package dev.overgrown.apoli.mixin.enchantment;

import dev.overgrown.apoli.enchantment.EnchantmentData;
import dev.overgrown.apoli.enchantment.EnchantmentDataAccess;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.enchantment.Enchantment;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(Enchantment.class)
public abstract class EnchantmentDataMixin implements EnchantmentDataAccess {
    @Shadow
    @Final
    @Mutable
    private EquipmentSlot[] slots;

    @Unique
    private volatile EnchantmentData apoli$data;

    @Unique
    private EquipmentSlot[] apoli$javaSlots;

    @Override
    @Nullable
    public EnchantmentData apoli$data() {
        return this.apoli$data;
    }

    @Override
    public void apoli$setData(@Nullable EnchantmentData data) {
        if (data != null) {
            if (this.apoli$data == null) this.apoli$javaSlots = this.slots;
            this.slots = data.slots();
        } else if (this.apoli$data != null) {
            this.slots = this.apoli$javaSlots;
            this.apoli$javaSlots = null;
        }
        this.apoli$data = data;
    }
}
