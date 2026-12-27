package dev.overgrown.apoli.compat.dummy;

import dev.overgrown.apoli.attribution.DamageShare;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class DamageTally {
    private static final int FIGHT_TICKS = 300;

    private final Map<ResourceLocation, Float> dealt = new LinkedHashMap<>();
    private final Map<ResourceLocation, Float> changed = new LinkedHashMap<>();
    private float total;
    private int lastHit;

    public void add(int tick, float damage, List<DamageShare> shares) {
        if (tick - lastHit > FIGHT_TICKS) {
            dealt.clear();
            changed.clear();
            total = 0;
        }
        lastHit = tick;
        total += damage;
        for (DamageShare share : shares) {
            (share.dealt() ? dealt : changed).merge(share.power(), share.amount(), Float::sum);
        }
    }

    public float total() {
        return total;
    }

    public List<DamageShare> shares() {
        List<DamageShare> out = new ArrayList<>(dealt.size() + changed.size());
        dealt.forEach((power, amount) -> out.add(new DamageShare(power, amount, true)));
        changed.forEach((power, amount) -> out.add(new DamageShare(power, amount, false)));
        out.sort(Comparator.comparingDouble((DamageShare share) -> -Math.abs(share.amount())));
        return out;
    }
}
