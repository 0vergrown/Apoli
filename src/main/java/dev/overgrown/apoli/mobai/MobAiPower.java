package dev.overgrown.apoli.mobai;

import dev.overgrown.apoli.entity.possession.Possession;
import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.action.DelayedActionQueue;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.mixin.mobai.AttributeMapAccessor;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.codec.SingleOrList;
import dev.overgrown.apoli.condition.BiEntityCondition;
import dev.overgrown.apoli.condition.context.BiEntityCtx;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.power.ApoliPowers;
import dev.overgrown.apoli.power.Power;
import dev.overgrown.apoli.power.PowerContainer;
import dev.overgrown.apoli.power.PowerLookup;
import dev.overgrown.apoli.power.PowerType;
import dev.overgrown.apoli.power.PowerTypeUsage;
import dev.overgrown.apoli.mobai.goal.GatedGoal;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class MobAiPower extends PowerType<MobAiPower.Config> {
    public static final ResourceLocation ID = Apoli.id("mob_ai");
    static final PowerTypeUsage.Handle HELD = PowerTypeUsage.handle(ID);

    static <A> MapCodec<A> strictOr(String name, Codec<A> codec, A fallback) {
        return LoggedOptionalField.strict(name, codec).xmap(o -> o.orElse(fallback), Optional::of);
    }

    public record Config(List<String> remove, List<GoalSpecs.Spec> goals, List<GoalSpecs.Spec> targets,
                         Optional<BiEntityCondition> neverTarget, Optional<Double> attackDamage, int reapplyInterval,
                         List<GoalCategories.Matcher> removeMatchers, boolean removesBrain) {
        static Config of(List<String> remove, List<GoalSpecs.Spec> goals, List<GoalSpecs.Spec> targets,
                         Optional<BiEntityCondition> neverTarget, Optional<Double> attackDamage, int reapplyInterval) {
            List<GoalCategories.Matcher> matchers = new ArrayList<>(remove.size());
            boolean brain = false;
            for (String entry : remove) {
                matchers.add(GoalCategories.Matcher.of(entry));
                if (entry.equalsIgnoreCase("brain") || entry.equalsIgnoreCase("all")) brain = true;
            }
            return new Config(remove, goals, targets, neverTarget, attackDamage, reapplyInterval, List.copyOf(matchers), brain);
        }

        boolean needsAttackDamage() {
            if (attackDamage.isPresent()) return true;
            for (GoalSpecs.Spec s : goals) if (s.melee()) return true;
            return false;
        }
    }

    @Override
    public MapCodec<Config> configCodec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            strictOr("remove", SingleOrList.of(Codec.STRING), List.<String>of()).forGetter(Config::remove),
            strictOr("goals", GoalSpecs.GOAL.listOf(), List.<GoalSpecs.Spec>of()).forGetter(Config::goals),
            strictOr("targets", GoalSpecs.TARGET.listOf(), List.<GoalSpecs.Spec>of()).forGetter(Config::targets),
            LoggedOptionalField.strict("never_target", BiEntityCondition.CODEC).forGetter(Config::neverTarget),
            Codec.DOUBLE.optionalFieldOf("attack_damage").forGetter(Config::attackDamage),
            Codec.INT.optionalFieldOf("reapply_interval", 20).forGetter(Config::reapplyInterval)
        ).apply(i, Config::of));
    }

    static MobAiState state(Mob mob) {
        return ((MobAiState.Holder) mob).apoli$mobAiState();
    }

    @Override
    public void tick(ResourceLocation powerId, Config cfg, PowerContainer holder) {
        if (holder.rawOwner() instanceof ServerPlayer player) {
            if (player.isSpectator() || !conditionHolds(powerId, player)) {
                release(PlayerAi.existing(player), powerId);
                return;
            }
            run(PlayerAi.pilot(player), powerId, cfg);
            return;
        }
        if (!(holder.rawOwner() instanceof Mob mob) || !(mob.level() instanceof ServerLevel)) return;
        if (conditionHolds(powerId, mob)) run(mob, powerId, cfg);
        else release(mob, powerId);
    }

    private static void run(Mob mob, ResourceLocation powerId, Config cfg) {
        MobAiState state = state(mob);
        Applied applied = state.applied.get(powerId);
        if (applied != null && applied.cfg != cfg) {
            applied.undo(mob, state);
            state.applied.remove(powerId);
            applied = null;
        }
        boolean fresh = applied == null;
        if (fresh) {
            applied = Applied.apply(mob, state, powerId, cfg);
            state.applied.put(powerId, applied);
        }
        applied.pendingUndo = false;
        if (fresh || !applied.gated.isEmpty()) replaceOwnAi(mob, state, fresh);
        if (controlled(mob)) return;
        applied.tick(mob);
    }

    private static void replaceOwnAi(Mob mob, MobAiState state, boolean changed) {
        if (!(mob instanceof ReplaceableAi own)) return;
        int parts = 0;
        for (Applied applied : state.applied.values()) parts |= applied.replaced();
        if (!changed && parts == state.replaced) return;
        state.replaced = parts;
        own.replaceAi(parts);
        removeAgain(mob);
    }

    public static void removeAgain(Mob mob) {
        MobAiState state = ((MobAiState.Holder) mob).apoli$existingMobAiState();
        if (state == null) return;
        for (Applied applied : state.applied.values()) applied.removeVanilla(state);
    }

    private static boolean controlled(Mob mob) {
        if (mob instanceof PlayerPilot pilot) return pilot.player() != null && PlayerAi.possessed(pilot.player());
        return Possession.possessorOf(mob) != null;
    }

    static boolean conditionHolds(ResourceLocation powerId, Entity entity) {
        Power loaded = ApoliPowers.get(powerId);
        if (loaded == null || loaded.condition().isEmpty()) return true;
        try {
            return loaded.condition().get().test(EntityCtx.of(entity, entity.level()));
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static void release(@Nullable Mob mob, ResourceLocation powerId) {
        MobAiState state = mob == null ? null : ((MobAiState.Holder) mob).apoli$existingMobAiState();
        Applied applied = state == null ? null : state.applied.get(powerId);
        if (applied == null) return;
        applied.undo(mob, state);
        state.applied.remove(powerId);
        replaceOwnAi(mob, state, true);
    }

    @Override
    public void onRemoved(ResourceLocation powerId, Config cfg, PowerContainer holder, ResourceLocation source) {
        if (!holder.hasPower(powerId)) releaseLater(holder, powerId);
    }

    @Override
    public void onSuppressed(ResourceLocation powerId, Config cfg, PowerContainer holder) {
        releaseLater(holder, powerId);
    }

    private static void releaseLater(PowerContainer holder, ResourceLocation powerId) {
        Mob mob = holder.rawOwner() instanceof ServerPlayer player ? PlayerAi.existing(player) : holder.rawOwner() instanceof Mob m ? m : null;
        if (mob == null || mob.level().isClientSide()) return;
        MobAiState state = ((MobAiState.Holder) mob).apoli$existingMobAiState();
        Applied applied = state == null ? null : state.applied.get(powerId);
        if (applied == null) return;
        applied.pendingUndo = true;
        DelayedActionQueue.schedule(1, DelayedActionQueue.ALWAYS, () -> {
            if (applied.pendingUndo && state.applied.get(powerId) == applied) {
                applied.undo(mob, state);
                state.applied.remove(powerId);
                replaceOwnAi(mob, state, true);
            }
        });
    }

    static List<Config> active(Mob mob) {
        if (!HELD.isHeld() || mob.level().isClientSide()) return List.of();
        Entity holder = holder(mob);
        if (!PowerLookup.holdsType(holder, ID)) return List.of();
        MobAiState state = state(mob);
        long stamp = MobPathingPower.stamp(mob);
        if (state.aiStamp != stamp) {
            state.aiStamp = stamp;
            state.ai.clear();
            try {
                PowerLookup.collect(holder, ID, Config.class, state.ai);
            } catch (RuntimeException e) {
                state.ai.clear();
            }
        }
        return state.ai;
    }

    static Entity holder(Mob mob) {
        return mob instanceof PlayerPilot p && p.player != null ? p.player : mob;
    }

    static LivingEntity body(Mob mob) {
        return mob instanceof PlayerPilot p && p.player != null ? p.player : mob;
    }

    public static boolean neverTargets(Mob mob, LivingEntity target) {
        List<Config> list = active(mob);
        for (int i = 0; i < list.size(); i++) {
            Optional<BiEntityCondition> c = list.get(i).neverTarget();
            if (c.isPresent()) {
                try {
                    if (c.get().test(BiEntityCtx.of(holder(mob), target, mob.level()))) return true;
                } catch (RuntimeException ignored) {
                }
            }
        }
        return false;
    }

    public static boolean suppressesBrain(Mob mob) {
        List<Config> list = active(mob);
        for (int i = 0; i < list.size(); i++) if (list.get(i).removesBrain()) return true;
        return false;
    }

    static final class Applied {
        final Config cfg;
        final java.util.UUID modifierId;
        boolean pendingUndo;
        final boolean ownSelectors;
        final GoalSelector goals;
        final GoalSelector targets;
        final Set<Goal> added = Collections.newSetFromMap(new IdentityHashMap<>());
        final List<Pair<Integer, Goal>> removedGoals = new ArrayList<>();
        final List<Pair<Integer, Goal>> removedTargets = new ArrayList<>();
        final List<Pair<Integer, GatedGoal>> gated = new ArrayList<>(0);
        int replaces;
        boolean damageModifier;
        boolean brainStopped;

        private Applied(Config cfg, ResourceLocation powerId, boolean ownSelectors, GoalSelector goals, GoalSelector targets) {
            this.cfg = cfg;
            this.modifierId = java.util.UUID.nameUUIDFromBytes(("apoli:mob_ai/" + powerId).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            this.ownSelectors = ownSelectors;
            this.goals = goals;
            this.targets = targets;
        }

        static Applied apply(Mob mob, MobAiState state, ResourceLocation powerId, Config cfg) {
            GoalSelector vanillaGoals = ((dev.overgrown.apoli.mixin.mobai.MobGoalsAccessor) mob).apoli$goalSelector();
            GoalSelector vanillaTargets = ((dev.overgrown.apoli.mixin.mobai.MobGoalsAccessor) mob).apoli$targetSelector();
            if (state.brainMob == null || state.applied.isEmpty()) {
                state.brainMob = mob instanceof PlayerPilot || onlyAea(vanillaGoals, state) && onlyAea(vanillaTargets, state);
            }
            Applied a;
            if (state.brainMob) {
                a = new Applied(cfg, powerId, true, new GoalSelector(mob.level().getProfilerSupplier()), new GoalSelector(mob.level().getProfilerSupplier()));
            } else {
                a = new Applied(cfg, powerId, false, vanillaGoals, vanillaTargets);
                a.removeVanilla(state);
            }
            for (GoalSpecs.Spec spec : cfg.goals()) {
                Goal g = spec.create(mob);
                if (g != null) {
                    a.goals.addGoal(spec.priority(), g);
                    a.added.add(g);
                    a.claim(spec, g);
                    state.addedGoals.add(g);
                }
            }
            for (GoalSpecs.Spec spec : cfg.targets()) {
                Goal g = spec.create(mob);
                if (g != null) {
                    a.targets.addGoal(spec.priority(), g);
                    a.added.add(g);
                    a.claim(spec, g);
                    state.addedGoals.add(g);
                }
            }
            a.applyAttributes(mob, state);
            return a;
        }

        private void claim(GoalSpecs.Spec spec, Goal goal) {
            int parts = spec.replaces();
            if (parts == 0) return;
            if (goal instanceof GatedGoal gate) gated.add(Pair.of(parts, gate));
            else replaces |= parts;
        }

        int replaced() {
            int parts = replaces;
            for (int i = 0; i < gated.size(); i++) {
                Pair<Integer, GatedGoal> claim = gated.get(i);
                if ((parts | claim.getFirst()) != parts && claim.getSecond().open()) parts |= claim.getFirst();
            }
            return parts;
        }

        private static boolean onlyAea(GoalSelector selector, MobAiState state) {
            for (WrappedGoal w : selector.getAvailableGoals()) {
                if (!state.addedGoals.contains(w.getGoal())) return false;
            }
            return true;
        }

        void tick(Mob mob) {
            MobAiState state = state(mob);
            if (!ownSelectors && cfg.reapplyInterval() > 0 && !cfg.remove().isEmpty() && mob.tickCount % cfg.reapplyInterval() == 0) {
                removeVanilla(state);
            }
            if (ownSelectors && !mob.isNoAi() && mob.isAlive()) {
                if (mob.tickCount % 2 == 0) {
                    targets.tick();
                    goals.tick();
                } else {
                    targets.tickRunningGoals(false);
                    goals.tickRunningGoals(false);
                }
            }
            if (damageModifier && mob.tickCount % 10 == 0) refreshDamage(mob);
            if (!brainStopped && cfg.removesBrain() && mob.level() instanceof ServerLevel level) {
                brainStopped = true;
                try {
                    stopBrain(mob, level);
                } catch (RuntimeException ignored) {
                }
            }
        }

        @SuppressWarnings({"unchecked", "rawtypes"})
        private static void stopBrain(Mob mob, ServerLevel level) {
            ((Brain) mob.getBrain()).stopAll(level, mob);
        }

        private void removeVanilla(MobAiState state) {
            if (cfg.remove().isEmpty()) return;
            strip(goals, removedGoals, true, state);
            strip(targets, removedTargets, false, state);
        }

        private void strip(GoalSelector selector, List<Pair<Integer, Goal>> removed, boolean goalSide, MobAiState state) {
            List<WrappedGoal> matched = null;
            for (WrappedGoal w : selector.getAvailableGoals()) {
                Goal g = w.getGoal();
                if (state.addedGoals.contains(g)) continue;
                List<GoalCategories.Matcher> matchers = cfg.removeMatchers();
                for (int i = 0; i < matchers.size(); i++) {
                    GoalCategories.Matcher m = matchers.get(i);
                    if (goalSide ? m.goal(g) : m.target(g)) {
                        if (matched == null) matched = new ArrayList<>();
                        matched.add(w);
                        break;
                    }
                }
            }
            if (matched == null) return;
            for (WrappedGoal w : matched) {
                Goal g = w.getGoal();
                boolean known = false;
                for (Pair<Integer, Goal> p : removed) {
                    if (p.getSecond() == g) {
                        known = true;
                        break;
                    }
                }
                if (!known) removed.add(Pair.of(w.getPriority(), g));
                selector.removeGoal(g);
            }
        }

        private void applyAttributes(Mob mob, MobAiState state) {
            if (!cfg.needsAttackDamage()) return;
            AttributeMap map = body(mob).getAttributes();
            Map<Attribute, AttributeInstance> custom = ((AttributeMapAccessor) map).apoli$attributes();
            if (!map.hasAttribute(Attributes.ATTACK_DAMAGE)) {
                AttributeInstance inst = new AttributeInstance(Attributes.ATTACK_DAMAGE, i -> {});
                inst.setBaseValue(2.0D);
                custom.put(Attributes.ATTACK_DAMAGE, inst);
                state.injectedAttackDamage = true;
            }
            if (!map.hasAttribute(Attributes.ATTACK_KNOCKBACK)) {
                AttributeInstance inst = new AttributeInstance(Attributes.ATTACK_KNOCKBACK, i -> {});
                inst.setBaseValue(0.0D);
                custom.put(Attributes.ATTACK_KNOCKBACK, inst);
            }
            if (cfg.attackDamage().isPresent()) {
                AttributeInstance inst = map.getInstance(Attributes.ATTACK_DAMAGE);
                if (inst != null) {
                    inst.removeModifier(modifierId);
                    inst.addTransientModifier(new AttributeModifier(modifierId, "apoli:mob_ai attack_damage", cfg.attackDamage().get() - inst.getValue(),
                        AttributeModifier.Operation.ADDITION));
                    damageModifier = true;
                }
            }
        }

        private void refreshDamage(Mob mob) {
            AttributeInstance inst = body(mob).getAttributes().getInstance(Attributes.ATTACK_DAMAGE);
            if (inst == null || cfg.attackDamage().isEmpty()) return;
            double want = cfg.attackDamage().get();
            if (Math.abs(inst.getValue() - want) < 1.0E-6D) return;
            inst.removeModifier(modifierId);
            inst.addTransientModifier(new AttributeModifier(modifierId, "apoli:mob_ai attack_damage", want - inst.getValue(), AttributeModifier.Operation.ADDITION));
        }

        void undo(Mob mob, MobAiState state) {
            for (Goal g : added) {
                goals.removeGoal(g);
                targets.removeGoal(g);
                state.addedGoals.remove(g);
            }
            added.clear();
            if (!ownSelectors) {
                restore(goals, removedGoals, true);
                restore(targets, removedTargets, false);
            }
            removedGoals.clear();
            removedTargets.clear();
            if (damageModifier) {
                AttributeInstance inst = body(mob).getAttributes().getInstance(Attributes.ATTACK_DAMAGE);
                if (inst != null) inst.removeModifier(modifierId);
                damageModifier = false;
            }
            if (state.applied.size() <= 1) state.brainMob = null;
        }

        private static void restore(GoalSelector selector, List<Pair<Integer, Goal>> removed, boolean goalSide) {
            List<Goal> present = new ArrayList<>();
            for (WrappedGoal w : selector.getAvailableGoals()) present.add(w.getGoal());
            for (Pair<Integer, Goal> p : removed) {
                Goal g = p.getSecond();
                boolean dup = false;
                boolean attack = goalSide && (GoalCategories.matchesGoal("melee", g) || GoalCategories.matchesGoal("ranged", g));
                for (Goal other : present) {
                    if (other == g || other.getClass() == g.getClass()
                        || (attack && (GoalCategories.matchesGoal("melee", other) || GoalCategories.matchesGoal("ranged", other)))) {
                        dup = true;
                        break;
                    }
                }
                if (!dup) selector.addGoal(p.getFirst(), g);
            }
        }
    }
}
