package dev.overgrown.apoli.strings.client;

import dev.overgrown.apoli.compat.replay.Replays;
import dev.overgrown.apoli.strings.StringResourcePower;
import dev.overgrown.apoli.client.ClientPowerState;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

@Environment(EnvType.CLIENT)
public final class ClientStringResources {
    private ClientStringResources() {}

    public static @Nullable Object read(Entity entity, ResourceLocation id) {
        if (!Replays.isOwn(entity)) return null;
        return StringResourcePower.decode(ClientPowerState.powerInventory(id), entity.registryAccess());
    }
}
