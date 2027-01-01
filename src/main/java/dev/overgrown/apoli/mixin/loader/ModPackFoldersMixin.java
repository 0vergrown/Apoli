package dev.overgrown.apoli.mixin.loader;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.overgrown.apoli.loader.PackFolders;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.IoSupplier;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;

import java.io.InputStream;

@Pseudo
@Mixin(targets = "net.fabricmc.fabric.impl.resource.loader.ModNioResourcePack")
public abstract class ModPackFoldersMixin {
    @Unique
    private @Nullable Boolean apoli$readsBoth;

    @WrapMethod(method = "listResources", require = 0)
    private void apoli$listBothFolders(PackType type, String namespace, String path, PackResources.ResourceOutput output,
                                       Operation<Void> original) {
        String other = type == PackType.SERVER_DATA ? PackFolders.other(path) : null;
        if (other == null || !apoli$readsBoth(other)) original.call(type, namespace, path, output);
        else PackFolders.list(path, other, output, (folder, files) -> original.call(type, namespace, folder, files));
    }

    @WrapMethod(method = "getResource(Lnet/minecraft/server/packs/PackType;Lnet/minecraft/resources/ResourceLocation;)"
        + "Lnet/minecraft/server/packs/resources/IoSupplier;", require = 0)
    private @Nullable IoSupplier<InputStream> apoli$openInBothFolders(PackType type, ResourceLocation id,
                                                                      Operation<IoSupplier<InputStream>> original) {
        IoSupplier<InputStream> file = original.call(type, id);
        if (file != null || type != PackType.SERVER_DATA) return file;
        String other = PackFolders.other(id.getPath());
        return other != null && apoli$readsBoth(other) ? original.call(type, id.withPath(other)) : null;
    }

    @Unique
    private boolean apoli$readsBoth(String other) {
        if (PackFolders.inEveryPack(other)) return true;
        Boolean known = this.apoli$readsBoth;
        if (known == null) this.apoli$readsBoth = known = PackFolders.readsBoth((PackResources) this);
        return known;
    }
}
