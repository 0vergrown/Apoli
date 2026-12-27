package dev.overgrown.apoli.compat.dummy;

import dev.overgrown.apoli.ApoliNetwork;
import dev.overgrown.apoli.attribution.DamageShare;
import dev.overgrown.apoli.attribution.DamageTrace;
import dev.overgrown.apoli.network.payload.DamagePowersS2C;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class DamageNumbers {
    private DamageNumbers() {}

    public static void onNumber(LivingEntity target, float damage, @Nullable DamageSource source, @Nullable DamageTally tally) {
        List<DamageShare> shares = DamageTrace.shares(target, source, damage);
        if (tally != null && damage > 0) tally.add(target.tickCount, damage, shares);
        if (!shares.isEmpty()) {
            ApoliNetwork.broadcastDamagePowers(target, new DamagePowersS2C(target.getId(), damage, false, shares));
        }
    }

    public static void onFightOver(LivingEntity target, ServerPlayer player, DamageTally tally) {
        List<DamageShare> shares = tally.shares();
        if (!shares.isEmpty()) {
            ApoliNetwork.sendDamagePowers(player, new DamagePowersS2C(target.getId(), tally.total(), true, shares));
        }
    }
}
