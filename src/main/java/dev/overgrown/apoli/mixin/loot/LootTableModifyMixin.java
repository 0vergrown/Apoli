package dev.overgrown.apoli.mixin.loot;

import dev.overgrown.apoli.access.KeyedLootTable;
import dev.overgrown.apoli.loot.LootStructure;
import dev.overgrown.apoli.power.builtin.ModifyLootTablePower;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

@Mixin(LootTable.class)
public abstract class LootTableModifyMixin implements KeyedLootTable {

    @Unique
    @Nullable
    private ResourceLocation apoli$key;

    @Unique
    @Nullable
    private volatile LootTable apoli$unkeyed;

    @Override
    @Nullable
    public ResourceLocation apoli$key() {
        return this.apoli$key;
    }

    @Override
    public void apoli$setKey(ResourceLocation key) {
        this.apoli$key = key;
    }

    @Override
    public LootTable apoli$unkeyed() {
        LootTable copy = this.apoli$unkeyed;
        if (copy == null) {
            copy = LootStructure.copy((LootTable) (Object) this);
            this.apoli$unkeyed = copy;
        }
        return copy;
    }

    @Inject(method = "getRandomItemsRaw(Lnet/minecraft/world/level/storage/loot/LootContext;Ljava/util/function/Consumer;)V",
        at = @At("HEAD"), cancellable = true)
    private void apoli$modifyTable(LootContext context, Consumer<ItemStack> consumer, CallbackInfo ci) {
        if (this.apoli$key == null || !ModifyLootTablePower.HELD.isHeld()) return;
        LootTable modified = ModifyLootTablePower.modify((LootTable) (Object) this, this.apoli$key, context);
        if (modified == null) return;
        modified.getRandomItemsRaw(context, consumer);
        ci.cancel();
    }
}
