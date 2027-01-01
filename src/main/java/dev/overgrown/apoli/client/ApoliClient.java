package dev.overgrown.apoli.client;

import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.PowerContainerAttachment;
import dev.overgrown.apoli.keybind.HeldKeys;
import dev.overgrown.apoli.network.payload.KeyHeldC2S;
import dev.overgrown.apoli.client.rope.RopeClientManager;
import dev.overgrown.apoli.client.rope.RopeRenderer;
import dev.overgrown.apoli.entity.ApoliEntities;
import dev.overgrown.apoli.power.PowerLookup;
import dev.overgrown.apoli.power.ApoliIds;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderBlockScreenEffectEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = Apoli.MOD_ID, value = Dist.CLIENT)
public final class ApoliClient {
    private ApoliClient() {}

    public static final net.minecraft.client.KeyMapping SKILL_TREE_KEY = new net.minecraft.client.KeyMapping(
        "key.apoli.skill_tree", com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM,
        org.lwjgl.glfw.GLFW.GLFW_KEY_K, "key.categories.apoli");

    @SubscribeEvent
    public static void onRegisterKeyMappings(net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent event) {
        event.register(SKILL_TREE_KEY);
    }

    @SubscribeEvent
    public static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerBelowAll(Apoli.id("overlay_below_hud"),
            (graphics, deltaTracker) -> OverlayRenderer.renderBelowHud(graphics, deltaTracker.getGameTimeDeltaPartialTick(false)));
        event.registerBelowAll(Apoli.id("text_behind_overlays"),
            (graphics, deltaTracker) -> TextOverlayRenderer.renderBehind(graphics, deltaTracker.getGameTimeDeltaPartialTick(false)));
        event.registerBelow(VanillaGuiLayers.SELECTED_ITEM_NAME, Apoli.id("power_hud"),
            (graphics, deltaTracker) -> PowerHudRenderer.render(graphics, deltaTracker.getGameTimeDeltaPartialTick(false)));
        event.registerAbove(VanillaGuiLayers.TAB_LIST, Apoli.id("text_overlay"),
            (graphics, deltaTracker) -> TextOverlayRenderer.render(graphics, deltaTracker.getGameTimeDeltaPartialTick(false)));
        event.registerAboveAll(Apoli.id("overlay_above_hud"),
            (graphics, deltaTracker) -> OverlayRenderer.renderAboveHud(graphics, deltaTracker.getGameTimeDeltaPartialTick(false)));
        event.registerAboveAll(Apoli.id("text_in_front"),
            (graphics, deltaTracker) -> TextOverlayRenderer.renderInFront(graphics, deltaTracker.getGameTimeDeltaPartialTick(false)));
        event.registerAboveAll(Apoli.id("dev_hud"),
            (graphics, deltaTracker) -> DevHudRenderer.render(graphics, deltaTracker.getGameTimeDeltaPartialTick(false)));
        NeoForge.EVENT_BUS.register(GameBus.class);
    }

    @SubscribeEvent
    public static void onRegisterMenuScreens(net.neoforged.neoforge.client.event.RegisterMenuScreensEvent event) {
        event.register(dev.overgrown.apoli.gui.ApoliMenus.gui(), dev.overgrown.apoli.client.gui.GuiScreen::new);
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ApoliEntities.CUSTOM_PROJECTILE.get(), CustomProjectileRenderer::new);
        event.registerEntityRenderer(ApoliEntities.MINION.get(), dev.overgrown.apoli.client.summon.MinionRenderer::new);
        event.registerEntityRenderer(ApoliEntities.CLONE.get(), dev.overgrown.apoli.client.summon.CloneRenderer::new);
        event.registerEntityRenderer(dev.overgrown.apoli.mobai.PlayerPilot.TYPE.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
    }

    @SubscribeEvent
    public static void onRegisterParticleProviders(net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent event) {
        event.registerSpecial(dev.overgrown.apoli.particle.ApoliParticles.CUSTOM.get(),
            new dev.overgrown.apoli.client.particle.CustomParticle.Provider());
    }

    @SubscribeEvent
    public static void onRegisterLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(dev.overgrown.apoli.client.summon.SummonModelLayers.MINION,
            dev.overgrown.apoli.client.summon.MinionModel::createBodyLayer);
        event.registerLayerDefinition(dev.overgrown.apoli.client.summon.SummonModelLayers.CLONE,
            () -> net.minecraft.client.model.geom.builders.LayerDefinition.create(
                net.minecraft.client.model.PlayerModel.createMesh(net.minecraft.client.model.geom.builders.CubeDeformation.NONE, false), 64, 64));
        event.registerLayerDefinition(dev.overgrown.apoli.client.summon.SummonModelLayers.CLONE_SLIM,
            () -> net.minecraft.client.model.geom.builders.LayerDefinition.create(
                net.minecraft.client.model.PlayerModel.createMesh(net.minecraft.client.model.geom.builders.CubeDeformation.NONE, true), 64, 64));
    }

    @SubscribeEvent
    public static void onRegisterClientReloadListeners(net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener) manager -> {
            dev.overgrown.apoli.compat.figura.FiguraModelPowerManager.onResourcesReloaded();
            ShaderPowerState.invalidate();
            dev.overgrown.apoli.client.particle.ParticleSheet.clearCache();
            dev.overgrown.apoli.client.particle.ParticleTextures.clearCache();
            dev.overgrown.apoli.client.render.AnimatedTextures.clearCache();
            dev.overgrown.apoli.client.render.ShaderAlpha.clear();
            dev.overgrown.apoli.client.render.ModelPreloader.onResourcesReloaded();
            TextureFallbacks.clear();
        });
        event.registerReloadListener(dev.overgrown.apoli.client.render.CustomModelManager.INSTANCE);
        event.registerReloadListener(dev.overgrown.apoli.client.render.AnimationManager.INSTANCE);
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        dev.overgrown.apoli.mobai.client.PilotClient.init();
        event.enqueueWork(() -> {
            PowerContainerAttachment.setClientLookup(ClientPowerState::containerFor);
            dev.overgrown.apoli.power.builtin.EntitySetPower.setClientView(dev.overgrown.apoli.client.ClientEntitySets.VIEW);
            dev.overgrown.apoli.answer.Question.setClientLookup(dev.overgrown.apoli.client.ClientAnswers::find);
            dev.overgrown.apoli.power.PowerResources.setClientCooldownLookup((owner, powerId) ->
                dev.overgrown.apoli.compat.replay.Replays.isOwn(owner) ? ClientPowerState.getCooldown(powerId) : 0);
            dev.overgrown.apoli.power.builtin.InventoryPower.setClientLookup((holder, powerId) ->
                dev.overgrown.apoli.compat.replay.Replays.isOwn(holder) ? ClientPowerState.powerInventory(powerId) : null);
            dev.overgrown.apoli.condition.builtin.entity.FpsCondition.setClientFps(() -> net.minecraft.client.Minecraft.getInstance().getFps());
            HeldKeys.setClientLookup((entity, key, grace) ->
                entity == Minecraft.getInstance().player && KeyPressWatcher.isLocalHeld(key, grace));
            KeyPressWatcher.setSender(keys -> PacketDistributor.sendToServer(new KeyHeldC2S(keys)));
            KeyReleases.setSender(power -> PacketDistributor.sendToServer(new dev.overgrown.apoli.network.payload.PowerReleaseC2S(power)));
            dev.overgrown.apoli.data.expr.ScreenMetrics.setSource(new dev.overgrown.apoli.data.expr.ScreenMetrics.Source() {
                @Override
                public boolean available() {
                    return com.mojang.blaze3d.systems.RenderSystem.isOnRenderThread();
                }

                @Override
                public double guiScale() {
                    return Minecraft.getInstance().getWindow().getGuiScale();
                }

                @Override
                public double guiWidth() {
                    return Minecraft.getInstance().getWindow().getGuiScaledWidth();
                }

                @Override
                public double guiHeight() {
                    return Minecraft.getInstance().getWindow().getGuiScaledHeight();
                }

                @Override
                public double windowWidth() {
                    return Minecraft.getInstance().getWindow().getWidth();
                }

                @Override
                public double windowHeight() {
                    return Minecraft.getInstance().getWindow().getHeight();
                }
            });
            dev.overgrown.apoli.power.builtin.ItemOnItemHandler.setCreativeRelay((player, slot, carried, primary) -> {
                net.minecraft.client.multiplayer.ClientPacketListener connection = Minecraft.getInstance().getConnection();
                if (connection == null || !connection.hasChannel(dev.overgrown.apoli.network.payload.ItemOnItemC2S.TYPE)) return false;
                net.minecraft.world.inventory.InventoryMenu menu = player.inventoryMenu;
                if (slot.index < 0 || slot.index >= menu.slots.size() || menu.slots.get(slot.index) != slot) return false;
                PacketDistributor.sendToServer(new dev.overgrown.apoli.network.payload.ItemOnItemC2S(slot.index, primary, carried.copy()));
                return true;
            });
            dev.overgrown.apoli.client.disguise.ClientDisguiseManager.install();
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
            if (dev.overgrown.apoli.compat.ModCompat.FLYWHEEL) {
                dev.overgrown.apoli.compat.flywheel.CustomProjectileVisualizer.register(
                    dev.overgrown.apoli.entity.ApoliEntities.CUSTOM_PROJECTILE.get());
            }
        });
    }

    public static final class GameBus {
        private GameBus() {}

        @SubscribeEvent
        public static void onClientTickPre(ClientTickEvent.Pre event) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && !mc.isPaused()) ApoliKeyHandler.onClientTick();
        }

        @SubscribeEvent
        public static void onClientTick(ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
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
            PlayerModelTypeReporter.tick(mc);
            CameraPerspectiveReporter.tick(mc);
            ClientResolvedPowers.tick(mc);
            dev.overgrown.apoli.client.camera.CameraController.clientTick(mc);
            if (mc.player == null || mc.isPaused()) {
                ForcedKeys.tick();
                return;
            }
            while (SKILL_TREE_KEY.consumeClick()) {
                if (mc.screen == null && dev.overgrown.apoli.client.skill.ClientSkillState.hasAnyTree()) {
                    if (mc.getConnection() != null && mc.getConnection().hasChannel(dev.overgrown.apoli.network.payload.RequestSkillStateC2S.TYPE)) {
                        net.neoforged.neoforge.network.PacketDistributor.sendToServer(dev.overgrown.apoli.network.payload.RequestSkillStateC2S.INSTANCE);
                    }
                    mc.setScreen(new dev.overgrown.apoli.client.skill.SkillTreeScreen());
                }
            }
            ForcedKeys.tick();
            dev.overgrown.apoli.power.builtin.ModifyFogInterpolator.tick(mc.player);
        }

        @SubscribeEvent
        public static void onDisconnect(ClientPlayerNetworkEvent.LoggingOut event) {
            DynamicKeyMappingManager.unregisterAll();
            ClientPowerState.clear();
            dev.overgrown.apoli.gamerule.DataGameRules.clearClient();
            KeyReleases.clear();
            StatusBarTextures.clear();
            dev.overgrown.apoli.client.ClientEntitySets.clear();
            dev.overgrown.apoli.entity.sleep.BedlessSleep.clearClient();
            dev.overgrown.apoli.client.ClientDevMode.clear();
            dev.overgrown.apoli.mount.MountOffsets.clearClient();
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
            ClientLabelState.clear();
            ClientScales.clear();
            ClientAnswers.clear();
            ClientTickRates.clear();
            DamageNumberPowers.clear();
            dev.overgrown.apoli.compat.backpack.ClientBackpacks.clear();
            RopeClientManager.clear();
            KeyPressWatcher.reset();
            ApoliKeyMappings.reset();
            ForcedKeys.clear();
                BlockedKeys.clear();
            CursorSpeedState.reset();
            dev.overgrown.apoli.client.disguise.ClientDisguiseManager.clear();
            dev.overgrown.apoli.client.possession.ClientPossession.clear();
            dev.overgrown.apoli.client.skill.ClientSkillState.clear();
            dev.overgrown.apoli.compat.figura.FiguraModelPowerManager.clear();
        }

        @SubscribeEvent
        public static void onEntityJoinLevel(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
            if (event.getLevel().isClientSide()) ClientScales.onLoad(event.getEntity());
        }

        @SubscribeEvent
        public static void onEntityLeaveLevel(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent event) {
            if (!event.getLevel().isClientSide()) return;
            ClientPowerState.removeEntity(event.getEntity().getId());
            ClientLabelState.removeEntity(event.getEntity().getId());
            ClientScales.forget(event.getEntity().getId());
            ClientAnswers.forget(event.getEntity().getId());
        }

        @SubscribeEvent
        public static void onLogin(ClientPlayerNetworkEvent.LoggingIn event) {
        }

        @SubscribeEvent
        public static void onRenderLevel(RenderLevelStageEvent event) {
            RopeRenderer.render(event);
        }

        @SubscribeEvent
        public static void onRenderBlockOverlay(RenderBlockScreenEffectEvent event) {
            if (event.getOverlayType() != RenderBlockScreenEffectEvent.OverlayType.BLOCK) return;
            Entity camera = Minecraft.getInstance().getCameraEntity();
            if (camera instanceof LivingEntity living && PowerLookup.hasActive(living, ApoliIds.PHASING)) {
                event.setCanceled(true);
            }
        }
    }
}
