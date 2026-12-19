package dev.overgrown.apoli.data;

import com.mojang.serialization.Codec;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.Level;

public enum CelestialBody implements StringRepresentable {
    SUN("sun", 1.0F),
    MOON("moon", -1.0F);

    public static final Codec<CelestialBody> CODEC = StringRepresentable.fromEnum(CelestialBody::values);

    private final String name;
    private final float sign;

    CelestialBody(String name, float sign) {
        this.name = name;
        this.sign = sign;
    }

    public float directionX(Level level) {
        return -sign * Mth.sin(level.getSunAngle(1.0F));
    }

    public float directionY(Level level) {
        return sign * Mth.cos(level.getSunAngle(1.0F));
    }

    public static float yRot(float directionX) {
        return directionX < 0.0F ? 90.0F : directionX > 0.0F ? -90.0F : 0.0F;
    }

    public static float xRot(float directionX, float directionY) {
        return (float) -Math.toDegrees(Math.atan2(directionY, Math.abs(directionX)));
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
