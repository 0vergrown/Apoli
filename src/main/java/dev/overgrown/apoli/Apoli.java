package dev.overgrown.apoli;

import com.mojang.logging.LogUtils;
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
import dev.overgrown.apoli.network.payload.PowerActivatedS2C;
import dev.overgrown.apoli.network.payload.PowerActivationC2S;
import dev.overgrown.apoli.network.payload.PowerToggleC2S;
import dev.overgrown.apoli.network.payload.SyncEntityPowersS2C;
import dev.overgrown.apoli.network.payload.SyncKeybindsS2C;
import dev.overgrown.apoli.power.ApoliPowers;
import dev.overgrown.apoli.power.Power;
import dev.overgrown.apoli.power.PowerContainer;
import dev.overgrown.apoli.power.PowerContainerImpl;
import dev.overgrown.apoli.power.PoweredEntities;
import dev.overgrown.apoli.power.PowerType;
import dev.overgrown.apoli.power.PowerTypeRegistry;
import dev.overgrown.apoli.power.PowerTypes;
import dev.overgrown.apoli.power.builtin.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent;
import net.neoforged.neoforge.network.event.RegisterConfigurationTasksEvent;
import net.neoforged.neoforge.server.permission.events.PermissionGatherEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import dev.overgrown.apoli.power.PowerResources;
import net.neoforged.neoforge.event.entity.living.LivingConversionEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

@Mod(Apoli.MOD_ID)
public final class Apoli {
    public static final String MOD_ID = "apoli";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    private final ApoliReloadListener powerLoader = new ApoliReloadListener();
    private final ApoliKeybindLoader keybindLoader = new ApoliKeybindLoader();
    private final dev.overgrown.apoli.skill.SkillTreeLoader skillLoader = new dev.overgrown.apoli.skill.SkillTreeLoader();

    public Apoli(IEventBus modBus, ModContainer container) {
        LOGGER.info("[Apoli] Initializing...");

        if (net.neoforged.fml.loading.FMLEnvironment.dist == net.neoforged.api.distmarker.Dist.CLIENT) {
            dev.overgrown.apoli.client.config.ApoliConfigScreens.register(container);
            dev.overgrown.apoli.packassets.client.ClientPackTextures.init();
            dev.overgrown.apoli.packassets.client.ClientPackAssets.init();
            dev.overgrown.apoli.strings.client.ClientGuiStrings.registerEvents();
            dev.overgrown.apoli.client.retexture.RetextureClient.init(modBus);
        }

        ApoliAliases.bootstrap();
        ConditionTypes.bootstrap();
        ActionTypes.bootstrap();
        PowerTypes.bootstrap();
        dev.overgrown.apoli.strings.StringTypes.register();
        dev.overgrown.apoli.gamerule.DataGameRules.bootstrap();
        dev.overgrown.apoli.command.MessageCommands.init();
        if (!dev.overgrown.apoli.compat.ModCompat.BIRDSONG) {
            dev.overgrown.apoli.compat.birdsong.BirdsongPlaceholders.register();
        }
        dev.overgrown.apoli.scale.ScaleTypes.bootstrap();
        dev.overgrown.apoli.power.PowerSources.bootstrap();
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
        if (Backpacks.PRESENT) {
            modBus.addListener((FMLCommonSetupEvent setup) -> setup.enqueueWork(Backpacks::bootstrap));
        }
        if (dev.overgrown.apoli.compat.ModCompat.TACZ) {
            dev.overgrown.apoli.compat.tacz.TaczCompat.init();
        }
        if (dev.overgrown.apoli.compat.ModCompat.APPLESKIN) {
            dev.overgrown.apoli.compat.appleskin.AppleSkinCompat.init();
        }

        PowerContainerAttachment.register(modBus);
        dev.overgrown.apoli.skill.SkillDataAttachment.register(modBus);
        dev.overgrown.apoli.entity.sleep.BedlessSleepEvents.register(modBus);
        dev.overgrown.apoli.advancement.ApoliCriteria.register(modBus);
        dev.overgrown.apoli.entity.ApoliEntities.register(modBus);
        dev.overgrown.apoli.mobai.PlayerPilot.register(modBus);
        dev.overgrown.apoli.gui.ApoliMenus.register(modBus);
        dev.overgrown.apoli.particle.ApoliParticles.register(modBus);
        modBus.addListener(dev.overgrown.apoli.entity.ApoliEntities::registerAttributes);
        modBus.addListener(ApoliNetwork::register);
        dev.overgrown.apoli.packassets.PackTextures.init();
        dev.overgrown.apoli.packassets.PackAssets.init();
        modBus.addListener(dev.overgrown.apoli.item.ApoliLootFunctions::register);
        modBus.addListener(EventPriority.LOWEST, dev.overgrown.apoli.brewing.ApoliBrewing::register);
        modBus.addListener(dev.overgrown.apoli.brewing.ApoliBrewing::modifyDefaultComponents);
        modBus.addListener(EventPriority.LOWEST, dev.overgrown.apoli.enchantment.ApoliEnchantmentEffects::register);
        NeoForge.EVENT_BUS.addListener(dev.overgrown.apoli.brewing.ApoliBrewing::onTagsUpdated);
        modBus.addListener(Apoli::onConfigTasks);

        NeoForge.EVENT_BUS.register(this);

        dev.overgrown.apoli.scale.Scales.setSyncer(entity ->
            ApoliNetwork.broadcastScale(entity, new dev.overgrown.apoli.network.payload.ScaleSyncS2C(
                entity.getId(), dev.overgrown.apoli.scale.ScaleSync.encode(entity))));
        dev.overgrown.apoli.entity.disguise.DisguiseManager.setBroadcaster((entity, data) ->
            ApoliNetwork.broadcastDisguise(entity, new dev.overgrown.apoli.network.payload.DisguiseUpdateS2C(entity.getId(), data)));
        dev.overgrown.apoli.entity.LabelManager.setBroadcaster((entity, texts) ->
            ApoliNetwork.broadcastLabel(entity, new dev.overgrown.apoli.network.payload.LabelUpdateS2C(entity.getId(), texts)));

        if (dev.overgrown.apoli.compat.ModCompat.PUFFISH_SKILLS) {
            dev.overgrown.apoli.compat.skills.SkillsCompat.init();
        }

        if (dev.overgrown.apoli.compat.ModCompat.YIGD) {
            dev.overgrown.apoli.compat.yigd.YigdCompat.init();
        }
        if (dev.overgrown.apoli.compat.ModCompat.CREATE) {
            dev.overgrown.apoli.compat.create.CreateCompat.init();
        }

        LOGGER.info("[Apoli] Ready. {} power type(s).", PowerTypeRegistry.view().size());
    }

    static void onConfigTasks(RegisterConfigurationTasksEvent event) {
        var listener = event.getListener();
        if (EffectConfig.get().enabled() && listener.hasChannel(CustomEffectNetworking.SyncCustomEffectsPayload.TYPE) && !listener.getConnection().isMemoryConnection()) {
            event.register(new CustomEffectNetworking.SyncCustomEffectConfigurationTask(CustomEffectRegistry.payload()));
        }
    }

    @SubscribeEvent
    public void onAddReloadListener(AddReloadListenerEvent event) {
        dev.overgrown.apoli.codec.ApoliOps.setLoadingRegistries(event.getRegistryAccess());
        event.addListener(powerLoader);
        event.addListener(keybindLoader);
        event.addListener(skillLoader);
        event.addListener(new dev.overgrown.apoli.global.GlobalPowerLoader());
        event.addListener(new dev.overgrown.apoli.script.ScriptLoader());
        event.addListener(new dev.overgrown.apoli.brewing.ContextNumberLoader());
        event.addListener(dev.overgrown.apoli.gamerule.DataGameRules.newLoader());
    }

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        ApoliPowerCommand.register(event.getDispatcher());
        ApoliResourceCommand.register(event.getDispatcher());
        dev.overgrown.apoli.gamerule.DataGameRules.registerCommand(event.getDispatcher());
        dev.overgrown.apoli.command.ApoliSkillTreeCommand.register(event.getDispatcher());
        dev.overgrown.apoli.command.ApoliDisguiseCommand.register(event.getDispatcher());
        dev.overgrown.apoli.command.ApoliCloneCommand.register(event.getDispatcher());
        dev.overgrown.apoli.command.ApoliMountCommand.register(event.getDispatcher());
        dev.overgrown.apoli.command.ApoliKeyCommand.register(event.getDispatcher());
        dev.overgrown.apoli.command.ApoliDevModeCommand.register(event.getDispatcher());
        dev.overgrown.apoli.command.ApoliTickCommand.register(event.getDispatcher());
        dev.overgrown.apoli.command.ApoliScaleCommand.register(event.getDispatcher());
        if (dev.overgrown.apoli.compat.ModCompat.anyAccessory()) {
            dev.overgrown.apoli.compat.accessory.command.AccessoryCommand.register(event.getDispatcher());
        }
        event.getDispatcher().register(net.minecraft.commands.Commands.literal("apoli:message")
            .requires(source -> source.hasPermission(0))
            .then(net.minecraft.commands.Commands.argument("text", com.mojang.brigadier.arguments.StringArgumentType.greedyString())
                .executes(ctx -> {
                    net.minecraft.world.entity.Entity holder = ctx.getSource().getEntityOrException();
                    String text = com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "text");
                    dev.overgrown.apoli.power.builtin.ActionOnSendingMessagePower.Report report =
                        dev.overgrown.apoli.power.builtin.ActionOnSendingMessagePower.diagnose(
                            holder, text, net.minecraft.network.chat.ChatType.CHAT.location());
                    for (String line : report.lines()) {
                        ctx.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal(line), false);
                    }
                    return report.matched() ? 1 : 0;
                })));
    }

    @SubscribeEvent
    public void onServerChat(net.neoforged.neoforge.event.ServerChatEvent event) {
        ServerPlayer sender = event.getPlayer();
        if (sender == null) {
            return;
        }
        dev.overgrown.apoli.power.builtin.MessagePowerHandler.handle(event);
    }

    @SubscribeEvent
    public void onPermissionGather(PermissionGatherEvent.Nodes event) {
        dev.overgrown.apoli.command.ApoliPermissions.gatherNodes(event);
    }

    @SubscribeEvent
    public void onDatapackSync(OnDatapackSyncEvent event) {
        if (event.getPlayer() != null) {
            ApoliNetwork.sendKeybinds(event.getPlayer(), SyncKeybindsS2C.fromCurrent());
            dev.overgrown.apoli.gamerule.DataGameRules.sendTo(event.getPlayer());
            ApoliNetwork.sendPowers(event.getPlayer());
            sendEntitySync(event.getPlayer());
        } else {
            ApoliNetwork.broadcastPowers(event.getPlayerList().getServer());
            ApoliNetwork.broadcastKeybinds(event.getPlayerList().getServer(), SyncKeybindsS2C.fromCurrent());
            dev.overgrown.apoli.gamerule.DataGameRules.onReloaded(event.getPlayerList().getServer());
            dev.overgrown.apoli.command.MessageCommands.install(event.getPlayerList().getServer());
            dev.overgrown.apoli.recipe.ApoliPowerRecipes.inject(event.getPlayerList().getServer());
            if (dev.overgrown.apoli.compat.ModCompat.SPELL_ENGINE) dev.overgrown.apoli.compat.spellengine.SpellEngineCompat.onPowersReloaded(event.getPlayerList().getServer());
            dev.overgrown.apoli.global.GlobalPowers.reapplyAll(event.getPlayerList().getServer());
            dev.overgrown.apoli.skill.SkillRegistry.reportOrphanedSkills();
            dev.overgrown.apoli.power.builtin.ModifyPlayerSpawnHandler.clearCache();
            if (EffectConfig.get().enabled()) CustomEffectRegistry.finishReload(true);
            for (ServerPlayer player : event.getPlayerList().getPlayers()) {
                dev.overgrown.apoli.skill.SkillTrees.grantOnJoin(player);
                ApoliNetwork.sendSkillDefs(player);
                ApoliNetwork.sendSkillState(player);
                CustomEffectNetworking.sync(player);
            }
            CustomEffectRegistry.reloading = false;
        }
    }

    @SubscribeEvent
    public void onServerAboutToStart(net.neoforged.neoforge.event.server.ServerAboutToStartEvent event) {
        dev.overgrown.apoli.codec.ApoliOps.setRegistries(event.getServer().registryAccess());
    }

    @SubscribeEvent
    public void onServerStarted(net.neoforged.neoforge.event.server.ServerStartedEvent event) {
        dev.overgrown.apoli.gamerule.DataGameRules.onServerStarted(event.getServer());
        dev.overgrown.apoli.command.MessageCommands.install(event.getServer());
        dev.overgrown.apoli.power.builtin.EntitySetStorage.attach(event.getServer());
            dev.overgrown.apoli.skill.SkillRegistry.reportOrphanedSkills();
        dev.overgrown.apoli.recipe.ApoliPowerRecipes.inject(event.getServer());
        if (dev.overgrown.apoli.compat.ModCompat.SPELL_ENGINE) dev.overgrown.apoli.compat.spellengine.SpellEngineCompat.onPowersReloaded(event.getServer());
        dev.overgrown.apoli.entity.GrabManager.clearAll();
        dev.overgrown.apoli.entity.possession.PossessionManager.clearAll();
        dev.overgrown.apoli.block.GhostBlocks.clear();
        dev.overgrown.apoli.block.BlockGlows.clear();
        dev.overgrown.apoli.block.RedstonePulses.clear();
        dev.overgrown.apoli.block.BlockGlows.load(event.getServer());
        if (EffectConfig.get().enabled()) CustomEffectRegistry.finishReload(true);
    }

    @SubscribeEvent
    public void onSwapHands(net.neoforged.neoforge.event.entity.living.LivingSwapItemsEvent.Hands event) {
        if (event.getEntity() instanceof ServerPlayer player
            && dev.overgrown.apoli.power.builtin.DisableSlotPower.refusesHandSwap(player)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            dev.overgrown.apoli.entity.OfflinePlayers.forget(sp.getUUID());
            dev.overgrown.apoli.entity.PlayerModelTypes.resolveFrom(sp.getUUID(), sp.getGameProfile());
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
        }
    }

    @SubscribeEvent
    public void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        LivingEntity victim = event.getEntity();
        LivingEntity attacker = event.getSource().getEntity() instanceof LivingEntity le ? le : null;
        float original = event.getAmount();
        float modified = ModifyDamageHandler.modifyIncoming(attacker, victim, event.getSource(), original, victim.level());
        if (original > 0 && modified <= 0) {
            event.setCanceled(true);
            return;
        }
        if (modified != original) event.setAmount(modified);
    }

    @SubscribeEvent
    public void onLivingDamagePost(LivingDamageEvent.Post event) {
        if (event.getEntity().level().isClientSide()) return;
        LivingEntity victim = event.getEntity();
        LivingEntity attacker = event.getSource().getEntity() instanceof LivingEntity le ? le : null;
        HitActionHandler.fire(attacker, victim, event.getSource(), event.getNewDamage(), event.getOriginalDamage(), victim.level(), true);
    }

    @SubscribeEvent
    public void onLivingUseTotem(net.neoforged.neoforge.event.entity.living.LivingUseTotemEvent event) {
        if (dev.overgrown.apoli.power.builtin.PreventTotemPopHandler.blocks(event.getEntity(), event.getSource())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onLivingDeath(net.neoforged.neoforge.event.entity.living.LivingDeathEvent event) {
        if (dev.overgrown.apoli.power.builtin.PreventDeathHandler.tryPrevent(event.getEntity(), event.getSource(), 0.0F)) {
            event.setCanceled(true);
            return;
        }
        dev.overgrown.apoli.power.builtin.DeathHandler.onDeath(event.getEntity(), event.getSource());
    }

    @SubscribeEvent(receiveCanceled = true)
    public void onLivingDrops(net.neoforged.neoforge.event.entity.living.LivingDropsEvent event) {
        dev.overgrown.apoli.power.builtin.DeathHandler.dropPowerInventories(event.getEntity(), event.getDrops(), event.isCanceled());
        dev.overgrown.apoli.power.builtin.DeathHandler.dropStationContents(event.getEntity(), event.getDrops(), event.isCanceled());
    }

    @SubscribeEvent
    public void onEffectApplicable(MobEffectEvent.Applicable event) {
        LivingEntity victim = event.getEntity();
        if (EffectImmunityPower.isImmuneTo(victim, event.getEffectInstance())) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    @SubscribeEvent
    public void onEffectCured(MobEffectEvent.Remove event) {
        if (event.getCure() == net.neoforged.neoforge.common.EffectCures.MILK
            && dev.overgrown.apoli.power.builtin.MilkImmunityPower.protects(event.getEntity(), event.getEffect())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        InteractionResult result = dev.overgrown.apoli.power.builtin.BlockUseHandler.handle(
            event.getEntity(), event.getLevel(), event.getHand(), event.getHitVec());
        if (result != InteractionResult.PASS) {
            event.setCancellationResult(result);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onCanPlayerSleep(CanPlayerSleepEvent event) {
        PreventSleepHandler.Decision decision = ((SleepDecisionHolder) event.getEntity()).apoli$takeSleepDecision();
        if (decision == null) return;
        Player.BedSleepingProblem vanilla = event.getVanillaProblem();
        if (vanilla != null && vanilla != Player.BedSleepingProblem.NOT_POSSIBLE_NOW
            && vanilla != Player.BedSleepingProblem.NOT_SAFE) return;
        event.setProblem(Player.BedSleepingProblem.OTHER_PROBLEM);
        event.getEntity().displayClientMessage(decision.message(), true);
    }

    @SubscribeEvent
    public void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        if (dev.overgrown.apoli.power.builtin.PreventUseHandler.isPrevented(
                event.getEntity(), event.getTarget(), event.getHand())) {
            event.setCancellationResult(InteractionResult.FAIL);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (dev.overgrown.apoli.power.builtin.PreventUseHandler.isPrevented(
                event.getEntity(), event.getTarget(), event.getHand())) {
            event.setCancellationResult(InteractionResult.FAIL);
            event.setCanceled(true);
            return;
        }
        if (event.getLevel().isClientSide()) return;
        InteractionResult result = ActionOnUseHandler.fire(event.getEntity(), event.getTarget(), event.getHand());
        if (result != InteractionResult.PASS) {
            event.setCancellationResult(result);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onSetSpawn(net.neoforged.neoforge.event.entity.player.PlayerSetSpawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player
            && dev.overgrown.apoli.power.builtin.PreventSpawnPointPower.blocks(player, event.getSpawnLevel(), event.getNewSpawn())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onEntityLeaveLevel(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        Entity e = event.getEntity();
        ActionOnCallbackPower.fireLifecycle(e, ActionOnCallbackPower.Config::entityActionRemoved);
        PoweredEntities.unregister(e);
        dev.overgrown.apoli.rope.RopeManager.onEntityGone(e.getUUID());
        dev.overgrown.apoli.entity.LabelManager.onEntityGone(e.getUUID());
        Entity.RemovalReason reason = e.getRemovalReason();
        if (reason != null && reason.shouldDestroy()) {
            EntitySetPower.onEntityGone(e);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onLivingConversion(LivingConversionEvent.Post event) {
        if (event.getEntity().level().isClientSide()) return;
        EntitySetPower.onEntityConverted(event.getEntity().getUUID(), event.getOutcome().getUUID());
        Entity outcome = event.getOutcome();
        if (!(PowerContainer.of(outcome) instanceof PowerContainerImpl impl) || impl.isEmpty()) return;
        PoweredEntities.register(outcome);
        ApoliNetwork.sendEntityPowersToTrackersAndSelf(outcome, new SyncEntityPowersS2C(
            outcome.getId(), impl.snapshot(), impl.auxSnapshot(), impl.suppressedPowers()));
        dev.overgrown.apoli.network.payload.SyncResourceTablesS2C tables = tablePayload(outcome, impl);
        if (tables != null) ApoliNetwork.sendResourceTablesToTrackersAndSelf(outcome, tables);
    }

    @SubscribeEvent
    public void onGetEnchantmentLevel(net.neoforged.neoforge.event.enchanting.GetEnchantmentLevelEvent event) {
        dev.overgrown.apoli.power.builtin.ModifyEnchantmentLevelHandler.onGetLevel(
            event.getStack(), event.getEnchantments(), event.getTargetEnchant());
    }

    @SubscribeEvent
    public void onLivingEquipmentChange(net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent event) {
        dev.overgrown.apoli.item.ItemPowerHandler.onEquipmentChange(event.getEntity(), event.getSlot());
    }

    @SubscribeEvent
    public void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        dev.overgrown.apoli.global.GlobalPowers.applyTo(event.getEntity());
        if (event.getEntity() instanceof net.minecraft.world.entity.LivingEntity living) {
            dev.overgrown.apoli.item.ItemPowerHandler.onLoad(living);
            dev.overgrown.apoli.entity.sleep.BedlessSleep.onLoad(living);
            CustomEffectRegistry.dropRetiredGrants(living);
        }
        PowerContainer c = PowerContainer.of(event.getEntity());
        if (c == null || c.isEmpty()) return;
        PoweredEntities.register(event.getEntity());
        for (net.minecraft.resources.ResourceLocation powerId : c.allPowers()) {
            dev.overgrown.apoli.power.builtin.ResourcePower.onEntityLoad(c, powerId);
        }
        ActionOnCallbackPower.fireLifecycle(event.getEntity(), ActionOnCallbackPower.Config::entityActionAdded);
    }

    @SubscribeEvent
    public void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            dev.overgrown.apoli.keybind.HeldKeys.clearServer(sp.getUUID());
            dev.overgrown.apoli.mobai.PlayerAi.forget(sp.getUUID());
            dev.overgrown.apoli.dev.DevMode.forget(sp.getUUID());
            if (dev.overgrown.apoli.power.PowerTypeRegistry.get(dev.overgrown.apoli.power.ApoliIds.ACTION_ON_KEY_SEQUENCE)
                instanceof dev.overgrown.apoli.power.builtin.ActionOnKeySequencePower seq) {
                seq.forget(sp.getUUID());
            }
            if (dev.overgrown.apoli.power.PowerTypeRegistry.get(dev.overgrown.apoli.power.ApoliIds.ACTION_ON_KEY_PRESS)
                instanceof dev.overgrown.apoli.power.builtin.ActionOnKeyPressPower press) {
                press.forget(sp.getUUID());
            }
        }
        dev.overgrown.apoli.entity.OfflinePlayers.forget(event.getEntity().getUUID());
        dev.overgrown.apoli.entity.GrabManager.release(event.getEntity().getUUID());
        dev.overgrown.apoli.entity.possession.PossessionManager.end(event.getEntity());
        dev.overgrown.apoli.entity.CameraPerspectives.remove(event.getEntity().getUUID());
        dev.overgrown.apoli.radial.RadialMenuManager.forget(event.getEntity().getUUID());
        dev.overgrown.apoli.power.builtin.ShaderPower.forget(event.getEntity().getUUID());
        dev.overgrown.apoli.entity.disguise.DisguiseManager.onPlayerLeave(event.getEntity().getUUID());
        dev.overgrown.apoli.entity.LabelManager.onEntityGone(event.getEntity().getUUID());
        dev.overgrown.apoli.action.builtin.entity.TextAction.onPlayerLeave(event.getEntity().getUUID());
        dev.overgrown.apoli.entity.PlayerModelTypes.remove(event.getEntity().getUUID());
        dev.overgrown.apoli.power.builtin.InventoryPower.onPlayerLeave(event.getEntity().getUUID());
        if (event.getEntity() instanceof ServerPlayer leaving) {
            dev.overgrown.apoli.station.StationStorage.onPlayerLeave(leaving);
            if (Backpacks.PRESENT) Backpacks.onPlayerLeave(leaving);
        }
        dev.overgrown.apoli.command.MessageCommands.forget(event.getEntity().getUUID());
        dev.overgrown.apoli.power.ResolvedPowers.forget(event.getEntity().getUUID());
        CustomEffectRegistry.waiting.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            dev.overgrown.apoli.power.builtin.ActionOverTimePower.resetEdges(sp);
            CustomEffectRegistry.dropOrphanedGrants(sp);
            resumePowers(sp);
            dev.overgrown.apoli.scale.Scales.syncIfScaled(sp);
            dev.overgrown.apoli.power.PowerLookup.forEach(sp,
                dev.overgrown.apoli.power.ApoliIds.STARTING_EQUIPMENT,
                dev.overgrown.apoli.power.builtin.StartingEquipmentPower.Config.class,
                cfg -> dev.overgrown.apoli.power.builtin.StartingEquipmentPower.onRespawn(sp, cfg));
            ActionOnCallbackPower.fireRespawn(sp);
            dev.overgrown.apoli.rope.RopeManager.syncTo(sp);
        }
    }

    @SubscribeEvent
    public void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            resumePowers(sp);
            dev.overgrown.apoli.scale.Scales.syncIfScaled(sp);
            dev.overgrown.apoli.rope.RopeManager.syncTo(sp);
        }
    }

    @SubscribeEvent
    public void onPlayerClone(PlayerEvent.Clone event) {
        PoweredEntities.unregister(event.getOriginal());
        dev.overgrown.apoli.scale.Scales.transfer(event.getOriginal(), event.getEntity());
    }

    @SubscribeEvent
    public void onServerStopping(net.neoforged.neoforge.event.server.ServerStoppingEvent event) {
        dev.overgrown.apoli.block.GhostBlocks.restoreAll(event.getServer());
        dev.overgrown.apoli.station.StationStorage.flushAll(event.getServer());
    }

    @SubscribeEvent
    public void onServerStopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event) {
        dev.overgrown.apoli.gamerule.DataGameRules.onServerStopped();
        dev.overgrown.apoli.entity.sleep.BedlessSleep.clearServer();
        dev.overgrown.apoli.command.MessageCommands.clear();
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
        dev.overgrown.apoli.entity.PlayerModelTypes.clear();
            dev.overgrown.apoli.tick.TickRates.clear();
        DelayedActionQueue.clear();
        dev.overgrown.apoli.entity.PendingTeleports.clear();
        dev.overgrown.apoli.mobai.PlayerAi.clear();
        if (dev.overgrown.apoli.compat.ModCompat.EXPOSURE) dev.overgrown.apoli.compat.exposure.PictureRequests.clear();
        dev.overgrown.apoli.rope.RopeManager.clear();
        dev.overgrown.apoli.power.builtin.ModifyPlayerSpawnHandler.clearCache();
        dev.overgrown.apoli.mount.MountOffsets.clearServer();
        dev.overgrown.apoli.entity.ProjectileTickManager.clearAll();
        dev.overgrown.apoli.compat.icarus.WingsAccess.clear();
            dev.overgrown.apoli.tick.TickRates.clear();
    }

    @SubscribeEvent
    public void onStartTracking(PlayerEvent.StartTracking event) {
        if (!(event.getEntity() instanceof ServerPlayer viewer)) return;
        Entity target = event.getTarget();
        dev.overgrown.apoli.entity.possession.PossessionManager.syncTo(viewer, target);
        PowerContainer c = PowerContainer.of(target);
        if (c instanceof PowerContainerImpl impl && !impl.isEmpty()) {
            ApoliNetwork.sendEntityPowers(viewer, new SyncEntityPowersS2C(
                target.getId(), impl.snapshot(), impl.auxSnapshot(), impl.suppressedPowers()));
            dev.overgrown.apoli.network.payload.SyncResourceTablesS2C tables = tablePayload(target, impl);
            if (tables != null) ApoliNetwork.sendResourceTables(viewer, tables);
            dev.overgrown.apoli.answer.HolderAnswers.syncTo(viewer, target);
        }
        dev.overgrown.apoli.entity.disguise.DisguiseData disguise =
            dev.overgrown.apoli.entity.disguise.DisguiseManager.get(target.getUUID());
        if (disguise != null) {
            ApoliNetwork.sendDisguise(viewer, new dev.overgrown.apoli.network.payload.DisguiseUpdateS2C(
                target.getId(), java.util.Optional.of(disguise)));
        }
        java.util.Map<net.minecraft.resources.ResourceLocation, net.minecraft.network.chat.Component> labels =
            dev.overgrown.apoli.entity.LabelManager.textsFor(target.getUUID());
        if (!labels.isEmpty()) {
            ApoliNetwork.sendLabel(viewer, new dev.overgrown.apoli.network.payload.LabelUpdateS2C(
                target.getId(), labels));
        }
        dev.overgrown.apoli.scale.ScaleState scales = dev.overgrown.apoli.scale.Scales.stateOf(target);
        if (scales != null && !scales.isDefault()) {
            ApoliNetwork.sendScale(viewer, new dev.overgrown.apoli.network.payload.ScaleSyncS2C(
                target.getId(), dev.overgrown.apoli.scale.ScaleSync.encode(target)));
        }
        dev.overgrown.apoli.power.builtin.EntitySetPower.syncTracking(target, viewer, true);
        dev.overgrown.apoli.entity.sleep.BedlessSleep.syncTracking(target, viewer, true);
        if (Backpacks.PRESENT) Backpacks.onStartTracking(target, viewer);
    }

    @SubscribeEvent
    public void onStopTracking(PlayerEvent.StopTracking event) {
        if (!(event.getEntity() instanceof ServerPlayer viewer)) return;
        dev.overgrown.apoli.power.builtin.EntitySetPower.syncTracking(event.getTarget(), viewer, false);
        dev.overgrown.apoli.entity.sleep.BedlessSleep.syncTracking(event.getTarget(), viewer, false);
    }

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        DelayedActionQueue.tick();
        dev.overgrown.apoli.entity.PendingTeleports.tick(event.getServer().getTickCount());
        if (dev.overgrown.apoli.compat.ModCompat.EXPOSURE) dev.overgrown.apoli.compat.exposure.PictureRequests.tick(event.getServer());
        CustomEffectRegistry.tick(event.getServer());
        dev.overgrown.apoli.keybind.HeldKeys.tickForced(event.getServer());
        dev.overgrown.apoli.rope.RopeManager.tick(event.getServer());
        dev.overgrown.apoli.entity.GrabManager.tick(event.getServer());
        dev.overgrown.apoli.entity.sleep.BedlessSleep.tick();
        dev.overgrown.apoli.command.MessageCommands.tick(event.getServer());
        dev.overgrown.apoli.entity.possession.PossessionManager.tick(event.getServer());
        dev.overgrown.apoli.entity.ProjectileTickManager.tick(event.getServer());
        dev.overgrown.apoli.tick.TickRates.serverTick(event.getServer());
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
                ApoliNetwork.sendEntityPowersToTrackersAndSelf(entity, new SyncEntityPowersS2C(
                    entity.getId(), impl.snapshot(), impl.auxSnapshot(), impl.suppressedPowers()));
                dev.overgrown.apoli.network.payload.SyncResourceTablesS2C tables = tablePayload(entity, impl);
                if (tables != null) ApoliNetwork.sendResourceTablesToTrackersAndSelf(entity, tables);
                impl.clearStructureDirty();
                impl.clearDirty();
            } else if (impl.isDirty()) {
                ApoliNetwork.sendAuxValuesToTrackersAndSelf(entity,
                    new dev.overgrown.apoli.network.payload.SyncAuxValuesS2C(entity.getId(), impl.auxSnapshot()));
                dev.overgrown.apoli.network.payload.SyncResourceTablesS2C tables = tablePayload(entity, impl);
                if (tables != null) ApoliNetwork.sendResourceTablesToTrackersAndSelf(entity, tables);
                impl.clearDirty();
            }
            dev.overgrown.apoli.answer.HolderAnswers.tick(entity, impl);
            if (impl.isEmpty()) PoweredEntities.unregister(entity);
        });

        dev.overgrown.apoli.power.PowerTypeUsage.endSweep();
        if (Backpacks.PRESENT) Backpacks.tick(event.getServer());
        dev.overgrown.apoli.mobai.PlayerAi.endTick();
        dev.overgrown.apoli.power.builtin.ModifyEnchantmentLevelHandler.endScan();
        dev.overgrown.apoli.block.GhostBlocks.tick(event.getServer());
        dev.overgrown.apoli.block.BlockGlows.tick(event.getServer());
        dev.overgrown.apoli.block.RedstonePulses.tick(event.getServer());
        dev.overgrown.apoli.power.builtin.ShaderPower.tick(event.getServer());
        dev.overgrown.apoli.power.ResolvedPowers.tick(event.getServer());
        dev.overgrown.apoli.loader.LoadProblems.tick(event.getServer());
        EntitySetPower.flushPendingRemovals();
        EntitySetPower.flushSync(event.getServer());
    }

    @SubscribeEvent
    void onPlayerAdvancement(AdvancementEvent.AdvancementEarnEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        ActionOnAdvancementHandler.run((ServerPlayer) event.getEntity(), event.getAdvancement());
    }

    public static void resumePowers(net.minecraft.world.entity.Entity entity) {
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
        ApoliNetwork.sendEntityPowersToTrackers(entity, new SyncEntityPowersS2C(
            entity.getId(), impl.snapshot(), impl.auxSnapshot(), impl.suppressedPowers()));
        dev.overgrown.apoli.network.payload.SyncResourceTablesS2C tables = tablePayload(entity, impl);
        if (tables != null) ApoliNetwork.sendResourceTablesToTrackersAndSelf(entity, tables);
    }

    private static dev.overgrown.apoli.network.payload.SyncResourceTablesS2C tablePayload(Entity entity,
                                                                                          PowerContainerImpl impl) {
        java.util.Map<net.minecraft.resources.ResourceLocation, double[]> tables = impl.auxTablesSnapshot();
        if (tables.isEmpty()) return null;
        return new dev.overgrown.apoli.network.payload.SyncResourceTablesS2C(entity.getId(), tables);
    }

    public static void sendEntitySync(ServerPlayer player) {
        PowerContainer c = PowerContainer.of(player);
        if (!(c instanceof PowerContainerImpl impl)) return;
        ApoliNetwork.sendEntityPowersToTrackersAndSelf(player, new SyncEntityPowersS2C(
            player.getId(), impl.snapshot(), impl.auxSnapshot(), impl.suppressedPowers()));
        dev.overgrown.apoli.network.payload.SyncResourceTablesS2C tables = tablePayload(player, impl);
        if (tables != null) ApoliNetwork.sendResourceTablesToTrackersAndSelf(player, tables);
        dev.overgrown.apoli.answer.HolderAnswers.syncTo(player, player);
        impl.clearDirty();
        impl.clearStructureDirty();
    }

    public static void handleActivation(ServerPlayer player, PowerActivationC2S payload) {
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

    public static void handleToggle(ServerPlayer player, PowerToggleC2S payload) {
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
}
