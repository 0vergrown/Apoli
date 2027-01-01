package dev.overgrown.apoli;

import dev.overgrown.apoli.action.EntityAction;
import dev.overgrown.apoli.network.payload.ApplyVelocityS2C;
import dev.overgrown.apoli.network.payload.DisguiseUpdateS2C;
import dev.overgrown.apoli.network.payload.PowerActivatedS2C;
import dev.overgrown.apoli.network.payload.SkillDefsSyncS2C;
import dev.overgrown.apoli.network.payload.SkillStateSyncS2C;
import dev.overgrown.apoli.skill.SkillData;
import dev.overgrown.apoli.skill.SkillDataAttachment;
import dev.overgrown.apoli.network.payload.RopeCreateS2C;
import dev.overgrown.apoli.network.payload.RopeDeleteS2C;
import dev.overgrown.apoli.network.payload.RopeVerletLengthS2C;
import dev.overgrown.apoli.network.payload.SyncEntityPowersS2C;
import dev.overgrown.apoli.network.payload.SyncKeybindsS2C;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

public final class ApoliNetwork {
    private ApoliNetwork() {}

    public static boolean connected(ServerPlayer recipient) {
        return recipient != null && recipient.connection != null;
    }

    public static void sendPowers(ServerPlayer recipient) {
        if (!connected(recipient)) return;
        dev.overgrown.apoli.network.PowerSyncCache.sendTo(recipient);
        sendAuxNbt(recipient);
    }

    public static void sendAuxNbt(ServerPlayer recipient) {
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

    public static void sendPowerInventory(ServerPlayer recipient,
                                          dev.overgrown.apoli.network.payload.PowerInventoryS2C payload) {
        if (connected(recipient)
            && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.PowerInventoryS2C.CHANNEL)) {
            send(recipient, dev.overgrown.apoli.network.payload.PowerInventoryS2C.CHANNEL, payload::write);
        }
    }

    public static void sendMountOffset(ServerPlayer recipient,
                                       dev.overgrown.apoli.network.payload.MountOffsetS2C payload) {
        if (connected(recipient)
            && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.MountOffsetS2C.CHANNEL)) {
            send(recipient, dev.overgrown.apoli.network.payload.MountOffsetS2C.CHANNEL, payload::write);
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
            && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.DamagePowersS2C.CHANNEL)) {
            send(recipient, dev.overgrown.apoli.network.payload.DamagePowersS2C.CHANNEL, payload::write);
        }
    }

    public static void broadcastAnimationTrigger(Entity entity,
                                                 dev.overgrown.apoli.network.payload.TriggerAnimationS2C payload) {
        for (ServerPlayer viewer : PlayerLookup.tracking(entity)) sendAnimationTrigger(viewer, payload);
        if (entity instanceof ServerPlayer self) sendAnimationTrigger(self, payload);
    }

    private static void sendAnimationTrigger(ServerPlayer recipient,
                                             dev.overgrown.apoli.network.payload.TriggerAnimationS2C payload) {
        if (connected(recipient)
            && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.TriggerAnimationS2C.CHANNEL)) {
            send(recipient, dev.overgrown.apoli.network.payload.TriggerAnimationS2C.CHANNEL, payload::write);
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
        if (receivesBackpacks(recipient)) {
            send(recipient, dev.overgrown.apoli.network.payload.BackpackStateS2C.CHANNEL, payload::write);
        }
    }

    public static boolean receivesBackpacks(ServerPlayer recipient) {
        return connected(recipient)
            && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.BackpackStateS2C.CHANNEL);
    }

    public static void broadcastHolderAnswers(Entity holder,
                                              dev.overgrown.apoli.network.payload.HolderAnswersS2C payload) {
        for (ServerPlayer viewer : PlayerLookup.tracking(holder)) sendHolderAnswers(viewer, payload);
        if (holder instanceof ServerPlayer self) sendHolderAnswers(self, payload);
    }

    public static void sendHolderAnswers(ServerPlayer recipient,
                                         dev.overgrown.apoli.network.payload.HolderAnswersS2C payload) {
        if (connected(recipient)
            && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.HolderAnswersS2C.CHANNEL)) {
            send(recipient, dev.overgrown.apoli.network.payload.HolderAnswersS2C.CHANNEL, payload::write);
        }
    }

    public static void broadcastMountOffset(Entity passenger,
                                            dev.overgrown.apoli.network.payload.MountOffsetS2C payload) {
        for (ServerPlayer viewer : PlayerLookup.tracking(passenger)) sendMountOffset(viewer, payload);
        if (passenger instanceof ServerPlayer self) sendMountOffset(self, payload);
    }

    public static boolean canSendAnchoredParticles(ServerPlayer recipient) {
        return connected(recipient)
            && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.AnchoredParticlesS2C.CHANNEL);
    }

    public static void sendAnchoredParticles(ServerPlayer recipient,
                                             dev.overgrown.apoli.network.payload.AnchoredParticlesS2C payload) {
        send(recipient, dev.overgrown.apoli.network.payload.AnchoredParticlesS2C.CHANNEL, payload::write);
    }

    public static boolean canSendRayParticles(ServerPlayer recipient) {
        return connected(recipient)
            && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.RayParticlesS2C.CHANNEL);
    }

    public static void sendRayParticles(ServerPlayer recipient,
                                        dev.overgrown.apoli.network.payload.RayParticlesS2C payload) {
        send(recipient, dev.overgrown.apoli.network.payload.RayParticlesS2C.CHANNEL, payload::write);
    }

    public static void sendResourceTables(ServerPlayer recipient,
                                          dev.overgrown.apoli.network.payload.SyncResourceTablesS2C payload) {
        if (connected(recipient)
            && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.SyncResourceTablesS2C.CHANNEL)) {
            send(recipient, dev.overgrown.apoli.network.payload.SyncResourceTablesS2C.CHANNEL, payload::write);
        }
    }

    public static boolean canSendAuxValues(ServerPlayer recipient) {
        return connected(recipient)
            && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.SyncAuxValuesS2C.CHANNEL);
    }

    public static void sendAuxValues(ServerPlayer recipient,
                                     dev.overgrown.apoli.network.payload.SyncAuxValuesS2C payload) {
        send(recipient, dev.overgrown.apoli.network.payload.SyncAuxValuesS2C.CHANNEL, payload::write);
    }

    public static void sendBlockGlows(ServerPlayer recipient, dev.overgrown.apoli.network.payload.BlockGlowsS2C payload) {
        if (connected(recipient)
            && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.BlockGlowsS2C.CHANNEL)) {
            send(recipient, dev.overgrown.apoli.network.payload.BlockGlowsS2C.CHANNEL, payload::write);
        }
    }

    public static void sendDevMode(ServerPlayer recipient,
                                   dev.overgrown.apoli.network.payload.DevModeS2C payload) {
        send(recipient, dev.overgrown.apoli.network.payload.DevModeS2C.CHANNEL, payload::write);
    }

    public static void sendEntitySets(ServerPlayer recipient,
                                      dev.overgrown.apoli.network.payload.SyncEntitySetsS2C payload) {
        send(recipient, dev.overgrown.apoli.network.payload.SyncEntitySetsS2C.CHANNEL, payload::write);
    }

    public static void sendTrackedEntitySet(ServerPlayer recipient,
                                            dev.overgrown.apoli.network.payload.SyncTrackedEntitySetS2C payload) {
        if (connected(recipient)
            && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.SyncTrackedEntitySetS2C.CHANNEL)) {
            send(recipient, dev.overgrown.apoli.network.payload.SyncTrackedEntitySetS2C.CHANNEL, payload::write);
        }
    }

    public static void sendEntitySetToTrackers(Entity owner,
                                               dev.overgrown.apoli.network.payload.SyncTrackedEntitySetS2C payload) {
        for (ServerPlayer viewer : PlayerLookup.tracking(owner)) {
            if (viewer != owner) sendTrackedEntitySet(viewer, payload);
        }
    }

    public static void sendEntityPowers(ServerPlayer recipient, SyncEntityPowersS2C payload) {
        send(recipient, SyncEntityPowersS2C.CHANNEL, payload::write);
    }

    public static void sendActivated(ServerPlayer recipient, PowerActivatedS2C payload) {
        send(recipient, PowerActivatedS2C.CHANNEL, payload::write);
    }

    public static void sendKeybinds(ServerPlayer recipient, SyncKeybindsS2C payload) {
        send(recipient, SyncKeybindsS2C.CHANNEL, payload::write);
    }

    public static void sendScale(ServerPlayer recipient, dev.overgrown.apoli.network.payload.ScaleSyncS2C payload) {
        send(recipient, dev.overgrown.apoli.network.payload.ScaleSyncS2C.CHANNEL, payload::write);
    }

    public static void broadcastScale(Entity entity, dev.overgrown.apoli.network.payload.ScaleSyncS2C payload) {
        for (ServerPlayer viewer : PlayerLookup.tracking(entity)) sendScale(viewer, payload);
        if (entity instanceof ServerPlayer self) sendScale(self, payload);
    }

    public static void broadcastTickRate(MinecraftServer server, dev.overgrown.apoli.network.payload.TickRateS2C payload) {
        broadcast(server, dev.overgrown.apoli.network.payload.TickRateS2C.CHANNEL, payload::write);
    }

    public static void sendTickRateToTrackers(Entity entity, dev.overgrown.apoli.network.payload.TickRateS2C payload) {
        for (ServerPlayer viewer : PlayerLookup.tracking(entity)) {
            send(viewer, dev.overgrown.apoli.network.payload.TickRateS2C.CHANNEL, payload::write);
        }
        if (entity instanceof ServerPlayer self) {
            send(self, dev.overgrown.apoli.network.payload.TickRateS2C.CHANNEL, payload::write);
        }
    }

    public static void sendApplyVelocityToTrackers(Entity entity, ApplyVelocityS2C payload) {
        for (ServerPlayer viewer : PlayerLookup.tracking(entity)) {
            send(viewer, ApplyVelocityS2C.CHANNEL, payload::write);
        }
        if (entity instanceof ServerPlayer self) {
            send(self, ApplyVelocityS2C.CHANNEL, payload::write);
        }
    }

    public static void pushPlayer(ServerPlayer player, net.minecraft.world.phys.Vec3 push) {
        if (connected(player) && ServerPlayNetworking.canSend(player, ApplyVelocityS2C.CHANNEL)) {
            send(player, ApplyVelocityS2C.CHANNEL, new ApplyVelocityS2C(player.getId(), push.x, push.y, push.z, false)::write);
        } else {
            player.hurtMarked = true;
        }
    }

    public static void broadcastDisguise(Entity entity, DisguiseUpdateS2C payload) {
        for (ServerPlayer viewer : PlayerLookup.tracking(entity)) {
            send(viewer, DisguiseUpdateS2C.CHANNEL, payload::write);
        }
        if (entity instanceof ServerPlayer self) {
            send(self, DisguiseUpdateS2C.CHANNEL, payload::write);
        }
    }

    public static void sendDisguise(ServerPlayer recipient, DisguiseUpdateS2C payload) {
        send(recipient, DisguiseUpdateS2C.CHANNEL, payload::write);
    }

    public static void sendTextDisplay(ServerPlayer recipient, dev.overgrown.apoli.network.payload.TextDisplayS2C payload) {
        if (connected(recipient) && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.TextDisplayS2C.CHANNEL)) {
            send(recipient, dev.overgrown.apoli.network.payload.TextDisplayS2C.CHANNEL, payload::write);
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
        if (connected(recipient) && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.BedlessSleepS2C.CHANNEL)) {
            send(recipient, dev.overgrown.apoli.network.payload.BedlessSleepS2C.CHANNEL, payload::write);
        }
    }

    public static void sendStopSound(ServerPlayer recipient, dev.overgrown.apoli.network.payload.StopSoundS2C payload) {
        if (connected(recipient) && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.StopSoundS2C.CHANNEL)) {
            send(recipient, dev.overgrown.apoli.network.payload.StopSoundS2C.CHANNEL, payload::write);
        }
    }

    public static void sendRotation(ServerPlayer recipient, dev.overgrown.apoli.network.payload.RotationS2C payload) {
        if (connected(recipient) && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.RotationS2C.CHANNEL)) {
            send(recipient, dev.overgrown.apoli.network.payload.RotationS2C.CHANNEL, payload::write);
        }
    }

    public static void sendToast(ServerPlayer recipient, dev.overgrown.apoli.network.payload.ShowToastS2C payload) {
        if (connected(recipient) && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.ShowToastS2C.CHANNEL)) {
            send(recipient, dev.overgrown.apoli.network.payload.ShowToastS2C.CHANNEL, payload::write);
        }
    }

    public static void sendGuiState(ServerPlayer recipient, dev.overgrown.apoli.network.payload.GuiStateS2C payload) {
        if (connected(recipient) && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.GuiStateS2C.CHANNEL)) {
            send(recipient, dev.overgrown.apoli.network.payload.GuiStateS2C.CHANNEL, payload::write);
        }
    }

    public static void sendForceKey(ServerPlayer recipient, dev.overgrown.apoli.network.payload.ForceKeyS2C payload) {
        if (connected(recipient) && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.ForceKeyS2C.CHANNEL)) {
            send(recipient, dev.overgrown.apoli.network.payload.ForceKeyS2C.CHANNEL, payload::write);
        }
    }

    public static void sendResolvedPowers(ServerPlayer recipient,
                                          dev.overgrown.apoli.network.payload.SyncResolvedPowersS2C payload) {
        if (connected(recipient) && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.SyncResolvedPowersS2C.CHANNEL)) {
            send(recipient, dev.overgrown.apoli.network.payload.SyncResolvedPowersS2C.CHANNEL, payload::write);
        }
    }

    public static void sendPerspective(ServerPlayer recipient,
                                       dev.overgrown.apoli.network.payload.SetPerspectiveS2C payload) {
        if (connected(recipient) && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.SetPerspectiveS2C.CHANNEL)) {
            send(recipient, dev.overgrown.apoli.network.payload.SetPerspectiveS2C.CHANNEL, payload::write);
        }
    }

    public static void sendShader(ServerPlayer recipient, dev.overgrown.apoli.network.payload.SyncShaderS2C payload) {
        if (connected(recipient) && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.SyncShaderS2C.CHANNEL)) {
            send(recipient, dev.overgrown.apoli.network.payload.SyncShaderS2C.CHANNEL, payload::write);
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

    public static void sendPossession(ServerPlayer recipient, dev.overgrown.apoli.network.payload.PossessionSyncS2C payload) {
        if (connected(recipient) && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.PossessionSyncS2C.CHANNEL)) {
            send(recipient, dev.overgrown.apoli.network.payload.PossessionSyncS2C.CHANNEL, payload::write);
        }
    }

    public static void broadcastPossession(ServerPlayer possessor, Entity host,
                                           dev.overgrown.apoli.network.payload.PossessionSyncS2C payload) {
        java.util.Set<ServerPlayer> recipients = new java.util.HashSet<>(PlayerLookup.tracking(possessor));
        recipients.addAll(PlayerLookup.tracking(host));
        recipients.add(possessor);
        for (ServerPlayer recipient : recipients) sendPossession(recipient, payload);
    }

    public static void sendLabel(ServerPlayer recipient, dev.overgrown.apoli.network.payload.LabelUpdateS2C payload) {
        if (connected(recipient) && ServerPlayNetworking.canSend(recipient, dev.overgrown.apoli.network.payload.LabelUpdateS2C.CHANNEL)) {
            send(recipient, dev.overgrown.apoli.network.payload.LabelUpdateS2C.CHANNEL, payload::write);
        }
    }

    public static void sendSkillDefs(ServerPlayer recipient) {
        boolean legacy = dev.overgrown.apoli.network.ProtocolCompat.useLegacyFormats(recipient);
        if (legacy) {
            dev.overgrown.apoli.network.ProtocolCompat.markSentLegacy(recipient);
        }
        send(recipient, SkillDefsSyncS2C.CHANNEL, SkillDefsSyncS2C.fromCurrent(legacy)::write);
    }

    public static void sendSkillState(ServerPlayer recipient) {
        if (!connected(recipient)) return;
        SkillData data = SkillDataAttachment.get(recipient);
        dev.overgrown.apoli.skill.SkillTrees.Visibility vis =
            dev.overgrown.apoli.skill.SkillTrees.computeVisibility(recipient);
        boolean legacy = dev.overgrown.apoli.network.ProtocolCompat.useLegacyFormats(recipient);
        if (legacy) {
            dev.overgrown.apoli.network.ProtocolCompat.markSentLegacy(recipient);
        }
        java.util.Set<ResourceLocation> nonRefundable = new java.util.HashSet<>();
        for (dev.overgrown.apoli.skill.SkillTree tree : dev.overgrown.apoli.skill.SkillRegistry.trees()) {
            if (!tree.refundable()) nonRefundable.add(tree.id());
        }
        SkillStateSyncS2C payload = new SkillStateSyncS2C(
            new java.util.HashMap<>(data.pointsView()), new java.util.HashSet<>(data.purchasedView()),
            vis.hidden(), vis.locked(), nonRefundable, legacy);
        send(recipient, SkillStateSyncS2C.CHANNEL, payload::write);
    }

    public static void sendProtocolVersion(ServerPlayer recipient) {
        send(recipient, dev.overgrown.apoli.network.payload.ProtocolVersionPayload.CHANNEL,
            new dev.overgrown.apoli.network.payload.ProtocolVersionPayload(
                dev.overgrown.apoli.network.ProtocolCompat.VERSION)::write);
    }

    public static void broadcastRopeCreate(net.minecraft.server.level.ServerLevel level, RopeCreateS2C payload) {
        for (ServerPlayer p : level.players()) send(p, RopeCreateS2C.CHANNEL, payload::write);
    }

    public static void sendRopeCreate(ServerPlayer recipient, RopeCreateS2C payload) {
        send(recipient, RopeCreateS2C.CHANNEL, payload::write);
    }

    public static void broadcastRopeDelete(net.minecraft.server.level.ServerLevel level, RopeDeleteS2C payload) {
        for (ServerPlayer p : level.players()) send(p, RopeDeleteS2C.CHANNEL, payload::write);
    }

    public static void broadcastRopeVerletLength(net.minecraft.server.level.ServerLevel level, RopeVerletLengthS2C payload) {
        for (ServerPlayer p : level.players()) send(p, RopeVerletLengthS2C.CHANNEL, payload::write);
    }

    public static void broadcastPowers(MinecraftServer server) {
        dev.overgrown.apoli.network.PowerSyncCache.broadcast(server);
    }

    public static void broadcastKeybinds(MinecraftServer server, SyncKeybindsS2C payload) {
        broadcast(server, SyncKeybindsS2C.CHANNEL, payload::write);
    }

    public static void openRadialMenu(ServerPlayer player,
                                      java.util.Optional<ResourceLocation> sprite,
                                      java.util.List<dev.overgrown.apoli.network.payload.RadialMenuOpenS2C.Entry> display,
                                      java.util.List<dev.overgrown.apoli.action.EntityAction> actions,
                                      java.util.Optional<EntityAction> onClose,
                                      boolean closeable) {
        if (!connected(player)) return;
        if (!ServerPlayNetworking.canSend(player, dev.overgrown.apoli.network.payload.RadialMenuOpenS2C.CHANNEL)) return;
        int nonce = dev.overgrown.apoli.radial.RadialMenuManager.open(player, actions, onClose);
        dev.overgrown.apoli.network.payload.RadialMenuOpenS2C payload =
            new dev.overgrown.apoli.network.payload.RadialMenuOpenS2C(nonce, sprite, fillTooltips(display, player), closeable);
        send(player, dev.overgrown.apoli.network.payload.RadialMenuOpenS2C.CHANNEL, payload::write);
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

    public static void sendCarriedItem(ServerPlayer player, net.minecraft.world.item.ItemStack stack) {
        if (!ServerPlayNetworking.canSend(player, dev.overgrown.apoli.network.payload.CarriedItemS2C.CHANNEL)) return;
        send(player, dev.overgrown.apoli.network.payload.CarriedItemS2C.CHANNEL, new dev.overgrown.apoli.network.payload.CarriedItemS2C(stack)::write);
    }

    private static void send(ServerPlayer recipient, ResourceLocation channel, java.util.function.Consumer<FriendlyByteBuf> writer) {
        if (!connected(recipient)) return;
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        writer.accept(buf);
        ServerPlayNetworking.send(recipient, channel, buf);
    }

    private static void broadcast(MinecraftServer server, ResourceLocation channel, java.util.function.Consumer<FriendlyByteBuf> writer) {
        FriendlyByteBuf prototype = new FriendlyByteBuf(Unpooled.buffer());
        writer.accept(prototype);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(p, channel, new FriendlyByteBuf(prototype.copy()));
        }
    }
}
