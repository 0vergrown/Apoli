package dev.overgrown.apoli.enchantment;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.mixin.enchantment.PlayerImpulseAccessor;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.EnchantedItemInUse;
import net.minecraft.world.item.enchantment.LevelBasedValue;
import net.minecraft.world.item.enchantment.effects.EnchantmentEntityEffect;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3d;

public record ApplyEntityImpulse(Vec3 direction, Vec3 coordinateScale, LevelBasedValue magnitude) implements EnchantmentEntityEffect {
    public static final MapCodec<ApplyEntityImpulse> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        Vec3.CODEC.fieldOf("direction").forGetter(ApplyEntityImpulse::direction),
        Vec3.CODEC.fieldOf("coordinate_scale").forGetter(ApplyEntityImpulse::coordinateScale),
        LevelBasedValue.CODEC.fieldOf("magnitude").forGetter(ApplyEntityImpulse::magnitude)
    ).apply(i, ApplyEntityImpulse::new));

    private static final int POST_IMPULSE_GRACE_TICKS = 10;

    @Override
    public void apply(ServerLevel level, int enchantmentLevel, EnchantedItemInUse item, Entity entity, Vec3 position) {
        Quaternionf look = new Quaternionf().rotationY(-entity.getYRot() * Mth.DEG_TO_RAD).rotateX(entity.getXRot() * Mth.DEG_TO_RAD);
        Vector3d impulse = look.transform(direction.x, direction.y, direction.z, new Vector3d())
            .mul(coordinateScale.x, coordinateScale.y, coordinateScale.z)
            .mul(magnitude.calculate(enchantmentLevel));
        entity.addDeltaMovement(new Vec3(impulse.x, impulse.y, impulse.z));
        if (entity instanceof ServerPlayer player) {
            player.connection.send(new ClientboundSetEntityMotionPacket(entity));
            entity.hurtMarked = false;
        } else {
            entity.hurtMarked = true;
        }
        if (entity instanceof Player player) {
            PlayerImpulseAccessor access = (PlayerImpulseAccessor) player;
            access.apoli$setImpulseGraceTime(Math.max(access.apoli$getImpulseGraceTime(), POST_IMPULSE_GRACE_TICKS));
        }
    }

    @Override
    public MapCodec<ApplyEntityImpulse> codec() {
        return CODEC;
    }
}
