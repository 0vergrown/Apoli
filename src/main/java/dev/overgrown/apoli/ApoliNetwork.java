package dev.overgrown.apoli;

import dev.overgrown.apoli.client.SyncCustomEffectRegistry;
import dev.overgrown.apoli.effects.CustomEffectNetworking;
import dev.overgrown.apoli.effects.CustomEffectRegistry;
import dev.overgrown.apoli.network.payload.ApplyVelocityS2C;
import dev.overgrown.apoli.network.payload.BuySkillC2S;
import dev.overgrown.apoli.network.payload.DisguiseUpdateS2C;
import dev.overgrown.apoli.network.payload.KeyHeldC2S;
import dev.overgrown.apoli.network.payload.SkillDefsSyncS2C;
import dev.overgrown.apoli.network.payload.SkillStateSyncS2C;
import dev.overgrown.apoli.skill.SkillData;
import dev.overgrown.apoli.skill.SkillDataAttachment;
import dev.overgrown.apoli.skill.SkillTrees;
import dev.overgrown.apoli.network.payload.PowerActivatedS2C;
import dev.overgrown.apoli.network.payload.PowerActivationC2S;
import dev.overgrown.apoli.network.payload.PowerToggleC2S;
import dev.overgrown.apoli.network.payload.RopeChangeLengthC2S;
import dev.overgrown.apoli.network.payload.RopeCreateS2C;
import dev.overgrown.apoli.network.payload.RopeDeleteS2C;
import dev.overgrown.apoli.network.payload.RopeSwingC2S;
import dev.overgrown.apoli.network.payload.RopeVerletLengthS2C;
import dev.overgrown.apoli.network.payload.SyncEntityPowersS2C;
import dev.overgrown.apoli.network.payload.SyncKeybindsS2C;
import dev.overgrown.apoli.network.payload.SyncPowersS2C;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ApoliNetwork {

    private static final String PROTOCOL_VERSION = "34";

    private ApoliNetwork() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(Apoli.MOD_ID).versioned(PROTOCOL_VERSION);
        dev.overgrown.apoli.packassets.PackTextures.registerPayloads(registrar);
        dev.overgrown.apoli.packassets.PackAssets.registerPayloads(registrar);
        registrar.playToClient(SyncPowersS2C.TYPE, SyncPowersS2C.STREAM_CODEC, ApoliNetwork::onSyncPowers);
        registrar.playToClient(dev.overgrown.apoli.network.payload.SyncPowersChunkS2C.TYPE,
            dev.overgrown.apoli.network.payload.SyncPowersChunkS2C.STREAM_CODEC, ApoliNetwork::onSyncPowersChunk);
        registrar.playToClient(SyncEntityPowersS2C.TYPE, SyncEntityPowersS2C.STREAM_CODEC, ApoliNetwork::onSyncEntityPowers);
        registrar.playToClient(dev.overgrown.apoli.network.payload.SyncResourceTablesS2C.TYPE,
            dev.overgrown.apoli.network.payload.SyncResourceTablesS2C.STREAM_CODEC, ApoliNetwork::onSyncResourceTables);
        registrar.playToClient(dev.overgrown.apoli.network.payload.SyncAuxValuesS2C.TYPE,
            dev.overgrown.apoli.network.payload.SyncAuxValuesS2C.STREAM_CODEC, ApoliNetwork::onSyncAuxValues);
        registrar.playToClient(dev.overgrown.apoli.network.payload.BlockGlowsS2C.TYPE,
            dev.overgrown.apoli.network.payload.BlockGlowsS2C.STREAM_CODEC, ApoliNetwork::onBlockGlows);
        registrar.playToClient(dev.overgrown.apoli.network.payload.DevModeS2C.TYPE,
            dev.overgrown.apoli.network.payload.DevModeS2C.STREAM_CODEC, ApoliNetwork::onDevMode);
        registrar.playToClient(dev.overgrown.apoli.network.payload.SyncEntitySetsS2C.TYPE,
            dev.overgrown.apoli.network.payload.SyncEntitySetsS2C.STREAM_CODEC, ApoliNetwork::onSyncEntitySets);
        registrar.playToClient(dev.overgrown.apoli.network.payload.SyncTrackedEntitySetS2C.TYPE,
            dev.overgrown.apoli.network.payload.SyncTrackedEntitySetS2C.STREAM_CODEC, ApoliNetwork::onSyncTrackedEntitySet);
        registrar.playToClient(PowerActivatedS2C.TYPE, PowerActivatedS2C.STREAM_CODEC, ApoliNetwork::onPowerActivated);
        registrar.playToClient(dev.overgrown.apoli.mobai.PilotNetwork.RoutePayload.TYPE,
            dev.overgrown.apoli.mobai.PilotNetwork.RoutePayload.CODEC, ApoliNetwork::onPilot);
        registrar.playToClient(dev.overgrown.apoli.mobai.PilotNetwork.DrivePayload.TYPE,
            dev.overgrown.apoli.mobai.PilotNetwork.DrivePayload.CODEC, ApoliNetwork::onPilot);
        registrar.playToClient(SyncKeybindsS2C.TYPE, SyncKeybindsS2C.STREAM_CODEC, ApoliNetwork::onSyncKeybinds);
        registrar.playToClient(dev.overgrown.apoli.network.payload.GunAmmoS2C.TYPE,
            dev.overgrown.apoli.network.payload.GunAmmoS2C.STREAM_CODEC, ApoliNetwork::onGunAmmo);
        registrar.playToClient(dev.overgrown.apoli.network.payload.GameRulesS2C.TYPE,
            dev.overgrown.apoli.network.payload.GameRulesS2C.STREAM_CODEC, ApoliNetwork::onGameRules);
        registrar.playToClient(ApplyVelocityS2C.TYPE, ApplyVelocityS2C.STREAM_CODEC, ApoliNetwork::onApplyVelocity);
        registrar.playToClient(dev.overgrown.apoli.network.payload.TickRateS2C.TYPE,
            dev.overgrown.apoli.network.payload.TickRateS2C.STREAM_CODEC, ApoliNetwork::onTickRate);
        registrar.playToClient(dev.overgrown.apoli.network.payload.PowerInventoryS2C.TYPE,
            dev.overgrown.apoli.network.payload.PowerInventoryS2C.STREAM_CODEC, ApoliNetwork::onPowerInventory);
        registrar.playToClient(dev.overgrown.apoli.network.payload.HolderAnswersS2C.TYPE,
            dev.overgrown.apoli.network.payload.HolderAnswersS2C.STREAM_CODEC, ApoliNetwork::onHolderAnswers);
        registrar.playToClient(dev.overgrown.apoli.network.payload.MountOffsetS2C.TYPE,
            dev.overgrown.apoli.network.payload.MountOffsetS2C.STREAM_CODEC, ApoliNetwork::onMountOffset);
        registrar.playToClient(dev.overgrown.apoli.network.payload.DamagePowersS2C.TYPE,
            dev.overgrown.apoli.network.payload.DamagePowersS2C.STREAM_CODEC, ApoliNetwork::onDamagePowers);
        registrar.playToClient(dev.overgrown.apoli.network.payload.TriggerAnimationS2C.TYPE,
            dev.overgrown.apoli.network.payload.TriggerAnimationS2C.STREAM_CODEC, ApoliNetwork::onTriggerAnimation);
        registrar.playToClient(dev.overgrown.apoli.network.payload.BackpackStateS2C.TYPE,
            dev.overgrown.apoli.network.payload.BackpackStateS2C.STREAM_CODEC, ApoliNetwork::onBackpackState);
        registrar.playToClient(dev.overgrown.apoli.network.payload.AnchoredParticlesS2C.TYPE,
            dev.overgrown.apoli.network.payload.AnchoredParticlesS2C.STREAM_CODEC, ApoliNetwork::onAnchoredParticles);
        registrar.playToClient(dev.overgrown.apoli.network.payload.RayParticlesS2C.TYPE,
            dev.overgrown.apoli.network.payload.RayParticlesS2C.STREAM_CODEC, ApoliNetwork::onRayParticles);
        registrar.playToClient(DisguiseUpdateS2C.TYPE, DisguiseUpdateS2C.STREAM_CODEC, ApoliNetwork::onDisguiseUpdate);
        registrar.playToClient(dev.overgrown.apoli.network.payload.PossessionSyncS2C.TYPE,
            dev.overgrown.apoli.network.payload.PossessionSyncS2C.STREAM_CODEC, ApoliNetwork::onPossessionSync);
        registrar.playToClient(dev.overgrown.apoli.network.payload.ScaleSyncS2C.TYPE,
            dev.overgrown.apoli.network.payload.ScaleSyncS2C.STREAM_CODEC, ApoliNetwork::onScaleSync);
        registrar.playToClient(dev.overgrown.apoli.network.payload.TextDisplayS2C.TYPE,
            dev.overgrown.apoli.network.payload.TextDisplayS2C.STREAM_CODEC, ApoliNetwork::onTextDisplay);
        registrar.playToClient(dev.overgrown.apoli.network.payload.ShowToastS2C.TYPE,
            dev.overgrown.apoli.network.payload.ShowToastS2C.STREAM_CODEC, ApoliNetwork::onShowToast);
        registrar.playToClient(dev.overgrown.apoli.network.payload.BedlessSleepS2C.TYPE,
            dev.overgrown.apoli.network.payload.BedlessSleepS2C.STREAM_CODEC, ApoliNetwork::onBedlessSleep);
        registrar.playToClient(dev.overgrown.apoli.network.payload.StopSoundS2C.TYPE,
            dev.overgrown.apoli.network.payload.StopSoundS2C.STREAM_CODEC, ApoliNetwork::onStopSound);
        registrar.playToClient(dev.overgrown.apoli.network.payload.RotationS2C.TYPE,
            dev.overgrown.apoli.network.payload.RotationS2C.STREAM_CODEC, ApoliNetwork::onRotation);
        registrar.playToClient(dev.overgrown.apoli.network.payload.GuiStateS2C.TYPE,
            dev.overgrown.apoli.network.payload.GuiStateS2C.STREAM_CODEC, ApoliNetwork::onGuiState);
        registrar.playToClient(dev.overgrown.apoli.network.payload.ForceKeyS2C.TYPE,
            dev.overgrown.apoli.network.payload.ForceKeyS2C.STREAM_CODEC, ApoliNetwork::onForceKey);
        registrar.playToClient(dev.overgrown.apoli.network.payload.SyncShaderS2C.TYPE,
            dev.overgrown.apoli.network.payload.SyncShaderS2C.STREAM_CODEC, ApoliNetwork::onSyncShader);
        registrar.playToClient(dev.overgrown.apoli.network.payload.SyncResolvedPowersS2C.TYPE,
            dev.overgrown.apoli.network.payload.SyncResolvedPowersS2C.STREAM_CODEC, ApoliNetwork::onSyncResolvedPowers);
        registrar.playToClient(dev.overgrown.apoli.network.payload.SetPerspectiveS2C.TYPE,
            dev.overgrown.apoli.network.payload.SetPerspectiveS2C.STREAM_CODEC, ApoliNetwork::onSetPerspective);
        registrar.playToServer(dev.overgrown.apoli.network.payload.CameraTypeC2S.TYPE,
            dev.overgrown.apoli.network.payload.CameraTypeC2S.STREAM_CODEC, ApoliNetwork::onCameraType);
        registrar.playToClient(dev.overgrown.apoli.network.payload.LabelUpdateS2C.TYPE,
            dev.overgrown.apoli.network.payload.LabelUpdateS2C.STREAM_CODEC, ApoliNetwork::onLabelUpdate);
        registrar.playToClient(SkillDefsSyncS2C.TYPE, SkillDefsSyncS2C.STREAM_CODEC, ApoliNetwork::onSkillDefs);
        registrar.playToClient(SkillStateSyncS2C.TYPE, SkillStateSyncS2C.STREAM_CODEC, ApoliNetwork::onSkillState);
        registrar.playToServer(BuySkillC2S.TYPE, BuySkillC2S.STREAM_CODEC, ApoliNetwork::onBuySkill);
        registrar.playToServer(dev.overgrown.apoli.network.payload.RequestSkillStateC2S.TYPE,
            dev.overgrown.apoli.network.payload.RequestSkillStateC2S.STREAM_CODEC, ApoliNetwork::onRequestSkillState);
        registrar.playToServer(dev.overgrown.apoli.network.payload.RefundSkillC2S.TYPE,
            dev.overgrown.apoli.network.payload.RefundSkillC2S.STREAM_CODEC, ApoliNetwork::onRefundSkill);
        registrar.playToServer(PowerActivationC2S.TYPE, PowerActivationC2S.STREAM_CODEC, ApoliNetwork::onPowerActivation);
        registrar.playToServer(dev.overgrown.apoli.network.payload.GuiTextC2S.TYPE,
            dev.overgrown.apoli.network.payload.GuiTextC2S.STREAM_CODEC, ApoliNetwork::onGuiText);
        registrar.playToServer(dev.overgrown.apoli.network.payload.GuiSliderC2S.TYPE,
            dev.overgrown.apoli.network.payload.GuiSliderC2S.STREAM_CODEC, ApoliNetwork::onGuiSlider);
        registrar.playToServer(PowerToggleC2S.TYPE, PowerToggleC2S.STREAM_CODEC, ApoliNetwork::onPowerToggle);
        registrar.playToServer(dev.overgrown.apoli.network.payload.PowerReleaseC2S.TYPE,
            dev.overgrown.apoli.network.payload.PowerReleaseC2S.STREAM_CODEC, ApoliNetwork::onPowerRelease);
        registrar.playToServer(KeyHeldC2S.TYPE, KeyHeldC2S.STREAM_CODEC, ApoliNetwork::onKeyHeld);
        registrar.playToServer(dev.overgrown.apoli.network.payload.ScrollWheelC2S.TYPE,
            dev.overgrown.apoli.network.payload.ScrollWheelC2S.STREAM_CODEC, ApoliNetwork::onScrollWheel);
        registrar.playToServer(dev.overgrown.apoli.network.payload.MouseMovementC2S.TYPE,
            dev.overgrown.apoli.network.payload.MouseMovementC2S.STREAM_CODEC, ApoliNetwork::onMouseMovement);
        registrar.playToServer(dev.overgrown.apoli.network.payload.PictureClickC2S.TYPE,
            dev.overgrown.apoli.network.payload.PictureClickC2S.STREAM_CODEC, ApoliNetwork::onPictureClick);
        registrar.playToServer(dev.overgrown.apoli.network.payload.PictureUnchangedC2S.TYPE,
            dev.overgrown.apoli.network.payload.PictureUnchangedC2S.STREAM_CODEC, ApoliNetwork::onPictureUnchanged);
        registrar.playToServer(
            dev.overgrown.apoli.network.payload.PlayerModelTypeC2S.TYPE,
            dev.overgrown.apoli.network.payload.PlayerModelTypeC2S.STREAM_CODEC,
            ApoliNetwork::onPlayerModelType);
        registrar.playToServer(
            dev.overgrown.apoli.network.payload.CameraPerspectiveC2S.TYPE,
            dev.overgrown.apoli.network.payload.CameraPerspectiveC2S.STREAM_CODEC,
            ApoliNetwork::onCameraPerspective);

        registrar.playToClient(dev.overgrown.apoli.network.payload.RadialMenuOpenS2C.TYPE,
            dev.overgrown.apoli.network.payload.RadialMenuOpenS2C.STREAM_CODEC, ApoliNetwork::onRadialMenuOpen);
        registrar.playToServer(dev.overgrown.apoli.network.payload.RadialMenuSelectC2S.TYPE,
            dev.overgrown.apoli.network.payload.RadialMenuSelectC2S.STREAM_CODEC, ApoliNetwork::onRadialMenuSelect);
        registrar.playToServer(dev.overgrown.apoli.network.payload.JumpC2S.TYPE,
            dev.overgrown.apoli.network.payload.JumpC2S.STREAM_CODEC, ApoliNetwork::onJump);
        registrar.playToServer(dev.overgrown.apoli.network.payload.ItemOnItemC2S.TYPE,
            dev.overgrown.apoli.network.payload.ItemOnItemC2S.STREAM_CODEC, ApoliNetwork::onItemOnItem);
        registrar.playToClient(dev.overgrown.apoli.network.payload.CarriedItemS2C.TYPE,
            dev.overgrown.apoli.network.payload.CarriedItemS2C.STREAM_CODEC, ApoliNetwork::onCarriedItem);

        registrar.playToClient(RopeCreateS2C.TYPE, RopeCreateS2C.STREAM_CODEC, ApoliNetwork::onRopeCreate);
        registrar.playToClient(RopeDeleteS2C.TYPE, RopeDeleteS2C.STREAM_CODEC, ApoliNetwork::onRopeDelete);
        registrar.playToClient(RopeVerletLengthS2C.TYPE, RopeVerletLengthS2C.STREAM_CODEC, ApoliNetwork::onRopeVerletLength);
        registrar.playToServer(RopeChangeLengthC2S.TYPE, RopeChangeLengthC2S.STREAM_CODEC, ApoliNetwork::onRopeChangeLength);
        registrar.playToServer(RopeSwingC2S.TYPE, RopeSwingC2S.STREAM_CODEC, ApoliNetwork::onRopeSwing);

        registrar.configurationToClient(CustomEffectNetworking.SyncCustomEffectsPayload.TYPE,
            CustomEffectNetworking.SyncCustomEffectsPayload.CODEC, SyncCustomEffectRegistry::sync);
        registrar.configurationToServer(CustomEffectNetworking.SyncCustomEffectsResponsePayload.TYPE,
            CustomEffectNetworking.SyncCustomEffectsResponsePayload.CODEC, ApoliNetwork::onCustomEffectsConfigured);
        registrar.playToClient(CustomEffectNetworking.SyncCustomEffectsPayload.TYPE,
            CustomEffectNetworking.SyncCustomEffectsPayload.CODEC, SyncCustomEffectRegistry::sync);
        registrar.playToServer(CustomEffectNetworking.SyncCustomEffectsResponsePayload.TYPE,
            CustomEffectNetworking.SyncCustomEffectsResponsePayload.CODEC, ApoliNetwork::onCustomEffectsAck);
    }

    private static void onCustomEffectsConfigured(CustomEffectNetworking.SyncCustomEffectsResponsePayload payload, IPayloadContext context) {
        context.finishCurrentTask(CustomEffectNetworking.SyncCustomEffectConfigurationTask.TYPE);
    }

    private static void onCustomEffectsAck(CustomEffectNetworking.SyncCustomEffectsResponsePayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) CustomEffectRegistry.acknowledge(player, payload.success());
    }

    private static void onClient(IPayloadContext ctx, Runnable work) {
        if (dev.overgrown.apoli.compat.replay.Replays.active()) work.run();
        else ctx.enqueueWork(work);
    }

    private static void onSyncPowers(SyncPowersS2C payload, IPayloadContext ctx) {
        onClient(ctx, () -> dev.overgrown.apoli.client.ClientPayloadHandlers.onSyncPowers(payload));
    }

    private static void onSyncPowersChunk(dev.overgrown.apoli.network.payload.SyncPowersChunkS2C payload, IPayloadContext ctx) {
        onClient(ctx, () -> dev.overgrown.apoli.client.ClientPayloadHandlers.onSyncPowersChunk(payload));
    }

    private static void onSyncEntityPowers(SyncEntityPowersS2C payload, IPayloadContext ctx) {
        onClient(ctx, () -> dev.overgrown.apoli.client.ClientPayloadHandlers.onSyncEntityPowers(payload));
    }

    private static void onSyncResourceTables(dev.overgrown.apoli.network.payload.SyncResourceTablesS2C payload,
                                             IPayloadContext ctx) {
        onClient(ctx, () -> dev.overgrown.apoli.client.ClientPowerState.applyResourceTables(payload));
    }

    private static void onSyncAuxValues(dev.overgrown.apoli.network.payload.SyncAuxValuesS2C payload,
                                        IPayloadContext ctx) {
        onClient(ctx, () -> dev.overgrown.apoli.client.ClientPowerState.applyAuxValues(payload));
    }

    private static void onBlockGlows(dev.overgrown.apoli.network.payload.BlockGlowsS2C payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> dev.overgrown.apoli.client.glow.ClientBlockGlows.apply(payload));
    }

    private static void onDevMode(dev.overgrown.apoli.network.payload.DevModeS2C payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> dev.overgrown.apoli.client.ClientDevMode.set(payload.enabled()));
    }

    private static void onSyncEntitySets(dev.overgrown.apoli.network.payload.SyncEntitySetsS2C payload,
                                         IPayloadContext ctx) {
        onClient(ctx, () -> dev.overgrown.apoli.client.ClientEntitySets.apply(payload.powerId(), payload.members()));
    }

    private static void onSyncTrackedEntitySet(dev.overgrown.apoli.network.payload.SyncTrackedEntitySetS2C payload,
                                               IPayloadContext ctx) {
        onClient(ctx, () -> dev.overgrown.apoli.client.ClientEntitySets.applyTracked(
            payload.owner(), payload.powerId(), payload.members()));
    }

    private static void onPilot(net.minecraft.network.protocol.common.custom.CustomPacketPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> dev.overgrown.apoli.mobai.client.PilotClient.receive(payload));
    }

    private static void onPowerActivated(PowerActivatedS2C payload, IPayloadContext ctx) {
        onClient(ctx, () -> dev.overgrown.apoli.client.ClientPayloadHandlers.onPowerActivated(payload));
    }

    private static void onGunAmmo(dev.overgrown.apoli.network.payload.GunAmmoS2C payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> dev.overgrown.apoli.client.ClientPayloadHandlers.onGunAmmo(payload));
    }

    private static void onGameRules(dev.overgrown.apoli.network.payload.GameRulesS2C payload, IPayloadContext ctx) {
        onClient(ctx, () -> dev.overgrown.apoli.client.ClientPayloadHandlers.onGameRules(payload));
    }

    private static void onSyncKeybinds(SyncKeybindsS2C payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> dev.overgrown.apoli.client.ClientPayloadHandlers.onSyncKeybinds(payload));
    }

    private static void onPowerInventory(dev.overgrown.apoli.network.payload.PowerInventoryS2C payload,
                                         IPayloadContext ctx) {
        onClient(ctx, () -> dev.overgrown.apoli.client.ClientPayloadHandlers.onPowerInventory(payload));
    }

    private static void onHolderAnswers(dev.overgrown.apoli.network.payload.HolderAnswersS2C payload,
                                        IPayloadContext ctx) {
        onClient(ctx, () -> dev.overgrown.apoli.client.ClientAnswers.apply(payload));
    }

    private static void onMountOffset(dev.overgrown.apoli.network.payload.MountOffsetS2C payload,
                                      IPayloadContext ctx) {
        onClient(ctx, () -> dev.overgrown.apoli.client.ClientPayloadHandlers.onMountOffset(payload));
    }

    private static void onDamagePowers(dev.overgrown.apoli.network.payload.DamagePowersS2C payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> dev.overgrown.apoli.client.ClientPayloadHandlers.onDamagePowers(payload));
    }

    private static void onTriggerAnimation(dev.overgrown.apoli.network.payload.TriggerAnimationS2C payload,
                                           IPayloadContext ctx) {
        onClient(ctx, () -> dev.overgrown.apoli.client.ClientPayloadHandlers.onTriggerAnimation(payload));
    }

    private static void onBackpackState(dev.overgrown.apoli.network.payload.BackpackStateS2C payload,
                                        IPayloadContext ctx) {
        onClient(ctx, () -> dev.overgrown.apoli.client.ClientPayloadHandlers.onBackpackState(payload));
    }

    private static void onAnchoredParticles(dev.overgrown.apoli.network.payload.AnchoredParticlesS2C payload,
                                            IPayloadContext ctx) {
        onClient(ctx, () -> dev.overgrown.apoli.client.ClientPayloadHandlers.onAnchoredParticles(payload));
    }

    private static void onRayParticles(dev.overgrown.apoli.network.payload.RayParticlesS2C payload,
                                       IPayloadContext ctx) {
        onClient(ctx, () -> dev.overgrown.apoli.client.ClientPayloadHandlers.onRayParticles(payload));
    }

    private static void onApplyVelocity(ApplyVelocityS2C payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> dev.overgrown.apoli.client.ClientPayloadHandlers.onApplyVelocity(payload));
    }

    private static void onGuiText(dev.overgrown.apoli.network.payload.GuiTextC2S payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp) payload.handle(sp);
        });
    }

    private static void onGuiState(dev.overgrown.apoli.network.payload.GuiStateS2C payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> dev.overgrown.apoli.client.ClientPayloadHandlers.onGuiState(payload));
    }

    private static void onGuiSlider(dev.overgrown.apoli.network.payload.GuiSliderC2S payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp) payload.handle(sp);
        });
    }

    private static void onPowerActivation(PowerActivationC2S payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp) {
                Apoli.handleActivation(sp, payload);
            }
        });
    }

    private static void onPowerRelease(dev.overgrown.apoli.network.payload.PowerReleaseC2S payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp) {
                dev.overgrown.apoli.keybind.KeyDispatch.releasePower(sp, payload.power());
            }
        });
    }

    private static void onPowerToggle(PowerToggleC2S payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp) {
                Apoli.handleToggle(sp, payload);
            }
        });
    }

    private static void onPlayerModelType(
        dev.overgrown.apoli.network.payload.PlayerModelTypeC2S payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> dev.overgrown.apoli.entity.PlayerModelTypes.set(
            ctx.player().getUUID(), payload.modelType()));
    }

    private static void onCameraPerspective(
        dev.overgrown.apoli.network.payload.CameraPerspectiveC2S payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> dev.overgrown.apoli.entity.CameraPerspectives.set(
            ctx.player().getUUID(), payload.firstPerson()));
    }

    private static void onCameraType(dev.overgrown.apoli.network.payload.CameraTypeC2S payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> dev.overgrown.apoli.entity.CameraPerspectives.setType(
            ctx.player().getUUID(), payload.cameraType()));
    }

    private static void onSyncResolvedPowers(dev.overgrown.apoli.network.payload.SyncResolvedPowersS2C payload,
                                             IPayloadContext ctx) {
        ctx.enqueueWork(() -> dev.overgrown.apoli.client.ClientPayloadHandlers.onSyncResolvedPowers(payload));
    }

    private static void onSetPerspective(dev.overgrown.apoli.network.payload.SetPerspectiveS2C payload,
                                         IPayloadContext ctx) {
        ctx.enqueueWork(() -> dev.overgrown.apoli.client.ClientPayloadHandlers.onSetPerspective(payload));
    }

    public static void sendResolvedPowers(ServerPlayer recipient,
                                          dev.overgrown.apoli.network.payload.SyncResolvedPowersS2C payload) {
        if (!connected(recipient)) return;
        PacketDistributor.sendToPlayer(recipient, payload);
    }

    public static void sendPerspective(ServerPlayer recipient,
                                       dev.overgrown.apoli.network.payload.SetPerspectiveS2C payload) {
        if (!connected(recipient)) return;
        PacketDistributor.sendToPlayer(recipient, payload);
    }

    private static void onTickRate(dev.overgrown.apoli.network.payload.TickRateS2C payload, IPayloadContext ctx) {
        onClient(ctx, () -> dev.overgrown.apoli.client.ClientPayloadHandlers.onTickRate(payload));
    }

    private static void onScrollWheel(dev.overgrown.apoli.network.payload.ScrollWheelC2S payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp) {
                dev.overgrown.apoli.power.builtin.ActionOnScrollWheelPower.scroll(sp,
                    payload.up() ? dev.overgrown.apoli.data.ScrollDirection.UP
                        : dev.overgrown.apoli.data.ScrollDirection.DOWN,
                    payload.notches());
            }
        });
    }

    private static void onPictureUnchanged(dev.overgrown.apoli.network.payload.PictureUnchangedC2S payload,
                                           IPayloadContext context) {
        context.enqueueWork(() -> {
            if (dev.overgrown.apoli.compat.ModCompat.EXPOSURE && context.player() instanceof ServerPlayer player) {
                dev.overgrown.apoli.compat.exposure.PictureRequests.unchanged(player, payload.picture());
            }
        });
    }

    private static void onPictureClick(dev.overgrown.apoli.network.payload.PictureClickC2S payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (dev.overgrown.apoli.compat.ModCompat.EXPOSURE && context.player() instanceof ServerPlayer player) {
                dev.overgrown.apoli.compat.exposure.PictureClickPower.click(player, payload.picture(), payload.x(), payload.y(), payload.button());
            }
        });
    }

    private static void onMouseMovement(dev.overgrown.apoli.network.payload.MouseMovementC2S payload,
                                        IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp) {
                dev.overgrown.apoli.power.builtin.ActionOnMouseMovementPower.moved(sp, payload.yaw(), payload.pitch());
            }
        });
    }

    private static void onKeyHeld(KeyHeldC2S payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp) {
                dev.overgrown.apoli.keybind.HeldKeys.setServerHeld(sp, payload.keys());
            }
        });
    }

    private static void onRopeCreate(RopeCreateS2C payload, IPayloadContext ctx) {
        onClient(ctx, () -> dev.overgrown.apoli.client.ClientPayloadHandlers.onRopeCreate(payload));
    }

    private static void onRopeDelete(RopeDeleteS2C payload, IPayloadContext ctx) {
        onClient(ctx, () -> dev.overgrown.apoli.client.ClientPayloadHandlers.onRopeDelete(payload));
    }

    private static void onRopeVerletLength(RopeVerletLengthS2C payload, IPayloadContext ctx) {
        onClient(ctx, () -> dev.overgrown.apoli.client.ClientPayloadHandlers.onRopeVerletLength(payload));
    }

    private static void onRopeChangeLength(RopeChangeLengthC2S payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp) {
                dev.overgrown.apoli.rope.RopeManager.handleLengthChange(sp, payload.ropeId(), payload.delta());
            }
        });
    }

    private static void onRopeSwing(RopeSwingC2S payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp) {
                dev.overgrown.apoli.rope.RopeManager.applySwingInput(sp, payload.ropeId(), payload.inputDir());
            }
        });
    }

    public static boolean connected(ServerPlayer recipient) {
        return recipient != null && recipient.connection != null;
    }

    public static void sendPowers(ServerPlayer recipient) {
        if (!connected(recipient)) return;
        dev.overgrown.apoli.network.PowerSyncCache.sendTo(recipient);
        sendAuxNbt(recipient);
    }

    private static void sendAuxNbt(ServerPlayer recipient) {
        if (!(dev.overgrown.apoli.power.PowerContainer.of(recipient) instanceof dev.overgrown.apoli.power.PowerContainerImpl impl)) return;
        for (net.minecraft.resources.ResourceLocation powerId : impl.allPowers()) {
            net.minecraft.nbt.CompoundTag stored = impl.getAuxNbt(powerId);
            if (stored == null) continue;
            dev.overgrown.apoli.power.Power loaded = dev.overgrown.apoli.power.ApoliPowers.get(powerId);
            if (loaded == null) continue;
            dev.overgrown.apoli.power.PowerType<?> type = dev.overgrown.apoli.power.PowerTypeRegistry.get(loaded.typeId());
            if (type != null && type.syncsAuxNbt()) {
                sendPowerInventory(recipient, new dev.overgrown.apoli.network.payload.PowerInventoryS2C(powerId, stored));
            }
        }
    }

    public static void sendBlockGlows(ServerPlayer recipient, dev.overgrown.apoli.network.payload.BlockGlowsS2C payload) {
        if (!connected(recipient)) return;
        PacketDistributor.sendToPlayer(recipient, payload);
    }

    public static void sendPowerInventory(ServerPlayer recipient,
                                          dev.overgrown.apoli.network.payload.PowerInventoryS2C payload) {
        if (!connected(recipient)) return;
        PacketDistributor.sendToPlayer(recipient, payload);
    }

    public static void sendMountOffset(ServerPlayer recipient,
                                       dev.overgrown.apoli.network.payload.MountOffsetS2C payload) {
        if (!connected(recipient)) return;
        PacketDistributor.sendToPlayer(recipient, payload);
    }

    public static void broadcastDamagePowers(Entity entity,
                                             dev.overgrown.apoli.network.payload.DamagePowersS2C payload) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(entity, payload);
    }

    public static void sendDamagePowers(ServerPlayer recipient,
                                        dev.overgrown.apoli.network.payload.DamagePowersS2C payload) {
        PacketDistributor.sendToPlayer(recipient, payload);
    }

    public static void broadcastAnimationTrigger(Entity entity,
                                                 dev.overgrown.apoli.network.payload.TriggerAnimationS2C payload) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(entity, payload);
    }

    public static void broadcastBackpacks(ServerPlayer holder,
                                          dev.overgrown.apoli.network.payload.BackpackStateS2C payload) {
        PacketDistributor.sendToPlayersTrackingEntity(holder, payload);
    }

    public static void sendBackpacks(ServerPlayer recipient,
                                     dev.overgrown.apoli.network.payload.BackpackStateS2C payload) {
        if (connected(recipient)) PacketDistributor.sendToPlayer(recipient, payload);
    }

    public static boolean receivesBackpacks(ServerPlayer recipient) {
        return connected(recipient);
    }

    public static void broadcastHolderAnswers(Entity holder,
                                              dev.overgrown.apoli.network.payload.HolderAnswersS2C payload) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(holder, payload);
    }

    public static void sendHolderAnswers(ServerPlayer recipient,
                                         dev.overgrown.apoli.network.payload.HolderAnswersS2C payload) {
        if (!connected(recipient)) return;
        PacketDistributor.sendToPlayer(recipient, payload);
    }

    public static void broadcastMountOffset(Entity passenger,
                                            dev.overgrown.apoli.network.payload.MountOffsetS2C payload) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(passenger, payload);
    }

    public static boolean canSendAnchoredParticles(ServerPlayer recipient) {
        return connected(recipient);
    }

    public static void sendAnchoredParticles(ServerPlayer recipient,
                                             dev.overgrown.apoli.network.payload.AnchoredParticlesS2C payload) {
        PacketDistributor.sendToPlayer(recipient, payload);
    }

    public static boolean canSendRayParticles(ServerPlayer recipient) {
        return connected(recipient);
    }

    public static void sendRayParticles(ServerPlayer recipient,
                                        dev.overgrown.apoli.network.payload.RayParticlesS2C payload) {
        PacketDistributor.sendToPlayer(recipient, payload);
    }

    public static void broadcastRopeCreate(net.minecraft.server.level.ServerLevel level, RopeCreateS2C payload) {
        for (ServerPlayer p : level.players()) { if (connected(p)) PacketDistributor.sendToPlayer(p, payload); }
    }

    public static void sendRopeCreate(ServerPlayer recipient, RopeCreateS2C payload) {
        if (connected(recipient)) PacketDistributor.sendToPlayer(recipient, payload);
    }

    public static void broadcastRopeDelete(net.minecraft.server.level.ServerLevel level, RopeDeleteS2C payload) {
        for (ServerPlayer p : level.players()) { if (connected(p)) PacketDistributor.sendToPlayer(p, payload); }
    }

    public static void broadcastRopeVerletLength(net.minecraft.server.level.ServerLevel level, RopeVerletLengthS2C payload) {
        for (ServerPlayer p : level.players()) { if (connected(p)) PacketDistributor.sendToPlayer(p, payload); }
    }

    public static void sendEntityPowers(ServerPlayer recipient, SyncEntityPowersS2C payload) {
        if (!connected(recipient)) return;
        PacketDistributor.sendToPlayer(recipient, payload);
    }

    public static void sendResourceTables(ServerPlayer recipient,
                                          dev.overgrown.apoli.network.payload.SyncResourceTablesS2C payload) {
        if (!connected(recipient)) return;
        PacketDistributor.sendToPlayer(recipient, payload);
    }

    public static void sendResourceTablesToTrackersAndSelf(Entity entity,
                                                           dev.overgrown.apoli.network.payload.SyncResourceTablesS2C payload) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(entity, payload);
    }

    public static void sendAuxValuesToTrackersAndSelf(Entity entity,
                                                      dev.overgrown.apoli.network.payload.SyncAuxValuesS2C payload) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(entity, payload);
    }

    public static void sendEntityPowersToTrackers(Entity entity, SyncEntityPowersS2C payload) {
        PacketDistributor.sendToPlayersTrackingEntity(entity, payload);
    }

    public static void sendEntityPowersToTrackersAndSelf(Entity entity, SyncEntityPowersS2C payload) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(entity, payload);
    }

    public static void sendActivated(ServerPlayer recipient, PowerActivatedS2C payload) {
        if (!connected(recipient)) return;
        PacketDistributor.sendToPlayer(recipient, payload);
    }

    public static void sendDevMode(ServerPlayer recipient,
                                   dev.overgrown.apoli.network.payload.DevModeS2C payload) {
        if (!connected(recipient)) return;
        PacketDistributor.sendToPlayer(recipient, payload);
    }

    public static void sendEntitySets(ServerPlayer recipient,
                                      dev.overgrown.apoli.network.payload.SyncEntitySetsS2C payload) {
        if (!connected(recipient)) return;
        PacketDistributor.sendToPlayer(recipient, payload);
    }

    public static void sendTrackedEntitySet(ServerPlayer recipient,
                                            dev.overgrown.apoli.network.payload.SyncTrackedEntitySetS2C payload) {
        if (!connected(recipient)) return;
        PacketDistributor.sendToPlayer(recipient, payload);
    }

    public static void sendEntitySetToTrackers(Entity owner,
                                               dev.overgrown.apoli.network.payload.SyncTrackedEntitySetS2C payload) {
        PacketDistributor.sendToPlayersTrackingEntity(owner, payload);
    }

    public static void sendKeybinds(ServerPlayer recipient, SyncKeybindsS2C payload) {
        if (!connected(recipient)) return;
        PacketDistributor.sendToPlayer(recipient, payload);
    }

    public static void broadcastTickRate(MinecraftServer server, dev.overgrown.apoli.network.payload.TickRateS2C payload) {
        PacketDistributor.sendToAllPlayers(payload);
    }

    public static void sendTickRateToTrackers(Entity entity, dev.overgrown.apoli.network.payload.TickRateS2C payload) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(entity, payload);
    }

    public static void sendApplyVelocityToTrackers(Entity entity, ApplyVelocityS2C payload) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(entity, payload);
    }

    public static void pushPlayer(ServerPlayer player, net.minecraft.world.phys.Vec3 push) {
        PacketDistributor.sendToPlayer(player, new ApplyVelocityS2C(player.getId(), push.x, push.y, push.z, false));
    }

    private static void onPossessionSync(dev.overgrown.apoli.network.payload.PossessionSyncS2C payload,
                                         net.neoforged.neoforge.network.handling.IPayloadContext ctx) {
        onClient(ctx, () -> dev.overgrown.apoli.client.ClientPayloadHandlers.onPossessionSync(payload));
    }

    public static void sendPossession(ServerPlayer recipient, dev.overgrown.apoli.network.payload.PossessionSyncS2C payload) {
        if (!connected(recipient)) return;
        PacketDistributor.sendToPlayer(recipient, payload);
    }

    public static void broadcastPossession(ServerPlayer possessor, Entity host,
                                           dev.overgrown.apoli.network.payload.PossessionSyncS2C payload) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(possessor, payload);
        PacketDistributor.sendToPlayersTrackingEntity(host, payload);
    }

    private static void onDisguiseUpdate(DisguiseUpdateS2C payload, net.neoforged.neoforge.network.handling.IPayloadContext ctx) {
        onClient(ctx, () -> dev.overgrown.apoli.client.ClientPayloadHandlers.onDisguiseUpdate(payload));
    }

    private static void onScaleSync(dev.overgrown.apoli.network.payload.ScaleSyncS2C payload,
                                    net.neoforged.neoforge.network.handling.IPayloadContext ctx) {
        onClient(ctx, () -> dev.overgrown.apoli.client.ClientPayloadHandlers.onScaleSync(payload));
    }

    public static void sendScale(ServerPlayer recipient, dev.overgrown.apoli.network.payload.ScaleSyncS2C payload) {
        PacketDistributor.sendToPlayer(recipient, payload);
    }

    public static void broadcastScale(Entity entity, dev.overgrown.apoli.network.payload.ScaleSyncS2C payload) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(entity, payload);
    }

    public static void broadcastDisguise(Entity entity, DisguiseUpdateS2C payload) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(entity, payload);
    }

    private static void onTextDisplay(dev.overgrown.apoli.network.payload.TextDisplayS2C payload,
                                      net.neoforged.neoforge.network.handling.IPayloadContext ctx) {
        ctx.enqueueWork(() -> dev.overgrown.apoli.client.ClientPayloadHandlers.onTextDisplay(payload));
    }

    private static void onShowToast(dev.overgrown.apoli.network.payload.ShowToastS2C payload,
                                    net.neoforged.neoforge.network.handling.IPayloadContext ctx) {
        ctx.enqueueWork(() -> dev.overgrown.apoli.client.ClientPayloadHandlers.onShowToast(payload));
    }

    private static void onBedlessSleep(dev.overgrown.apoli.network.payload.BedlessSleepS2C payload,
                                    net.neoforged.neoforge.network.handling.IPayloadContext ctx) {
        dev.overgrown.apoli.client.ClientPayloadHandlers.onBedlessSleep(payload);
    }

    private static void onStopSound(dev.overgrown.apoli.network.payload.StopSoundS2C payload,
                                    net.neoforged.neoforge.network.handling.IPayloadContext ctx) {
        dev.overgrown.apoli.client.ClientPayloadHandlers.onStopSound(payload);
    }

    private static void onRotation(dev.overgrown.apoli.network.payload.RotationS2C payload,
                                    net.neoforged.neoforge.network.handling.IPayloadContext ctx) {
        dev.overgrown.apoli.client.ClientPayloadHandlers.onRotation(payload);
    }

    private static void onLabelUpdate(dev.overgrown.apoli.network.payload.LabelUpdateS2C payload,
                                      net.neoforged.neoforge.network.handling.IPayloadContext ctx) {
        onClient(ctx, () -> dev.overgrown.apoli.client.ClientPayloadHandlers.onLabelUpdate(payload));
    }

    public static void broadcastBedlessSleep(Entity entity, dev.overgrown.apoli.network.payload.BedlessSleepS2C payload) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(entity, payload);
    }

    public static void sendBedlessSleep(ServerPlayer recipient, dev.overgrown.apoli.network.payload.BedlessSleepS2C payload) {
        if (connected(recipient)) PacketDistributor.sendToPlayer(recipient, payload);
    }

    public static void sendStopSound(ServerPlayer recipient, dev.overgrown.apoli.network.payload.StopSoundS2C payload) {
        if (connected(recipient)) PacketDistributor.sendToPlayer(recipient, payload);
    }

    public static void sendRotation(ServerPlayer recipient, dev.overgrown.apoli.network.payload.RotationS2C payload) {
        if (connected(recipient)) PacketDistributor.sendToPlayer(recipient, payload);
    }

    public static void sendToast(ServerPlayer recipient, dev.overgrown.apoli.network.payload.ShowToastS2C payload) {
        if (!connected(recipient)) return;
        PacketDistributor.sendToPlayer(recipient, payload);
    }

    public static void sendTextDisplay(ServerPlayer recipient, dev.overgrown.apoli.network.payload.TextDisplayS2C payload) {
        if (!connected(recipient)) return;
        PacketDistributor.sendToPlayer(recipient, payload);
    }

    private static void onForceKey(dev.overgrown.apoli.network.payload.ForceKeyS2C payload,
                                   net.neoforged.neoforge.network.handling.IPayloadContext ctx) {
        ctx.enqueueWork(() -> dev.overgrown.apoli.client.ClientPayloadHandlers.onForceKey(payload));
    }

    public static void sendGuiState(ServerPlayer recipient, dev.overgrown.apoli.network.payload.GuiStateS2C payload) {
        if (!connected(recipient)) return;
        PacketDistributor.sendToPlayer(recipient, payload);
    }

    public static void sendForceKey(ServerPlayer recipient, dev.overgrown.apoli.network.payload.ForceKeyS2C payload) {
        if (!connected(recipient)) return;
        PacketDistributor.sendToPlayer(recipient, payload);
    }

    private static void onSyncShader(dev.overgrown.apoli.network.payload.SyncShaderS2C payload,
                                     net.neoforged.neoforge.network.handling.IPayloadContext ctx) {
        ctx.enqueueWork(() -> dev.overgrown.apoli.client.ClientPayloadHandlers.onSyncShader(payload));
    }

    public static void sendShader(ServerPlayer recipient, dev.overgrown.apoli.network.payload.SyncShaderS2C payload) {
        if (!connected(recipient)) return;
        PacketDistributor.sendToPlayer(recipient, payload);
    }

    public static void broadcastLabel(Entity entity, dev.overgrown.apoli.network.payload.LabelUpdateS2C payload) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(entity, payload);
    }

    public static void sendLabel(ServerPlayer recipient, dev.overgrown.apoli.network.payload.LabelUpdateS2C payload) {
        if (!connected(recipient)) return;
        PacketDistributor.sendToPlayer(recipient, payload);
    }

    private static void onSkillDefs(SkillDefsSyncS2C payload, net.neoforged.neoforge.network.handling.IPayloadContext ctx) {
        ctx.enqueueWork(() -> dev.overgrown.apoli.client.ClientPayloadHandlers.onSkillDefs(payload));
    }

    private static void onSkillState(SkillStateSyncS2C payload, net.neoforged.neoforge.network.handling.IPayloadContext ctx) {
        ctx.enqueueWork(() -> dev.overgrown.apoli.client.ClientPayloadHandlers.onSkillState(payload));
    }

    private static void onBuySkill(BuySkillC2S payload, net.neoforged.neoforge.network.handling.IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player && SkillTrees.tryPurchase(player, payload.skill())) {
                sendSkillState(player);
            }
        });
    }

    private static void onRequestSkillState(dev.overgrown.apoli.network.payload.RequestSkillStateC2S payload,
                                            net.neoforged.neoforge.network.handling.IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) {
                sendSkillState(player);
            }
        });
    }

    private static void onRefundSkill(dev.overgrown.apoli.network.payload.RefundSkillC2S payload,
                                      net.neoforged.neoforge.network.handling.IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player
                && SkillTrees.tryRefund(player, payload.skill(), false)) {
                sendSkillState(player);
            }
        });
    }

    private static void onRadialMenuOpen(dev.overgrown.apoli.network.payload.RadialMenuOpenS2C payload,
                                         net.neoforged.neoforge.network.handling.IPayloadContext ctx) {
        ctx.enqueueWork(() -> dev.overgrown.apoli.client.ClientPayloadHandlers.onRadialMenuOpen(payload));
    }

    private static void onItemOnItem(dev.overgrown.apoli.network.payload.ItemOnItemC2S payload,
                                     net.neoforged.neoforge.network.handling.IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer clicker)) return;
            net.minecraft.world.item.ItemStack carried = dev.overgrown.apoli.power.builtin.ItemOnItemHandler
                .creativeClick(clicker, payload.slot(), payload.primary(), payload.carried());
            if (carried != null && clicker.connection.hasChannel(dev.overgrown.apoli.network.payload.CarriedItemS2C.TYPE)) {
                PacketDistributor.sendToPlayer(clicker, new dev.overgrown.apoli.network.payload.CarriedItemS2C(carried));
            }
        });
    }

    private static void onCarriedItem(dev.overgrown.apoli.network.payload.CarriedItemS2C payload,
                                      net.neoforged.neoforge.network.handling.IPayloadContext ctx) {
        ctx.enqueueWork(() -> dev.overgrown.apoli.client.ClientPayloadHandlers.onCarriedItem(payload));
    }

    private static void onJump(dev.overgrown.apoli.network.payload.JumpC2S payload,
                               net.neoforged.neoforge.network.handling.IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) {
                dev.overgrown.apoli.power.builtin.ModifyJumpHandler.onPlayerJumped(player);
            }
        });
    }

    private static void onRadialMenuSelect(dev.overgrown.apoli.network.payload.RadialMenuSelectC2S payload,
                                           net.neoforged.neoforge.network.handling.IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) {
                dev.overgrown.apoli.radial.RadialMenuManager.select(player, payload.nonce(), payload.index());
            }
        });
    }

    public static void openRadialMenu(ServerPlayer player,
                                      java.util.Optional<net.minecraft.resources.ResourceLocation> sprite,
                                      java.util.List<dev.overgrown.apoli.network.payload.RadialMenuOpenS2C.Entry> display,
                                      java.util.List<dev.overgrown.apoli.action.EntityAction> actions,
                                      java.util.Optional<dev.overgrown.apoli.action.EntityAction> onClose,
                                      boolean closeable) {
        if (!connected(player)) return;
        int nonce = dev.overgrown.apoli.radial.RadialMenuManager.open(player, actions, onClose);
        PacketDistributor.sendToPlayer(player, new dev.overgrown.apoli.network.payload.RadialMenuOpenS2C(nonce, sprite,
            fillTooltips(display, player), closeable));
    }

    private static java.util.List<dev.overgrown.apoli.network.payload.RadialMenuOpenS2C.Entry> fillTooltips(
        java.util.List<dev.overgrown.apoli.network.payload.RadialMenuOpenS2C.Entry> display, ServerPlayer player) {
        java.util.List<dev.overgrown.apoli.network.payload.RadialMenuOpenS2C.Entry> out = null;
        for (int i = 0; i < display.size(); i++) {
            dev.overgrown.apoli.network.payload.RadialMenuOpenS2C.Entry e = display.get(i);
            if (e.tooltip().isEmpty()) continue;
            java.util.Optional<net.minecraft.network.chat.Component> tooltip =
                dev.overgrown.apoli.strings.StrFill.component(e.tooltip(), player);
            if (tooltip == e.tooltip()) continue;
            if (out == null) out = new java.util.ArrayList<>(display);
            out.set(i, new dev.overgrown.apoli.network.payload.RadialMenuOpenS2C.Entry(e.item(), e.buttonTexture(), e.icon(),
                e.highlightIcon(), e.highlightButtonTexture(), tooltip, e.distance(), e.velocity(), e.buttonWidth(),
                e.buttonHeight(), e.iconWidth(), e.iconHeight(), e.itemWidth(), e.itemHeight(), e.offsetX(), e.offsetY(),
                e.angle()));
        }
        return out == null ? display : out;
    }

    public static void sendSkillDefs(ServerPlayer recipient) {
        if (!connected(recipient)) return;
        PacketDistributor.sendToPlayer(recipient, SkillDefsSyncS2C.fromCurrent());
    }

    public static void sendSkillState(ServerPlayer recipient) {
        if (!connected(recipient)) return;
        SkillData data = SkillDataAttachment.get(recipient);
        dev.overgrown.apoli.skill.SkillTrees.Visibility vis =
            dev.overgrown.apoli.skill.SkillTrees.computeVisibility(recipient);
        java.util.Set<net.minecraft.resources.ResourceLocation> nonRefundable = new java.util.HashSet<>();
        for (dev.overgrown.apoli.skill.SkillTree tree : dev.overgrown.apoli.skill.SkillRegistry.trees()) {
            if (!tree.refundable()) nonRefundable.add(tree.id());
        }
        PacketDistributor.sendToPlayer(recipient, new SkillStateSyncS2C(
            new java.util.HashMap<>(data.pointsView()), new java.util.HashSet<>(data.purchasedView()),
            vis.hidden(), vis.locked(), nonRefundable));
    }

    public static void sendDisguise(ServerPlayer recipient, DisguiseUpdateS2C payload) {
        if (!connected(recipient)) return;
        PacketDistributor.sendToPlayer(recipient, payload);
    }

    public static void broadcastPowers(MinecraftServer server) {
        dev.overgrown.apoli.network.PowerSyncCache.broadcast(server);
    }

    public static void broadcastKeybinds(MinecraftServer server, SyncKeybindsS2C payload) {
        PacketDistributor.sendToAllPlayers(payload);
    }
}
