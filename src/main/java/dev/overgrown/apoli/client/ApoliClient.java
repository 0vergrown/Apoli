package dev.overgrown.apoli.client;

import dev.overgrown.apoli.PowerContainerAttachment;
import dev.overgrown.apoli.effects.CustomEffectNetworking;
import dev.overgrown.apoli.keybind.HeldKeys;
import dev.overgrown.apoli.network.payload.KeyHeldC2S;
import dev.overgrown.apoli.client.rope.RopeClientManager;
import dev.overgrown.apoli.client.rope.RopeRenderer;
import dev.overgrown.apoli.client.rope.VerletRopeState;
import dev.overgrown.apoli.network.payload.ApplyVelocityS2C;
import dev.overgrown.apoli.network.payload.PowerActivatedS2C;
import dev.overgrown.apoli.network.payload.RopeCreateS2C;
import dev.overgrown.apoli.network.payload.RopeDeleteS2C;
import dev.overgrown.apoli.network.payload.RopeVerletLengthS2C;
import dev.overgrown.apoli.network.payload.SyncEntityPowersS2C;
import dev.overgrown.apoli.network.payload.SyncKeybindsS2C;
import dev.overgrown.apoli.network.payload.SyncPowersS2C;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

public final class ApoliClient implements ClientModInitializer {
    private static final net.minecraft.client.KeyMapping SKILL_TREE_KEY = new net.minecraft.client.KeyMapping(
        "key.apoli.skill_tree", com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM,
        org.lwjgl.glfw.GLFW.GLFW_KEY_K, "key.categories.apoli");

    @Override
    public void onInitializeClient() {
        net.minecraft.client.gui.screens.MenuScreens.register(dev.overgrown.apoli.gui.ApoliMenus.gui(),
            dev.overgrown.apoli.client.gui.GuiScreen::new);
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

        PowerContainerAttachment.setClientLookup(ClientPowerState::containerFor);
        dev.overgrown.apoli.power.builtin.EntitySetPower.setClientView(dev.overgrown.apoli.client.ClientEntitySets.VIEW);

        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            ClientScales.onLoad(entity);
            dev.overgrown.apoli.compat.replay.ReplayJournal.arrived(entity);
        });
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
            if (dev.overgrown.apoli.compat.replay.ReplayServers.running()) return;
            ClientPowerState.removeEntity(entity.getId());
            ClientLabelState.removeEntity(entity.getId());
            ClientScales.forget(entity.getId());
            ClientAnswers.forget(entity.getId());
            dev.overgrown.apoli.compat.replay.ReplaySnapshot.entityGone(entity.getId());
        });

        dev.overgrown.apoli.answer.Question.setClientLookup(dev.overgrown.apoli.client.ClientAnswers::find);
        dev.overgrown.apoli.power.PowerResources.setClientCooldownLookup((owner, powerId) ->
            dev.overgrown.apoli.compat.replay.Replays.isOwn(owner) ? ClientPowerState.getCooldown(powerId) : 0);

        dev.overgrown.apoli.condition.builtin.entity.FpsCondition.setClientFps(() -> net.minecraft.client.Minecraft.getInstance().getFps());

        HeldKeys.setClientLookup((entity, key, grace) ->
            entity == net.minecraft.client.Minecraft.getInstance().player && KeyPressWatcher.isLocalHeld(key, grace));
        KeyPressWatcher.setSender(keys -> ClientPlayNetworking.send(new KeyHeldC2S(keys)));
        KeyReleases.setSender(power -> {
            if (ClientPlayNetworking.canSend(dev.overgrown.apoli.network.payload.PowerReleaseC2S.TYPE)) {
                ClientPlayNetworking.send(new dev.overgrown.apoli.network.payload.PowerReleaseC2S(power));
            }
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
            if (!ClientPlayNetworking.canSend(dev.overgrown.apoli.network.payload.ItemOnItemC2S.TYPE)) return false;
            net.minecraft.world.inventory.InventoryMenu menu = player.inventoryMenu;
            if (slot.index < 0 || slot.index >= menu.slots.size() || menu.slots.get(slot.index) != slot) return false;
            ClientPlayNetworking.send(new dev.overgrown.apoli.network.payload.ItemOnItemC2S(slot.index, primary, carried.copy()));
            return true;
        });
        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.CarriedItemS2C.TYPE, (payload, context) ->
            context.client().execute(() -> {
                net.minecraft.client.player.LocalPlayer player = context.client().player;
                if (player != null) player.containerMenu.setCarried(payload.stack());
            }));

        ClientPlayNetworking.registerGlobalReceiver(CustomEffectNetworking.SyncCustomEffectsPayload.TYPE, SyncCustomEffectRegistry::onPlay);
        ClientConfigurationNetworking.registerGlobalReceiver(CustomEffectNetworking.SyncCustomEffectsPayload.TYPE, (payload, context) -> SyncCustomEffectRegistry.onConfiguration(payload));
        net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationConnectionEvents.COMPLETE.register((handler, client) ->
            SyncCustomEffectRegistry.onConfigurationComplete());
        net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationConnectionEvents.DISCONNECT.register((handler, client) ->
            SyncCustomEffectRegistry.onDisconnect());

        handle(dev.overgrown.apoli.network.payload.ReplaySnapshotS2C.TYPE, dev.overgrown.apoli.compat.replay.ReplaySnapshot::restore);
        handle(dev.overgrown.apoli.network.payload.ReplayTickS2C.TYPE, payload ->
            dev.overgrown.apoli.compat.replay.ReplayProgress.at(payload.tick(), payload.ahead(), false));
        receive(SyncPowersS2C.TYPE, ClientPowerState::applyPowersSync);
        receive(dev.overgrown.apoli.network.payload.SyncPowersChunkS2C.TYPE, ClientPowerState::applyPowersChunk);
        receive(dev.overgrown.apoli.network.payload.SyncResourceTablesS2C.TYPE, ClientPowerState::applyResourceTables);
        receive(SyncEntityPowersS2C.TYPE, ClientPowerState::applyEntityPowersSync);
        receive(dev.overgrown.apoli.network.payload.SyncAuxValuesS2C.TYPE, ClientPowerState::applyAuxValues);

        ClientPlayNetworking.registerGlobalReceiver(
            dev.overgrown.apoli.network.payload.DevModeS2C.TYPE, (payload, context) ->
                context.client().execute(() -> ClientDevMode.set(payload.enabled())));

        receive(dev.overgrown.apoli.network.payload.SyncEntitySetsS2C.TYPE, payload ->
            dev.overgrown.apoli.client.ClientEntitySets.apply(payload.powerId(), payload.members()));
        receive(dev.overgrown.apoli.network.payload.SyncTrackedEntitySetS2C.TYPE, payload ->
            dev.overgrown.apoli.client.ClientEntitySets.applyTracked(payload.owner(), payload.powerId(), payload.members()));

        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.mobai.PilotNetwork.RoutePayload.TYPE, (payload, context) ->
            context.client().execute(() -> dev.overgrown.apoli.mobai.client.PilotClient.receive(payload)));
        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.mobai.PilotNetwork.DrivePayload.TYPE, (payload, context) ->
            context.client().execute(() -> dev.overgrown.apoli.mobai.client.PilotClient.receive(payload)));
        dev.overgrown.apoli.mobai.client.PilotClient.init();
        net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(
            dev.overgrown.apoli.mobai.PlayerPilot.TYPE, net.minecraft.client.renderer.entity.NoopRenderer::new);

        receive(PowerActivatedS2C.TYPE, payload -> ClientPowerState.setCooldown(payload.power(), payload.cooldown()));

        ClientPlayNetworking.registerGlobalReceiver(SyncKeybindsS2C.TYPE, (payload, context) ->
            context.client().execute(() -> DynamicKeyMappingManager.applyKeybinds(payload.keybinds())));

        if (dev.overgrown.apoli.compat.ModCompat.POINT_BLANK) {
            ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.GunAmmoS2C.TYPE, (payload, context) ->
                context.client().execute(() -> dev.overgrown.apoli.compat.pointblank.PointBlankClient.onAmmo(payload)));
        }

        receive(dev.overgrown.apoli.network.payload.GameRulesS2C.TYPE, payload ->
            dev.overgrown.apoli.gamerule.DataGameRules.applyClient(payload.values()));
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) ->
            mc.execute(dev.overgrown.apoli.gamerule.DataGameRules::clearClient));

        receive(dev.overgrown.apoli.network.payload.PowerInventoryS2C.TYPE, ClientPowerState::applyPowerInventory);

        ClientPlayNetworking.registerGlobalReceiver(
            dev.overgrown.apoli.network.payload.BlockGlowsS2C.TYPE, (payload, context) ->
                context.client().execute(() -> dev.overgrown.apoli.client.glow.ClientBlockGlows.apply(payload)));

        dev.overgrown.apoli.power.builtin.InventoryPower.setClientLookup((holder, powerId) ->
            dev.overgrown.apoli.compat.replay.Replays.isOwn(holder) ? ClientPowerState.powerInventory(powerId) : null);

        receive(dev.overgrown.apoli.network.payload.MountOffsetS2C.TYPE, payload ->
            dev.overgrown.apoli.mount.MountOffsets.putClient(payload.passengerId(),
                new dev.overgrown.apoli.mount.MountOffsets.Offset(
                    payload.x(), payload.y(), payload.z(), payload.space(), payload.rotation())));

        ClientPlayNetworking.registerGlobalReceiver(
            dev.overgrown.apoli.network.payload.DamagePowersS2C.TYPE, (payload, context) -> DamageNumberPowers.receive(payload));

        receive(dev.overgrown.apoli.network.payload.TriggerAnimationS2C.TYPE,
            dev.overgrown.apoli.client.render.AnimationTriggers::receive);

        receive(dev.overgrown.apoli.network.payload.BackpackStateS2C.TYPE,
            dev.overgrown.apoli.compat.backpack.ClientBackpacks::receive);

        handle(dev.overgrown.apoli.network.payload.AnchoredParticlesS2C.TYPE, dev.overgrown.apoli.client.particle.AnchoredParticleClient::enqueue);
        handle(dev.overgrown.apoli.network.payload.RayParticlesS2C.TYPE, dev.overgrown.apoli.client.particle.RayParticleClient::spawn);

        receive(dev.overgrown.apoli.network.payload.ScaleSyncS2C.TYPE, ClientScales::receive);
        receive(dev.overgrown.apoli.network.payload.HolderAnswersS2C.TYPE, ClientAnswers::apply);
        receive(dev.overgrown.apoli.network.payload.TickRateS2C.TYPE, payload ->
            dev.overgrown.apoli.client.ClientTickRates.set(payload.entityId(), payload.rate(), payload.baseRate()));

        ClientPlayNetworking.registerGlobalReceiver(ApplyVelocityS2C.TYPE, (payload, context) ->
            context.client().execute(() -> {
                if (context.client().level == null) return;
                net.minecraft.world.entity.Entity e = context.client().level.getEntity(payload.entityId());
                if (e == null) return;
                net.minecraft.world.phys.Vec3 delta = new net.minecraft.world.phys.Vec3(payload.x(), payload.y(), payload.z());
                e.setDeltaMovement(payload.set() ? delta : e.getDeltaMovement().add(delta));
            }));

        dev.overgrown.apoli.client.disguise.ClientDisguiseManager.install();
        receive(dev.overgrown.apoli.network.payload.DisguiseUpdateS2C.TYPE, payload -> payload.data().ifPresentOrElse(
            data -> dev.overgrown.apoli.client.disguise.ClientDisguiseManager.apply(payload.entityId(), data),
            () -> dev.overgrown.apoli.client.disguise.ClientDisguiseManager.remove(payload.entityId())));

        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.ProtocolVersionPayload.TYPE, (payload, context) ->
            context.client().execute(() -> ClientProtocolState.setServerVersion(payload.version())));

        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.TextDisplayS2C.TYPE, (payload, context) ->
            context.client().execute(() -> TextOverlayRenderer.apply(payload)));
        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.ShowToastS2C.TYPE, (payload, context) ->
            context.client().execute(() -> PowerToast.show(payload)));
        java.util.function.Consumer<dev.overgrown.apoli.network.payload.BedlessSleepS2C> sleep = payload -> {
            dev.overgrown.apoli.entity.sleep.BedlessSleep.applyClient(
                payload.entityId(), payload.facing(), net.minecraft.client.Minecraft.getInstance().level);
            dev.overgrown.apoli.compat.replay.ReplaySnapshot.keep(payload);
        };
        dev.overgrown.apoli.compat.replay.Replays.receiver(dev.overgrown.apoli.network.payload.BedlessSleepS2C.TYPE, sleep);
        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.BedlessSleepS2C.TYPE, (payload, context) -> sleep.accept(payload));
        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.StopSoundS2C.TYPE, (payload, context) ->
            dev.overgrown.apoli.client.sound.SoundStopper.apply(payload));
        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.RotationS2C.TYPE, (payload, context) ->
            dev.overgrown.apoli.entity.Rotations.apply(context.player(), payload.yaw(), payload.pitch(), payload.relative()));
        receive(dev.overgrown.apoli.network.payload.LabelUpdateS2C.TYPE, payload ->
            ClientLabelState.apply(payload.entityId(), payload.texts()));
        receive(dev.overgrown.apoli.network.payload.PossessionSyncS2C.TYPE, payload ->
            dev.overgrown.apoli.client.possession.ClientPossession.apply(payload.possessorId(), payload.hostId()));
        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.GuiStateS2C.TYPE, (payload, context) ->
            context.client().execute(() -> dev.overgrown.apoli.client.gui.GuiNet.applyState(payload)));
        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.ForceKeyS2C.TYPE, (payload, context) ->
            context.client().execute(() -> ForcedKeys.force(payload.key(), payload.duration(), payload.release())));
        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.SyncShaderS2C.TYPE, (payload, context) ->
            context.client().execute(() -> ShaderPowerState.accept(payload.shader(), payload.toggleable())));
        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.SyncResolvedPowersS2C.TYPE, (payload, context) ->
            context.client().execute(() -> ClientResolvedPowers.apply(payload)));
        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.SetPerspectiveS2C.TYPE, (payload, context) ->
            context.client().execute(() -> dev.overgrown.apoli.client.camera.CameraController.setPerspective(
                context.client(), payload.perspective())));

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            ClientPlayNetworking.send(new dev.overgrown.apoli.network.payload.ProtocolVersionPayload(
                dev.overgrown.apoli.network.ProtocolCompat.VERSION));
        });

        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.SkillDefsSyncS2C.TYPE, (payload, context) ->
            context.client().execute(() -> dev.overgrown.apoli.client.skill.ClientSkillState.applyDefs(payload)));
        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.SkillStateSyncS2C.TYPE, (payload, context) ->
            context.client().execute(() -> dev.overgrown.apoli.client.skill.ClientSkillState.applyState(payload)));

        ClientPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.RadialMenuOpenS2C.TYPE, (payload, context) ->
            context.client().execute(() -> context.client().setScreen(new dev.overgrown.apoli.client.radial.RadialMenuScreen(payload))));

        receive(RopeCreateS2C.TYPE, payload -> {
            net.minecraft.client.multiplayer.ClientLevel level = net.minecraft.client.Minecraft.getInstance().level;
            if (level != null) RopeClientManager.attach(payload, level);
        });
        receive(RopeDeleteS2C.TYPE, payload -> RopeClientManager.detach(payload.id()));
        receive(RopeVerletLengthS2C.TYPE, payload -> {
            VerletRopeState rope = RopeClientManager.get(payload.id());
            if (rope != null) rope.targetLength = payload.length();
        });

        net.fabricmc.fabric.api.resource.ResourceManagerHelper.get(net.minecraft.server.packs.PackType.CLIENT_RESOURCES)
            .registerReloadListener(new net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener() {
                @Override
                public net.minecraft.resources.ResourceLocation getFabricId() {
                    return dev.overgrown.apoli.Apoli.id("figura_avatars");
                }

                @Override
                public void onResourceManagerReload(net.minecraft.server.packs.resources.ResourceManager manager) {
                    dev.overgrown.apoli.compat.figura.FiguraModelPowerManager.onResourcesReloaded();
                    IconRenderer.clearCache();
                    ShaderPowerState.invalidate();
                    dev.overgrown.apoli.client.particle.ParticleSheet.clearCache();
                    dev.overgrown.apoli.client.particle.ParticleTextures.clearCache();
                    dev.overgrown.apoli.client.render.AnimatedTextures.clearCache();
                    dev.overgrown.apoli.client.render.ShaderAlpha.clear();
                    dev.overgrown.apoli.client.render.ModelPreloader.onResourcesReloaded();
                    TextureFallbacks.clear();
                }
            });

        net.fabricmc.fabric.api.resource.ResourceManagerHelper.get(net.minecraft.server.packs.PackType.CLIENT_RESOURCES)
            .registerReloadListener(dev.overgrown.apoli.client.render.CustomModelManager.INSTANCE);
        net.fabricmc.fabric.api.resource.ResourceManagerHelper.get(net.minecraft.server.packs.PackType.CLIENT_RESOURCES)
            .registerReloadListener(dev.overgrown.apoli.client.render.AnimationManager.INSTANCE);
        dev.overgrown.apoli.packassets.client.ClientPackTextures.init();
        dev.overgrown.apoli.packassets.client.ClientPackAssets.init();
        dev.overgrown.apoli.strings.client.ClientGuiStrings.registerEvents();
        dev.overgrown.apoli.client.retexture.RetextureClient.init();

        net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.registerKeyBinding(SKILL_TREE_KEY);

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
            CursorSpeedState.tick(mc);
            dev.overgrown.apoli.client.render.ModelPreloader.tick();
            dev.overgrown.apoli.client.MouseMovementWatcher.clientTick(mc);
            dev.overgrown.apoli.client.render.ClientRenderFlags.clientTick(mc);
            dev.overgrown.apoli.client.render.BlockRenderRules.clientTick(mc);
            dev.overgrown.apoli.client.glow.ClientBlockGlows.clientTick(mc);
            dev.overgrown.apoli.client.glow.BlockGlowScanner.clientTick(mc);
            dev.overgrown.apoli.client.light.EntityLights.clientTick(mc);
            PhasingRenderState.clientTick(mc);
            RopeClientManager.tick();
            TextOverlayRenderer.tick();
            dev.overgrown.apoli.compat.replay.ReplayProgress.tick(mc);
            dev.overgrown.apoli.client.disguise.ClientDisguiseManager.tick(mc);
            dev.overgrown.apoli.client.possession.ClientPossession.tick(mc);
            if (dev.overgrown.apoli.compat.ModCompat.FLYWHEEL) {
                dev.overgrown.apoli.compat.flywheel.FlywheelBridge.clientTick(mc);
            }
            if (dev.overgrown.apoli.compat.ModCompat.FIGURA) {
                dev.overgrown.apoli.compat.figura.FiguraModelPowerManager.tick(mc);
            }
            while (SKILL_TREE_KEY.consumeClick()) {
                if (mc.screen == null && dev.overgrown.apoli.client.skill.ClientSkillState.hasAnyTree()) {
                    if (net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.canSend(dev.overgrown.apoli.network.payload.RequestSkillStateC2S.TYPE)) {
                        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(dev.overgrown.apoli.network.payload.RequestSkillStateC2S.INSTANCE);
                    }
                    mc.setScreen(new dev.overgrown.apoli.client.skill.SkillTreeScreen());
                }
            }
            PlayerModelTypeReporter.tick(mc);
            CameraPerspectiveReporter.tick(mc);
            ClientResolvedPowers.tick(mc);
            dev.overgrown.apoli.client.camera.CameraController.clientTick(mc);
            ForcedKeys.tick();
            dev.overgrown.apoli.power.builtin.ModifyFogInterpolator.tick(mc.player);
        });

        WorldRenderEvents.AFTER_ENTITIES.register(RopeRenderer::render);

        HudRenderCallback.EVENT.register((gfx, tracker) -> TextOverlayRenderer.renderBehind(gfx, tracker.getGameTimeDeltaPartialTick(false)));
        HudRenderCallback.EVENT.register((gfx, tracker) -> OverlayRenderer.renderBelowHud(gfx, tracker.getGameTimeDeltaPartialTick(false)));
        HudRenderCallback.EVENT.register((gfx, tracker) -> PowerHudRenderer.render(gfx, tracker.getGameTimeDeltaPartialTick(false)));
        HudRenderCallback.EVENT.register((gfx, tracker) -> TextOverlayRenderer.render(gfx, tracker.getGameTimeDeltaPartialTick(false)));
        HudRenderCallback.EVENT.register((gfx, tracker) -> OverlayRenderer.renderAboveHud(gfx, tracker.getGameTimeDeltaPartialTick(false)));
        HudRenderCallback.EVENT.register((gfx, tracker) -> TextOverlayRenderer.renderInFront(gfx, tracker.getGameTimeDeltaPartialTick(false)));
        HudRenderCallback.EVENT.register((gfx, tracker) -> DevHudRenderer.render(gfx, tracker.getGameTimeDeltaPartialTick(false)));
    }

    private static <T extends net.minecraft.network.protocol.common.custom.CustomPacketPayload> void receive(
            net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type<T> type,
            java.util.function.Consumer<T> apply) {
        handle(type, payload -> {
            apply.accept(payload);
            if (dev.overgrown.apoli.compat.replay.ReplayServers.running()) dev.overgrown.apoli.compat.replay.ReplayJournal.add(payload, apply);
            dev.overgrown.apoli.compat.replay.ReplaySnapshot.keep(payload);
        });
    }

    private static <T extends net.minecraft.network.protocol.common.custom.CustomPacketPayload> void handle(
            net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type<T> type,
            java.util.function.Consumer<T> apply) {
        dev.overgrown.apoli.compat.replay.Replays.receiver(type, apply);
        ClientPlayNetworking.registerGlobalReceiver(type, (payload, context) -> {
            if (dev.overgrown.apoli.compat.replay.Replays.active()) apply.accept(payload);
            else context.client().execute(() -> apply.accept(payload));
        });
    }

    public static void clearEntityState() {
        ClientPowerState.clear();
        dev.overgrown.apoli.client.ClientEntitySets.clear();
        ClientLabelState.clear();
        ClientScales.clear();
        ClientAnswers.clear();
        ClientTickRates.clear();
        dev.overgrown.apoli.mount.MountOffsets.clearClient();
        dev.overgrown.apoli.entity.sleep.BedlessSleep.clearClient();
        dev.overgrown.apoli.compat.backpack.ClientBackpacks.clear();
        RopeClientManager.clear();
        dev.overgrown.apoli.client.disguise.ClientDisguiseManager.clear();
        dev.overgrown.apoli.client.possession.ClientPossession.clear();
    }

    public static void clearSession() {
        clearEntityState();
        dev.overgrown.apoli.compat.replay.ReplaySnapshot.clear();
        dev.overgrown.apoli.compat.replay.Replays.setRecordedPlayer(null);
        DynamicKeyMappingManager.unregisterAll();
        KeyReleases.clear();
        StatusBarTextures.clear();
        ClientDevMode.clear();
        ShaderPowerState.clear();
        ScreenCloseKeys.clear();
        ClientResolvedPowers.clear();
        dev.overgrown.apoli.client.camera.CameraController.reset();
        CameraPerspectiveReporter.reset();
        dev.overgrown.apoli.client.render.BlockRenderRules.clear();
        dev.overgrown.apoli.client.glow.ClientBlockGlows.clear();
        dev.overgrown.apoli.client.light.EntityLights.clear();
        dev.overgrown.apoli.client.glow.BlockGlowScanner.clear();
        dev.overgrown.apoli.client.glow.BlockGlowRenderer.clear();
        dev.overgrown.apoli.client.render.ClientRenderFlags.clear();
        TextOverlayRenderer.clear();
        DamageNumberPowers.clear();
        KeyPressWatcher.reset();
        ApoliKeyMappings.reset();
        ForcedKeys.clear();
        BlockedKeys.clear();
        CursorSpeedState.reset();
        dev.overgrown.apoli.client.skill.ClientSkillState.clear();
        dev.overgrown.apoli.compat.figura.FiguraModelPowerManager.clear();
        ClientProtocolState.reset();
    }
}
