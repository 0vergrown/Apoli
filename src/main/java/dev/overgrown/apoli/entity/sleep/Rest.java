package dev.overgrown.apoli.entity.sleep;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

public record Rest(Direction facing, long day, boolean night) {
    private static final long DAY_LENGTH = 24000L;

    public static final Codec<Rest> CODEC = RecordCodecBuilder.create(i -> i.group(
        Direction.CODEC.fieldOf("facing").forGetter(Rest::facing),
        Codec.LONG.fieldOf("day").forGetter(Rest::day),
        Codec.BOOL.optionalFieldOf("night", false).forGetter(Rest::night)
    ).apply(i, Rest::new));

    static Rest begin(Direction facing, Level level) {
        return new Rest(facing, today(level), !level.isDay());
    }

    boolean over(Level level) {
        return today(level) != day || night && level.isDay();
    }

    Rest advance(Level level) {
        return night || level.isDay() ? this : new Rest(facing, day, true);
    }

    private static long today(Level level) {
        return level.getDayTime() / DAY_LENGTH;
    }
}
