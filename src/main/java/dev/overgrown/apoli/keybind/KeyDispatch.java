package dev.overgrown.apoli.keybind;

import dev.overgrown.apoli.ApoliNetwork;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.Key;
import dev.overgrown.apoli.network.payload.PowerActivatedS2C;
import dev.overgrown.apoli.power.ApoliPowers;
import dev.overgrown.apoli.power.Power;
import dev.overgrown.apoli.power.PowerContainer;
import dev.overgrown.apoli.power.PowerContainerImpl;
import dev.overgrown.apoli.power.PowerKeys;
import dev.overgrown.apoli.power.PowerType;
import dev.overgrown.apoli.power.PowerTypeRegistry;
import dev.overgrown.apoli.power.builtin.ActionOnKeyPressPower;
import dev.overgrown.apoli.power.builtin.BackpackPower;
import dev.overgrown.apoli.power.builtin.FireProjectilePower;
import dev.overgrown.apoli.power.builtin.InventoryPower;
import dev.overgrown.apoli.power.builtin.MultiplePower;
import dev.overgrown.apoli.power.builtin.PreventKeyPressPower;
import dev.overgrown.apoli.power.builtin.StationPower;
import dev.overgrown.apoli.power.builtin.TogglePower;
import dev.overgrown.apoli.power.PowerResources;
import dev.overgrown.apoli.network.payload.ForceKeyS2C;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class KeyDispatch {
    public static final int UNTIL_RELEASED = Integer.MAX_VALUE;

    private KeyDispatch() {}

    public static void force(Entity entity, String key, int duration, boolean release) {
        if (entity == null || !(entity.level() instanceof ServerLevel)) return;
        if (key == null || key.isEmpty()) return;
        if (!release && PreventKeyPressPower.blocksForcedKeys(entity, key)) return;

        boolean client = clientDriven(entity);
        if (client) {
            ApoliNetwork.sendForceKey((ServerPlayer) entity, new ForceKeyS2C(key, Math.max(1, duration), release));
        }

        if (release) {
            HeldKeys.release(entity.getUUID(), key);
            if (!client) releaseKey(entity, key);
            return;
        }

        HeldKeys.force(entity.getUUID(), key, Math.max(1, duration));
        if (!client) press(entity, key);
    }

    public static void releaseExpired(MinecraftServer server, UUID entityId, String key) {
        ActionOnKeyPressPower active = keyPressType();
        if (active == null || active.pressedPowers(entityId).isEmpty()) return;
        Entity entity = dev.overgrown.apoli.power.builtin.EntitySetPower.resolveEntity(server, entityId);
        if (entity == null) {
            active.forget(entityId);
            return;
        }
        if (clientDriven(entity)) return;
        releaseKey(entity, key);
    }

    public static void releaseKey(Entity entity, String key) {
        ActionOnKeyPressPower active = keyPressType();
        if (active == null) return;
        List<ResourceLocation> pressed = active.pressedPowers(entity.getUUID());
        for (int i = 0; i < pressed.size(); i++) {
            Power loaded = ApoliPowers.get(pressed.get(i));
            if (loaded == null || !(loaded.config() instanceof ActionOnKeyPressPower.Config cfg)) continue;
            if (cfg.key().key().equals(key)) releasePower(entity, pressed.get(i));
        }
    }

    public static boolean releasePower(Entity entity, ResourceLocation powerId) {
        if (entity == null || !(entity.level() instanceof ServerLevel)) return false;
        ActionOnKeyPressPower active = keyPressType();
        if (active == null) return false;
        Power loaded = ApoliPowers.get(powerId);
        if (loaded == null || !(loaded.config() instanceof ActionOnKeyPressPower.Config cfg)) return false;
        PowerContainer container = PowerContainer.of(entity);
        if (container == null) return false;
        boolean usable = container.hasPower(powerId) && !container.isSuppressed(powerId);
        return active.release(powerId, cfg, container, usable);
    }

    private static @Nullable ActionOnKeyPressPower keyPressType() {
        return PowerTypeRegistry.get(dev.overgrown.apoli.power.ApoliIds.ACTION_ON_KEY_PRESS) instanceof ActionOnKeyPressPower active
            ? active : null;
    }

    private static boolean clientDriven(Entity entity) {
        return entity instanceof ServerPlayer && !dev.overgrown.apoli.compat.FakePlayers.isBot(entity);
    }

    public static void tickForcedNonPlayer(Entity entity) {
        if (clientDriven(entity)) return;
        Set<String> forced = HeldKeys.forcedKeys(entity.getUUID());
        if (forced.isEmpty()) return;
        for (String key : forced) dispatch(entity, key, true);
    }

    public static int press(Entity entity, String key) {
        return dispatch(entity, key, false);
    }

    public static boolean blocked(Entity entity, String key) {
        if (!PreventKeyPressPower.any(entity)) return false;
        if (HeldKeys.forcedHeld(entity.getUUID(), key)) {
            return PreventKeyPressPower.blocksForcedKeys(entity, key);
        }
        return PreventKeyPressPower.blocks(entity, key);
    }

    public static boolean pressPower(Entity entity, ResourceLocation powerId, @Nullable String key) {
        if (entity == null || !(entity.level() instanceof ServerLevel level)) return false;
        PowerContainer container = PowerContainer.of(entity);
        if (container == null) return false;
        if (container.isSuppressed(powerId)) return false;
        Power loaded = ApoliPowers.get(powerId);
        if (loaded == null) return false;
        if (key != null && blocked(entity, key)) return false;
        EntityCtx ctx = new EntityCtx(entity, level);
        if (loaded.condition().isPresent() && !loaded.condition().get().test(ctx)) return false;
        ServerPlayer player = entity instanceof ServerPlayer sp ? sp : null;
        if (!activate(container, player, powerId, loaded, null, false)) return false;
        releasePower(entity, powerId);
        if (loaded.config() instanceof MultiplePower.Cfg multiple) {
            List<ResourceLocation> subs = multiple.subPowerIds();
            for (int i = 0; i < subs.size(); i++) releasePower(entity, subs.get(i));
        }
        return true;
    }

    private static int dispatch(Entity entity, String key, boolean continuousOnly) {
        if (entity == null || !(entity.level() instanceof ServerLevel level)) return 0;
        PowerContainer container = PowerContainer.of(entity);
        if (container == null || container.isEmpty()) return 0;

        List<ResourceLocation> candidates = PowerKeys.heldPowersUsingKey(container, key);
        if (candidates.isEmpty()) return 0;
        if (blocked(entity, key)) return 0;

        EntityCtx ctx = new EntityCtx(entity, level);
        ServerPlayer player = entity instanceof ServerPlayer sp ? sp : null;
        int fired = 0;

        for (int i = 0; i < candidates.size(); i++) {
            ResourceLocation id = candidates.get(i);
            if (container.isSuppressed(id)) continue;
            if (dev.overgrown.apoli.power.builtin.PowerStoragePower.keyMuted(container, id)) continue;
            Power loaded = ApoliPowers.get(id);
            if (loaded == null) continue;
            if (loaded.condition().isPresent() && !loaded.condition().get().test(ctx)) continue;
            if (activate(container, player, id, loaded, key, continuousOnly)) fired++;
        }
        return fired;
    }

    private static boolean activate(PowerContainer container, @Nullable ServerPlayer player,
                                    ResourceLocation id, Power loaded,
                                    @Nullable String key, boolean continuousOnly) {
        boolean attributed = dev.overgrown.apoli.attribution.PowerCause.push(container.rawOwner(), id);
        try {
            return activateTyped(container, player, id, loaded, key, continuousOnly);
        } finally {
            if (attributed) dev.overgrown.apoli.attribution.PowerCause.pop();
        }
    }

    private static boolean activateTyped(PowerContainer container, @Nullable ServerPlayer player,
                                         ResourceLocation id, Power loaded,
                                         @Nullable String key, boolean continuousOnly) {
        PowerType<?> type = PowerTypeRegistry.get(loaded.typeId());
        Object cfg = loaded.config();

        if (type instanceof MultiplePower && cfg instanceof MultiplePower.Cfg multiple) {
            return activateSubPowers(container, player, multiple, key, continuousOnly);
        }
        if (type instanceof ActionOnKeyPressPower active && cfg instanceof ActionOnKeyPressPower.Config c) {
            if (key != null && !c.key().key().equals(key)) return false;
            if (continuousOnly && !c.key().continuous()) return false;
            if (!active.tryActivate(id, c, container)) return false;
            if (player != null) {
                ApoliNetwork.sendActivated(player,
                    new PowerActivatedS2C(id, PowerResources.cooldownTicks(c.cooldown(), container)));
            }
            return true;
        }
        if (type instanceof FireProjectilePower fire && cfg instanceof FireProjectilePower.Config c) {
            if (key != null && c.params().key().map(Key::key).filter(key::equals).isEmpty()) return false;
            if (continuousOnly && !c.params().key().map(Key::continuous).orElse(false)) return false;
            if (!fire.tryActivate(id, c, container)) return false;
            if (player != null) {
                ApoliNetwork.sendActivated(player,
                    new PowerActivatedS2C(id, PowerResources.cooldownTicks(c.params().cooldown(), container)));
            }
            return true;
        }
        if (type instanceof TogglePower && cfg instanceof TogglePower.Config c) {
            if (continuousOnly) return false;
            if (key != null && !c.key().key().equals(key)) return false;
            return TogglePower.toggleByKey(container, id, c);
        }
        if (type instanceof InventoryPower inventory && cfg instanceof InventoryPower.Config c) {
            if (continuousOnly) return false;
            if (player == null || !(container instanceof PowerContainerImpl impl)) return false;
            if (key != null && !c.key().key().equals(key)) return false;
            inventory.open(id, c, player, impl);
            return true;
        }
        if (type instanceof BackpackPower && cfg instanceof BackpackPower.Config c) {
            if (continuousOnly || player == null) return false;
            if (key != null && !c.key().key().equals(key)) return false;
            return BackpackPower.open(id, player);
        }
        if (type instanceof dev.overgrown.apoli.power.builtin.GuiPower && cfg instanceof dev.overgrown.apoli.power.builtin.GuiPower.Config c) {
            if (continuousOnly || !c.openWithKey()) return false;
            if (player == null) return false;
            if (key != null && !c.key().key().equals(key)) return false;
            return dev.overgrown.apoli.power.builtin.GuiPower.open(id, player);
        }
        if (type instanceof StationPower<?> && cfg instanceof StationPower.Config c) {
            if (continuousOnly) return false;
            if (player == null) return false;
            if (key != null && !c.settings().key().key().equals(key)) return false;
            return StationPower.open(id, player);
        }
        return false;
    }

    private static boolean activateSubPowers(PowerContainer container, @Nullable ServerPlayer player,
                                             MultiplePower.Cfg cfg, @Nullable String key, boolean continuousOnly) {
        List<ResourceLocation> subs = cfg.subPowerIds();
        if (subs.isEmpty()) return false;
        Entity owner = container.rawOwner();
        if (!(owner.level() instanceof ServerLevel level)) return false;
        EntityCtx ctx = null;
        boolean fired = false;
        for (int i = 0; i < subs.size(); i++) {
            ResourceLocation subId = subs.get(i);
            if (container.isSuppressed(subId)) continue;
            Power sub = ApoliPowers.get(subId);
            if (sub == null) continue;
            if (PowerTypeRegistry.get(sub.typeId()) instanceof MultiplePower) continue;
            if (sub.condition().isPresent()) {
                if (ctx == null) ctx = new EntityCtx(owner, level);
                if (!sub.condition().get().test(ctx)) continue;
            }
            if (activate(container, player, subId, sub, key, continuousOnly)) fired = true;
        }
        return fired;
    }
}
