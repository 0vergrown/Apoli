package dev.overgrown.apoli;

import dev.overgrown.apoli.action.ActionTypes;
import dev.overgrown.apoli.action.DelayedActionQueue;
import dev.overgrown.apoli.alias.ApoliAliases;
import dev.overgrown.apoli.command.ApoliPowerCommand;
import dev.overgrown.apoli.command.ApoliResourceCommand;
import dev.overgrown.apoli.compat.backpack.Backpacks;
import dev.overgrown.apoli.condition.ConditionTypes;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.effects.CustomEffectNetworking;
import dev.overgrown.apoli.effects.CustomEffectRegistry;
import dev.overgrown.apoli.effects.EffectConfig;
import dev.overgrown.apoli.loader.ApoliKeybindLoader;
import dev.overgrown.apoli.loader.ApoliReloadListener;
import dev.overgrown.apoli.keybind.HeldKeys;
import dev.overgrown.apoli.network.payload.KeyHeldC2S;
import dev.overgrown.apoli.network.payload.PowerActivatedS2C;
import dev.overgrown.apoli.network.payload.PowerActivationC2S;
import dev.overgrown.apoli.network.payload.PowerToggleC2S;
import dev.overgrown.apoli.network.payload.SyncEntityPowersS2C;
import dev.overgrown.apoli.network.payload.SyncKeybindsS2C;
import dev.overgrown.apoli.network.payload.RopeChangeLengthC2S;
import dev.overgrown.apoli.network.payload.RopeSwingC2S;
import dev.overgrown.apoli.power.ApoliPowers;
import dev.overgrown.apoli.power.Power;
import dev.overgrown.apoli.power.PowerLookup;
import dev.overgrown.apoli.power.PowerSources;
import dev.overgrown.apoli.power.PowerContainer;
import dev.overgrown.apoli.power.PowerContainerImpl;
import dev.overgrown.apoli.power.PoweredEntities;
import dev.overgrown.apoli.power.PowerType;
import dev.overgrown.apoli.power.PowerTypeRegistry;
import dev.overgrown.apoli.power.PowerTypes;
import dev.overgrown.apoli.power.builtin.ActionOnCallbackPower;
import dev.overgrown.apoli.power.builtin.ActionOnKeyPressPower;
import dev.overgrown.apoli.power.builtin.BackpackPower;
import dev.overgrown.apoli.power.builtin.FireProjectilePower;
import dev.overgrown.apoli.power.builtin.InventoryPower;
import dev.overgrown.apoli.power.builtin.ActionOnUseHandler;
import dev.overgrown.apoli.power.builtin.StationPower;
import dev.overgrown.apoli.power.builtin.TogglePower;
import dev.overgrown.apoli.power.PowerResources;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.EntityElytraEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.world.InteractionResult;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.Entity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

public final class Apoli implements ModInitializer {
    public static final String MOD_ID = "apoli";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    private ApoliReloadListener powerLoader;
    private ApoliKeybindLoader keybindLoader;
    private dev.overgrown.apoli.skill.SkillTreeLoader skillLoader;

    @Override
    public void onInitialize() {
        LOGGER.info("[Apoli] Initializing...");

        ApoliAliases.bootstrap();
        ConditionTypes.bootstrap();
        ActionTypes.bootstrap();
        PowerTypes.bootstrap();
        dev.overgrown.apoli.strings.StringTypes.register();
        if (!dev.overgrown.apoli.compat.ModCompat.BIRDSONG) {
            dev.overgrown.apoli.compat.birdsong.BirdsongPlaceholders.register();
        }
        dev.overgrown.apoli.scale.ScaleTypes.bootstrap();
        PowerSources.bootstrap();
        dev.overgrown.apoli.advancement.ApoliCriteria.register();
        dev.overgrown.apoli.attribution.PowerCause.bootstrap();
        dev.overgrown.apoli.compat.accessory.AccessoryCompat.init();
        if (dev.overgrown.apoli.compat.ModCompat.HARDCORE_REVIVAL) {
            dev.overgrown.apoli.compat.hardcorerevival.HardcoreRevivalCompat.init();
        }
        if (dev.overgrown.apoli.compat.ModCompat.SPELL_ENGINE) {
            dev.overgrown.apoli.compat.spellengine.SpellEngineCompat.init();
        }
        if (dev.overgrown.apoli.compat.ModCompat.EXPOSURE) {
            dev.overgrown.apoli.compat.exposure.ExposureCompat.init();
        }
        Backpacks.bootstrap();
        dev.overgrown.apoli.entity.ApoliEntities.register();
        dev.overgrown.apoli.mobai.PlayerPilot.register();
        dev.overgrown.apoli.gui.ApoliMenus.register();
        dev.overgrown.apoli.particle.ApoliParticles.register();
        dev.overgrown.apoli.item.ApoliLootFunctions.register();
        dev.overgrown.apoli.brewing.ApoliBrewing.init();

        java.util.Objects.requireNonNull(PowerContainerAttachment.TYPE);
        java.util.Objects.requireNonNull(dev.overgrown.apoli.skill.SkillDataAttachment.TYPE);
        dev.overgrown.apoli.entity.sleep.BedlessSleepEvents.register();

        ApoliNetwork.registerPayloads();

        powerLoader = new ApoliReloadListener();
        keybindLoader = new ApoliKeybindLoader();
        skillLoader = new dev.overgrown.apoli.skill.SkillTreeLoader();
        IdentifiedReloader powersReloader = new IdentifiedReloader(id("powers_reloader"), powerLoader);
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(id("powers_reloader"), registries -> {
            dev.overgrown.apoli.codec.ApoliOps.setLoadingRegistries(registries);
            return powersReloader;
        });
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(
            new IdentifiedReloader(id("keybinds_reloader"), keybindLoader));
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(
            new IdentifiedReloader(id("skill_trees_reloader"), skillLoader));
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(
            new IdentifiedReloader(id("global_powers_reloader"), new dev.overgrown.apoli.global.GlobalPowerLoader()));
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(
            new IdentifiedReloader(id("scripts_reloader"), new dev.overgrown.apoli.script.ScriptLoader()));
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(
            new IdentifiedReloader(id("context_numbers_reloader"), new dev.overgrown.apoli.brewing.ContextNumberLoader()));
        dev.overgrown.apoli.gamerule.DataGameRules.init();
        dev.overgrown.apoli.command.MessageCommands.init();
        ServerLifecycleEvents.SERVER_STARTED.register(dev.overgrown.apoli.command.MessageCommands::install);
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) -> {
            if (success) dev.overgrown.apoli.command.MessageCommands.install(server);
        });

        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            dev.overgrown.apoli.compat.replay.ReplayServers.starting(server);
            dev.overgrown.apoli.codec.ApoliOps.setRegistries(server.registryAccess());
            powerLoader.attachServer(server);
            keybindLoader.attachServer(server);
            dev.overgrown.apoli.entity.GrabManager.clearAll();
            dev.overgrown.apoli.entity.possession.PossessionManager.clearAll();
            dev.overgrown.apoli.block.GhostBlocks.clear();
            dev.overgrown.apoli.block.BlockGlows.clear();
            dev.overgrown.apoli.block.RedstonePulses.clear();
            dev.overgrown.apoli.entity.PlayerModelTypes.clear();
            dev.overgrown.apoli.tick.TickRates.clear();
        });
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            dev.overgrown.apoli.power.builtin.EntitySetStorage.attach(server);
            dev.overgrown.apoli.block.BlockGlows.load(server);
            dev.overgrown.apoli.skill.SkillRegistry.reportOrphanedSkills();
            ApoliNetwork.broadcastPowers(server);
            ApoliNetwork.broadcastKeybinds(server, SyncKeybindsS2C.fromCurrent());
            if (EffectConfig.get().enabled()) CustomEffectRegistry.finishReload(true);
            dev.overgrown.apoli.recipe.ApoliPowerRecipes.inject(server);
            if (dev.overgrown.apoli.compat.ModCompat.SPELL_ENGINE) dev.overgrown.apoli.compat.spellengine.SpellEngineCompat.onPowersReloaded(server);
        });
        ServerLifecycleEvents.START_DATA_PACK_RELOAD.register(((server, resourceManager) -> {
            if (EffectConfig.get().enabled() && !dev.overgrown.apoli.compat.replay.ReplayServers.running()) {
                CustomEffectRegistry.reloading = true;
                CustomEffectRegistry.purge(server);
            }
        }));
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resourceManager, success) -> {
            if (dev.overgrown.apoli.compat.replay.ReplayServers.running()) return;
            dev.overgrown.apoli.skill.SkillRegistry.reportOrphanedSkills();
            dev.overgrown.apoli.power.builtin.ModifyPlayerSpawnHandler.clearCache();
            dev.overgrown.apoli.recipe.ApoliPowerRecipes.inject(server);
            if (dev.overgrown.apoli.compat.ModCompat.SPELL_ENGINE) dev.overgrown.apoli.compat.spellengine.SpellEngineCompat.onPowersReloaded(server);
            dev.overgrown.apoli.global.GlobalPowers.reapplyAll(server);
            if (EffectConfig.get().enabled()) CustomEffectRegistry.finishReload(success);
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                dev.overgrown.apoli.skill.SkillTrees.grantOnJoin(player);
                ApoliNetwork.sendSkillDefs(player);
                ApoliNetwork.sendSkillState(player);
                if (ServerPlayNetworking.canSend(player, CustomEffectNetworking.SyncCustomEffectsPayload.TYPE)) {
                    CustomEffectNetworking.sync(player, null, server.isSingleplayerOwner(player.getGameProfile()));
                }
            }
            CustomEffectRegistry.reloading = false;
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            dev.overgrown.apoli.block.GhostBlocks.restoreAll(server);
            dev.overgrown.apoli.station.StationStorage.flushAll(server);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            dev.overgrown.apoli.compat.replay.ReplayServers.stopped();
            dev.overgrown.apoli.codec.ApoliOps.setRegistries(null);
            dev.overgrown.apoli.codec.ApoliOps.setLoadingRegistries(null);
            PoweredEntities.clear();
            dev.overgrown.apoli.power.builtin.EntitySetPower.reset();
            dev.overgrown.apoli.entity.OfflinePlayers.clear();
            dev.overgrown.apoli.power.PowerTypeUsage.reset();
            dev.overgrown.apoli.power.ResolvedPowers.clear();
            dev.overgrown.apoli.power.builtin.ModifyEnchantmentLevelHandler.clearServer();
            dev.overgrown.apoli.block.GhostBlocks.clear();
            dev.overgrown.apoli.block.BlockGlows.clear();
            dev.overgrown.apoli.block.RedstonePulses.clear();
            dev.overgrown.apoli.station.StationStorage.clear();
            dev.overgrown.apoli.attribution.DamageTrace.clear();
            if (Backpacks.PRESENT) Backpacks.onServerStopped();
            DelayedActionQueue.clear();
            dev.overgrown.apoli.entity.PendingTeleports.clear();
            dev.overgrown.apoli.mobai.PlayerAi.clear();
            if (dev.overgrown.apoli.compat.ModCompat.EXPOSURE) dev.overgrown.apoli.compat.exposure.PictureRequests.clear();
            dev.overgrown.apoli.rope.RopeManager.clear();
            dev.overgrown.apoli.power.builtin.ModifyPlayerSpawnHandler.clearCache();
            dev.overgrown.apoli.mount.MountOffsets.clearServer();
            dev.overgrown.apoli.entity.sleep.BedlessSleep.clearServer();
            dev.overgrown.apoli.command.MessageCommands.clear();
            dev.overgrown.apoli.entity.ProjectileTickManager.clearAll();
            dev.overgrown.apoli.compat.icarus.WingsAccess.clear();
            dev.overgrown.apoli.tick.TickRates.clear();
        });

        ServerConfigurationConnectionEvents.CONFIGURE.register((handler, server) -> {
            if (ServerConfigurationNetworking.canSend(handler, CustomEffectNetworking.SyncCustomEffectsPayload.TYPE)) {
                CustomEffectNetworking.sync(null, handler, server.isSingleplayerOwner(handler.getOwner()));
            }
        });

        net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register(
            (player, level, hand, hitResult) ->
                dev.overgrown.apoli.power.builtin.BlockUseHandler.handle(player, level, hand, hitResult));

        net.fabricmc.fabric.api.message.v1.ServerMessageEvents.ALLOW_CHAT_MESSAGE.register((message, sender, params) ->
            dev.overgrown.apoli.power.builtin.MessagePowerHandler.handle(
                sender, sender, message.signedContent(), params));

        net.fabricmc.fabric.api.message.v1.ServerMessageEvents.ALLOW_COMMAND_MESSAGE.register((message, source, params) ->
            dev.overgrown.apoli.power.builtin.MessagePowerHandler.handle(
                source.getEntity(), source.getPlayer(), message.signedContent(), params));

        CommandRegistrationCallback.EVENT.register((dispatcher, registry, env) -> {
            ApoliPowerCommand.register(dispatcher);
            ApoliResourceCommand.register(dispatcher);
            dev.overgrown.apoli.gamerule.DataGameRules.registerCommand(dispatcher);
            dev.overgrown.apoli.command.ApoliSkillTreeCommand.register(dispatcher);
            dev.overgrown.apoli.command.ApoliDisguiseCommand.register(dispatcher);
            dev.overgrown.apoli.command.ApoliCloneCommand.register(dispatcher);
            dev.overgrown.apoli.command.ApoliMountCommand.register(dispatcher);
            dev.overgrown.apoli.command.ApoliKeyCommand.register(dispatcher);
            dev.overgrown.apoli.command.ApoliDevModeCommand.register(dispatcher);
            dev.overgrown.apoli.command.ApoliTickCommand.register(dispatcher);
            dev.overgrown.apoli.command.ApoliScaleCommand.register(dispatcher);
            if (dev.overgrown.apoli.compat.ModCompat.anyAccessory()) {
                dev.overgrown.apoli.compat.accessory.command.AccessoryCommand.register(dispatcher);
            }
            dispatcher.register(net.minecraft.commands.Commands.literal("apoli:message")
                .requires(source -> source.hasPermission(0))
                .then(net.minecraft.commands.Commands.argument("text", com.mojang.brigadier.arguments.StringArgumentType.greedyString())
                    .executes(ctx -> {
                        Entity holder = ctx.getSource().getEntityOrException();
                        String text = com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "text");
                        dev.overgrown.apoli.power.builtin.ActionOnSendingMessagePower.Report report =
                            dev.overgrown.apoli.power.builtin.ActionOnSendingMessagePower.diagnose(
                                holder, text, net.minecraft.network.chat.ChatType.CHAT.location());
                        for (String line : report.lines()) {
                            ctx.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal(line), false);
                        }
                        return report.matched() ? 1 : 0;
                    })));
        });

        if (dev.overgrown.apoli.compat.ModCompat.PUFFISH_SKILLS) {
            dev.overgrown.apoli.compat.skills.SkillsCompat.init();
        }

        if (dev.overgrown.apoli.compat.ModCompat.YIGD) {
            dev.overgrown.apoli.compat.yigd.YigdCompat.init();
        }
        if (dev.overgrown.apoli.compat.ModCompat.CREATE) {
            dev.overgrown.apoli.compat.create.CreateCompat.init();
        }

        if (dev.overgrown.apoli.compat.ModCompat.GRAVESTONES) {
            dev.overgrown.apoli.compat.gravestones.GravestonesCompat.init();
        }

        ServerTickEvents.END_SERVER_TICK.register(Apoli::onServerTick);
        dev.overgrown.apoli.packassets.PackTextures.init();
        dev.overgrown.apoli.packassets.PackAssets.init();

        EntityElytraEvents.CUSTOM.register((entity, tickElytra) ->
            PowerLookup.hasActive(entity, dev.overgrown.apoli.power.ApoliIds.ELYTRA_FLIGHT));

        ServerPlayNetworking.registerGlobalReceiver(PowerActivationC2S.TYPE, (payload, context) ->
            handleActivation(context.player(), payload));
        ServerPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.GuiTextC2S.TYPE, (payload, context) ->
            context.player().server.execute(() -> payload.handle(context.player())));
        ServerPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.GuiSliderC2S.TYPE, (payload, context) ->
            context.player().server.execute(() -> payload.handle(context.player())));

        ServerPlayNetworking.registerGlobalReceiver(PowerToggleC2S.TYPE, (payload, context) ->
            handleToggle(context.player(), payload));

        ServerPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.PowerReleaseC2S.TYPE, (payload, context) ->
            dev.overgrown.apoli.keybind.KeyDispatch.releasePower(context.player(), payload.power()));

        ServerPlayNetworking.registerGlobalReceiver(
            dev.overgrown.apoli.network.payload.PlayerModelTypeC2S.TYPE, (payload, context) ->
                context.player().server.execute(() -> dev.overgrown.apoli.entity.PlayerModelTypes.set(
                    context.player().getUUID(), payload.modelType())));
        ServerPlayNetworking.registerGlobalReceiver(
            dev.overgrown.apoli.network.payload.CameraPerspectiveC2S.TYPE, (payload, context) ->
                context.player().server.execute(() -> dev.overgrown.apoli.entity.CameraPerspectives.set(
                    context.player().getUUID(), payload.firstPerson())));
        ServerPlayNetworking.registerGlobalReceiver(
            dev.overgrown.apoli.network.payload.CameraTypeC2S.TYPE, (payload, context) ->
                context.player().server.execute(() -> dev.overgrown.apoli.entity.CameraPerspectives.setType(
                    context.player().getUUID(), payload.cameraType())));
        ServerPlayNetworking.registerGlobalReceiver(KeyHeldC2S.TYPE, (payload, context) ->
            HeldKeys.setServerHeld(context.player(), payload.keys()));

        ServerPlayNetworking.registerGlobalReceiver(
            dev.overgrown.apoli.network.payload.ScrollWheelC2S.TYPE, (payload, context) -> {
                ServerPlayer scroller = context.player();
                context.server().execute(() -> dev.overgrown.apoli.power.builtin.ActionOnScrollWheelPower.scroll(
                    scroller,
                    payload.up() ? dev.overgrown.apoli.data.ScrollDirection.UP
                        : dev.overgrown.apoli.data.ScrollDirection.DOWN,
                    payload.notches()));
            });

        ServerPlayNetworking.registerGlobalReceiver(
            dev.overgrown.apoli.network.payload.MouseMovementC2S.TYPE, (payload, context) -> {
                ServerPlayer mover = context.player();
                context.server().execute(() ->
                    dev.overgrown.apoli.power.builtin.ActionOnMouseMovementPower.moved(
                        mover, payload.yaw(), payload.pitch()));
            });

        ServerPlayNetworking.registerGlobalReceiver(
            dev.overgrown.apoli.network.payload.ItemOnItemC2S.TYPE, (payload, context) -> {
                ServerPlayer clicker = context.player();
                net.minecraft.world.item.ItemStack carried = dev.overgrown.apoli.power.builtin.ItemOnItemHandler
                    .creativeClick(clicker, payload.slot(), payload.primary(), payload.carried());
                if (carried != null && ServerPlayNetworking.canSend(clicker, dev.overgrown.apoli.network.payload.CarriedItemS2C.TYPE)) {
                    ServerPlayNetworking.send(clicker, new dev.overgrown.apoli.network.payload.CarriedItemS2C(carried));
                }
            });

        ServerPlayNetworking.registerGlobalReceiver(
            dev.overgrown.apoli.network.payload.PictureClickC2S.TYPE, (payload, context) -> {
                ServerPlayer clicker = context.player();
                context.server().execute(() -> {
                    if (dev.overgrown.apoli.compat.ModCompat.EXPOSURE) {
                        dev.overgrown.apoli.compat.exposure.PictureClickPower.click(clicker, payload.picture(), payload.x(), payload.y(), payload.button());
                    }
                });
            });

        ServerPlayNetworking.registerGlobalReceiver(
            dev.overgrown.apoli.network.payload.PictureUnchangedC2S.TYPE, (payload, context) -> {
                ServerPlayer renderer = context.player();
                context.server().execute(() -> {
                    if (dev.overgrown.apoli.compat.ModCompat.EXPOSURE) {
                        dev.overgrown.apoli.compat.exposure.PictureRequests.unchanged(renderer, payload.picture());
                    }
                });
            });

        ServerPlayNetworking.registerGlobalReceiver(CustomEffectNetworking.SyncCustomEffectsResponsePayload.TYPE, (payload, context) ->
            CustomEffectRegistry.acknowledge(context.player(), payload.success()));

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            HeldKeys.clearServer(handler.player.getUUID());
            dev.overgrown.apoli.mobai.PlayerAi.forget(handler.player.getUUID());
            dev.overgrown.apoli.entity.OfflinePlayers.forget(handler.player.getUUID());
            dev.overgrown.apoli.dev.DevMode.forget(handler.player.getUUID());
            dev.overgrown.apoli.network.ProtocolCompat.forget(handler.player.getUUID());
            dev.overgrown.apoli.network.PowerSyncCache.forget(handler.player.getUUID());
            if (dev.overgrown.apoli.power.PowerTypeRegistry.get(dev.overgrown.apoli.power.ApoliIds.ACTION_ON_KEY_SEQUENCE)
                instanceof dev.overgrown.apoli.power.builtin.ActionOnKeySequencePower seq) {
                seq.forget(handler.player.getUUID());
            }
            if (dev.overgrown.apoli.power.PowerTypeRegistry.get(dev.overgrown.apoli.power.ApoliIds.ACTION_ON_KEY_PRESS)
                instanceof dev.overgrown.apoli.power.builtin.ActionOnKeyPressPower press) {
                press.forget(handler.player.getUUID());
            }
            dev.overgrown.apoli.radial.RadialMenuManager.forget(handler.player.getUUID());
            dev.overgrown.apoli.power.builtin.ShaderPower.forget(handler.player.getUUID());
            dev.overgrown.apoli.entity.GrabManager.release(handler.player.getUUID());
            dev.overgrown.apoli.entity.CameraPerspectives.remove(handler.player.getUUID());
            CustomEffectRegistry.waiting.remove(handler.player.getUUID());
        });

        ServerPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.ProtocolVersionPayload.TYPE, (payload, context) ->
            context.player().server.execute(() -> {
                int serverVersion = dev.overgrown.apoli.network.ProtocolCompat.VERSION;
                if (payload.version() != serverVersion) {
                    context.player().connection.disconnect(net.minecraft.network.chat.Component.literal(
                        "Apoli network protocol mismatch (server " + serverVersion + ", client " + payload.version()
                            + "). Update Apoli to the same build on both sides."));
                    return;
                }
                ServerPlayNetworking.send(context.player(),
                    new dev.overgrown.apoli.network.payload.ProtocolVersionPayload(serverVersion));
                if (dev.overgrown.apoli.network.ProtocolCompat.consumeSentLegacy(context.player())) {
                    ApoliNetwork.sendSkillDefs(context.player());
                    ApoliNetwork.sendSkillState(context.player());
                }
                dev.overgrown.apoli.network.PowerSyncCache.onProtocolEcho(context.player());
            }));

        ServerPlayNetworking.registerGlobalReceiver(RopeChangeLengthC2S.TYPE, (payload, context) ->
            context.player().server.execute(() ->
                dev.overgrown.apoli.rope.RopeManager.handleLengthChange(context.player(), payload.ropeId(), payload.delta())));

        ServerPlayNetworking.registerGlobalReceiver(RopeSwingC2S.TYPE, (payload, context) ->
            context.player().server.execute(() ->
                dev.overgrown.apoli.rope.RopeManager.applySwingInput(context.player(), payload.ropeId(), payload.inputDir())));

        ServerPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.BuySkillC2S.TYPE, (payload, context) ->
            context.player().server.execute(() -> {
                if (dev.overgrown.apoli.skill.SkillTrees.tryPurchase(context.player(), payload.skill())) {
                    ApoliNetwork.sendSkillState(context.player());
                }
            }));

        ServerPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.RequestSkillStateC2S.TYPE, (payload, context) ->
            context.player().server.execute(() -> ApoliNetwork.sendSkillState(context.player())));

        ServerPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.RefundSkillC2S.TYPE, (payload, context) ->
            context.player().server.execute(() -> {
                if (dev.overgrown.apoli.skill.SkillTrees.tryRefund(context.player(), payload.skill(), false)) {
                    ApoliNetwork.sendSkillState(context.player());
                }
            }));

        ServerPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.RadialMenuSelectC2S.TYPE, (payload, context) ->
            context.player().server.execute(() ->
                dev.overgrown.apoli.radial.RadialMenuManager.select(context.player(), payload.nonce(), payload.index())));

        ServerPlayNetworking.registerGlobalReceiver(dev.overgrown.apoli.network.payload.JumpC2S.TYPE, (payload, context) ->
            dev.overgrown.apoli.power.builtin.ModifyJumpHandler.onPlayerJumped(context.player()));

        UseEntityCallback.EVENT.register((player, level, hand, target, hitResult) -> {
            if (dev.overgrown.apoli.power.builtin.PreventUseHandler.isPrevented(player, target, hand)) {
                return InteractionResult.FAIL;
            }
            if (level.isClientSide()) return InteractionResult.PASS;
            return ActionOnUseHandler.fireOncePerTick(player, target, hand);
        });

        ServerEntityEvents.EQUIPMENT_CHANGE.register((living, slot, previous, next) ->
            dev.overgrown.apoli.item.ItemPowerHandler.onEquipmentChange(living, slot));

        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (dev.overgrown.apoli.compat.replay.ReplayServers.running()) return;
            dev.overgrown.apoli.global.GlobalPowers.applyTo(entity);
            dev.overgrown.apoli.entity.sleep.BedlessSleep.onLoad(entity);
            if (entity instanceof net.minecraft.world.entity.LivingEntity living) {
                dev.overgrown.apoli.item.ItemPowerHandler.onLoad(living);
                CustomEffectRegistry.dropRetiredGrants(living);
            }
            PowerContainer c = PowerContainer.of(entity);
            if (c != null && !c.isEmpty()) {
                PoweredEntities.register(entity);
                for (ResourceLocation powerId : c.allPowers()) {
                    dev.overgrown.apoli.power.builtin.ResourcePower.onEntityLoad(c, powerId);
                }
                ActionOnCallbackPower.fireLifecycle(entity, ActionOnCallbackPower.Config::entityActionAdded);
            }
            if (entity instanceof ServerPlayer sp) {
                dev.overgrown.apoli.entity.OfflinePlayers.forget(sp.getUUID());
                dev.overgrown.apoli.entity.PlayerModelTypes.resolveFrom(sp.getUUID(), sp.getGameProfile());
                level.getServer().execute(() -> {
                    ApoliNetwork.sendKeybinds(sp, SyncKeybindsS2C.fromCurrent());
                    ApoliNetwork.sendPowers(sp);
                    sendEntitySync(sp);
                    dev.overgrown.apoli.power.PowerResources.resendCooldowns(sp);
                    if (dev.overgrown.apoli.compat.ModCompat.PUFFISH_SKILLS) {
                        dev.overgrown.apoli.compat.skills.SkillsCompat.onJoin(sp);
                    }
                    dev.overgrown.apoli.skill.SkillTrees.grantOnJoin(sp);
                    ApoliNetwork.sendSkillDefs(sp);
                    ApoliNetwork.sendSkillState(sp);
                    dev.overgrown.apoli.power.builtin.EntitySetPower.syncAllTo(sp);
                    dev.overgrown.apoli.scale.Scales.syncIfScaled(sp);
                    dev.overgrown.apoli.rope.RopeManager.syncTo(sp);
                });
            }
        });

        ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
            ActionOnCallbackPower.fireLifecycle(entity, ActionOnCallbackPower.Config::entityActionRemoved);
            PoweredEntities.unregister(entity);
            dev.overgrown.apoli.rope.RopeManager.onEntityGone(entity.getUUID());
            dev.overgrown.apoli.entity.LabelManager.onEntityGone(entity.getUUID());
            Entity.RemovalReason reason = entity.getRemovalReason();
            if (reason != null && reason.shouldDestroy()) {
                dev.overgrown.apoli.power.builtin.EntitySetPower.onEntityGone(entity);
            }
        });

        ResourceLocation afterAttachmentTransfer = id("after_attachment_transfer");
        ServerPlayerEvents.AFTER_RESPAWN.addPhaseOrdering(net.fabricmc.fabric.api.event.Event.DEFAULT_PHASE, afterAttachmentTransfer);
        ServerPlayerEvents.AFTER_RESPAWN.register(afterAttachmentTransfer, (oldPlayer, newPlayer, alive) ->
            CustomEffectRegistry.dropOrphanedGrants(newPlayer));

        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            PoweredEntities.unregister(oldPlayer);
            dev.overgrown.apoli.power.builtin.ActionOverTimePower.resetEdges(newPlayer);
            dev.overgrown.apoli.scale.Scales.transfer(oldPlayer, newPlayer);
            resumePowers(newPlayer);
            dev.overgrown.apoli.power.PowerLookup.forEach(newPlayer,
                dev.overgrown.apoli.power.ApoliIds.STARTING_EQUIPMENT,
                dev.overgrown.apoli.power.builtin.StartingEquipmentPower.Config.class,
                cfg -> dev.overgrown.apoli.power.builtin.StartingEquipmentPower.onRespawn(newPlayer, cfg));
            ActionOnCallbackPower.fireRespawn(newPlayer);
        });

        net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD
            .register((player, origin, destination) -> {
                resumePowers(player);
                dev.overgrown.apoli.scale.Scales.syncIfScaled(player);
            });

        net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents.AFTER_ENTITY_CHANGE_WORLD
            .register((originalEntity, newEntity, origin, destination) -> {
                PoweredEntities.unregister(originalEntity);
                resumePowers(newEntity);
                dev.overgrown.apoli.scale.Scales.syncIfScaled(newEntity);
            });

        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DEATH.register(
            (entity, source) -> dev.overgrown.apoli.power.builtin.DeathHandler.onDeath(entity, source));

        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DEATH.register(
            (entity, source, amount) -> !dev.overgrown.apoli.power.builtin.PreventDeathHandler.tryPrevent(entity, source, amount));

        dev.overgrown.apoli.scale.Scales.setSyncer(entity -> {
            dev.overgrown.apoli.network.payload.ScaleSyncS2C payload =
                new dev.overgrown.apoli.network.payload.ScaleSyncS2C(entity.getId(),
                    dev.overgrown.apoli.scale.ScaleSync.encode(entity));
            ApoliNetwork.broadcastScale(entity, payload);
        });

        EntityTrackingEvents.START_TRACKING.register((trackedEntity, player) -> {
            dev.overgrown.apoli.scale.ScaleState scales =
                dev.overgrown.apoli.scale.Scales.stateOf(trackedEntity);
            if (scales != null && !scales.isDefault()) {
                ApoliNetwork.sendScale(player, new dev.overgrown.apoli.network.payload.ScaleSyncS2C(
                    trackedEntity.getId(), dev.overgrown.apoli.scale.ScaleSync.encode(trackedEntity)));
            }
        });

        EntityTrackingEvents.START_TRACKING.register((trackedEntity, player) -> {
            PowerContainer c = PowerContainer.of(trackedEntity);
            if (c instanceof PowerContainerImpl impl && !impl.isEmpty()) {
                ApoliNetwork.sendEntityPowers(player, new SyncEntityPowersS2C(
                    trackedEntity.getId(), impl.snapshot(), impl.auxSnapshot(), impl.suppressedPowers()));
                dev.overgrown.apoli.network.payload.SyncResourceTablesS2C tables = tablePayload(trackedEntity, impl);
                if (tables != null) ApoliNetwork.sendResourceTables(player, tables);
                dev.overgrown.apoli.answer.HolderAnswers.syncTo(player, trackedEntity);
            }
        });

        EntityTrackingEvents.START_TRACKING.register((trackedEntity, player) ->
            dev.overgrown.apoli.power.builtin.EntitySetPower.syncTracking(trackedEntity, player, true));
        EntityTrackingEvents.STOP_TRACKING.register((trackedEntity, player) ->
            dev.overgrown.apoli.power.builtin.EntitySetPower.syncTracking(trackedEntity, player, false));
        EntityTrackingEvents.START_TRACKING.register((trackedEntity, player) ->
            dev.overgrown.apoli.entity.sleep.BedlessSleep.syncTracking(trackedEntity, player, true));
        EntityTrackingEvents.STOP_TRACKING.register((trackedEntity, player) ->
            dev.overgrown.apoli.entity.sleep.BedlessSleep.syncTracking(trackedEntity, player, false));

        if (Backpacks.PRESENT) EntityTrackingEvents.START_TRACKING.register(Backpacks::onStartTracking);

        dev.overgrown.apoli.entity.disguise.DisguiseManager.setBroadcaster((entity, data) ->
            ApoliNetwork.broadcastDisguise(entity, new dev.overgrown.apoli.network.payload.DisguiseUpdateS2C(entity.getId(), data)));
        dev.overgrown.apoli.entity.LabelManager.setBroadcaster((entity, texts) ->
            ApoliNetwork.broadcastLabel(entity, new dev.overgrown.apoli.network.payload.LabelUpdateS2C(entity.getId(), texts)));
        EntityTrackingEvents.START_TRACKING.register((trackedEntity, player) -> {
            dev.overgrown.apoli.entity.possession.PossessionManager.syncTo(player, trackedEntity);
            dev.overgrown.apoli.entity.disguise.DisguiseData disguise =
                dev.overgrown.apoli.entity.disguise.DisguiseManager.get(trackedEntity.getUUID());
            if (disguise != null) {
                ApoliNetwork.sendDisguise(player, new dev.overgrown.apoli.network.payload.DisguiseUpdateS2C(
                    trackedEntity.getId(), java.util.Optional.of(disguise)));
            }
            java.util.Map<ResourceLocation, net.minecraft.network.chat.Component> labels =
                dev.overgrown.apoli.entity.LabelManager.textsFor(trackedEntity.getUUID());
            if (!labels.isEmpty()) {
                ApoliNetwork.sendLabel(player, new dev.overgrown.apoli.network.payload.LabelUpdateS2C(
                    trackedEntity.getId(), labels));
            }
        });
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            dev.overgrown.apoli.entity.disguise.DisguiseManager.onPlayerLeave(handler.player.getUUID());
            dev.overgrown.apoli.entity.possession.PossessionManager.end(handler.player);
            dev.overgrown.apoli.entity.LabelManager.onEntityGone(handler.player.getUUID());
            dev.overgrown.apoli.action.builtin.entity.TextAction.onPlayerLeave(handler.player.getUUID());
            dev.overgrown.apoli.entity.PlayerModelTypes.remove(handler.player.getUUID());
            dev.overgrown.apoli.power.builtin.InventoryPower.onPlayerLeave(handler.player.getUUID());
            dev.overgrown.apoli.station.StationStorage.onPlayerLeave(handler.player);
            if (Backpacks.PRESENT) Backpacks.onPlayerLeave(handler.player);
            dev.overgrown.apoli.command.MessageCommands.forget(handler.player.getUUID());
            dev.overgrown.apoli.power.ResolvedPowers.forget(handler.player.getUUID());
        });

        LOGGER.info("[Apoli] Ready. {} power type(s).", PowerTypeRegistry.view().size());
    }

    private static void onServerTick(MinecraftServer server) {
        if (dev.overgrown.apoli.compat.replay.ReplayServers.running()) return;
        DelayedActionQueue.tick();
        dev.overgrown.apoli.entity.PendingTeleports.tick(server.getTickCount());
        if (dev.overgrown.apoli.compat.ModCompat.EXPOSURE) dev.overgrown.apoli.compat.exposure.PictureRequests.tick(server);
        dev.overgrown.apoli.keybind.HeldKeys.tickForced(server);
        dev.overgrown.apoli.rope.RopeManager.tick(server);
        dev.overgrown.apoli.entity.GrabManager.tick(server);
        dev.overgrown.apoli.entity.sleep.BedlessSleep.tick();
        dev.overgrown.apoli.command.MessageCommands.tick(server);
        dev.overgrown.apoli.entity.possession.PossessionManager.tick(server);
        dev.overgrown.apoli.entity.ProjectileTickManager.tick(server);
        dev.overgrown.apoli.tick.TickRates.serverTick(server);
        boolean forcedKeys = dev.overgrown.apoli.keybind.HeldKeys.anyForced();
        dev.overgrown.apoli.power.builtin.ModifyEnchantmentLevelHandler.beginScan();
        dev.overgrown.apoli.power.PowerTypeUsage.beginSweep();
        PoweredEntities.forEach(entity -> {
            PowerContainer c = PowerContainer.of(entity);
            if (!(c instanceof PowerContainerImpl impl)) return;
            impl.tickActive();
            dev.overgrown.apoli.power.PowerTypeUsage.accumulate(impl.heldTypeBits());
            dev.overgrown.apoli.power.builtin.ModifyEnchantmentLevelHandler.scan(entity, impl);
            if (forcedKeys) dev.overgrown.apoli.keybind.KeyDispatch.tickForcedNonPlayer(entity);
            if (impl.isStructureDirty()) {
                syncEntityToTrackers(entity, impl);
                if (entity instanceof ServerPlayer sp) {
                    ApoliNetwork.sendEntityPowers(sp, fullPayload(sp, impl));
                    dev.overgrown.apoli.network.payload.SyncResourceTablesS2C tables = tablePayload(sp, impl);
                    if (tables != null) ApoliNetwork.sendResourceTables(sp, tables);
                }
                impl.clearStructureDirty();
                impl.clearDirty();
            } else if (impl.isDirty()) {
                broadcastAuxState(entity, impl);
                impl.clearDirty();
            }
            dev.overgrown.apoli.answer.HolderAnswers.tick(entity, impl);
            if (impl.isEmpty()) PoweredEntities.unregister(entity);
        });
        dev.overgrown.apoli.power.PowerTypeUsage.endSweep();
        if (Backpacks.PRESENT) Backpacks.tick(server);
        dev.overgrown.apoli.mobai.PlayerAi.endTick();
        dev.overgrown.apoli.power.builtin.ModifyEnchantmentLevelHandler.endScan();
        dev.overgrown.apoli.block.GhostBlocks.tick(server);
        dev.overgrown.apoli.block.BlockGlows.tick(server);
        dev.overgrown.apoli.block.RedstonePulses.tick(server);
        dev.overgrown.apoli.power.builtin.ShaderPower.tick(server);
        dev.overgrown.apoli.power.ResolvedPowers.tick(server);
        dev.overgrown.apoli.loader.LoadProblems.tick(server);
        dev.overgrown.apoli.power.builtin.EntitySetPower.flushPendingRemovals();
        dev.overgrown.apoli.power.builtin.EntitySetPower.flushSync(server);
        CustomEffectRegistry.tick(server);
    }

    private static SyncEntityPowersS2C fullPayload(Entity entity, PowerContainerImpl impl) {
        return new SyncEntityPowersS2C(entity.getId(), impl.snapshot(), impl.auxSnapshot(), impl.suppressedPowers());
    }

    private static void broadcastAuxState(Entity entity, PowerContainerImpl impl) {
        dev.overgrown.apoli.network.payload.SyncAuxValuesS2C aux =
            new dev.overgrown.apoli.network.payload.SyncAuxValuesS2C(entity.getId(), impl.auxSnapshot());
        dev.overgrown.apoli.network.payload.SyncResourceTablesS2C tables = tablePayload(entity, impl);
        SyncEntityPowersS2C fallback = null;
        if (entity instanceof ServerPlayer self) {
            if (ApoliNetwork.canSendAuxValues(self)) {
                ApoliNetwork.sendAuxValues(self, aux);
            } else {
                fallback = fullPayload(entity, impl);
                ApoliNetwork.sendEntityPowers(self, fallback);
            }
            if (tables != null) ApoliNetwork.sendResourceTables(self, tables);
        }
        for (ServerPlayer viewer : PlayerLookup.tracking(entity)) {
            if (ApoliNetwork.canSendAuxValues(viewer)) {
                ApoliNetwork.sendAuxValues(viewer, aux);
            } else {
                if (fallback == null) fallback = fullPayload(entity, impl);
                ApoliNetwork.sendEntityPowers(viewer, fallback);
            }
            if (tables != null) ApoliNetwork.sendResourceTables(viewer, tables);
        }
    }

    private static void syncEntityToTrackers(Entity entity, PowerContainerImpl impl) {
        SyncEntityPowersS2C payload = fullPayload(entity, impl);
        dev.overgrown.apoli.network.payload.SyncResourceTablesS2C tables = tablePayload(entity, impl);
        for (ServerPlayer viewer : PlayerLookup.tracking(entity)) {
            ApoliNetwork.sendEntityPowers(viewer, payload);
            if (tables != null) ApoliNetwork.sendResourceTables(viewer, tables);
        }
    }

    private static dev.overgrown.apoli.network.payload.SyncResourceTablesS2C tablePayload(Entity entity,
                                                                                          PowerContainerImpl impl) {
        java.util.Map<net.minecraft.resources.ResourceLocation, double[]> tables = impl.auxTablesSnapshot();
        if (tables.isEmpty()) return null;
        return new dev.overgrown.apoli.network.payload.SyncResourceTablesS2C(entity.getId(), tables);
    }

    private static void resumePowers(Entity entity) {
        PowerContainer container = PowerContainer.of(entity);
        if (!(container instanceof PowerContainerImpl impl) || impl.isEmpty()) return;
        PoweredEntities.register(entity);
        if (entity instanceof ServerPlayer player) {
            player.server.execute(() -> {
                ApoliNetwork.sendPowers(player);
                sendEntitySync(player);
            });
            return;
        }
        syncEntityToTrackers(entity, impl);
    }

    private static void sendEntitySync(ServerPlayer player) {
        PowerContainer c = PowerContainer.of(player);
        if (!(c instanceof PowerContainerImpl impl)) return;
        SyncEntityPowersS2C payload = new SyncEntityPowersS2C(player.getId(), impl.snapshot(), impl.auxSnapshot(), impl.suppressedPowers());
        dev.overgrown.apoli.network.payload.SyncResourceTablesS2C tables = tablePayload(player, impl);
        ApoliNetwork.sendEntityPowers(player, payload);
        if (tables != null) ApoliNetwork.sendResourceTables(player, tables);
        for (ServerPlayer viewer : PlayerLookup.tracking(player)) {
            ApoliNetwork.sendEntityPowers(viewer, payload);
            if (tables != null) ApoliNetwork.sendResourceTables(viewer, tables);
        }
        dev.overgrown.apoli.answer.HolderAnswers.syncTo(player, player);
        impl.clearDirty();
        impl.clearStructureDirty();
    }

    private static void handleActivation(ServerPlayer player, PowerActivationC2S payload) {
        if (dev.overgrown.apoli.entity.GrabManager.keybindsDisabled(player.getUUID())) return;
        PowerContainer c = PowerContainer.of(player);
        if (c == null || !c.hasPower(payload.power()) || c.isSuppressed(payload.power())) return;
        if (dev.overgrown.apoli.power.builtin.PowerStoragePower.keyMuted(c, payload.power())) return;
        Power loaded = ApoliPowers.get(payload.power());
        if (loaded == null) return;
        PowerType<?> type = PowerTypeRegistry.get(loaded.typeId());
        if (loaded.condition().isPresent()
            && !loaded.condition().get().test(new EntityCtx(player, player.serverLevel()))) {
            return;
        }
        if (type instanceof ActionOnKeyPressPower active
            && loaded.config() instanceof ActionOnKeyPressPower.Config cfg) {
            if (active.tryActivate(payload.power(), cfg, c)) {
                ApoliNetwork.sendActivated(player, new PowerActivatedS2C(payload.power(), PowerResources.cooldownTicks(cfg.cooldown(), c)));
            }
        } else if (type instanceof FireProjectilePower fpp
            && loaded.config() instanceof FireProjectilePower.Config cfg) {
            if (fpp.tryActivate(payload.power(), cfg, c)) {
                ApoliNetwork.sendActivated(player, new PowerActivatedS2C(payload.power(), PowerResources.cooldownTicks(cfg.params().cooldown(), c)));
            }
        } else if (type instanceof InventoryPower inv
            && loaded.config() instanceof InventoryPower.Config cfg
            && c instanceof PowerContainerImpl impl) {
            inv.open(payload.power(), cfg, player, impl);
        } else if (type instanceof BackpackPower) {
            BackpackPower.open(payload.power(), player);
        } else if (type instanceof StationPower<?>) {
            StationPower.open(payload.power(), player);
        } else if (type instanceof dev.overgrown.apoli.power.builtin.GuiPower && loaded.config() instanceof dev.overgrown.apoli.power.builtin.GuiPower.Config gui
            && gui.openWithKey()) {
            dev.overgrown.apoli.power.builtin.GuiPower.open(payload.power(), player);
        }
    }

    private static void handleToggle(ServerPlayer player, PowerToggleC2S payload) {
        if (dev.overgrown.apoli.entity.GrabManager.keybindsDisabled(player.getUUID())) return;
        PowerContainer c = PowerContainer.of(player);
        if (c == null || !c.hasPower(payload.power()) || c.isSuppressed(payload.power())) return;
        if (dev.overgrown.apoli.power.builtin.PowerStoragePower.keyMuted(c, payload.power())) return;
        Power loaded = ApoliPowers.get(payload.power());
        if (loaded == null) return;
        if (!(PowerTypeRegistry.get(loaded.typeId()) instanceof TogglePower)) return;
        if (!(loaded.config() instanceof TogglePower.Config cfg)) return;
        if (loaded.condition().isPresent()
            && !loaded.condition().get().test(new EntityCtx(player, player.serverLevel()))) {
            return;
        }
        if (!TogglePower.toggleByKey(c, payload.power(), cfg)) return;
        sendEntitySync(player);
    }

    private static final class IdentifiedReloader implements IdentifiableResourceReloadListener {
        private final ResourceLocation id;
        private final PreparableReloadListener delegate;

        IdentifiedReloader(ResourceLocation id, PreparableReloadListener delegate) {
            this.id = id;
            this.delegate = delegate;
        }

        @Override public ResourceLocation getFabricId() { return id; }

        @Override
        public CompletableFuture<Void> reload(PreparationBarrier barrier, ResourceManager rm,
                                              ProfilerFiller prep, ProfilerFiller apply,
                                              Executor prepExec, Executor applyExec) {
            return delegate.reload(barrier, rm, prep, apply, prepExec, applyExec);
        }
    }
}
