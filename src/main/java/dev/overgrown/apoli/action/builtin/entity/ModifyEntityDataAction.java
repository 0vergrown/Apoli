package dev.overgrown.apoli.action.builtin.entity;

import com.mojang.datafixers.util.Either;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.TextComponent;
import dev.overgrown.apoli.entity.EntityVariants;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;

import java.util.Optional;

public final class ModifyEntityDataAction implements ActionType<EntityCtx, ModifyEntityDataAction.Cfg> {
    public record Cfg(DataKey data, Optional<Either<Scalar, Component>> value) {}

    public record Scalar(boolean bool, double number) {
        static final Codec<Scalar> CODEC = new Codec<>() {
            @Override
            public <T> DataResult<Pair<Scalar, T>> decode(DynamicOps<T> ops, T input) {
                DataResult<Number> number = ops.getNumberValue(input);
                DataResult<Boolean> bool = ops.getBooleanValue(input);
                if (number.result().isEmpty() && bool.result().isEmpty()) {
                    return DataResult.error(() -> "Not a boolean or a number: " + input);
                }
                double n = number.result().map(Number::doubleValue).orElse(bool.result().orElse(false) ? 1.0 : 0.0);
                boolean b = bool.result().orElse(n != 0.0);
                return DataResult.success(Pair.of(new Scalar(b, n), ops.empty()));
            }

            @Override
            public <T> DataResult<T> encode(Scalar scalar, DynamicOps<T> ops, T prefix) {
                boolean flag = scalar.number == (scalar.bool ? 1.0 : 0.0);
                return DataResult.success(flag ? ops.createBoolean(scalar.bool) : ops.createDouble(scalar.number));
            }
        };
    }

    public enum DataKey implements StringRepresentable {
        NO_GRAVITY("no_gravity"),
        INVULNERABLE("invulnerable"),
        SILENT("silent"),
        GLOWING("glowing"),
        INVISIBLE("invisible"),
        CUSTOM_NAME_VISIBLE("custom_name_visible"),
        NO_AI("no_ai"),
        FALL_DISTANCE("fall_distance"),
        AIR("air"),
        FIRE_TICKS("fire_ticks"),
        CUSTOM_NAME("custom_name"),
        VARIANT("variant"),
        COLOR("color");

        public static final Codec<DataKey> CODEC = StringRepresentable.fromEnum(DataKey::values);

        private final String name;

        DataKey(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    private static final Codec<Either<Scalar, Component>> VALUE_CODEC = Codec.either(Scalar.CODEC, TextComponent.CODEC);

    public static final MapCodec<Cfg> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        DataKey.CODEC.fieldOf("data").forGetter(Cfg::data),
        VALUE_CODEC.optionalFieldOf("value").forGetter(Cfg::value)
    ).apply(i, Cfg::new));

    @Override
    public MapCodec<Cfg> codec() {
        return CODEC;
    }

    @Override
    public void run(Cfg cfg, EntityCtx ctx) {
        Entity entity = ctx.raw();
        if (entity == null) return;
        apply(cfg, entity);
    }

    public static void apply(Cfg cfg, Entity entity) {
        Scalar scalar = cfg.value.isPresent() ? cfg.value.get().left().orElse(null) : null;
        Component text = cfg.value.isPresent() ? cfg.value.get().right().orElse(null) : null;
        Boolean flag = scalar != null ? Boolean.valueOf(scalar.bool) : text != null ? flag(text.getString()) : null;
        switch (cfg.data) {
            case NO_GRAVITY -> entity.setNoGravity(flag != null ? flag : !entity.isNoGravity());
            case INVULNERABLE -> entity.setInvulnerable(flag != null ? flag : !entity.isInvulnerable());
            case SILENT -> entity.setSilent(flag != null ? flag : !entity.isSilent());
            case GLOWING -> entity.setGlowingTag(flag != null ? flag : !entity.hasGlowingTag());
            case INVISIBLE -> entity.setInvisible(flag != null ? flag : !entity.isInvisible());
            case CUSTOM_NAME_VISIBLE -> entity.setCustomNameVisible(flag != null ? flag : !entity.isCustomNameVisible());
            case NO_AI -> {
                if (entity instanceof Mob mob) mob.setNoAi(flag != null ? flag : !mob.isNoAi());
            }
            case FALL_DISTANCE -> {
                if (scalar != null) entity.fallDistance = (float) scalar.number;
            }
            case AIR -> {
                if (scalar != null) entity.setAirSupply((int) scalar.number);
            }
            case FIRE_TICKS -> {
                if (scalar != null) entity.setRemainingFireTicks((int) scalar.number);
            }
            case CUSTOM_NAME -> entity.setCustomName(text);
            case VARIANT -> {
                if (text != null) EntityVariants.setVariant(entity, text.getString());
            }
            case COLOR -> {
                if (text != null) EntityVariants.setColor(entity, text.getString());
            }
        }
    }

    private static Boolean flag(String text) {
        if (text.equalsIgnoreCase("true")) return Boolean.TRUE;
        if (text.equalsIgnoreCase("false")) return Boolean.FALSE;
        return null;
    }
}
