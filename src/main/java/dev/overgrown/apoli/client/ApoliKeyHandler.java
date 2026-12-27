package dev.overgrown.apoli.client;

import dev.overgrown.apoli.network.payload.PowerActivationC2S;
import dev.overgrown.apoli.network.payload.PowerToggleC2S;
import dev.overgrown.apoli.power.ApoliPowers;
import dev.overgrown.apoli.power.Power;
import dev.overgrown.apoli.power.PowerType;
import dev.overgrown.apoli.power.PowerTypeRegistry;
import dev.overgrown.apoli.data.Key;
import dev.overgrown.apoli.power.builtin.ActionOnKeyPressPower;
import dev.overgrown.apoli.power.builtin.BackpackPower;
import dev.overgrown.apoli.power.builtin.FireProjectilePower;
import dev.overgrown.apoli.power.builtin.InventoryPower;
import dev.overgrown.apoli.power.builtin.StationPower;
import dev.overgrown.apoli.power.builtin.TogglePower;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

public final class ApoliKeyHandler {
    private ApoliKeyHandler() {}

    public static void onClientTick() {
        ClientPowerState.tickCooldowns();
        ApoliKeyMappings.beginTick();
        BlockedKeys.tick();
        for (ResourceLocation powerId : ClientPowerState.localPowers()) {
            Power power = ApoliPowers.get(powerId);
            if (power == null) continue;
            PowerType<?> type = PowerTypeRegistry.get(power.typeId());
            if (type instanceof ActionOnKeyPressPower) {
                if (!(power.config() instanceof ActionOnKeyPressPower.Config cfg)) continue;
                KeyMapping km = ApoliKeyMappings.resolve(cfg.key().key());
                if (km == null || !ApoliKeyMappings.consumePress(km, cfg.key().continuous())) continue;
                if (ClientPowerState.getCooldown(powerId) > 0) continue;
                FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
                new PowerActivationC2S(powerId).write(buf);
                ClientPlayNetworking.send(PowerActivationC2S.CHANNEL, buf);
                if (cfg.releases()) KeyReleases.pressed(powerId, km);
                ScreenCloseKeys.expect(km);
            } else if (type instanceof FireProjectilePower) {
                if (!(power.config() instanceof FireProjectilePower.Config cfg)) continue;
                Key fpKey = cfg.params().key().orElse(Key.DEFAULT_PRIMARY);
                KeyMapping km = ApoliKeyMappings.resolve(fpKey.key());
                if (km == null || !ApoliKeyMappings.consumePress(km, fpKey.continuous())) continue;
                if (ClientPowerState.getCooldown(powerId) > 0) continue;
                FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
                new PowerActivationC2S(powerId).write(buf);
                ClientPlayNetworking.send(PowerActivationC2S.CHANNEL, buf);
            } else if (type instanceof InventoryPower) {
                if (!(power.config() instanceof InventoryPower.Config cfg)) continue;
                KeyMapping km = ApoliKeyMappings.resolve(cfg.key().key());
                if (km == null || !ApoliKeyMappings.consumePress(km, cfg.key().continuous())) continue;
                FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
                new PowerActivationC2S(powerId).write(buf);
                ClientPlayNetworking.send(PowerActivationC2S.CHANNEL, buf);
                ScreenCloseKeys.expect(km);
            } else if (type instanceof BackpackPower) {
                if (!(power.config() instanceof BackpackPower.Config cfg)) continue;
                KeyMapping km = ApoliKeyMappings.resolve(cfg.key().key());
                if (km == null || !ApoliKeyMappings.consumePress(km, cfg.key().continuous())) continue;
                FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
                new PowerActivationC2S(powerId).write(buf);
                ClientPlayNetworking.send(PowerActivationC2S.CHANNEL, buf);
                ScreenCloseKeys.expect(km);
            } else if (type instanceof dev.overgrown.apoli.power.builtin.GuiPower) {
                if (!(power.config() instanceof dev.overgrown.apoli.power.builtin.GuiPower.Config cfg)) continue;
                if (!cfg.openWithKey()) continue;
                KeyMapping km = ApoliKeyMappings.resolve(cfg.key().key());
                if (km == null || !ApoliKeyMappings.consumePress(km, cfg.key().continuous())) continue;
                FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
                new PowerActivationC2S(powerId).write(buf);
                ClientPlayNetworking.send(PowerActivationC2S.CHANNEL, buf);
                ScreenCloseKeys.expect(km);
            } else if (type instanceof StationPower<?>) {
                if (!(power.config() instanceof StationPower.Config cfg)) continue;
                KeyMapping km = ApoliKeyMappings.resolve(cfg.settings().key().key());
                if (km == null || !ApoliKeyMappings.consumePress(km, cfg.settings().key().continuous())) continue;
                FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
                new PowerActivationC2S(powerId).write(buf);
                ClientPlayNetworking.send(PowerActivationC2S.CHANNEL, buf);
                ScreenCloseKeys.expect(km);
            } else if (type instanceof TogglePower) {
                if (!(power.config() instanceof TogglePower.Config cfg)) continue;
                KeyMapping km = ApoliKeyMappings.resolve(cfg.key().key());
                if (km == null || !ApoliKeyMappings.consumePress(km, false)) continue;
                FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
                new PowerToggleC2S(powerId).write(buf);
                ClientPlayNetworking.send(PowerToggleC2S.CHANNEL, buf);
            }
        }
        KeyReleases.tick();
        KeyPressWatcher.tick();
        ScreenCloseKeys.tick(Minecraft.getInstance());
    }
}
