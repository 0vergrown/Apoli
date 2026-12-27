package dev.overgrown.apoli.power.builtin;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.ApoliNetwork;
import dev.overgrown.apoli.action.EntityAction;
import dev.overgrown.apoli.attribution.PowerCause;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.FunctionalKey;
import dev.overgrown.apoli.data.HudRender;
import dev.overgrown.apoli.data.SequenceStep;
import dev.overgrown.apoli.keybind.HeldKeys;
import dev.overgrown.apoli.network.payload.PowerActivatedS2C;
import dev.overgrown.apoli.power.ApoliIds;
import dev.overgrown.apoli.power.ApoliPowers;
import dev.overgrown.apoli.power.Power;
import dev.overgrown.apoli.power.PowerContainer;
import dev.overgrown.apoli.power.PowerLookup;
import dev.overgrown.apoli.power.PowerResources;
import dev.overgrown.apoli.power.PowerType;
import dev.overgrown.apoli.data.Expression;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;

public final class ActionOnKeySequencePower extends PowerType<ActionOnKeySequencePower.Config> {

    public record Config(
        Optional<EntityAction> successAction,
        Optional<EntityAction> failAction,
        Expression cooldown,
        int timeout,
        HudRender hudRender,
        List<FunctionalKey> keys,
        List<SequenceStep> keySequence,
        List<String> atomKeys,
        int[] atomHold,
        int[] atomGap,
        int[] prefixFunction
    ) implements dev.overgrown.apoli.power.HudRendered {}

    private static final class SeqState {
        int progress;
        int cooldown;
        int idle;
        int sinceAdvance;
        int holdLeft;
        boolean pending;
        boolean completedNow;
        boolean available;
    }

    private static final class PlayerState {
        final Set<String> heldLast = new HashSet<>();
        final List<String> edges = new ArrayList<>(4);
        final Map<ResourceLocation, SeqState> seqs = new HashMap<>();
        final List<ResourceLocation> ids = new ArrayList<>(4);
        final Map<ResourceLocation, Config> configs = new HashMap<>();
        final BiConsumer<ResourceLocation, Config> collector = (id, cfg) -> {
            ids.add(id);
            configs.put(id, cfg);
        };
        long lastTick = Long.MIN_VALUE;
    }

    private final Map<UUID, PlayerState> states = new HashMap<>();

    @Override
    public MapCodec<Config> configCodec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            dev.overgrown.apoli.codec.LoggedOptionalField.of("success_action", EntityAction.CODEC).forGetter(Config::successAction),
            dev.overgrown.apoli.codec.LoggedOptionalField.of("fail_action", EntityAction.CODEC).forGetter(Config::failAction),
            Expression.INT_OR_EXPR.optionalFieldOf("cooldown", Expression.constant(0)).forGetter(Config::cooldown),
            Codec.INT.optionalFieldOf("timeout", 20).forGetter(Config::timeout),
            HudRender.CODEC.optionalFieldOf("hud_render", HudRender.DONT_RENDER).forGetter(Config::hudRender),
            Codec.list(FunctionalKey.CODEC).fieldOf("keys").forGetter(Config::keys),
            Codec.list(SequenceStep.CODEC).fieldOf("key_sequence").forGetter(Config::keySequence)
        ).apply(i, ActionOnKeySequencePower::assemble));
    }

    private static Config assemble(Optional<EntityAction> successAction, Optional<EntityAction> failAction,
                                   Expression cooldown, int timeout, HudRender hudRender,
                                   List<FunctionalKey> keys, List<SequenceStep> steps) {
        int atoms = SequenceStep.atomCount(steps);
        List<String> atomKeys = new ArrayList<>(atoms);
        int[] hold = new int[atoms];
        int[] gap = new int[atoms];
        SequenceStep.expand(steps, atomKeys, hold, gap);
        List<String> frozen = List.copyOf(atomKeys);
        return new Config(successAction, failAction, cooldown, timeout, hudRender, keys, steps,
            frozen, hold, gap, computePrefix(frozen));
    }

    @Override
    public void onAdded(ResourceLocation powerId, Config cfg, PowerContainer holder, ResourceLocation source) {
        PlayerState ps = states.get(holder.rawOwner().getUUID());
        if (ps != null) ps.seqs.remove(powerId);
    }

    @Override
    public void onRemoved(ResourceLocation powerId, Config cfg, PowerContainer holder, ResourceLocation source) {
        if (holder.hasPower(powerId)) return;
        PlayerState ps = states.get(holder.rawOwner().getUUID());
        if (ps != null) ps.seqs.remove(powerId);
    }

    public void forget(UUID player) {
        states.remove(player);
    }

    @Override
    public boolean mirrorsCooldown() {
        return true;
    }

    @Override

    public boolean isCooldown() {

        return true;

    }


    @Override
    public OptionalDouble readResource(ResourceLocation powerId, Config cfg, PowerContainer holder) {
        LivingEntity owner = holder.owner();
        if (owner == null) return OptionalDouble.of(0);
        if (owner.level().isClientSide()) {
            return OptionalDouble.of(PowerResources.clientCooldown(holder, powerId));
        }
        PlayerState ps = states.get(owner.getUUID());
        SeqState st = ps == null ? null : ps.seqs.get(powerId);
        return OptionalDouble.of(st == null ? 0 : Math.max(0, st.cooldown));
    }

    @Override
    public OptionalDouble writeResource(ResourceLocation powerId, Config cfg, PowerContainer holder, double value) {
        LivingEntity owner = holder.owner();
        if (owner == null || owner.level().isClientSide()) return OptionalDouble.empty();
        int clamped = Math.max(0, Math.min(PowerResources.whole(value), Math.max(PowerResources.cooldownTicks(cfg.cooldown, holder), 0)));
        states.computeIfAbsent(owner.getUUID(), u -> new PlayerState())
            .seqs.computeIfAbsent(powerId, k -> new SeqState()).cooldown = clamped;
        if (owner instanceof ServerPlayer player) {
            ApoliNetwork.sendActivated(player, new PowerActivatedS2C(powerId, clamped));
        }
        return OptionalDouble.of(clamped);
    }

    @Override
    public OptionalDouble resourceBound(ResourceLocation powerId, Config cfg, PowerContainer holder, boolean max) {
        return OptionalDouble.of(max ? Math.max(PowerResources.cooldownTicks(cfg.cooldown, holder), 0) : 0);
    }

    @Override
    public void tick(ResourceLocation powerId, Config cfg, PowerContainer holder) {
        LivingEntity owner = holder.owner();
        if (!(owner instanceof ServerPlayer player)) return;
        if (!(owner.level() instanceof ServerLevel level)) return;

        PlayerState ps = states.computeIfAbsent(player.getUUID(), u -> new PlayerState());
        long now = level.getGameTime();
        if (ps.lastTick == now) return;
        ps.lastTick = now;
        process(player, level, ps, holder);
    }

    private void process(ServerPlayer player, ServerLevel level, PlayerState ps, PowerContainer holder) {
        ps.ids.clear();
        ps.configs.clear();
        PowerLookup.forEachEntry(player, ApoliIds.ACTION_ON_KEY_SEQUENCE, Config.class, ps.collector);
        if (ps.ids.isEmpty()) return;
        if (ps.ids.size() > 1) Collections.sort(ps.ids);

        boolean anyStorage = !holder.powersOfType(ApoliIds.POWER_STORAGE).isEmpty();
        EntityCtx ctx = new EntityCtx(player, level);
        UUID uuid = player.getUUID();
        long now = player.server.getTickCount();
        Set<String> held = HeldKeys.serverHeldSet(uuid);
        List<String> edges = edges(ps, uuid, held, now);
        ps.heldLast.clear();
        ps.heldLast.addAll(held);

        for (int i = 0; i < ps.ids.size(); i++) {
            ResourceLocation id = ps.ids.get(i);
            Config cfg = ps.configs.get(id);
            if (anyStorage && PowerStoragePower.keyMuted(holder, id)) continue;
            SeqState st = ps.seqs.computeIfAbsent(id, k -> new SeqState());
            st.completedNow = false;

            if (st.cooldown > 0) {
                st.cooldown--;
                continue;
            }
            st.available = conditionHolds(id, ctx);
            if (!st.available) {
                expireWhileUnavailable(cfg, st);
                continue;
            }

            for (int k = 0; k < cfg.keys.size(); k++) {
                FunctionalKey fk = cfg.keys.get(k);
                String keyName = fk.key().key();
                boolean down = down(held, uuid, keyName, now);
                boolean edge = edges != null && edges.contains(keyName);
                if (fk.key().continuous() ? down : edge) run(fk.action(), id, ctx);
            }

            if (cfg.atomKeys.isEmpty()) continue;
            if (st.progress > 0 || st.holdLeft > 0) st.sinceAdvance++;

            if (st.holdLeft > 0) {
                if (!down(held, uuid, cfg.atomKeys.get(st.progress - 1), now)) {
                    breakRun(id, cfg, st, ctx);
                    continue;
                }
                st.idle = 0;
                if (--st.holdLeft == 0) {
                    st.sinceAdvance = 0;
                    if (st.progress == cfg.atomKeys.size()) {
                        st.progress = 0;
                        st.pending = true;
                        st.completedNow = true;
                    }
                }
                continue;
            }

            if (st.progress > 0 && st.progress < cfg.atomKeys.size()) {
                int gap = cfg.atomGap[st.progress];
                if (gap > 0 && st.sinceAdvance > gap) breakRun(id, cfg, st, ctx);
            }

            if (edges == null) {
                if (st.progress > 0 || st.pending) {
                    st.idle++;
                    if (cfg.timeout > 0 && st.idle >= cfg.timeout) {
                        st.progress = 0;
                        st.idle = 0;
                        st.sinceAdvance = 0;
                        if (st.pending) fire(player, id, cfg, st, ctx);
                    }
                }
                continue;
            }

            st.idle = 0;
            for (int e = 0; e < edges.size(); e++) {
                if (st.holdLeft > 0) break;
                if (feed(edges.get(e), id, cfg, st, ctx)) {
                    st.pending = true;
                    st.completedNow = true;
                    break;
                }
            }
        }

        arbitrate(player, ps, ctx);
    }

    private static void expireWhileUnavailable(Config cfg, SeqState st) {
        if (cfg.timeout <= 0 || st.progress == 0 && st.holdLeft == 0 && !st.pending) return;
        if (++st.idle < cfg.timeout) return;
        st.progress = 0;
        st.holdLeft = 0;
        st.idle = 0;
        st.sinceAdvance = 0;
        st.pending = false;
    }

    private static void run(Optional<EntityAction> action, ResourceLocation powerId, EntityCtx ctx) {
        if (action.isPresent()) PowerCause.run(ctx.entity(), powerId, () -> action.get().run(ctx));
    }

    private static void breakRun(ResourceLocation powerId, Config cfg, SeqState st, EntityCtx ctx) {
        st.progress = 0;
        st.holdLeft = 0;
        st.idle = 0;
        st.sinceAdvance = 0;
        run(cfg.failAction, powerId, ctx);
    }

    private void arbitrate(ServerPlayer player, PlayerState ps, EntityCtx ctx) {
        for (int i = 0; i < ps.ids.size(); i++) {
            SeqState st = ps.seqs.get(ps.ids.get(i));
            if (st == null || !st.pending || !st.available) continue;
            ResourceLocation id = ps.ids.get(i);
            Config cfg = ps.configs.get(id);
            if (subsumedByLongerCompletion(ps, id, cfg)) {
                st.pending = false;
                st.idle = 0;
                continue;
            }
            if (blockedByViableExtension(ps, id, cfg)) continue;
            fire(player, id, cfg, st, ctx);
        }
    }

    private static boolean subsumedByLongerCompletion(PlayerState ps, ResourceLocation self, Config cfg) {
        for (int i = 0; i < ps.ids.size(); i++) {
            ResourceLocation other = ps.ids.get(i);
            if (other.equals(self)) continue;
            SeqState st = ps.seqs.get(other);
            if (st == null || !st.completedNow) continue;
            if (isProperInfix(cfg.atomKeys, ps.configs.get(other).atomKeys)) return true;
        }
        return false;
    }

    private static boolean blockedByViableExtension(PlayerState ps, ResourceLocation self, Config cfg) {
        int len = cfg.atomKeys.size();
        for (int i = 0; i < ps.ids.size(); i++) {
            ResourceLocation other = ps.ids.get(i);
            if (other.equals(self)) continue;
            SeqState st = ps.seqs.get(other);
            if (st == null || st.cooldown > 0 || !st.available) continue;
            if (st.progress < len && st.holdLeft == 0) continue;
            if (isProperInfix(cfg.atomKeys, ps.configs.get(other).atomKeys)) return true;
        }
        return false;
    }

    private static boolean isProperInfix(List<String> shorter, List<String> longer) {
        int n = shorter.size();
        int m = longer.size();
        if (n >= m) return false;
        outer:
        for (int start = 0; start <= m - n; start++) {
            for (int i = 0; i < n; i++) {
                if (!shorter.get(i).equals(longer.get(start + i))) continue outer;
            }
            return true;
        }
        return false;
    }

    private void fire(ServerPlayer player, ResourceLocation powerId, Config cfg, SeqState st, EntityCtx ctx) {
        st.pending = false;
        st.progress = 0;
        st.holdLeft = 0;
        st.idle = 0;
        st.sinceAdvance = 0;
        int ticks = Math.max(PowerResources.cooldownTicks(cfg.cooldown, PowerContainer.of(player)), 0);
        st.cooldown = ticks;
        run(cfg.successAction, powerId, ctx);
        ApoliNetwork.sendActivated(player, new PowerActivatedS2C(powerId, ticks));
    }

    private static boolean down(Set<String> held, UUID uuid, String key, long now) {
        return held.contains(key) || HeldKeys.justReleased(uuid, key, now);
    }

    private static List<String> edges(PlayerState ps, UUID uuid, Set<String> held, long now) {
        List<String> out = ps.edges;
        out.clear();
        HeldKeys.drainPresses(uuid, now, out);
        int logged = out.size();
        for (String key : held) {
            if (ps.heldLast.contains(key) || loggedPress(out, logged, key)) continue;
            out.add(key);
        }
        if (out.size() - logged > 1) Collections.sort(out.subList(logged, out.size()));
        return out.isEmpty() ? null : out;
    }

    private static boolean loggedPress(List<String> presses, int logged, String key) {
        for (int i = 0; i < logged; i++) {
            if (presses.get(i).equals(key)) return true;
        }
        return false;
    }

    private boolean feed(String key, ResourceLocation powerId, Config cfg, SeqState state, EntityCtx ctx) {
        List<String> seq = cfg.atomKeys;
        int m = seq.size();
        int before = state.progress;
        int q = before;
        while (q > 0 && !seq.get(q).equals(key)) q = cfg.prefixFunction[q - 1];
        if (seq.get(q).equals(key)) q++;

        if (q < before) {
            run(cfg.failAction, powerId, ctx);
        }
        if (q != before) state.sinceAdvance = 0;

        if (q > 0 && cfg.atomHold[q - 1] > 0) {
            state.progress = q;
            state.holdLeft = cfg.atomHold[q - 1];
            return false;
        }
        if (q == m) {
            state.progress = 0;
            return true;
        }
        state.progress = q;
        return false;
    }

    private static boolean conditionHolds(ResourceLocation powerId, EntityCtx ctx) {
        Power loaded = ApoliPowers.get(powerId);
        if (loaded == null || loaded.condition().isEmpty()) return true;
        return loaded.condition().get().test(ctx);
    }

    private static int[] computePrefix(List<String> pattern) {
        int m = pattern.size();
        int[] pi = new int[m];
        int k = 0;
        for (int i = 1; i < m; i++) {
            while (k > 0 && !pattern.get(i).equals(pattern.get(k))) k = pi[k - 1];
            if (pattern.get(i).equals(pattern.get(k))) k++;
            pi[i] = k;
        }
        return pi;
    }
}
