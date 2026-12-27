package dev.overgrown.apoli.action.builtin.entity;

import com.google.common.hash.Hashing;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.ApoliNetwork;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.condition.EntityCondition;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.Expression;
import dev.overgrown.apoli.data.TextBar;
import dev.overgrown.apoli.data.TextComponent;
import dev.overgrown.apoli.network.payload.TextDisplayS2C;
import dev.overgrown.apoli.strings.StrFill;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class TextAction implements ActionType<EntityCtx, TextAction.Cfg> {
    private static final int MAX_TEXTS = 256;
    private static final int SWEEP_SIZE = 32;
    private static final Expression ZERO = Expression.constant(0.0);

    public record Segment(Component text, Optional<EntityCondition> condition) {}

    private static final Codec<Segment> SEGMENT_CODEC = RecordCodecBuilder.create(i -> i.group(
        TextComponent.CODEC.fieldOf("text").forGetter(Segment::text),
        dev.overgrown.apoli.codec.LoggedOptionalField.strict("condition", EntityCondition.CODEC).forGetter(Segment::condition)
    ).apply(i, Segment::new));

    private static final Codec<List<Segment>> TEXT_CODEC = Codec.either(
        SEGMENT_CODEC.listOf(),
        TextComponent.CODEC.xmap(
            c -> new Segment(c, Optional.empty()),
            Segment::text)
    ).xmap(
        either -> either.map(java.util.function.Function.identity(), List::of),
        list -> com.mojang.datafixers.util.Either.left(list)
    );

    public record Cfg(
        TextBar bar,
        List<Segment> text,
        Expression x,
        Expression y,
        Expression z,
        int fadeIn,
        int duration,
        int fadeOut,
        long place
    ) {
        private Cfg(TextBar bar, List<Segment> text, Expression x, Expression y, Expression z,
                    int fadeIn, int duration, int fadeOut) {
            this(bar, text, x, y, z, fadeIn, duration, fadeOut, placeOf(bar, x, y, z));
        }

        private static long placeOf(TextBar bar, Expression x, Expression y, Expression z) {
            if (x.equals(ZERO) && y.equals(ZERO) && z.equals(ZERO)) return bar.ordinal();
            String written = bar.getSerializedName() + '|' + x.source() + '|' + y.source() + '|' + z.source();
            return Hashing.murmur3_128().hashUnencodedChars(written).asLong() | Long.MIN_VALUE;
        }
    }

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            TextBar.CODEC.optionalFieldOf("bar", TextBar.ACTIONBAR).forGetter(Cfg::bar),
            TEXT_CODEC.fieldOf("text").forGetter(Cfg::text),
            Expression.INT_OR_EXPR.optionalFieldOf("x", ZERO).forGetter(Cfg::x),
            Expression.INT_OR_EXPR.optionalFieldOf("y", ZERO).forGetter(Cfg::y),
            Expression.INT_OR_EXPR.optionalFieldOf("z", ZERO).forGetter(Cfg::z),
            Codec.INT.optionalFieldOf("fadein", 10).forGetter(Cfg::fadeIn),
            Codec.INT.optionalFieldOf("duration", 70).forGetter(Cfg::duration),
            Codec.INT.optionalFieldOf("fadeout", 20).forGetter(Cfg::fadeOut)
        ).apply(i, Cfg::new));
    }

    private static final class Shown {
        Component text;
        int x, y, z;
        int fadeIn, stay, fadeOut;
        long refreshAt;
        long goneAt;

        boolean matches(Component text, int x, int y, int z, Cfg cfg) {
            return this.x == x && this.y == y && this.z == z
                && this.fadeIn == cfg.fadeIn && this.stay == cfg.duration && this.fadeOut == cfg.fadeOut
                && text.equals(this.text);
        }
    }

    private static final Map<UUID, Long2ObjectOpenHashMap<Shown>> SHOWN = new ConcurrentHashMap<>();

    @Override
    public void run(Cfg cfg, EntityCtx ctx) {
        if (!(ctx.raw() instanceof ServerPlayer player)) return;
        Component text = compose(cfg, ctx);
        int x = offset(cfg.x, player);
        int y = offset(cfg.y, player);
        int z = offset(cfg.z, player);

        Long2ObjectOpenHashMap<Shown> texts = SHOWN.computeIfAbsent(player.getUUID(), id -> new Long2ObjectOpenHashMap<>());
        Shown shown = texts.get(cfg.place);
        long now = player.level().getGameTime();
        if (shown != null && now < shown.refreshAt && shown.matches(text, x, y, z, cfg)) return;

        if (text.getString().isEmpty()) {
            if (shown == null) return;
            texts.remove(cfg.place);
            send(player, cfg, text, x, y, z);
            return;
        }
        if (shown == null) {
            shown = new Shown();
            if (!admit(texts, now)) return;
            texts.put(cfg.place, shown);
        }
        boolean permanent = cfg.duration < 0;
        shown.text = text;
        shown.x = x;
        shown.y = y;
        shown.z = z;
        shown.fadeIn = cfg.fadeIn;
        shown.stay = cfg.duration;
        shown.fadeOut = cfg.fadeOut;
        shown.refreshAt = permanent ? Long.MAX_VALUE : now + Math.max(1, cfg.duration / 2);
        shown.goneAt = permanent ? Long.MAX_VALUE : now + Math.max(0, cfg.fadeIn) + cfg.duration + Math.max(0, cfg.fadeOut);
        send(player, cfg, text, x, y, z);
    }

    private static boolean admit(Long2ObjectOpenHashMap<Shown> texts, long now) {
        if (texts.size() < SWEEP_SIZE) return true;
        texts.values().removeIf(shown -> shown.goneAt < now);
        if (texts.size() < MAX_TEXTS) return true;
        Apoli.LOGGER.warn("[Apoli] apoli:text already shows {} texts to one player, so a new one was skipped", MAX_TEXTS);
        return false;
    }

    private static int offset(Expression expression, Entity entity) {
        return Mth.clamp(expression.evalInt(entity), Short.MIN_VALUE, Short.MAX_VALUE);
    }

    private static Component compose(Cfg cfg, EntityCtx ctx) {
        if (cfg.text.size() == 1) {
            Segment only = cfg.text.get(0);
            return visible(only, ctx) ? StrFill.component(only.text(), ctx.raw()) : Component.empty();
        }
        MutableComponent out = Component.empty();
        for (int i = 0; i < cfg.text.size(); i++) {
            Segment segment = cfg.text.get(i);
            if (visible(segment, ctx)) out.append(segment.text());
        }
        return StrFill.component(out, ctx.raw());
    }

    private static boolean visible(Segment segment, EntityCtx ctx) {
        return segment.condition().isEmpty() || segment.condition().get().test(ctx);
    }

    private static void send(ServerPlayer player, Cfg cfg, Component text, int x, int y, int z) {
        ApoliNetwork.sendTextDisplay(player, new TextDisplayS2C(cfg.place, cfg.bar, x, y, z, text,
            cfg.fadeIn, cfg.duration, cfg.fadeOut));
    }

    public static void onPlayerLeave(UUID player) {
        SHOWN.remove(player);
    }
}
