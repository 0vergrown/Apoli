package dev.overgrown.apoli.mixin.brewing;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.overgrown.apoli.brewing.BrewingFuel;
import dev.overgrown.apoli.brewing.BrewingFuels;
import dev.overgrown.apoli.brewing.BrewingRecipes;
import dev.overgrown.apoli.brewing.BrewingStandTimes;
import dev.overgrown.apoli.brewing.ScaledBrewingData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.Containers;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BrewingStandBlockEntity.class)
public abstract class BrewingStandBlockEntityMixin extends BaseContainerBlockEntity implements BrewingStandTimes {
    @Shadow int brewTime;
    @Shadow int fuel;
    @Shadow private Item ingredient;

    @Unique private int apoli$totalBrewTime = ScaledBrewingData.VANILLA_BREW_TIME;
    @Unique private int apoli$totalFuel = ScaledBrewingData.VANILLA_FUEL;
    @Unique private float apoli$speedMultiplier = 1.0F;

    protected BrewingStandBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public int apoli$totalBrewTime() {
        return apoli$totalBrewTime;
    }

    @Override
    public int apoli$totalFuel() {
        return apoli$totalFuel;
    }

    @Override
    public float apoli$speedMultiplier() {
        return apoli$speedMultiplier;
    }

    @Override
    public void apoli$setFuelTotals(int totalFuel, float speedMultiplier) {
        apoli$totalFuel = totalFuel;
        apoli$speedMultiplier = speedMultiplier;
    }

    @Override
    public void apoli$setTotalBrewTime(int totalBrewTime) {
        apoli$totalBrewTime = totalBrewTime;
    }

    @WrapOperation(method = "serverTick", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/ItemStack;is(Lnet/minecraft/world/item/Item;)Z", ordinal = 0))
    private static boolean apoli$isBrewingFuel(ItemStack stack, Item item, Operation<Boolean> original) {
        return BrewingFuels.acceptsFuel(stack, original.call(stack, item));
    }

    @ModifyExpressionValue(method = "serverTick", at = @At(value = "CONSTANT", args = "intValue=20"))
    private static int apoli$fuelUses(int original, @Local(argsOnly = true) BrewingStandBlockEntity entity,
                                      @Local(ordinal = 0) ItemStack fuelStack) {
        BrewingFuel brewingFuel = BrewingFuels.of(fuelStack);
        int uses = brewingFuel != null ? brewingFuel.resolveUses() : original;
        ((BrewingStandTimes) entity).apoli$setFuelTotals(uses, brewingFuel != null ? brewingFuel.resolveSpeedMultiplier() : 1.0F);
        return uses;
    }

    @WrapOperation(method = "serverTick", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/ItemStack;shrink(I)V", ordinal = 0))
    private static void apoli$fuelRemainder(ItemStack fuelStack, int amount, Operation<Void> original,
                                            @Local(argsOnly = true) Level level, @Local(argsOnly = true) BlockPos pos,
                                            @Local(argsOnly = true) BrewingStandBlockEntity entity) {
        Item item = fuelStack.getItem();
        original.call(fuelStack, amount);
        if (!item.hasCraftingRemainingItem()) return;
        ItemStack remainder = new ItemStack(item.getCraftingRemainingItem());
        if (fuelStack.isEmpty()) {
            entity.setItem(4, remainder);
        } else {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), remainder);
        }
    }

    @ModifyExpressionValue(method = "serverTick", at = @At(value = "CONSTANT", args = "intValue=400"))
    private static int apoli$brewTime(int original, @Local(argsOnly = true) BrewingStandBlockEntity entity) {
        BrewingStandTimes times = (BrewingStandTimes) entity;
        float speed = times.apoli$speedMultiplier() > 0.0F ? times.apoli$speedMultiplier() : 1.0F;
        int time = Math.max(1, (int) Math.ceil(original / speed));
        times.apoli$setTotalBrewTime(time);
        return time;
    }

    @ModifyArg(method = "createMenu", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/inventory/BrewingStandMenu;<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/Container;Lnet/minecraft/world/inventory/ContainerData;)V"),
        index = 3)
    private ContainerData apoli$scaledData(ContainerData data) {
        return new ScaledBrewingData(this, data);
    }

    @ModifyReturnValue(method = "canPlaceItem", at = @At("RETURN"))
    private boolean apoli$canPlace(boolean original, @Local(argsOnly = true) int slot, @Local(argsOnly = true) ItemStack stack) {
        if (slot == 4) return BrewingFuels.acceptsFuel(stack, original);
        if (slot < 3 && !original) return BrewingRecipes.isPotionInput(stack) && getItem(slot).isEmpty();
        return original;
    }

    @Inject(method = "loadAdditional", at = @At("TAIL"))
    private void apoli$loadTimes(CompoundTag tag, HolderLookup.Provider provider, CallbackInfo ci) {
        brewTime = tag.getInt("BrewTime");
        fuel = tag.getInt("Fuel");
        if (brewTime > 0) ingredient = getItem(3).getItem();
        apoli$totalBrewTime = tag.contains("total_brew_time", Tag.TAG_ANY_NUMERIC) ? tag.getInt("total_brew_time") : ScaledBrewingData.VANILLA_BREW_TIME;
        apoli$totalFuel = tag.contains("total_fuel", Tag.TAG_ANY_NUMERIC) ? tag.getInt("total_fuel") : ScaledBrewingData.VANILLA_FUEL;
        apoli$speedMultiplier = tag.contains("speed_multiplier", Tag.TAG_ANY_NUMERIC) ? tag.getFloat("speed_multiplier") : 1.0F;
    }

    @Inject(method = "saveAdditional", at = @At("TAIL"))
    private void apoli$saveTimes(CompoundTag tag, HolderLookup.Provider provider, CallbackInfo ci) {
        tag.putInt("BrewTime", brewTime);
        tag.putInt("total_brew_time", apoli$totalBrewTime);
        tag.putInt("Fuel", fuel);
        tag.putInt("total_fuel", apoli$totalFuel);
        tag.putFloat("speed_multiplier", apoli$speedMultiplier);
    }
}
