package dev.overgrown.apoli;

import dev.overgrown.apoli.action.EntityAction;
import dev.overgrown.apoli.effects.CustomEffectNetworking;
import dev.overgrown.apoli.network.ProtocolCompat;
import dev.overgrown.apoli.network.payload.ApplyVelocityS2C;
import dev.overgrown.apoli.network.payload.BuySkillC2S;
import dev.overgrown.apoli.network.payload.DisguiseUpdateS2C;
import dev.overgrown.apoli.network.payload.KeyHeldC2S;
import dev.overgrown.apoli.network.payload.ProtocolVersionPayload;
import dev.overgrown.apoli.network.payload.SkillDefsSyncS2C;
import dev.overgrown.apoli.network.payload.SkillStateSyncS2C;
import dev.overgrown.apoli.skill.SkillData;
import dev.overgrown.apoli.skill.SkillDataAttachment;
import dev.overgrown.apoli.network.payload.PowerActivatedS2C;
import dev.overgrown.apoli.network.payload.PowerActivationC2S;
import dev.overgrown.apoli.network.payload.PowerToggleC2S;
import dev.overgrown.apoli.network.payload.RopeChangeLengthC2S;
import dev.overgrown.apoli.network.payload.RopeCreateS2C;
import dev.overgrown.apoli.network.payload.RopeDeleteS2C;
import dev.overgrown.apoli.network.payload.RopeSwingC2S;
import dev.overgrown.apoli.network.payload.RopeVerletLengthS2C;
import dev.overgrown.apoli.network.PowerSyncCache;
import dev.overgrown.apoli.network.payload.SyncEntityPowersS2C;
import dev.overgrown.apoli.network.payload.SyncAuxValuesS2C;
import dev.overgrown.apoli.network.payload.SyncResourceTablesS2C;
import dev.overgrown.apoli.network.payload.SyncKeybindsS2C;
import dev.overgrown.apoli.network.payload.SyncPowersChunkS2C;
import dev.overgrown.apoli.network.payload.SyncPowersS2C;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

public final class ApoliNetwork {
    private ApoliNetwork() {}

    public static void registerPayloads() {
        PayloadTypeRegistry.playS2C().register(ProtocolVersionPayload.TYPE, ProtocolVersionPayload.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(ProtocolVersionPayload.TYPE, ProtocolVersionPayload.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(dev.overgrown.apoli.network.payload.ReplaySnapshotS2C.TYPE,
            dev.overgrown.apoli.network.payload.ReplaySnapshotS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(dev.overgrown.apoli.network.payload.ReplayTickS2C.TYPE,
            dev.overgrown.apoli.network.payload.ReplayTickS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(SyncPowersS2C.TYPE, SyncPowersS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(SyncPowersChunkS2C.TYPE, SyncPowersChunkS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(SyncEntityPowersS2C.TYPE, SyncEntityPowersS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(SyncResourceTablesS2C.TYPE, SyncResourceTablesS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(SyncAuxValuesS2C.TYPE, SyncAuxValuesS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(dev.overgrown.apoli.network.payload.BlockGlowsS2C.TYPE,
            dev.overgrown.apoli.network.payload.BlockGlowsS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(dev.overgrown.apoli.network.payload.DevModeS2C.TYPE,
            dev.overgrown.apoli.network.payload.DevModeS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(dev.overgrown.apoli.network.payload.SyncEntitySetsS2C.TYPE,
            dev.overgrown.apoli.network.payload.SyncEntitySetsS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(dev.overgrown.apoli.network.payload.SyncTrackedEntitySetS2C.TYPE,
            dev.overgrown.apoli.network.payload.SyncTrackedEntitySetS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(PowerActivatedS2C.TYPE, PowerActivatedS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(dev.overgrown.apoli.mobai.PilotNetwork.RoutePayload.TYPE,
            dev.overgrown.apoli.mobai.PilotNetwork.RoutePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(dev.overgrown.apoli.mobai.PilotNetwork.DrivePayload.TYPE,
            dev.overgrown.apoli.mobai.PilotNetwork.DrivePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(SyncKeybindsS2C.TYPE, SyncKeybindsS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(dev.overgrown.apoli.network.payload.GunAmmoS2C.TYPE,
            dev.overgrown.apoli.network.payload.GunAmmoS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(dev.overgrown.apoli.network.payload.GameRulesS2C.TYPE,
            dev.overgrown.apoli.network.payload.GameRulesS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(ApplyVelocityS2C.TYPE, ApplyVelocityS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(dev.overgrown.apoli.network.payload.TickRateS2C.TYPE,
            dev.overgrown.apoli.network.payload.TickRateS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(DisguiseUpdateS2C.TYPE, DisguiseUpdateS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(dev.overgrown.apoli.network.payload.PossessionSyncS2C.TYPE,
            dev.overgrown.apoli.network.payload.PossessionSyncS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(dev.overgrown.apoli.network.payload.ScaleSyncS2C.TYPE,
            dev.overgrown.apoli.network.payload.ScaleSyncS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(dev.overgrown.apoli.network.payload.TextDisplayS2C.TYPE,
            dev.overgrown.apoli.network.payload.TextDisplayS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(dev.overgrown.apoli.network.payload.ShowToastS2C.TYPE,
            dev.overgrown.apoli.network.payload.ShowToastS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(dev.overgrown.apoli.network.payload.BedlessSleepS2C.TYPE,
            dev.overgrown.apoli.network.payload.BedlessSleepS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(dev.overgrown.apoli.network.payload.StopSoundS2C.TYPE,
            dev.overgrown.apoli.network.payload.StopSoundS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(dev.overgrown.apoli.network.payload.RotationS2C.TYPE,
            dev.overgrown.apoli.network.payload.RotationS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(dev.overgrown.apoli.network.payload.LabelUpdateS2C.TYPE,
            dev.overgrown.apoli.network.payload.LabelUpdateS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(dev.overgrown.apoli.network.payload.GuiStateS2C.TYPE,
            dev.overgrown.apoli.network.payload.GuiStateS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(dev.overgrown.apoli.network.payload.ForceKeyS2C.TYPE,
            dev.overgrown.apoli.network.payload.ForceKeyS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(dev.overgrown.apoli.network.payload.SyncShaderS2C.TYPE,
            dev.overgrown.apoli.network.payload.SyncShaderS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(dev.overgrown.apoli.network.payload.SyncResolvedPowersS2C.TYPE,
            dev.overgrown.apoli.network.payload.SyncResolvedPowersS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(dev.overgrown.apoli.network.payload.SetPerspectiveS2C.TYPE,
            dev.overgrown.apoli.network.payload.SetPerspectiveS2C.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(dev.overgrown.apoli.network.payload.CameraTypeC2S.TYPE,
            dev.overgrown.apoli.network.payload.CameraTypeC2S.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(SkillDefsSyncS2C.TYPE, SkillDefsSyncS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(SkillStateSyncS2C.TYPE, SkillStateSyncS2C.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(BuySkillC2S.TYPE, BuySkillC2S.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(PowerActivationC2S.TYPE, PowerActivationC2S.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(dev.overgrown.apoli.network.payload.GuiTextC2S.TYPE, dev.overgrown.apoli.network.payload.GuiTextC2S.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(dev.overgrown.apoli.network.payload.GuiSliderC2S.TYPE, dev.overgrown.apoli.network.payload.GuiSliderC2S.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(PowerToggleC2S.TYPE, PowerToggleC2S.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(dev.overgrown.apoli.network.payload.PowerReleaseC2S.TYPE, dev.overgrown.apoli.network.payload.PowerReleaseC2S.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(dev.overgrown.apoli.network.payload.RequestSkillStateC2S.TYPE, dev.overgrown.apoli.network.payload.RequestSkillStateC2S.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(dev.overgrown.apoli.network.payload.RefundSkillC2S.TYPE, dev.overgrown.apoli.network.payload.RefundSkillC2S.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(KeyHeldC2S.TYPE, KeyHeldC2S.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(dev.overgrown.apoli.network.payload.ScrollWheelC2S.TYPE,
            dev.overgrown.apoli.network.payload.ScrollWheelC2S.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(dev.overgrown.apoli.network.payload.MouseMovementC2S.TYPE,
            dev.overgrown.apoli.network.payload.MouseMovementC2S.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(dev.overgrown.apoli.network.payload.PictureClickC2S.TYPE,
            dev.overgrown.apoli.network.payload.PictureClickC2S.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(dev.overgrown.apoli.network.payload.PictureUnchangedC2S.TYPE,
            dev.overgrown.apoli.network.payload.PictureUnchangedC2S.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(
            dev.overgrown.apoli.network.payload.PlayerModelTypeC2S.TYPE,
            dev.overgrown.apoli.network.payload.PlayerModelTypeC2S.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(
            dev.overgrown.apoli.network.payload.CameraPerspectiveC2S.TYPE,
            dev.overgrown.apoli.network.payload.CameraPerspectiveC2S.STREAM_CODEC);

        PayloadTypeRegistry.playS2C().register(dev.overgrown.apoli.network.payload.RadialMenuOpenS2C.TYPE,
            dev.overgrown.apoli.network.payload.RadialMenuOpenS2C.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(dev.overgrown.apoli.network.payload.RadialMenuSelectC2S.TYPE,
            dev.overgrown.apoli.network.payload.RadialMenuSelectC2S.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(dev.overgrown.apoli.network.payload.JumpC2S.TYPE,
            dev.overgrown.apoli.network.payload.JumpC2S.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(dev.overgrown.apoli.network.payload.ItemOnItemC2S.TYPE,
            dev.overgrown.apoli.network.payload.ItemOnItemC2S.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(dev.overgrown.apoli.network.payload.CarriedItemS2C.TYPE,
            dev.overgrown.apoli.network.payload.CarriedItemS2C.STREAM_CODEC);

        PayloadTypeRegistry.playS2C().register(
            dev.overgrown.apoli.network.payload.PowerInventoryS2C.TYPE,
            dev.overgrown.apoli.network.payload.PowerInventoryS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(
            dev.overgrown.apoli.network.payload.HolderAnswersS2C.TYPE,
            dev.overgrown.apoli.network.payload.HolderAnswersS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(
            dev.overgrown.apoli.network.payload.MountOffsetS2C.TYPE,
            dev.overgrown.apoli.network.payload.MountOffsetS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(
            dev.overgrown.apoli.network.payload.DamagePowersS2C.TYPE,
            dev.overgrown.apoli.network.payload.DamagePowersS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(
            dev.overgrown.apoli.network.payload.TriggerAnimationS2C.TYPE,
            dev.overgrown.apoli.network.payload.TriggerAnimationS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(
            dev.overgrown.apoli.network.payload.BackpackStateS2C.TYPE,
            dev.overgrown.apoli.network.payload.BackpackStateS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(
            dev.overgrown.apoli.network.payload.AnchoredParticlesS2C.TYPE,
            dev.overgrown.apoli.network.payload.AnchoredParticlesS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(
            dev.overgrown.apoli.network.payload.RayParticlesS2C.TYPE,
            dev.overgrown.apoli.network.payload.RayParticlesS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(RopeCreateS2C.TYPE, RopeCreateS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(RopeDeleteS2C.TYPE, RopeDeleteS2C.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(RopeVerletLengthS2C.TYPE, RopeVerletLengthS2C.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(RopeChangeLengthC2S.TYPE, RopeChangeLengthC2S.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(RopeSwingC2S.TYPE, RopeSwingC2S.STREAM_CODEC);
        PayloadTypeRegistry.configurationS2C().register(CustomEffectNetworking.SyncCustomEffectsPayload.TYPE, CustomEffectNetworking.SyncCustomEffectsPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(CustomEffectNetworking.SyncCustomEffectsPayload.TYPE, CustomEffectNetworking.SyncCustomEffectsPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(CustomEffectNetworking.SyncCustomEffectsResponsePayload.TYPE, CustomEffectNetworking.SyncCustomEffectsResponsePayload.CODEC);
    }

    public static void broadcastRopeCreate(ServerLevel level, RopeCreateS2C payload) {
        for (ServerPlayer p : level.players()) ServerPlayNetworking.send(p, payload);
    }

    public static void sendRopeCreate(ServerPlayer recipient, RopeCreateS2C payload) {
        if (connected(recipient)) ServerPlayNetworking.send(recipient, payload);
    }

    public static void broadcastRopeDelete(ServerLevel level, RopeDeleteS2C payload) {
        for (ServerPlayer p : level.players()) ServerPlayNetworking.send(p, payload);
    }

    public static void broadcastRopeVerletLength(ServerLevel level, RopeVerletLengthS2C payload) {
        for (ServerPlayer p : level.players()) ServerPlayNetworking.send(p, payload);
    }

    public static void sendPowers(ServerPlayer recipient) {
        if (!connected(recipient)) return;
        PowerSyncCache.sendTo(recipient);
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
        if (connected(recipient)
            && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.BlockGlowsS2C.TYPE)) {
            ServerPlayNetworking.send(recipient, payload);
        }
    }

    public static void sendPowerInventory(ServerPlayer recipient,
                                         dev.overgrown.apoli.network.payload.PowerInventoryS2C payload) {
        if (connected(recipient)
            && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.PowerInventoryS2C.TYPE)) {
            ServerPlayNetworking.send(recipient, payload);
        }
    }

    public static void sendMountOffset(ServerPlayer recipient,
                                      dev.overgrown.apoli.network.payload.MountOffsetS2C payload) {
        if (connected(recipient)
            && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.MountOffsetS2C.TYPE)) {
            ServerPlayNetworking.send(recipient, payload);
        }
    }

    public static void broadcastDamagePowers(Entity entity,
                                             dev.overgrown.apoli.network.payload.DamagePowersS2C payload) {
        for (ServerPlayer viewer : PlayerLookup.tracking(entity)) sendDamagePowers(viewer, payload);
        if (entity instanceof ServerPlayer self) sendDamagePowers(self, payload);
    }

    public static void sendDamagePowers(ServerPlayer recipient,
                                        dev.overgrown.apoli.network.payload.DamagePowersS2C payload) {
        if (connected(recipient)
            && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.DamagePowersS2C.TYPE)) {
            ServerPlayNetworking.send(recipient, payload);
        }
    }

    public static void broadcastBackpacks(ServerPlayer holder,
                                          dev.overgrown.apoli.network.payload.BackpackStateS2C payload) {
        for (ServerPlayer viewer : PlayerLookup.tracking(holder)) {
            if (viewer != holder) sendBackpacks(viewer, payload);
        }
    }

    public static void sendBackpacks(ServerPlayer recipient,
                                     dev.overgrown.apoli.network.payload.BackpackStateS2C payload) {
        if (receivesBackpacks(recipient)) ServerPlayNetworking.send(recipient, payload);
    }

    public static boolean receivesBackpacks(ServerPlayer recipient) {
        return connected(recipient)
            && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.BackpackStateS2C.TYPE);
    }

    public static void broadcastAnimationTrigger(Entity entity,
                                                 dev.overgrown.apoli.network.payload.TriggerAnimationS2C payload) {
        for (ServerPlayer viewer : PlayerLookup.tracking(entity)) sendAnimationTrigger(viewer, payload);
        if (entity instanceof ServerPlayer self) sendAnimationTrigger(self, payload);
    }

    private static void sendAnimationTrigger(ServerPlayer recipient,
                                             dev.overgrown.apoli.network.payload.TriggerAnimationS2C payload) {
        if (connected(recipient)
            && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.TriggerAnimationS2C.TYPE)) {
            ServerPlayNetworking.send(recipient, payload);
        }
    }

    public static void broadcastHolderAnswers(Entity holder,
                                              dev.overgrown.apoli.network.payload.HolderAnswersS2C payload) {
        for (ServerPlayer viewer : PlayerLookup.tracking(holder)) sendHolderAnswers(viewer, payload);
        if (holder instanceof ServerPlayer self) sendHolderAnswers(self, payload);
    }

    public static void sendHolderAnswers(ServerPlayer recipient,
                                         dev.overgrown.apoli.network.payload.HolderAnswersS2C payload) {
        if (connected(recipient)
            && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.HolderAnswersS2C.TYPE)) {
            ServerPlayNetworking.send(recipient, payload);
        }
    }

    public static void broadcastMountOffset(Entity passenger,
                                            dev.overgrown.apoli.network.payload.MountOffsetS2C payload) {
        for (ServerPlayer viewer : PlayerLookup.tracking(passenger)) sendMountOffset(viewer, payload);
        if (passenger instanceof ServerPlayer self) sendMountOffset(self, payload);
    }

    public static boolean canSendAnchoredParticles(ServerPlayer recipient) {
        return connected(recipient)
            && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.AnchoredParticlesS2C.TYPE);
    }

    public static void sendAnchoredParticles(ServerPlayer recipient,
                                             dev.overgrown.apoli.network.payload.AnchoredParticlesS2C payload) {
        ServerPlayNetworking.send(recipient, payload);
    }

    public static boolean canSendRayParticles(ServerPlayer recipient) {
        return connected(recipient)
            && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.RayParticlesS2C.TYPE);
    }

    public static void sendRayParticles(ServerPlayer recipient,
                                        dev.overgrown.apoli.network.payload.RayParticlesS2C payload) {
        ServerPlayNetworking.send(recipient, payload);
    }

    public static boolean connected(ServerPlayer recipient) {
        return recipient != null && recipient.connection != null;
    }

    public static void sendEntityPowers(ServerPlayer recipient, SyncEntityPowersS2C payload) {
        if (connected(recipient)) ServerPlayNetworking.send(recipient, payload);
    }

    public static void sendResourceTables(ServerPlayer recipient, SyncResourceTablesS2C payload) {
        if (connected(recipient) && ServerPlayNetworking.canSend(recipient, SyncResourceTablesS2C.TYPE)) {
            ServerPlayNetworking.send(recipient, payload);
        }
    }

    public static boolean canSendAuxValues(ServerPlayer recipient) {
        return connected(recipient) && ServerPlayNetworking.canSend(recipient, SyncAuxValuesS2C.TYPE);
    }

    public static void sendAuxValues(ServerPlayer recipient, SyncAuxValuesS2C payload) {
        ServerPlayNetworking.send(recipient, payload);
    }

    public static void sendActivated(ServerPlayer recipient, PowerActivatedS2C payload) {
        if (connected(recipient)) ServerPlayNetworking.send(recipient, payload);
    }

    public static void sendDevMode(ServerPlayer recipient,
                                   dev.overgrown.apoli.network.payload.DevModeS2C payload) {
        if (connected(recipient)
            && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.DevModeS2C.TYPE)) {
            ServerPlayNetworking.send(recipient, payload);
        }
    }

    public static void sendEntitySets(ServerPlayer recipient,
                                      dev.overgrown.apoli.network.payload.SyncEntitySetsS2C payload) {
        if (connected(recipient)
            && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.SyncEntitySetsS2C.TYPE)) {
            ServerPlayNetworking.send(recipient, payload);
        }
    }

    public static void sendTrackedEntitySet(ServerPlayer recipient,
                                            dev.overgrown.apoli.network.payload.SyncTrackedEntitySetS2C payload) {
        if (connected(recipient)
            && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.SyncTrackedEntitySetS2C.TYPE)) {
            ServerPlayNetworking.send(recipient, payload);
        }
    }

    public static void sendEntitySetToTrackers(Entity owner,
                                               dev.overgrown.apoli.network.payload.SyncTrackedEntitySetS2C payload) {
        for (ServerPlayer viewer : PlayerLookup.tracking(owner)) {
            if (viewer != owner) sendTrackedEntitySet(viewer, payload);
        }
    }

    public static void sendKeybinds(ServerPlayer recipient, SyncKeybindsS2C payload) {
        if (connected(recipient)) ServerPlayNetworking.send(recipient, payload);
    }

    public static void sendShader(ServerPlayer recipient, dev.overgrown.apoli.network.payload.SyncShaderS2C payload) {
        if (connected(recipient)
            && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.SyncShaderS2C.TYPE)) {
            ServerPlayNetworking.send(recipient, payload);
        }
    }

    public static void sendResolvedPowers(ServerPlayer recipient,
                                          dev.overgrown.apoli.network.payload.SyncResolvedPowersS2C payload) {
        if (connected(recipient)
            && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.SyncResolvedPowersS2C.TYPE)) {
            ServerPlayNetworking.send(recipient, payload);
        }
    }

    public static void sendPerspective(ServerPlayer recipient,
                                       dev.overgrown.apoli.network.payload.SetPerspectiveS2C payload) {
        if (connected(recipient)
            && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.SetPerspectiveS2C.TYPE)) {
            ServerPlayNetworking.send(recipient, payload);
        }
    }

    public static void sendScale(ServerPlayer recipient, dev.overgrown.apoli.network.payload.ScaleSyncS2C payload) {
        if (connected(recipient)
            && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.ScaleSyncS2C.TYPE)) {
            ServerPlayNetworking.send(recipient, payload);
        }
    }

    public static void broadcastScale(Entity entity, dev.overgrown.apoli.network.payload.ScaleSyncS2C payload) {
        for (ServerPlayer viewer : PlayerLookup.tracking(entity)) sendScale(viewer, payload);
        if (entity instanceof ServerPlayer self) sendScale(self, payload);
    }

    public static void broadcastTickRate(MinecraftServer server, dev.overgrown.apoli.network.payload.TickRateS2C payload) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (connected(p)) ServerPlayNetworking.send(p, payload);
        }
    }

    public static void sendTickRateToTrackers(Entity entity, dev.overgrown.apoli.network.payload.TickRateS2C payload) {
        for (ServerPlayer viewer : PlayerLookup.tracking(entity)) {
            if (connected(viewer)) ServerPlayNetworking.send(viewer, payload);
        }
        if (entity instanceof ServerPlayer self && connected(self)) {
            ServerPlayNetworking.send(self, payload);
        }
    }

    public static void sendApplyVelocityToTrackers(Entity entity, ApplyVelocityS2C payload) {
        for (ServerPlayer viewer : PlayerLookup.tracking(entity)) {
            if (connected(viewer)) ServerPlayNetworking.send(viewer, payload);
        }
        if (entity instanceof ServerPlayer self && connected(self)) {
            ServerPlayNetworking.send(self, payload);
        }
    }

    public static void pushPlayer(ServerPlayer player, net.minecraft.world.phys.Vec3 push) {
        if (connected(player) && ServerPlayNetworking.canSend(player, ApplyVelocityS2C.TYPE)) {
            ServerPlayNetworking.send(player, new ApplyVelocityS2C(player.getId(), push.x, push.y, push.z, false));
        } else {
            player.hurtMarked = true;
        }
    }

    public static void broadcastDisguise(Entity entity, DisguiseUpdateS2C payload) {
        for (ServerPlayer viewer : PlayerLookup.tracking(entity)) {
            if (connected(viewer)) ServerPlayNetworking.send(viewer, payload);
        }
        if (entity instanceof ServerPlayer self && connected(self)) {
            ServerPlayNetworking.send(self, payload);
        }
    }

    public static void sendPossession(ServerPlayer recipient, dev.overgrown.apoli.network.payload.PossessionSyncS2C payload) {
        if (connected(recipient) && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.PossessionSyncS2C.TYPE)) {
            ServerPlayNetworking.send(recipient, payload);
        }
    }

    public static void broadcastPossession(ServerPlayer possessor, Entity host,
                                           dev.overgrown.apoli.network.payload.PossessionSyncS2C payload) {
        java.util.Set<ServerPlayer> recipients = new java.util.HashSet<>(PlayerLookup.tracking(possessor));
        recipients.addAll(PlayerLookup.tracking(host));
        recipients.add(possessor);
        for (ServerPlayer recipient : recipients) sendPossession(recipient, payload);
    }

    public static void sendDisguise(ServerPlayer recipient, DisguiseUpdateS2C payload) {
        if (connected(recipient)) ServerPlayNetworking.send(recipient, payload);
    }

    public static void sendTextDisplay(ServerPlayer recipient, dev.overgrown.apoli.network.payload.TextDisplayS2C payload) {
        if (connected(recipient) && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.TextDisplayS2C.TYPE)) {
            ServerPlayNetworking.send(recipient, payload);
        }
    }

    public static void sendToast(ServerPlayer recipient, dev.overgrown.apoli.network.payload.ShowToastS2C payload) {
        if (connected(recipient) && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.ShowToastS2C.TYPE)) {
            ServerPlayNetworking.send(recipient, payload);
        }
    }

    public static void sendGuiState(ServerPlayer recipient, dev.overgrown.apoli.network.payload.GuiStateS2C payload) {
        if (connected(recipient) && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.GuiStateS2C.TYPE)) {
            ServerPlayNetworking.send(recipient, payload);
        }
    }

    public static void sendForceKey(ServerPlayer recipient, dev.overgrown.apoli.network.payload.ForceKeyS2C payload) {
        if (connected(recipient) && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.ForceKeyS2C.TYPE)) {
            ServerPlayNetworking.send(recipient, payload);
        }
    }

    public static void broadcastLabel(Entity entity, dev.overgrown.apoli.network.payload.LabelUpdateS2C payload) {
        for (ServerPlayer viewer : PlayerLookup.tracking(entity)) {
            sendLabel(viewer, payload);
        }
        if (entity instanceof ServerPlayer self) {
            sendLabel(self, payload);
        }
    }

    public static void sendLabel(ServerPlayer recipient, dev.overgrown.apoli.network.payload.LabelUpdateS2C payload) {
        if (connected(recipient) && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.LabelUpdateS2C.TYPE)) {
            ServerPlayNetworking.send(recipient, payload);
        }
    }

    public static void broadcastBedlessSleep(Entity entity, dev.overgrown.apoli.network.payload.BedlessSleepS2C payload) {
        for (ServerPlayer viewer : PlayerLookup.tracking(entity)) {
            sendBedlessSleep(viewer, payload);
        }
        if (entity instanceof ServerPlayer self) {
            sendBedlessSleep(self, payload);
        }
    }

    public static void sendBedlessSleep(ServerPlayer recipient, dev.overgrown.apoli.network.payload.BedlessSleepS2C payload) {
        if (connected(recipient) && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.BedlessSleepS2C.TYPE)) {
            ServerPlayNetworking.send(recipient, payload);
        }
    }

    public static void sendStopSound(ServerPlayer recipient, dev.overgrown.apoli.network.payload.StopSoundS2C payload) {
        if (connected(recipient) && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.StopSoundS2C.TYPE)) {
            ServerPlayNetworking.send(recipient, payload);
        }
    }

    public static void sendRotation(ServerPlayer recipient, dev.overgrown.apoli.network.payload.RotationS2C payload) {
        if (connected(recipient) && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.RotationS2C.TYPE)) {
            ServerPlayNetworking.send(recipient, payload);
        }
    }

    public static void sendSkillDefs(ServerPlayer recipient) {
        if (!connected(recipient)) return;
        boolean legacy = ProtocolCompat.useLegacyFormats(recipient);
        if (legacy) {
            ProtocolCompat.markSentLegacy(recipient);
        }
        ServerPlayNetworking.send(recipient, SkillDefsSyncS2C.fromCurrent(legacy));
    }

    public static void sendSkillState(ServerPlayer recipient) {
        if (!connected(recipient)) return;
        SkillData data = SkillDataAttachment.get(recipient);
        dev.overgrown.apoli.skill.SkillTrees.Visibility vis =
            dev.overgrown.apoli.skill.SkillTrees.computeVisibility(recipient);
        boolean legacy = ProtocolCompat.useLegacyFormats(recipient);
        if (legacy) {
            ProtocolCompat.markSentLegacy(recipient);
        }
        java.util.Set<net.minecraft.resources.ResourceLocation> nonRefundable = new java.util.HashSet<>();
        for (dev.overgrown.apoli.skill.SkillTree tree : dev.overgrown.apoli.skill.SkillRegistry.trees()) {
            if (!tree.refundable()) nonRefundable.add(tree.id());
        }
        ServerPlayNetworking.send(recipient, new SkillStateSyncS2C(
            new java.util.HashMap<>(data.pointsView()), new java.util.HashSet<>(data.purchasedView()),
            vis.hidden(), vis.locked(), nonRefundable, legacy));
    }

    public static void broadcastPowers(MinecraftServer server) {
        PowerSyncCache.broadcast(server);
    }

    public static void broadcastKeybinds(MinecraftServer server, SyncKeybindsS2C payload) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(p, payload);
        }
    }

    public static void openRadialMenu(ServerPlayer player,
                                      java.util.Optional<net.minecraft.resources.ResourceLocation> sprite,
                                      java.util.List<dev.overgrown.apoli.network.payload.RadialMenuOpenS2C.Entry> display,
                                      java.util.List<dev.overgrown.apoli.action.EntityAction> actions,
                                      java.util.Optional<EntityAction> onClose,
                                      boolean closeable) {
        if (!connected(player)) return;
        if (!ServerPlayNetworking.canSend(player, dev.overgrown.apoli.network.payload.RadialMenuOpenS2C.TYPE)) return;
        int nonce = dev.overgrown.apoli.radial.RadialMenuManager.open(player, actions, onClose);
        ServerPlayNetworking.send(player, new dev.overgrown.apoli.network.payload.RadialMenuOpenS2C(nonce, sprite,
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
}
