package dev.overgrown.apoli.condition.builtin.entity;

import net.minecraft.server.level.ServerPlayer;
import dev.overgrown.apoli.keybind.HeldKeys;
import com.mojang.serialization.MapCodec;
import dev.overgrown.apoli.condition.ConditionType;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.shared.EmptyCfg;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.entity.player.Player;

import java.util.function.Predicate;

public final class SimpleFlagConditions {
    private SimpleFlagConditions() {}

    private record FlagCondition(Predicate<Entity> check) implements ConditionType<EntityCtx, EmptyCfg> {
        @Override
        public MapCodec<EmptyCfg> codec() {
            return MapCodec.unit(EmptyCfg.INSTANCE);
        }

        @Override
        public boolean test(EmptyCfg cfg, EntityCtx ctx) {
            return check.test(ctx.entity());
        }
    }

    public static ConditionType<EntityCtx, EmptyCfg> climbing() {
        return new FlagCondition(e -> e instanceof LivingEntity le && le.onClimbable());
    }

    public static ConditionType<EntityCtx, EmptyCfg> collidedHoriz(){
        return new FlagCondition(e -> e.horizontalCollision
            || e instanceof ServerPlayer && HeldKeys.collidingHorizontally(e.getUUID()));
    }

    public static ConditionType<EntityCtx, EmptyCfg> creativeFly() {
        return new FlagCondition(e -> e instanceof Player p && p.getAbilities().flying);
    }

    public static ConditionType<EntityCtx, EmptyCfg> daytime() {
        return new FlagCondition(e -> syncedSky(e.level()).isDay());
    }

    public static ConditionType<EntityCtx, EmptyCfg> exists() {
        return new FlagCondition(e -> e != null && !e.isRemoved() && !dev.overgrown.apoli.entity.OfflinePlayers.isSnapshot(e));
    }

    public static ConditionType<EntityCtx, EmptyCfg> exposedToSky() {
        return new FlagCondition(e -> e.level().canSeeSky(e.blockPosition()));
    }

    public static ConditionType<EntityCtx, EmptyCfg> exposedToSun() {
        return new FlagCondition(e -> {
            net.minecraft.world.level.Level level = syncedSky(e.level());
            if (!level.isDay()) return false;
            net.minecraft.core.BlockPos pos =
                net.minecraft.core.BlockPos.containing(e.getX(), e.getEyeY(), e.getZ());
            if (!level.canSeeSky(pos)) return false;
            if (level.isRainingAt(pos)) return false;
            return e.getLightLevelDependentMagicValue() > 0.5f;
        });
    }

    private static long clientSkyTick = Long.MIN_VALUE;

    public static net.minecraft.world.level.Level syncedSky(net.minecraft.world.level.Level level) {
        if (level.isClientSide()) {
            long now = level.getGameTime();
            if (now != clientSkyTick) {
                clientSkyTick = now;
                level.updateSkyBrightness();
            }
        }
        return level;
    }
    public static ConditionType<EntityCtx, EmptyCfg> fallFlying() {
        return new FlagCondition(e -> e instanceof LivingEntity le && le.isFallFlying());
    }

    public static ConditionType<EntityCtx, EmptyCfg> glowing() {
        return new FlagCondition(Entity::isCurrentlyGlowing);
    }

    public static ConditionType<EntityCtx, EmptyCfg> inRain() {
        return new FlagCondition(e -> e.level().isRainingAt(e.blockPosition()));
    }

    public static ConditionType<EntityCtx, EmptyCfg> inSnow() {
        return new FlagCondition(e -> {
            net.minecraft.world.level.Level level = e.level();
            net.minecraft.core.BlockPos pos = e.blockPosition();
            return level.isRaining() && level.getBiome(pos).value().coldEnoughToSnow(pos);
        });
    }
    public static ConditionType<EntityCtx, EmptyCfg> inThunder() {
        return new FlagCondition(e -> e.level().isThundering() && e.level().isRainingAt(e.blockPosition()));
    }
    public static ConditionType<EntityCtx, EmptyCfg> onFire() {
        return new FlagCondition(Entity::isOnFire);
    }

    public static ConditionType<EntityCtx, EmptyCfg> sprinting() {
        return new FlagCondition(Entity::isSprinting);
    }

    public static ConditionType<EntityCtx, EmptyCfg> swimming() {
        return new FlagCondition(Entity::isSwimming);
    }

    public static ConditionType<EntityCtx, EmptyCfg> tamed() {
        return new FlagCondition(e -> e instanceof TamableAnimal t && t.isTame());
    }

    public static ConditionType<EntityCtx, EmptyCfg> usingEffectiveTool() {
        return new FlagCondition(e -> {
            if (!(e instanceof Player player)) return false;
            net.minecraft.world.phys.HitResult hit = player.pick(4.5, 1f, false);
            if (!(hit instanceof net.minecraft.world.phys.BlockHitResult bhr)
                || bhr.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) return false;
            return player.hasCorrectToolForDrops(player.level().getBlockState(bhr.getBlockPos()));
        });
    }

    @SuppressWarnings("unused")
    private static void keepImports(Abilities a) {}
}
