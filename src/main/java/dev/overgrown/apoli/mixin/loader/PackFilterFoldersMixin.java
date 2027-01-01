package dev.overgrown.apoli.mixin.loader;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.overgrown.apoli.loader.BothFoldersFilter;
import dev.overgrown.apoli.loader.PackFolders;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.packs.resources.ResourceFilterSection;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MultiPackResourceManager.class)
public abstract class PackFilterFoldersMixin {
    @ModifyReturnValue(method = "getPackFilterSection", at = @At("RETURN"))
    private @Nullable ResourceFilterSection apoli$filterBothFolders(@Nullable ResourceFilterSection filter, PackResources pack) {
        return filter != null && PackFolders.readsBoth(pack) ? new BothFoldersFilter(filter) : filter;
    }
}
