package dev.overgrown.apoli.mixin.enchantment;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;

@Mixin(CrossbowItem.class)
public interface CrossbowItemInvoker {
    @Invoker("getChargedProjectiles")
    static List<ItemStack> apoli$getChargedProjectiles(ItemStack crossbow) {
        throw new AssertionError();
    }

    @Invoker("getRandomShotPitch")
    static float apoli$getRandomShotPitch(boolean high, RandomSource random) {
        throw new AssertionError();
    }

    @Invoker("shootProjectile")
    static void apoli$shootProjectile(Level level, LivingEntity shooter, InteractionHand hand, ItemStack crossbow, ItemStack ammo,
                                     float pitch, boolean creative, float power, float inaccuracy, float angle) {
        throw new AssertionError();
    }

    @Invoker("onCrossbowShot")
    static void apoli$onCrossbowShot(Level level, LivingEntity shooter, ItemStack crossbow) {
        throw new AssertionError();
    }
}
