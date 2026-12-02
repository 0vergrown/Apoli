package dev.overgrown.apoli.condition.builtin.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.condition.ConditionType;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.Comparison;
import dev.overgrown.apoli.data.TimeZoneData;

import java.util.Calendar;
import java.util.Optional;
import java.util.TimeZone;

public class RealTimeCondition implements ConditionType<EntityCtx, RealTimeCondition.Cfg> {
    public record Cfg(Comparison comparison, float compareTo, String time, Optional<TimeZone> timezone) {}

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
                Comparison.CODEC.fieldOf("comparison").forGetter(Cfg::comparison),
                Codec.FLOAT.fieldOf("compare_to").forGetter(Cfg::compareTo),
                Codec.STRING.fieldOf("time").forGetter(Cfg::time),
                TimeZoneData.TIME_ZONE.optionalFieldOf("timezone").forGetter(Cfg::timezone)
        ).apply(i, Cfg::new));
    }

    @Override
    public boolean test(Cfg cfg, EntityCtx entityCtx) {
        if (cfg.timezone.isEmpty()) {
            return switch (cfg.time) {
                case "hour", "Hour" ->
                        cfg.comparison.compare(Calendar.getInstance().get(Calendar.HOUR_OF_DAY), cfg.compareTo);
                case "day", "Day" ->
                        cfg.comparison.compare(Calendar.getInstance().get(Calendar.DAY_OF_MONTH), cfg.compareTo);
                case "month", "Month" ->
                        cfg.comparison.compare(Calendar.getInstance().get(Calendar.MONTH), cfg.compareTo);
                case "year", "Year" ->
                        cfg.comparison.compare(Calendar.getInstance().get(Calendar.YEAR), cfg.compareTo);
                case "minute", "Minute" ->
                        cfg.comparison.compare(Calendar.getInstance().get(Calendar.MINUTE), cfg.compareTo);
                case "second", "Second" ->
                        cfg.comparison.compare(Calendar.getInstance().get(Calendar.SECOND), cfg.compareTo);
                case "millisecond", "Millisecond" ->
                        cfg.comparison.compare(Calendar.getInstance().get(Calendar.MILLISECOND), cfg.compareTo);
                default -> false;
            };
        } else {
            TimeZone tz = cfg.timezone.get();
            Calendar cal = Calendar.getInstance(tz);
            int time = cal.get(Calendar.HOUR_OF_DAY);

            switch (cfg.time) {
                case "hour", "Hour" ->
                        time = cal.get(Calendar.HOUR_OF_DAY);
                case "day", "Day" ->
                        time = cal.get(Calendar.DAY_OF_MONTH);
                case "month", "Month" ->
                        time = cal.get(Calendar.MONTH);
                case "year", "Year" ->
                        time = cal.get(Calendar.YEAR);
                case "minute", "Minute" ->
                        time = cal.get(Calendar.MINUTE);
                case "second", "Second" ->
                        time = cal.get(Calendar.SECOND);
                case "millisecond", "Millisecond" ->
                        time = cal.get(Calendar.MILLISECOND);
            };

            return cfg.comparison.compare(time, cfg.compareTo);
        }
    }
}