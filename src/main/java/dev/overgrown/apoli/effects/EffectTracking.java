package dev.overgrown.apoli.effects;

import net.minecraft.network.protocol.game.ClientboundRemoveMobEffectPacket;
import net.minecraft.network.protocol.game.ClientboundUpdateMobEffectPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.List;

public final class EffectTracking {
    private EffectTracking() {}

    public static void sendUpdate(LivingEntity entity, MobEffectInstance instance) {
        if (entity.level() instanceof ServerLevel level) {
            level.getChunkSource().broadcast(entity, new ClientboundUpdateMobEffectPacket(entity.getId(), instance));
        }
    }

    public static void sendRemoval(LivingEntity entity, MobEffectInstance instance) {
        if (entity.level() instanceof ServerLevel level) {
            level.getChunkSource().broadcast(entity, new ClientboundRemoveMobEffectPacket(entity.getId(), instance.getEffect()));
        }
    }

    public static void sendCustomNearby(ServerPlayer viewer) {
        double range = viewer.server.getPlayerList().getViewDistance() * 16.0;
        List<LivingEntity> affected = viewer.serverLevel().getEntitiesOfClass(LivingEntity.class,
            viewer.getBoundingBox().inflate(range), entity -> !entity.getActiveEffects().isEmpty());
        for (LivingEntity living : affected) {
            for (MobEffectInstance instance : living.getActiveEffects()) {
                if (!(instance.getEffect() instanceof CustomMobEffect)) continue;
                viewer.connection.send(new ClientboundUpdateMobEffectPacket(living.getId(), instance));
            }
        }
    }

    public static void sendAll(Entity tracked, ServerPlayer viewer) {
        if (!(tracked instanceof LivingEntity living) || living.getActiveEffects().isEmpty()) return;
        for (MobEffectInstance instance : living.getActiveEffects()) {
            viewer.connection.send(new ClientboundUpdateMobEffectPacket(living.getId(), instance));
        }
    }
}
