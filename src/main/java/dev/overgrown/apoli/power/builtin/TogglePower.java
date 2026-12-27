package dev.overgrown.apoli.power.builtin;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.action.EntityAction;
import dev.overgrown.apoli.attribution.PowerCause;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.condition.EntityCondition;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.Key;
import dev.overgrown.apoli.power.ApoliPowers;
import dev.overgrown.apoli.power.Power;
import dev.overgrown.apoli.power.PowerContainer;
import dev.overgrown.apoli.power.PowerContainerImpl;
import dev.overgrown.apoli.power.PowerType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.Optional;

public final class TogglePower extends PowerType<TogglePower.Config> {
    public static final ResourceLocation CANONICAL = Apoli.id("toggle");

    private static final Logger LOG = LogUtils.getLogger();
    private static final int MAX_DEPTH = 16;
    private static final ThreadLocal<int[]> DEPTH = ThreadLocal.withInitial(() -> new int[1]);

    public record Config(boolean activeByDefault, Key key, boolean retainState,
                         Optional<EntityCondition> turnOnCondition,
                         Optional<EntityCondition> turnOffCondition,
                         Optional<EntityAction> turnOnAction,
                         Optional<EntityAction> turnOffAction,
                         Optional<EntityAction> tickAction) {}

    @Override
    public MapCodec<Config> configCodec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.BOOL.optionalFieldOf("active_by_default", true).forGetter(Config::activeByDefault),
                Key.CODEC.optionalFieldOf("key", Key.DEFAULT_PRIMARY).forGetter(Config::key),
                Codec.BOOL.optionalFieldOf("retain_state", true).forGetter(Config::retainState),
                LoggedOptionalField.strict("turn_on_condition", EntityCondition.CODEC).forGetter(Config::turnOnCondition),
                LoggedOptionalField.strict("turn_off_condition", EntityCondition.CODEC).forGetter(Config::turnOffCondition),
                LoggedOptionalField.strict("turn_on_action", EntityAction.CODEC).forGetter(Config::turnOnAction),
                LoggedOptionalField.strict("turn_off_action", EntityAction.CODEC).forGetter(Config::turnOffAction),
                LoggedOptionalField.strict("tick_action", EntityAction.CODEC).forGetter(Config::tickAction)
        ).apply(i, Config::new));
    }

    @Override
    public void onAdded(ResourceLocation powerId, Config cfg, PowerContainer holder, ResourceLocation source) {
        if (!(holder instanceof PowerContainerImpl impl)) return;
        if (impl.getAuxInt(powerId).isPresent()) return;
        impl.setAuxInt(powerId, cfg.activeByDefault ? 1 : 0);
    }

    @Override
    public void onRemoved(ResourceLocation powerId, Config cfg, PowerContainer holder, ResourceLocation source) {
        if (!(holder instanceof PowerContainerImpl impl)) return;
        if (!holder.hasPower(powerId)) impl.removeAux(powerId);
    }

    @Override
    public void tick(ResourceLocation powerId, Config cfg, PowerContainer holder) {
        EntityAction tickAction = cfg.tickAction.orElse(null);
        if (tickAction == null && cfg.retainState) return;
        if (!(holder instanceof PowerContainerImpl impl) || impl.getAuxIntOr(powerId, 0) == 0) return;
        EntityCtx ctx = context(holder);
        if (ctx == null) return;
        Power loaded = ApoliPowers.get(powerId);
        if (loaded != null && loaded.condition().isPresent() && !loaded.condition().get().test(ctx)) {
            if (!cfg.retainState) set(impl, powerId, cfg, false, ctx);
            return;
        }
        if (tickAction != null) tickAction.run(ctx);
    }

    public static void toggle(PowerContainer holder, ResourceLocation powerId) {
        if (!(holder instanceof PowerContainerImpl impl)) return;
        boolean on = impl.getAuxIntOr(powerId, 0) == 0;
        Power loaded = ApoliPowers.get(powerId);
        if (loaded != null && loaded.config() instanceof Config cfg) {
            set(impl, powerId, cfg, on, null);
        } else {
            impl.setAuxInt(powerId, on ? 1 : 0);
        }
    }

    public static boolean toggleByKey(PowerContainer holder, ResourceLocation powerId, Config cfg) {
        if (!(holder instanceof PowerContainerImpl impl)) return false;
        boolean on = impl.getAuxIntOr(powerId, 0) == 0;
        Optional<EntityCondition> gate = on ? cfg.turnOnCondition : cfg.turnOffCondition;
        EntityCtx ctx = null;
        if (gate.isPresent()) {
            ctx = context(holder);
            if (ctx == null || !gate.get().test(ctx)) return false;
        }
        set(impl, powerId, cfg, on, ctx);
        return true;
    }

    private static void set(PowerContainerImpl impl, ResourceLocation powerId, Config cfg, boolean on, @Nullable EntityCtx ctx) {
        impl.setAuxInt(powerId, on ? 1 : 0);
        Optional<EntityAction> action = on ? cfg.turnOnAction : cfg.turnOffAction;
        if (action.isEmpty()) return;
        if (ctx == null && (ctx = context(impl)) == null) return;
        int[] depth = DEPTH.get();
        if (depth[0] >= MAX_DEPTH) {
            if (FunctionWarnings.first(powerId, "toggle_depth")) {
                LOG.warn("[Apoli] {} stopped running its turn_on_action and turn_off_action at depth {}: they keep toggling it.",
                    powerId, MAX_DEPTH);
            }
            return;
        }
        depth[0]++;
        boolean attributed = PowerCause.push(impl.rawOwner(), powerId);
        try {
            action.get().run(ctx);
        } finally {
            if (attributed) PowerCause.pop();
            depth[0]--;
        }
    }

    private static @Nullable EntityCtx context(PowerContainer holder) {
        Entity owner = holder.rawOwner();
        return owner != null && owner.level() instanceof ServerLevel level ? EntityCtx.of(owner, level) : null;
    }

    public static boolean isActive(Entity entity, ResourceLocation powerId) {
        PowerContainer holder = PowerContainer.of(entity);
        if (holder == null) return false;
        Power power = ApoliPowers.get(powerId);
        return power != null && power.config() instanceof Config && holder.getAuxIntOr(powerId, 0) != 0;
    }
}
