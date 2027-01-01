package dev.overgrown.apoli.answer;

import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.power.ApoliPowers;
import dev.overgrown.apoli.power.Power;
import dev.overgrown.apoli.power.PowerType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

public final class Question {
    @FunctionalInterface
    public interface Asker {
        double ask(EntityCtx ctx);
    }

    @FunctionalInterface
    public interface Lookup {
        double find(Entity entity, Question question);
    }

    private static final AtomicLong NEXT = new AtomicLong();
    private static volatile Lookup clientLookup = (entity, question) -> Double.NaN;

    private final long id;
    private final KnownBy knownBy;
    private final List<ResourceLocation> resources;
    private final boolean costly;
    private final @Nullable Asker asker;
    private volatile boolean partOfAnother;

    Question(long id, KnownBy knownBy, List<ResourceLocation> resources, boolean costly, @Nullable Asker asker) {
        this.id = id;
        this.knownBy = knownBy;
        this.resources = resources;
        this.costly = costly;
        this.asker = asker;
    }

    static long nextId() {
        return NEXT.incrementAndGet();
    }

    public static void setClientLookup(Lookup lookup) {
        clientLookup = lookup;
    }

    public static double find(Entity entity, Question question) {
        return clientLookup.find(entity, question);
    }

    public long id() {
        return id;
    }

    public KnownBy knownBy() {
        return knownBy;
    }

    public List<ResourceLocation> resources() {
        return resources;
    }

    public boolean costly() {
        return costly;
    }

    void joinAnother() {
        partOfAnother = true;
    }

    public boolean needed() {
        if (partOfAnother || asker == null) return false;
        if (knownBy != KnownBy.EVERYONE) return true;
        for (int i = 0; i < resources.size(); i++) {
            if (staysWithHolder(resources.get(i))) return true;
        }
        return false;
    }

    private static boolean staysWithHolder(ResourceLocation powerId) {
        Power power = ApoliPowers.get(powerId);
        PowerType<?> type = power == null ? null : power.type();
        return type != null && (type.mirrorsCooldown() || type.syncsAuxNbt());
    }

    public double ask(EntityCtx ctx) {
        return asker == null ? Double.NaN : asker.ask(ctx);
    }
}
