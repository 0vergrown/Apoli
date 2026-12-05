package dev.overgrown.apoli.mobai.goal;

import dev.overgrown.apoli.mobai.PlayerNavigation;
import dev.overgrown.apoli.mobai.PlayerPilot;
import dev.overgrown.apoli.condition.ItemCondition;
import dev.overgrown.apoli.condition.context.ItemCtx;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;

import java.util.Optional;

/** Walks over to items lying within range (those passing the item condition) to pick them up. */
public final class AiCollectGoal extends PlayerTaskGoal {
    private final Optional<ItemCondition> condition;
    private final double range;
    private final IntOpenHashSet skip = new IntOpenHashSet();
    private ItemEntity item;
    private long since, nextLook;

    public AiCollectGoal(PlayerPilot pilot, Optional<ItemCondition> condition, double range, double speed) {
        super(pilot, speed);
        this.condition = condition;
        this.range = range;
    }

    private boolean allowed(ServerPlayer p, ItemEntity e) {
        if (skip.contains(e.getId())) return false;
        if (condition.isEmpty()) return true;
        try {
            return condition.get().test(new ItemCtx(e.getItem(), p.level(), p));
        } catch (RuntimeException ex) {
            return false;
        }
    }

    @Override
    public boolean canUse() {
        ServerPlayer p = player();
        if (p == null || now() < nextLook) return false;
        nextLook = now() + 10;
        item = nearestItem(p, p.position(), range, e -> allowed(p, e));
        return item != null;
    }

    @Override
    public boolean canContinueToUse() {
        ServerPlayer p = player();
        return p != null && item != null && item.isAlive() && room(p, item) && now() - since < 400;
    }

    @Override
    public void start() {
        since = now();
    }

    @Override
    public void tick() {
        if (item == null) return;
        fetch(item);
        PlayerNavigation nav = nav();
        if (nav != null && nav.failedAt() >= since) {
            if (skip.size() > 256) skip.clear();
            skip.add(item.getId());
            item = null;
        }
    }

    @Override
    public void stop() {
        super.stop();
        item = null;
    }
}
