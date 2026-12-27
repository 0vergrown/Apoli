package dev.overgrown.apoli.attribution;

import dev.overgrown.apoli.compat.ModCompat;
import dev.overgrown.apoli.data.AttributeModifierHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class DamageTrace implements AttributeModifierHelper.ChangeListener {
    public static final boolean ACTIVE = ModCompat.TARGET_DUMMY;

    private static final int KEPT = 8;
    private static final float NOTICEABLE = 0.005F;

    private static final DamageTrace[] RECENT = new DamageTrace[KEPT];
    private static int next;

    private final LivingEntity target;
    private final DamageSource source;
    private final Map<ResourceLocation, Double> changes = new LinkedHashMap<>(4);
    private float result;

    private DamageTrace(LivingEntity target, DamageSource source, float amount) {
        this.target = target;
        this.source = source;
        this.result = amount;
    }

    public static @Nullable DamageTrace begin(LivingEntity target, DamageSource source, float amount) {
        if (!ACTIVE) return null;
        DamageTrace trace = new DamageTrace(target, source, amount);
        RECENT[next] = trace;
        next = (next + 1) % KEPT;
        return trace;
    }

    public static void clear() {
        java.util.Arrays.fill(RECENT, null);
    }

    @Override
    public void changed(AttributeModifierHelper.Owned owned, double before, double after) {
        if (owned.power() != null) changes.merge(owned.power(), after - before, Double::sum);
    }

    public void settle(float amount) {
        result = amount;
    }

    public static List<DamageShare> shares(LivingEntity target, @Nullable DamageSource source, float shown) {
        ResourceLocation cause = PowerCause.powerId();
        DamageTrace trace = source == null ? null : find(target, source);
        if (cause == null && (trace == null || trace.changes.isEmpty())) return List.of();

        List<DamageShare> shares = new ArrayList<>();
        float own = shown;
        if (trace != null && trace.result > 0) {
            float kept = shown / trace.result;
            for (Map.Entry<ResourceLocation, Double> change : trace.changes.entrySet()) {
                float amount = (float) (change.getValue() * kept);
                own -= amount;
                if (Math.abs(amount) >= NOTICEABLE) shares.add(new DamageShare(change.getKey(), amount, false));
            }
        }
        if (cause != null) shares.add(0, new DamageShare(cause, own, true));
        return shares;
    }

    private static @Nullable DamageTrace find(LivingEntity target, DamageSource source) {
        for (int i = 1; i <= KEPT; i++) {
            DamageTrace trace = RECENT[Math.floorMod(next - i, KEPT)];
            if (trace == null) return null;
            if (trace.target == target && trace.source == source) return trace;
        }
        return null;
    }
}
