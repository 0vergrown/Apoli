package dev.overgrown.apoli.mixin.packassets;

import com.google.common.collect.ImmutableMap;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.overgrown.apoli.packassets.client.ClientModTextures;
import dev.overgrown.apoli.packassets.client.ClientPackAssets;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;

@Mixin(PackRepository.class)
public abstract class PackRepositoryAssetsMixin {
    @ModifyReturnValue(method = "discoverAvailable", at = @At("RETURN"))
    private Map<String, Pack> apoli$addDataPackAssets(Map<String, Pack> original) {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.getResourcePackRepository() != (Object) this) return original;
        Pack assets = ClientPackAssets.profile();
        Pack textures = ClientModTextures.profile();
        boolean addAssets = assets != null && !original.containsKey(assets.getId());
        boolean addTextures = textures != null && !original.containsKey(textures.getId());
        if (!addAssets && !addTextures) return original;
        ImmutableMap.Builder<String, Pack> packs = ImmutableMap.<String, Pack>builder().putAll(original);
        if (addAssets) packs.put(assets.getId(), assets);
        if (addTextures) packs.put(textures.getId(), textures);
        return packs.build();
    }
}
