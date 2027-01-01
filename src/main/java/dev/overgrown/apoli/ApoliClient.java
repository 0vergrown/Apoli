package dev.overgrown.apoli;

import dev.overgrown.apoli.client.*;
import dev.overgrown.apoli.effects.CustomEffectNetworking;
import dev.overgrown.apoli.keybind.HeldKeys;
import dev.overgrown.apoli.client.rope.RopeClientManager;
import dev.overgrown.apoli.client.rope.RopeRenderer;
import dev.overgrown.apoli.client.rope.VerletRopeState;
import dev.overgrown.apoli.network.payload.ApplyVelocityS2C;
import dev.overgrown.apoli.network.payload.KeyHeldC2S;
import dev.overgrown.apoli.network.payload.PowerActivatedS2C;
import dev.overgrown.apoli.network.payload.RopeCreateS2C;
import dev.overgrown.apoli.network.payload.RopeDeleteS2C;
import dev.overgrown.apoli.network.payload.RopeVerletLengthS2C;
import dev.overgrown.apoli.network.payload.SyncEntityPowersS2C;
import dev.overgrown.apoli.network.payload.SyncKeybindsS2C;
import dev.overgrown.apoli.network.payload.SyncPowersS2C;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import io.netty.buffer.Unpooled;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;

public final class ApoliClient implements ClientModInitializer {
    private static final net.minecraft.client.KeyMapping SKILL_TREE_KEY = new net.minecraft.client.KeyMapping(
        "key.apoli.skill_tree", com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM,
        org.lwjgl.glfw.GLFW.GLFW_KEY_K, "key.categories.apoli");


    @Override
    public void onInitializeClient() {
        net.minecraft.client.gui.screens.MenuScreens.register(dev.overgrown.apoli.gui.ApoliMenus.gui(),
            dev.overgrown.apoli.client.gui.GuiScreen::new);
        net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.registerKeyBinding(SKILL_TREE_KEY);
        net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(
            dev.overgrown.apoli.entity.ApoliEntities.CUSTOM_PROJECTILE,
            dev.overgrown.apoli.client.CustomProjectileRenderer::new);
        if (dev.overgrown.apoli.compat.ModCompat.FLYWHEEL) {
            dev.overgrown.apoli.compat.flywheel.CustomProjectileVisualizer.register(
                dev.overgrown.apoli.entity.ApoliEntities.CUSTOM_PROJECTILE);
        }

        net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry.getInstance().register(
            dev.overgrown.apoli.particle.ApoliParticles.CUSTOM,
            new dev.overgrown.apoli.client.particle.CustomParticle.Provider());

        net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry.registerModelLayer(
            dev.overgrown.apoli.client.summon.SummonModelLayers.MINION,
            dev.overgrown.apoli.client.summon.MinionModel::createBodyLayer);
        net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry.registerModelLayer(
            dev.overgrown.apoli.client.summon.SummonModelLayers.CLONE,
            () -> net.minecraft.client.model.geom.builders.LayerDefinition.create(
                net.minecraft.client.model.PlayerModel.createMesh(net.minecraft.client.model.geom.builders.CubeDeformation.NONE, false), 64, 64));
        net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry.registerModelLayer(
            dev.overgrown.apoli.client.summon.SummonModelLayers.CLONE_SLIM,
            () -> net.minecraft.client.model.geom.builders.LayerDefinition.create(
                net.minecraft.client.model.PlayerModel.createMesh(net.minecraft.client.model.geom.builders.CubeDeformation.NONE, true), 64, 64));
        net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(
            dev.overgrown.apoli.entity.ApoliEntities.MINION,
            dev.overgrown.apoli.client.summon.MinionRenderer::new);
        net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(
            dev.overgrown.apoli.entity.ApoliEntities.CLONE,
            dev.overgrown.apoli.client.summon.CloneRenderer::new);

        PowerContainerAttachment.setClientLookup(dev.overgrown.apoli.client.ClientPowerState::containerFor);
        dev.overgrown.apoli.power.builtin.EntitySetPower.setClientView(dev.overgrown.apoli.client.ClientEntitySets.VIEW);

        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents.ENTITY_LOAD.register((entity, level) ->
            dev.overgrown.apoli.client.ClientScales.onLoad(entity));
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
            dev.overgrown.apoli.client.ClientPowerState.removeEntity(entity.getId());
            dev.overgrown.apoli.client.ClientLabelState.removeEntity(entity.getId());
            dev.overgrown.apoli.client.ClientScales.forget(entity.getId());
            dev.overgrown.apoli.client.ClientAnswers.forget(entity.getId());
        });

        dev.overgrown.apoli.answer.Question.setClientLookup(dev.overgrown.apoli.client.ClientAnswers::find);
        dev.overgrown.apoli.power.PowerResources.setClientCooldownLookup((owner, powerId) ->
            dev.overgrown.apoli.compat.replay.Replays.isOwn(owner)
                ? dev.overgrown.apoli.client.ClientPowerState.getCooldown(powerId)
                : 0);

        dev.overgrown.apoli.condition.builtin.entity.FpsCondition.setClientFps(() -> net.minecraft.client.Minecraft.getInstance().getFps());

        HeldKeys.setClientLookup((entity, key, grace) ->
            entity == Minecraft.getInstance().player && KeyPressWatcher.isLocalHeld(key, grace));
        KeyPressWatcher.setSender(keys -> {
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
            new KeyHeldC2S(keys).write(buf);
            ClientPlayNetworking.send(KeyHeldC2S.CHANNEL, buf);
        });
        KeyReleases.setSender(power -> {
            if (!ClientPlayNetworking.canSend(dev.overgrown.apoli.network.payload.PowerReleaseC2S.CHANNEL)) return;
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
            new dev.overgrown.apoli.network.payload.PowerReleaseC2S(power).write(buf);
            ClientPlayNetworking.send(dev.overgrown.apoli.network.payload.PowerReleaseC2S.CHANNEL, buf);
        });

        dev.overgrown.apoli.data.expr.ScreenMetrics.setSource(new dev.overgrown.apoli.data.expr.ScreenMetrics.Source() {
            @Override
            public boolean available() {
                return com.mojang.blaze3d.systems.RenderSystem.isOnRenderThread();
            }

            @Override
            public double guiScale() {
                return net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScale();
            }

            @Override
            public double guiWidth() {
                return net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScaledWidth();
            }

            @Override
            public double guiHeight() {
                return net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScaledHeight();
            }

            @Override
            public double windowWidth() {
                return net.minecraft.client.Minecraft.getInstance().getWindow().getWidth();
            }

            @Override
            public double windowHeight() {
                return net.minecraft.client.Minecraft.getInstance().getWindow().getHeight();
            }
        });
        dev.overgrown.apoli.power.builtin.ItemOnItemHandler.setCreativeRelay((player, slot, carried, primary) -> {
            if (!ClientPlayNetworking.canSend(dev.overgrown.apoli.network.payload.ItemOnItemC2S.CHANNEL)) return false;
            net.minecraft.world.inventory.InventoryMenu menu = player.inventoryMenu;
            if (slot.index < 0 || slot.index >= menu.slots.size() || menu.slots.get(slot.index) != slot) return false;
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
            new dev.overgrown.apoli.network.payload.ItemOnItemC2S(slot.index, primary, carried.copy()).write(buf);
            ClientPlayNetworking.send(dev.overgrown.apoli.network.payload.ItemOnItemC2S.CHANNEL, buf);
            return true;
        });
        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.CarriedItemS2C.CHANNEL, (mc, handler, buf, sender) -> {
            dev.overgrown.apoli.network.payload.CarriedItemS2C payload = dev.overgrown.apoli.network.payload.CarriedItemS2C.read(buf);
            mc.execute(() -> {
                if (mc.player != null) mc.player.containerMenu.setCarried(payload.stack());
            });
        });

        ClientPlayNetworking.registerGlobalReceiver(CustomEffectNetworking.SyncCustomEffectsPacket.CHANNEL, (mc, listener, byteBuf, sender) -> SyncCustomEffectRegistry.sync(mc, byteBuf, sender));
        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.enchantment.EnchantmentNetworking.SyncEnchantmentsPacket.CHANNEL,
            (mc, listener, byteBuf, sender) -> dev.overgrown.apoli.client.SyncEnchantmentRegistry.sync(mc, listener, byteBuf));
        ClientPlayConnectionEvents.DISCONNECT.register((listener, mc) ->
            dev.overgrown.apoli.client.SyncEnchantmentRegistry.disconnect(mc));

        ClientPlayNetworking.registerGlobalReceiver(SyncPowersS2C.CHANNEL, (mc, handler, buf, sender) -> {
            SyncPowersS2C payload = SyncPowersS2C.read(buf);
            mc.execute(() -> ClientPowerState.applyPowersSync(payload));
        });

        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.SyncPowersChunkS2C.CHANNEL,
            (mc, handler, buf, sender) -> {
                dev.overgrown.apoli.network.payload.SyncPowersChunkS2C payload =
                    dev.overgrown.apoli.network.payload.SyncPowersChunkS2C.read(buf);
                mc.execute(() -> ClientPowerState.applyPowersChunk(payload));
            });

        ClientPlayNetworking.registerGlobalReceiver(
            dev.overgrown.apoli.network.payload.SyncResourceTablesS2C.CHANNEL, (mc, handler, buf, sender) -> {
                dev.overgrown.apoli.network.payload.SyncResourceTablesS2C tables =
                    dev.overgrown.apoli.network.payload.SyncResourceTablesS2C.read(buf);
                mc.execute(() -> ClientPowerState.applyResourceTables(tables));
            });

        ClientPlayNetworking.registerGlobalReceiver(SyncEntityPowersS2C.CHANNEL, (mc, handler, buf, sender) -> {
            SyncEntityPowersS2C payload = SyncEntityPowersS2C.read(buf);
            mc.execute(() -> ClientPowerState.applyEntityPowersSync(payload));
        });

        ClientPlayNetworking.registerGlobalReceiver(
            dev.overgrown.apoli.network.payload.DevModeS2C.CHANNEL, (mc, handler, buf, sender) -> {
                dev.overgrown.apoli.network.payload.DevModeS2C mode =
                    dev.overgrown.apoli.network.payload.DevModeS2C.read(buf);
                mc.execute(() -> dev.overgrown.apoli.client.ClientDevMode.set(mode.enabled()));
            });

        ClientPlayNetworking.registerGlobalReceiver(
            dev.overgrown.apoli.network.payload.SyncEntitySetsS2C.CHANNEL, (mc, handler, buf, sender) -> {
                dev.overgrown.apoli.network.payload.SyncEntitySetsS2C sets =
                    dev.overgrown.apoli.network.payload.SyncEntitySetsS2C.read(buf);
                mc.execute(() -> dev.overgrown.apoli.client.ClientEntitySets.apply(sets.powerId(), sets.members()));
            });

        ClientPlayNetworking.registerGlobalReceiver(
            dev.overgrown.apoli.network.payload.SyncTrackedEntitySetS2C.CHANNEL, (mc, handler, buf, sender) -> {
                dev.overgrown.apoli.network.payload.SyncTrackedEntitySetS2C sets =
                    dev.overgrown.apoli.network.payload.SyncTrackedEntitySetS2C.read(buf);
                mc.execute(() -> dev.overgrown.apoli.client.ClientEntitySets.applyTracked(
                    sets.owner(), sets.powerId(), sets.members()));
            });

        ClientPlayNetworking.registerGlobalReceiver(
            dev.overgrown.apoli.network.payload.SyncAuxValuesS2C.CHANNEL, (mc, handler, buf, sender) -> {
                dev.overgrown.apoli.network.payload.SyncAuxValuesS2C aux =
                    dev.overgrown.apoli.network.payload.SyncAuxValuesS2C.read(buf);
                mc.execute(() -> ClientPowerState.applyAuxValues(aux));
            });

        ClientPlayNetworking.registerGlobalReceiver(
            dev.overgrown.apoli.network.payload.BlockGlowsS2C.CHANNEL, (mc, handler, buf, sender) -> {
                dev.overgrown.apoli.network.payload.BlockGlowsS2C glows =
                    dev.overgrown.apoli.network.payload.BlockGlowsS2C.read(buf);
                mc.execute(() -> dev.overgrown.apoli.client.glow.ClientBlockGlows.apply(glows));
            });

        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.mobai.PilotNetwork.RoutePayload.CHANNEL, (mc, handler, buf, sender) -> {
            dev.overgrown.apoli.mobai.PilotNetwork.RoutePayload payload = dev.overgrown.apoli.mobai.PilotNetwork.RoutePayload.read(buf);
            mc.execute(() -> dev.overgrown.apoli.mobai.client.PilotClient.receive(payload));
        });
        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.mobai.PilotNetwork.DrivePayload.CHANNEL, (mc, handler, buf, sender) -> {
            dev.overgrown.apoli.mobai.PilotNetwork.DrivePayload payload = dev.overgrown.apoli.mobai.PilotNetwork.DrivePayload.read(buf);
            mc.execute(() -> dev.overgrown.apoli.mobai.client.PilotClient.receive(payload));
        });
        dev.overgrown.apoli.mobai.client.PilotClient.init();
        net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(
            dev.overgrown.apoli.mobai.PlayerPilot.TYPE, net.minecraft.client.renderer.entity.NoopRenderer::new);

        ClientPlayNetworking.registerGlobalReceiver(PowerActivatedS2C.CHANNEL, (mc, handler, buf, sender) -> {
            PowerActivatedS2C payload = PowerActivatedS2C.read(buf);
            mc.execute(() -> ClientPowerState.setCooldown(payload.power(), payload.cooldown()));
        });

        ClientPlayNetworking.registerGlobalReceiver(SyncKeybindsS2C.CHANNEL, (mc, handler, buf, sender) -> {
            SyncKeybindsS2C payload = SyncKeybindsS2C.read(buf);
            mc.execute(() -> DynamicKeyMappingManager.applyKeybinds(payload.keybinds()));
        });

        if (dev.overgrown.apoli.compat.ModCompat.POINT_BLANK) {
            ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.GunAmmoS2C.CHANNEL, (mc, handler, buf, sender) -> {
                dev.overgrown.apoli.network.payload.GunAmmoS2C payload = dev.overgrown.apoli.network.payload.GunAmmoS2C.read(buf);
                mc.execute(() -> dev.overgrown.apoli.compat.pointblank.PointBlankClient.onAmmo(payload));
            });
        }

        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.GameRulesS2C.CHANNEL, (mc, handler, buf, sender) -> {
            dev.overgrown.apoli.network.payload.GameRulesS2C payload = dev.overgrown.apoli.network.payload.GameRulesS2C.read(buf);
            mc.execute(() -> dev.overgrown.apoli.gamerule.DataGameRules.applyClient(payload.values()));
        });
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) ->
            mc.execute(dev.overgrown.apoli.gamerule.DataGameRules::clearClient));

        ClientPlayNetworking.registerGlobalReceiver(
            dev.overgrown.apoli.network.payload.PowerInventoryS2C.CHANNEL, (mc, handler, buf, sender) -> {
                dev.overgrown.apoli.network.payload.PowerInventoryS2C payload =
                    dev.overgrown.apoli.network.payload.PowerInventoryS2C.read(buf);
                mc.execute(() -> dev.overgrown.apoli.client.ClientPowerState.applyPowerInventory(payload));
            });

        ClientPlayNetworking.registerGlobalReceiver(
            dev.overgrown.apoli.network.payload.DamagePowersS2C.CHANNEL, (mc, handler, buf, sender) -> {
                dev.overgrown.apoli.network.payload.DamagePowersS2C payload =
                    dev.overgrown.apoli.network.payload.DamagePowersS2C.read(buf);
                mc.execute(() -> dev.overgrown.apoli.client.DamageNumberPowers.receive(payload));
            });

        ClientPlayNetworking.registerGlobalReceiver(
            dev.overgrown.apoli.network.payload.BackpackStateS2C.CHANNEL, (mc, handler, buf, sender) -> {
                dev.overgrown.apoli.network.payload.BackpackStateS2C payload =
                    dev.overgrown.apoli.network.payload.BackpackStateS2C.read(buf);
                mc.execute(() -> dev.overgrown.apoli.compat.backpack.ClientBackpacks.receive(payload));
            });

        ClientPlayNetworking.registerGlobalReceiver(
            dev.overgrown.apoli.network.payload.TriggerAnimationS2C.CHANNEL, (mc, handler, buf, sender) -> {
                dev.overgrown.apoli.network.payload.TriggerAnimationS2C payload =
                    dev.overgrown.apoli.network.payload.TriggerAnimationS2C.read(buf);
                mc.execute(() -> dev.overgrown.apoli.client.render.AnimationTriggers.receive(payload));
            });

        ClientPlayNetworking.registerGlobalReceiver(
            dev.overgrown.apoli.network.payload.MountOffsetS2C.CHANNEL, (mc, handler, buf, sender) -> {
                dev.overgrown.apoli.network.payload.MountOffsetS2C payload =
                    dev.overgrown.apoli.network.payload.MountOffsetS2C.read(buf);
                mc.execute(() -> dev.overgrown.apoli.mount.MountOffsets.putClient(payload.passengerId(),
                    new dev.overgrown.apoli.mount.MountOffsets.Offset(
                        payload.x(), payload.y(), payload.z(), payload.space(), payload.rotation())));
            });

        ClientPlayNetworking.registerGlobalReceiver(
            dev.overgrown.apoli.network.payload.AnchoredParticlesS2C.CHANNEL, (mc, handler, buf, sender) -> {
                dev.overgrown.apoli.network.payload.AnchoredParticlesS2C payload =
                    dev.overgrown.apoli.network.payload.AnchoredParticlesS2C.read(buf);
                mc.execute(() -> dev.overgrown.apoli.client.particle.AnchoredParticleClient.enqueue(payload));
            });

        ClientPlayNetworking.registerGlobalReceiver(
            dev.overgrown.apoli.network.payload.RayParticlesS2C.CHANNEL, (mc, handler, buf, sender) -> {
                dev.overgrown.apoli.network.payload.RayParticlesS2C payload =
                    dev.overgrown.apoli.network.payload.RayParticlesS2C.read(buf);
                mc.execute(() -> dev.overgrown.apoli.client.particle.RayParticleClient.spawn(payload));
            });

        dev.overgrown.apoli.power.builtin.InventoryPower.setClientLookup((holder, powerId) ->
            dev.overgrown.apoli.compat.replay.Replays.isOwn(holder)
                ? dev.overgrown.apoli.client.ClientPowerState.powerInventory(powerId)
                : null);

        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.ScaleSyncS2C.CHANNEL,
            (client, handler, buf, sender) -> {
                dev.overgrown.apoli.network.payload.ScaleSyncS2C payload =
                    dev.overgrown.apoli.network.payload.ScaleSyncS2C.read(buf);
                client.execute(() -> dev.overgrown.apoli.client.ClientScales.receive(payload));
            });

        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.HolderAnswersS2C.CHANNEL,
            (client, handler, buf, sender) -> {
                dev.overgrown.apoli.network.payload.HolderAnswersS2C payload =
                    dev.overgrown.apoli.network.payload.HolderAnswersS2C.read(buf);
                client.execute(() -> dev.overgrown.apoli.client.ClientAnswers.apply(payload));
            });

        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.TickRateS2C.CHANNEL,
            (client, handler, buf, sender) -> {
                dev.overgrown.apoli.network.payload.TickRateS2C payload =
                    dev.overgrown.apoli.network.payload.TickRateS2C.read(buf);
                client.execute(() -> dev.overgrown.apoli.client.ClientTickRates.set(
                    payload.entityId(), payload.rate(), payload.baseRate()));
            });

        ClientPlayNetworking.registerGlobalReceiver(ApplyVelocityS2C.CHANNEL, (mc, handler, buf, sender) -> {
            ApplyVelocityS2C payload = ApplyVelocityS2C.read(buf);
            mc.execute(() -> {
                if (mc.level == null) return;
                net.minecraft.world.entity.Entity e = mc.level.getEntity(payload.entityId());
                if (e == null) return;
                net.minecraft.world.phys.Vec3 delta = new net.minecraft.world.phys.Vec3(payload.x(), payload.y(), payload.z());
                e.setDeltaMovement(payload.set() ? delta : e.getDeltaMovement().add(delta));
            });
        });

        dev.overgrown.apoli.client.disguise.ClientDisguiseManager.install();
        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.DisguiseUpdateS2C.CHANNEL, (mc, handler, buf, sender) -> {
            dev.overgrown.apoli.network.payload.DisguiseUpdateS2C payload = dev.overgrown.apoli.network.payload.DisguiseUpdateS2C.read(buf);
            mc.execute(() -> payload.data().ifPresentOrElse(
                data -> dev.overgrown.apoli.client.disguise.ClientDisguiseManager.apply(payload.entityId(), data),
                () -> dev.overgrown.apoli.client.disguise.ClientDisguiseManager.remove(payload.entityId())));
        });

        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.ProtocolVersionPayload.CHANNEL, (mc, handler, buf, sender) -> {
            dev.overgrown.apoli.network.payload.ProtocolVersionPayload payload =
                dev.overgrown.apoli.network.payload.ProtocolVersionPayload.read(buf);
            mc.execute(() -> dev.overgrown.apoli.client.ClientProtocolState.setServerVersion(payload.version()));
        });

        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.TextDisplayS2C.CHANNEL, (mc, handler, buf, sender) -> {
            dev.overgrown.apoli.network.payload.TextDisplayS2C payload = dev.overgrown.apoli.network.payload.TextDisplayS2C.read(buf);
            mc.execute(() -> dev.overgrown.apoli.client.TextOverlayRenderer.apply(payload));
        });

        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.ShowToastS2C.CHANNEL, (mc, handler, buf, sender) -> {
            dev.overgrown.apoli.network.payload.ShowToastS2C payload = dev.overgrown.apoli.network.payload.ShowToastS2C.read(buf);
            mc.execute(() -> dev.overgrown.apoli.client.PowerToast.show(payload));
        });

        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.BedlessSleepS2C.CHANNEL, (mc, handler, buf, sender) -> {
            dev.overgrown.apoli.network.payload.BedlessSleepS2C payload = dev.overgrown.apoli.network.payload.BedlessSleepS2C.read(buf);
            mc.execute(() -> dev.overgrown.apoli.entity.sleep.BedlessSleep.applyClient(payload.entityId(), payload.facing(), mc.level));
        });

        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.StopSoundS2C.CHANNEL, (mc, handler, buf, sender) -> {
            dev.overgrown.apoli.network.payload.StopSoundS2C payload = dev.overgrown.apoli.network.payload.StopSoundS2C.read(buf);
            mc.execute(() -> dev.overgrown.apoli.client.sound.SoundStopper.apply(payload));
        });

        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.RotationS2C.CHANNEL, (mc, handler, buf, sender) -> {
            dev.overgrown.apoli.network.payload.RotationS2C payload = dev.overgrown.apoli.network.payload.RotationS2C.read(buf);
            mc.execute(() -> {
                if (mc.player == null) return;
                dev.overgrown.apoli.entity.Rotations.apply(mc.player, payload.yaw(), payload.pitch(), payload.relative());
            });
        });

        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.LabelUpdateS2C.CHANNEL, (mc, handler, buf, sender) -> {
            dev.overgrown.apoli.network.payload.LabelUpdateS2C payload = dev.overgrown.apoli.network.payload.LabelUpdateS2C.read(buf);
            mc.execute(() -> dev.overgrown.apoli.client.ClientLabelState.apply(payload.entityId(), payload.texts()));
        });

        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.PossessionSyncS2C.CHANNEL, (mc, handler, buf, sender) -> {
            dev.overgrown.apoli.network.payload.PossessionSyncS2C payload = dev.overgrown.apoli.network.payload.PossessionSyncS2C.read(buf);
            mc.execute(() -> dev.overgrown.apoli.client.possession.ClientPossession.apply(payload.possessorId(), payload.hostId()));
        });

        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.GuiStateS2C.CHANNEL, (mc, handler, buf, sender) -> {
            dev.overgrown.apoli.network.payload.GuiStateS2C payload = dev.overgrown.apoli.network.payload.GuiStateS2C.read(buf);
            mc.execute(() -> dev.overgrown.apoli.client.gui.GuiNet.applyState(payload));
        });

        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.ForceKeyS2C.CHANNEL, (mc, handler, buf, sender) -> {
            dev.overgrown.apoli.network.payload.ForceKeyS2C payload = dev.overgrown.apoli.network.payload.ForceKeyS2C.read(buf);
            mc.execute(() -> dev.overgrown.apoli.client.ForcedKeys.force(payload.key(), payload.duration(), payload.release()));
        });

        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.SyncResolvedPowersS2C.CHANNEL, (mc, handler, buf, sender) -> {
            dev.overgrown.apoli.network.payload.SyncResolvedPowersS2C payload = dev.overgrown.apoli.network.payload.SyncResolvedPowersS2C.read(buf);
            mc.execute(() -> dev.overgrown.apoli.client.ClientResolvedPowers.apply(payload));
        });

        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.SetPerspectiveS2C.CHANNEL, (mc, handler, buf, sender) -> {
            dev.overgrown.apoli.network.payload.SetPerspectiveS2C payload = dev.overgrown.apoli.network.payload.SetPerspectiveS2C.read(buf);
            mc.execute(() -> dev.overgrown.apoli.client.camera.CameraController.setPerspective(mc, payload.perspective()));
        });

        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.SyncShaderS2C.CHANNEL, (mc, handler, buf, sender) -> {
            dev.overgrown.apoli.network.payload.SyncShaderS2C payload = dev.overgrown.apoli.network.payload.SyncShaderS2C.read(buf);
            mc.execute(() -> dev.overgrown.apoli.client.ShaderPowerState.accept(payload.shader(), payload.toggleable()));
        });

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
            new dev.overgrown.apoli.network.payload.ProtocolVersionPayload(
                dev.overgrown.apoli.network.ProtocolCompat.VERSION).write(buf);
            ClientPlayNetworking.send(dev.overgrown.apoli.network.payload.ProtocolVersionPayload.CHANNEL, buf);
        });

        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.SkillDefsSyncS2C.CHANNEL, (mc, handler, buf, sender) -> {
            dev.overgrown.apoli.network.payload.SkillDefsSyncS2C payload = dev.overgrown.apoli.network.payload.SkillDefsSyncS2C.read(buf);
            mc.execute(() -> dev.overgrown.apoli.client.skill.ClientSkillState.applyDefs(payload));
        });

        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.SkillStateSyncS2C.CHANNEL, (mc, handler, buf, sender) -> {
            dev.overgrown.apoli.network.payload.SkillStateSyncS2C payload = dev.overgrown.apoli.network.payload.SkillStateSyncS2C.read(buf);
            mc.execute(() -> dev.overgrown.apoli.client.skill.ClientSkillState.applyState(payload));
        });

        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.RadialMenuOpenS2C.CHANNEL, (mc, handler, buf, sender) -> {
            dev.overgrown.apoli.network.payload.RadialMenuOpenS2C payload = dev.overgrown.apoli.network.payload.RadialMenuOpenS2C.read(buf);
            mc.execute(() -> mc.setScreen(new dev.overgrown.apoli.client.radial.RadialMenuScreen(payload)));
        });

        ClientPlayNetworking.registerGlobalReceiver(RopeCreateS2C.CHANNEL, (mc, handler, buf, sender) -> {
            RopeCreateS2C payload = RopeCreateS2C.read(buf);
            mc.execute(() -> {
                if (mc.level != null) RopeClientManager.attach(payload, mc.level);
            });
        });

        ClientPlayNetworking.registerGlobalReceiver(RopeDeleteS2C.CHANNEL, (mc, handler, buf, sender) -> {
            RopeDeleteS2C payload = RopeDeleteS2C.read(buf);
            mc.execute(() -> RopeClientManager.detach(payload.id()));
        });

        ClientPlayNetworking.registerGlobalReceiver(RopeVerletLengthS2C.CHANNEL, (mc, handler, buf, sender) -> {
            RopeVerletLengthS2C payload = RopeVerletLengthS2C.read(buf);
            mc.execute(() -> {
                VerletRopeState rope = RopeClientManager.get(payload.id());
                if (rope != null) rope.targetLength = payload.length();
            });
        });

        net.fabricmc.fabric.api.resource.ResourceManagerHelper.get(net.minecraft.server.packs.PackType.CLIENT_RESOURCES)
            .registerReloadListener(new net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener() {
                @Override
                public net.minecraft.resources.ResourceLocation getFabricId() {
                    return Apoli.id("figura_avatars");
                }

                @Override
                public void onResourceManagerReload(net.minecraft.server.packs.resources.ResourceManager manager) {
                    dev.overgrown.apoli.compat.figura.FiguraModelPowerManager.onResourcesReloaded();
                    dev.overgrown.apoli.client.ShaderPowerState.invalidate();
                    dev.overgrown.apoli.client.particle.ParticleSheet.clearCache();
                    dev.overgrown.apoli.client.particle.ParticleTextures.clearCache();
                    dev.overgrown.apoli.client.render.AnimatedTextures.clearCache();
                    dev.overgrown.apoli.client.render.ShaderAlpha.clear();
                    dev.overgrown.apoli.client.render.ModelPreloader.onResourcesReloaded();
                    dev.overgrown.apoli.client.TextureFallbacks.clear();
                }
            });

        net.fabricmc.fabric.api.resource.ResourceManagerHelper.get(net.minecraft.server.packs.PackType.CLIENT_RESOURCES)
            .registerReloadListener(dev.overgrown.apoli.client.render.CustomModelManager.INSTANCE);
        net.fabricmc.fabric.api.resource.ResourceManagerHelper.get(net.minecraft.server.packs.PackType.CLIENT_RESOURCES)
            .registerReloadListener(dev.overgrown.apoli.client.render.AnimationManager.INSTANCE);
        dev.overgrown.apoli.packassets.client.ClientPackTextures.init();
        dev.overgrown.apoli.packassets.client.ClientPackAssets.init();
        dev.overgrown.apoli.client.retexture.RetextureClient.init();
        dev.overgrown.apoli.strings.client.ClientGuiStrings.registerEvents();

        if (dev.overgrown.apoli.compat.ModCompat.LAMBDYNLIGHTS) {
            dev.overgrown.apoli.compat.lambdynlights.LambDynamicLightsCompat.init();
        }
        if (dev.overgrown.apoli.compat.ModCompat.EXPOSURE) {
            dev.overgrown.apoli.compat.exposure.client.PictureTemplate.register();
            dev.overgrown.apoli.compat.exposure.client.PictureClicks.init();
        }
        if (dev.overgrown.apoli.compat.ModCompat.EARS) {
            dev.overgrown.apoli.compat.ears.EarsCompat.init();
        }
        if (dev.overgrown.apoli.compat.ModCompat.ENTITY_MODEL_FEATURES) {
            dev.overgrown.apoli.compat.entitymodelfeatures.EntityModelFeaturesCompat.init();
        }

        ClientTickEvents.START_CLIENT_TICK.register(mc -> {
            if (mc.player != null && !mc.isPaused()) ApoliKeyHandler.onClientTick();
        });

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            dev.overgrown.apoli.power.builtin.ModifyEnchantmentLevelHandler.clientTick(mc.player);
            dev.overgrown.apoli.client.CursorSpeedState.tick(mc);
            dev.overgrown.apoli.client.render.ModelPreloader.tick();
            dev.overgrown.apoli.client.MouseMovementWatcher.clientTick(mc);
            dev.overgrown.apoli.client.render.ClientRenderFlags.clientTick(mc);
            dev.overgrown.apoli.client.render.BlockRenderRules.clientTick(mc);
            dev.overgrown.apoli.client.glow.ClientBlockGlows.clientTick(mc);
            dev.overgrown.apoli.client.glow.BlockGlowScanner.clientTick(mc);
            dev.overgrown.apoli.client.light.EntityLights.clientTick(mc);
            if (dev.overgrown.apoli.compat.ModCompat.FLYWHEEL) {
                dev.overgrown.apoli.compat.flywheel.FlywheelBridge.clientTick(mc);
            }
            if (mc.player != null && !mc.isPaused()) {
                while (SKILL_TREE_KEY.consumeClick()) {
                    if (mc.screen == null && dev.overgrown.apoli.client.skill.ClientSkillState.hasAnyTree()) {
                        if (net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.canSend(dev.overgrown.apoli.network.payload.RequestSkillStateC2S.CHANNEL)) {
                            net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(dev.overgrown.apoli.network.payload.RequestSkillStateC2S.CHANNEL, net.fabricmc.fabric.api.networking.v1.PacketByteBufs.create());
                        }
                        mc.setScreen(new dev.overgrown.apoli.client.skill.SkillTreeScreen());
                    }
                }
            }
            PhasingRenderState.clientTick(mc);
            RopeClientManager.tick();
            dev.overgrown.apoli.client.TextOverlayRenderer.tick();
            dev.overgrown.apoli.compat.replay.ReplayProgress.tick(mc);
            dev.overgrown.apoli.client.disguise.ClientDisguiseManager.tick(mc);
            dev.overgrown.apoli.client.possession.ClientPossession.tick(mc);
            if (dev.overgrown.apoli.compat.ModCompat.FIGURA) {
                dev.overgrown.apoli.compat.figura.FiguraModelPowerManager.tick(mc);
            }
            dev.overgrown.apoli.client.PlayerModelTypeReporter.tick(mc);
            dev.overgrown.apoli.client.CameraPerspectiveReporter.tick(mc);
            dev.overgrown.apoli.client.ClientResolvedPowers.tick(mc);
            dev.overgrown.apoli.client.camera.CameraController.clientTick(mc);
            dev.overgrown.apoli.client.ForcedKeys.tick();
            dev.overgrown.apoli.power.builtin.ModifyFogInterpolator.tick(mc.player);
        });

        WorldRenderEvents.AFTER_ENTITIES.register(RopeRenderer::render);

        HudRenderCallback.EVENT.register(dev.overgrown.apoli.client.TextOverlayRenderer::renderBehind);
        HudRenderCallback.EVENT.register(OverlayRenderer::renderBelowHud);
        HudRenderCallback.EVENT.register(PowerHudRenderer::render);
        HudRenderCallback.EVENT.register(dev.overgrown.apoli.client.TextOverlayRenderer::render);
        HudRenderCallback.EVENT.register(OverlayRenderer::renderAboveHud);
        HudRenderCallback.EVENT.register(dev.overgrown.apoli.client.TextOverlayRenderer::renderInFront);
        HudRenderCallback.EVENT.register(dev.overgrown.apoli.client.DevHudRenderer::render);
    }

    public static void clearSession() {
        DynamicKeyMappingManager.unregisterAll();
        ClientPowerState.clear();
        KeyReleases.clear();
        StatusBarTextures.clear();
        dev.overgrown.apoli.client.ClientEntitySets.clear();
        dev.overgrown.apoli.client.ClientDevMode.clear();
        dev.overgrown.apoli.mount.MountOffsets.clearClient();
        dev.overgrown.apoli.entity.sleep.BedlessSleep.clearClient();
        dev.overgrown.apoli.client.ShaderPowerState.clear();
        dev.overgrown.apoli.client.ScreenCloseKeys.clear();
        dev.overgrown.apoli.client.ClientResolvedPowers.clear();
        dev.overgrown.apoli.client.camera.CameraController.reset();
        dev.overgrown.apoli.client.CameraPerspectiveReporter.reset();
        dev.overgrown.apoli.client.render.BlockRenderRules.clear();
        dev.overgrown.apoli.client.glow.ClientBlockGlows.clear();
        dev.overgrown.apoli.client.light.EntityLights.clear();
        dev.overgrown.apoli.client.glow.BlockGlowScanner.clear();
        dev.overgrown.apoli.client.glow.BlockGlowRenderer.clear();
        dev.overgrown.apoli.client.render.ClientRenderFlags.clear();
        dev.overgrown.apoli.client.TextOverlayRenderer.clear();
        dev.overgrown.apoli.client.ClientLabelState.clear();
        dev.overgrown.apoli.client.ClientScales.clear();
        dev.overgrown.apoli.client.ClientAnswers.clear();
        dev.overgrown.apoli.client.ClientTickRates.clear();
        dev.overgrown.apoli.client.DamageNumberPowers.clear();
        dev.overgrown.apoli.compat.backpack.ClientBackpacks.clear();
        RopeClientManager.clear();
        KeyPressWatcher.reset();
        dev.overgrown.apoli.client.ApoliKeyMappings.reset();
        dev.overgrown.apoli.client.ForcedKeys.clear();
        dev.overgrown.apoli.client.BlockedKeys.clear();
        dev.overgrown.apoli.client.CursorSpeedState.reset();
        dev.overgrown.apoli.client.disguise.ClientDisguiseManager.clear();
        dev.overgrown.apoli.client.possession.ClientPossession.clear();
        dev.overgrown.apoli.client.skill.ClientSkillState.clear();
        dev.overgrown.apoli.compat.figura.FiguraModelPowerManager.clear();
        dev.overgrown.apoli.client.ClientProtocolState.reset();
    }
}
