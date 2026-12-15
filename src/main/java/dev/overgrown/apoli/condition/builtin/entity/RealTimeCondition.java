package dev.overgrown.apoli.condition.builtin.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.condition.ConditionType;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.Comparison;
import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.Nullable;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.zone.ZoneOffsetTransition;
import java.time.zone.ZoneRules;
import java.util.Optional;

public final class RealTimeCondition implements ConditionType<EntityCtx, RealTimeCondition.Cfg> {
    private static final long SECOND = 1000L;
    private static final long MINUTE = 60L * SECOND;
    private static final long HOUR = 60L * MINUTE;
    private static final long DAY = 24L * HOUR;

    public enum Unit implements StringRepresentable {
        MILLISECOND("millisecond"),
        SECOND("second"),
        MINUTE("minute"),
        HOUR("hour"),
        DAY("day"),
        MONTH("month"),
        YEAR("year");

        private static final Unit[] VALUES = values();
        public static final Codec<Unit> CODEC = Codec.STRING.comapFlatMap(Unit::read, Unit::getSerializedName);
        private final String name;
        private final String capitalized;

        Unit(String name) {
            this.name = name;
            this.capitalized = Character.toUpperCase(name.charAt(0)) + name.substring(1);
        }

        @Override
        public String getSerializedName() {
            return name;
        }

        private static DataResult<Unit> read(String raw) {
            for (Unit unit : VALUES) {
                if (unit.name.equals(raw) || unit.capitalized.equals(raw)) return DataResult.success(unit);
            }
            return DataResult.error(() -> "Unknown time \"" + raw
                + "\". Use millisecond, second, minute, hour, day, month or year.");
        }
    }

    private static final Codec<ZoneId> ZONE = Codec.STRING.comapFlatMap(RealTimeCondition::zone, ZoneId::getId);

    private static DataResult<ZoneId> zone(String id) {
        try {
            return DataResult.success(ZoneId.of(id, ZoneId.SHORT_IDS));
        } catch (DateTimeException e) {
            return DataResult.error(() -> "Unknown time zone \"" + id + "\": " + e.getMessage());
        }
    }

    public record Cfg(Comparison comparison, float compareTo, Unit time, Optional<ZoneId> timezone, Clock clock) {
        static Cfg of(Comparison comparison, float compareTo, Unit time, Optional<ZoneId> timezone) {
            return new Cfg(comparison, compareTo, time, timezone, new Clock(timezone.orElse(null)));
        }
    }

    private static final MapCodec<Cfg> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        Comparison.CODEC.fieldOf("comparison").forGetter(Cfg::comparison),
        Codec.FLOAT.fieldOf("compare_to").forGetter(Cfg::compareTo),
        Unit.CODEC.fieldOf("time").forGetter(Cfg::time),
        LoggedOptionalField.strict("timezone", ZONE).forGetter(Cfg::timezone)
    ).apply(i, Cfg::of));

    @Override
    public MapCodec<Cfg> codec() {
        return CODEC;
    }

    @Override
    public boolean test(Cfg cfg, EntityCtx ctx) {
        return cfg.comparison.compare(cfg.clock.read(cfg.time, System.currentTimeMillis()), cfg.compareTo);
    }

    public static final class Clock {
        private final @Nullable ZoneId zone;
        private volatile Window window = Window.NONE;
        private volatile Date date = Date.NONE;

        Clock(@Nullable ZoneId zone) {
            this.zone = zone;
        }

        long read(Unit unit, long now) {
            Window current = window;
            if (now < current.from || now >= current.until) window = current = Window.at(zone != null ? zone : ZoneId.systemDefault(), now);
            long local = now + current.offset;
            return switch (unit) {
                case MILLISECOND -> Math.floorMod(local, RealTimeCondition.SECOND);
                case SECOND -> Math.floorMod(Math.floorDiv(local, RealTimeCondition.SECOND), 60L);
                case MINUTE -> Math.floorMod(Math.floorDiv(local, RealTimeCondition.MINUTE), 60L);
                case HOUR -> Math.floorMod(Math.floorDiv(local, RealTimeCondition.HOUR), 24L);
                case DAY -> date(local).day;
                case MONTH -> date(local).month;
                case YEAR -> date(local).year;
            };
        }

        private Date date(long local) {
            long epochDay = Math.floorDiv(local, RealTimeCondition.DAY);
            Date current = date;
            if (current.epochDay != epochDay) date = current = Date.of(epochDay);
            return current;
        }
    }

    private record Window(long from, long until, long offset) {
        static final Window NONE = new Window(Long.MAX_VALUE, Long.MIN_VALUE, 0L);

        static Window at(ZoneId zone, long now) {
            ZoneRules rules = zone.getRules();
            Instant instant = Instant.ofEpochMilli(now);
            ZoneOffsetTransition previous = rules.previousTransition(instant);
            ZoneOffsetTransition next = rules.nextTransition(instant);
            return new Window(previous == null ? Long.MIN_VALUE : previous.getInstant().toEpochMilli(),
                next == null ? Long.MAX_VALUE : next.getInstant().toEpochMilli(),
                rules.getOffset(instant).getTotalSeconds() * RealTimeCondition.SECOND);
        }
    }

    private record Date(long epochDay, int day, int month, int year) {
        static final Date NONE = new Date(Long.MIN_VALUE, 0, 0, 0);

        static Date of(long epochDay) {
            LocalDate date = LocalDate.ofEpochDay(epochDay);
            return new Date(epochDay, date.getDayOfMonth(), date.getMonthValue(), date.getYear());
        }
    }
}
