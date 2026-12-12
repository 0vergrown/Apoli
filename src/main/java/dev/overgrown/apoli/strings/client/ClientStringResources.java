package dev.overgrown.apoli.strings.client;

import dev.overgrown.apoli.strings.StringResourcePower;
import dev.overgrown.apoli.client.ClientPowerState;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

@Environment(EnvType.CLIENT)
public final class ClientStringResources {
    private ClientStringResources() {}

    public static @Nullable Object read(Entity entity, ResourceLocation id) {
        if (entity != Minecraft.getInstance().player) return null;
        return StringResourcePower.decode(ClientPowerState.powerInventory(id), entity.registryAccess());
    }
}
