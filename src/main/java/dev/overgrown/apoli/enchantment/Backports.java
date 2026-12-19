package dev.overgrown.apoli.enchantment;

import dev.overgrown.apoli.attribute.ApoliAttributes;
import dev.overgrown.apoli.util.KnownMotion;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.function.Consumer;

public final class Backports {
    private Backports() {}

    public static void igniteForSeconds(Entity entity, float seconds) {
        igniteForTicks(entity, Mth.floor(seconds * 20.0F));
    }

    public static void igniteForTicks(Entity entity, int ticks) {
        if (entity instanceof LivingEntity living) {
            ticks = Mth.ceil(ticks * ApoliAttributes.value(living, ApoliAttributes.BURNING_TIME));
        }
        if (entity.getRemainingFireTicks() < ticks) entity.setRemainingFireTicks(ticks);
    }

    public static Vec3 knownMovement(Entity entity) {
        if (entity instanceof ServerPlayer player) {
            Entity vehicle = player.getVehicle();
            if (vehicle != null && vehicle.getControllingPassenger() != player) return knownMovement(vehicle);
            return KnownMotion.of(player);
        }
        if (entity.getControllingPassenger() instanceof Player player && entity.isAlive()) return knownMovement(player);
        return entity.getDeltaMovement();
    }

    public static boolean hasInfiniteMaterials(@Nullable Entity entity) {
        return entity instanceof Player player && player.getAbilities().instabuild;
    }

    public static void hurtAndBreak(ItemStack stack, int amount, ServerLevel level, @Nullable ServerPlayer player, Consumer<Item> onBreak) {
        if (!stack.isDamageableItem() || hasInfiniteMaterials(player)) return;
        if (stack.hurt(amount, level.getRandom(), player)) {
            Item item = stack.getItem();
            stack.shrink(1);
            if (player != null) player.awardStat(Stats.ITEM_BROKEN.get(item));
            stack.setDamageValue(0);
            onBreak.accept(item);
        }
    }

    public static void explode(ServerLevel level, @Nullable Entity source, @Nullable DamageSource damageSource, ExplosionDamageCalculator calculator,
                               Vec3 at, float radius, boolean fire, Level.ExplosionInteraction interaction,
                               @Nullable ParticleOptions small, @Nullable ParticleOptions large, @Nullable Holder<SoundEvent> sound, boolean vanillaVisuals) {
        if (vanillaVisuals) {
            level.explode(source, damageSource, calculator, at.x, at.y, at.z, radius, fire, interaction);
            return;
        }
        Explosion explosion = level.explode(source, damageSource, calculator, at.x, at.y, at.z, radius, fire, interaction, false);
        if (sound != null) {
            float pitch = (1.0F + (level.random.nextFloat() - level.random.nextFloat()) * 0.2F) * 0.7F;
            level.playSeededSound(null, at.x, at.y, at.z, sound, SoundSource.BLOCKS, 4.0F, pitch, level.random.nextLong());
        }
        ParticleOptions particle = radius >= 2.0F && explosion.interactsWithBlocks() ? large : small;
        if (particle != null) level.sendParticles(particle, at.x, at.y, at.z, 0, 1.0, 0.0, 0.0, 1.0);
        for (Map.Entry<Player, Vec3> hit : explosion.getHitPlayers().entrySet()) {
            if (hit.getKey() instanceof ServerPlayer player && player.distanceToSqr(at) < 4096.0) {
                player.connection.send(new ClientboundSetEntityMotionPacket(player.getId(), knownMovement(player).add(hit.getValue())));
            }
        }
    }
}
