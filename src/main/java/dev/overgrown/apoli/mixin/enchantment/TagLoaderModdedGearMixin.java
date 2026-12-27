package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.overgrown.apoli.enchantment.ModdedGearTags;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagLoader;
import net.minecraft.tags.TagManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;
import java.util.Map;

@Mixin(TagLoader.class)
public abstract class TagLoaderModdedGearMixin {
    @Shadow
    @Final
    private String directory;

    @ModifyReturnValue(method = "load", at = @At("RETURN"))
    private Map<ResourceLocation, List<TagLoader.EntryWithSource>> apoli$moddedGear(
        Map<ResourceLocation, List<TagLoader.EntryWithSource>> tags) {
        if (directory.equals(TagManager.getTagDir(Registries.ITEM))) ModdedGearTags.add(tags);
        return tags;
    }
}
