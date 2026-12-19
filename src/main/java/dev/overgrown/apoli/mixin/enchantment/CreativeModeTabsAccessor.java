package dev.overgrown.apoli.mixin.enchantment;

import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(CreativeModeTabs.class)
public interface CreativeModeTabsAccessor {
    @Accessor("CACHED_PARAMETERS")
    static CreativeModeTab.ItemDisplayParameters apoli$getCachedParameters() {
        throw new AssertionError();
    }

    @Invoker("buildAllTabContents")
    static void apoli$buildAllTabContents(CreativeModeTab.ItemDisplayParameters parameters) {
        throw new AssertionError();
    }
}
