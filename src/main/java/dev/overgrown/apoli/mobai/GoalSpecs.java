package dev.overgrown.apoli.mobai;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.mobai.goal.AiCollectGoal;
import dev.overgrown.apoli.mobai.goal.AiCustomGoal;
import dev.overgrown.apoli.mobai.goal.AiDefendGoal;
import dev.overgrown.apoli.mobai.goal.AiExploreGoal;
import dev.overgrown.apoli.mobai.goal.AiFarmGoal;
import dev.overgrown.apoli.mobai.goal.AiFleeGoal;
import dev.overgrown.apoli.mobai.goal.AiFollowGoal;
import dev.overgrown.apoli.mobai.goal.AiGotoGoal;
import dev.overgrown.apoli.mobai.goal.AiLookAtGoal;
import dev.overgrown.apoli.mobai.goal.AiMeleeGoal;
import dev.overgrown.apoli.mobai.goal.AiMineGoal;
import dev.overgrown.apoli.mobai.goal.AiRetaliateGoal;
import dev.overgrown.apoli.mobai.goal.AiTargetActionGoal;
import dev.overgrown.apoli.mobai.goal.AiTargetGoal;
import dev.overgrown.apoli.mobai.goal.AiTunnelGoal;
import dev.overgrown.apoli.mobai.goal.AiWanderGoal;
import dev.overgrown.apoli.mobai.goal.BlockSet;
import dev.overgrown.apoli.mobai.goal.GatedGoal;
import dev.overgrown.apoli.action.BiEntityAction;
import dev.overgrown.apoli.action.EntityAction;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.codec.SingleOrList;
import dev.overgrown.apoli.condition.BiEntityCondition;
import dev.overgrown.apoli.condition.BlockCondition;
import dev.overgrown.apoli.condition.EntityCondition;
import dev.overgrown.apoli.condition.ItemCondition;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public final class GoalSpecs {
    private GoalSpecs() {}

    private static final Map<String, Goal.Flag> CONTROLS = Map.of(
        "move", Goal.Flag.MOVE, "look", Goal.Flag.LOOK, "jump", Goal.Flag.JUMP, "target", Goal.Flag.TARGET);

    private static final Codec<Goal.Flag> CONTROL = Codec.STRING.comapFlatMap(s -> {
        Goal.Flag f = CONTROLS.get(s.toLowerCase(Locale.ROOT));
        return f != null ? DataResult.success(f) : DataResult.error(() -> "Unknown goal control '" + s + "' (use move, look, jump or target)");
    }, f -> CONTROLS.entrySet().stream().filter(e -> e.getValue() == f).map(Map.Entry::getKey).findFirst().orElse("move"));

    public interface Spec {
        String type();
        int priority();
        Optional<EntityCondition> condition();
        Goal build(Mob mob);

        default boolean melee() {
            return false;
        }

        default int replaces() {
            return 0;
        }

        default Goal create(Mob mob) {
            Goal g = build(mob);
            if (g == null) return null;
            return condition().isPresent() ? new GatedGoal(g, condition().get(), mob) : g;
        }
    }

    private static <A> MapCodec<Optional<A>> opt(String name, Codec<A> codec) {
        return LoggedOptionalField.strict(name, codec);
    }

    private static String key(String type) {
        String s = type.toLowerCase(Locale.ROOT);
        if (s.startsWith("apoli:")) return s.substring(6);
        return s.startsWith("aea:") ? s.substring(4) : s;
    }

    public record Wander(int priority, double speed, int interval, int horizontal, int vertical, Optional<EntityCondition> condition) implements Spec {
        static final MapCodec<Wander> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.optionalFieldOf("priority", 6).forGetter(Wander::priority),
            Codec.DOUBLE.optionalFieldOf("speed", 1.0D).forGetter(Wander::speed),
            Codec.INT.optionalFieldOf("interval", 120).forGetter(Wander::interval),
            Codec.INT.optionalFieldOf("horizontal_range", 10).forGetter(Wander::horizontal),
            Codec.INT.optionalFieldOf("vertical_range", 7).forGetter(Wander::vertical),
            opt("condition", EntityCondition.CODEC).forGetter(Wander::condition)
        ).apply(i, Wander::new));

        @Override public String type() { return "apoli:wander"; }

        @Override public int replaces() { return ReplaceableAi.ACTIONS; }

        @Override
        public Goal build(Mob mob) {
            return mob instanceof PathfinderMob p ? new AiWanderGoal(p, speed, interval, horizontal, vertical) : null;
        }
    }

    public record LookAround(int priority, Optional<EntityCondition> condition) implements Spec {
        static final MapCodec<LookAround> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.optionalFieldOf("priority", 8).forGetter(LookAround::priority),
            opt("condition", EntityCondition.CODEC).forGetter(LookAround::condition)
        ).apply(i, LookAround::new));

        @Override public String type() { return "apoli:look_around"; }

        @Override public int replaces() { return ReplaceableAi.LOOKING; }

        @Override
        public Goal build(Mob mob) {
            return new RandomLookAroundGoal(mob);
        }
    }

    public record LookAt(int priority, double range, float chance, Optional<BiEntityCondition> bientityCondition, Optional<EntityCondition> condition) implements Spec {
        static final MapCodec<LookAt> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.optionalFieldOf("priority", 7).forGetter(LookAt::priority),
            Codec.DOUBLE.optionalFieldOf("range", 8.0D).forGetter(LookAt::range),
            Codec.FLOAT.optionalFieldOf("chance", 0.02F).forGetter(LookAt::chance),
            opt("bientity_condition", BiEntityCondition.CODEC).forGetter(LookAt::bientityCondition),
            opt("condition", EntityCondition.CODEC).forGetter(LookAt::condition)
        ).apply(i, LookAt::new));

        @Override public String type() { return "apoli:look_at"; }

        @Override public int replaces() { return ReplaceableAi.LOOKING; }

        @Override
        public Goal build(Mob mob) {
            return new AiLookAtGoal(mob, range, chance, bientityCondition);
        }
    }

    public record MeleeAttack(int priority, double speed, boolean pauseWhenIdle, int attackCooldown, Optional<EntityCondition> condition) implements Spec {
        static final MapCodec<MeleeAttack> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.optionalFieldOf("priority", 2).forGetter(MeleeAttack::priority),
            Codec.DOUBLE.optionalFieldOf("speed", 1.0D).forGetter(MeleeAttack::speed),
            Codec.BOOL.optionalFieldOf("pause_when_idle", false).forGetter(MeleeAttack::pauseWhenIdle),
            Codec.intRange(0, 72000).optionalFieldOf("attack_cooldown", 0).forGetter(MeleeAttack::attackCooldown),
            opt("condition", EntityCondition.CODEC).forGetter(MeleeAttack::condition)
        ).apply(i, MeleeAttack::new));

        @Override public String type() { return "apoli:melee_attack"; }

        @Override public int replaces() { return ReplaceableAi.ACTIONS; }

        @Override public boolean melee() { return true; }

        @Override
        public Goal build(Mob mob) {
            return mob instanceof PathfinderMob p ? new AiMeleeGoal(p, speed, pauseWhenIdle, attackCooldown) : null;
        }
    }

    public record Follow(int priority, String target, Optional<BiEntityCondition> bientityCondition, double speed, double startDistance,
                         double stopDistance, double range, double teleportDistance, Optional<EntityCondition> condition) implements Spec {
        static final MapCodec<Follow> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.optionalFieldOf("priority", 4).forGetter(Follow::priority),
            Codec.STRING.optionalFieldOf("target", "owner").forGetter(Follow::target),
            opt("bientity_condition", BiEntityCondition.CODEC).forGetter(Follow::bientityCondition),
            Codec.DOUBLE.optionalFieldOf("speed", 1.0D).forGetter(Follow::speed),
            Codec.DOUBLE.optionalFieldOf("start_distance", 6.0D).forGetter(Follow::startDistance),
            Codec.DOUBLE.optionalFieldOf("stop_distance", 2.5D).forGetter(Follow::stopDistance),
            Codec.DOUBLE.optionalFieldOf("range", 16.0D).forGetter(Follow::range),
            Codec.DOUBLE.optionalFieldOf("teleport_distance", 0.0D).forGetter(Follow::teleportDistance),
            opt("condition", EntityCondition.CODEC).forGetter(Follow::condition)
        ).apply(i, Follow::new));

        @Override public String type() { return "apoli:follow"; }

        @Override public int replaces() { return ReplaceableAi.ACTIONS; }

        @Override
        public Goal build(Mob mob) {
            boolean owner = !"nearest".equalsIgnoreCase(target);
            return new AiFollowGoal(mob, owner, bientityCondition, speed, startDistance, stopDistance, range, teleportDistance);
        }
    }

    public record Flee(int priority, double range, double speed, double fastSpeed, Optional<BiEntityCondition> bientityCondition, Optional<EntityCondition> condition) implements Spec {
        static final MapCodec<Flee> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.optionalFieldOf("priority", 1).forGetter(Flee::priority),
            Codec.DOUBLE.optionalFieldOf("range", 8.0D).forGetter(Flee::range),
            Codec.DOUBLE.optionalFieldOf("speed", 1.0D).forGetter(Flee::speed),
            Codec.DOUBLE.optionalFieldOf("fast_speed", 1.25D).forGetter(Flee::fastSpeed),
            opt("bientity_condition", BiEntityCondition.CODEC).forGetter(Flee::bientityCondition),
            opt("condition", EntityCondition.CODEC).forGetter(Flee::condition)
        ).apply(i, Flee::new));

        @Override public String type() { return "apoli:flee"; }

        @Override public int replaces() { return ReplaceableAi.ACTIONS; }

        @Override
        public Goal build(Mob mob) {
            return mob instanceof PathfinderMob p ? new AiFleeGoal(p, range, speed, fastSpeed, bientityCondition) : null;
        }
    }

    public record Custom(int priority, List<Goal.Flag> controls, Optional<EntityCondition> startCondition, Optional<EntityCondition> continueCondition,
                         Optional<EntityAction> startAction, Optional<EntityAction> tickAction, Optional<EntityAction> stopAction,
                         int interval, int duration, int cooldown) implements Spec {
        static final MapCodec<Custom> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.optionalFieldOf("priority", 3).forGetter(Custom::priority),
            CONTROL.listOf().optionalFieldOf("controls", List.of()).forGetter(Custom::controls),
            opt("start_condition", EntityCondition.CODEC).forGetter(Custom::startCondition),
            opt("continue_condition", EntityCondition.CODEC).forGetter(Custom::continueCondition),
            opt("start_action", EntityAction.CODEC).forGetter(Custom::startAction),
            opt("tick_action", EntityAction.CODEC).forGetter(Custom::tickAction),
            opt("stop_action", EntityAction.CODEC).forGetter(Custom::stopAction),
            Codec.INT.optionalFieldOf("interval", 1).forGetter(Custom::interval),
            Codec.INT.optionalFieldOf("duration", 0).forGetter(Custom::duration),
            Codec.INT.optionalFieldOf("cooldown", 0).forGetter(Custom::cooldown)
        ).apply(i, Custom::new));

        @Override public String type() { return "apoli:custom"; }

        @Override public Optional<EntityCondition> condition() { return Optional.empty(); }

        @Override
        public Goal build(Mob mob) {
            EnumSet<Goal.Flag> flags = EnumSet.noneOf(Goal.Flag.class);
            flags.addAll(controls);
            return new AiCustomGoal(mob, flags, startCondition, continueCondition, startAction, tickAction, stopAction, interval, duration, cooldown);
        }
    }

    public record TargetAction(int priority, List<Goal.Flag> controls, double minDistance, double maxDistance, boolean mustSee,
                               Optional<BiEntityCondition> bientityCondition, Optional<EntityAction> entityAction,
                               Optional<BiEntityAction> bientityAction, int cooldown, int duration, Optional<EntityCondition> condition) implements Spec {
        static final MapCodec<TargetAction> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.optionalFieldOf("priority", 2).forGetter(TargetAction::priority),
            CONTROL.listOf().optionalFieldOf("controls", List.of()).forGetter(TargetAction::controls),
            Codec.DOUBLE.optionalFieldOf("min_distance", 0.0D).forGetter(TargetAction::minDistance),
            Codec.DOUBLE.optionalFieldOf("max_distance", 16.0D).forGetter(TargetAction::maxDistance),
            Codec.BOOL.optionalFieldOf("must_see", true).forGetter(TargetAction::mustSee),
            opt("bientity_condition", BiEntityCondition.CODEC).forGetter(TargetAction::bientityCondition),
            opt("entity_action", EntityAction.CODEC).forGetter(TargetAction::entityAction),
            opt("bientity_action", BiEntityAction.CODEC).forGetter(TargetAction::bientityAction),
            Codec.INT.optionalFieldOf("cooldown", 20).forGetter(TargetAction::cooldown),
            Codec.INT.optionalFieldOf("duration", 0).forGetter(TargetAction::duration),
            opt("condition", EntityCondition.CODEC).forGetter(TargetAction::condition)
        ).apply(i, TargetAction::new));

        @Override public String type() { return "apoli:target_action"; }

        @Override
        public Goal build(Mob mob) {
            EnumSet<Goal.Flag> flags = EnumSet.noneOf(Goal.Flag.class);
            flags.addAll(controls);
            return new AiTargetActionGoal(mob, flags, minDistance, maxDistance, mustSee, bientityCondition, entityAction, bientityAction, cooldown, duration);
        }
    }

    public record Target(int priority, Optional<Double> range, boolean mustSee, int interval, Optional<BiEntityCondition> bientityCondition, Optional<EntityCondition> condition) implements Spec {
        static final MapCodec<Target> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.optionalFieldOf("priority", 2).forGetter(Target::priority),
            Codec.DOUBLE.optionalFieldOf("range").forGetter(Target::range),
            Codec.BOOL.optionalFieldOf("must_see", true).forGetter(Target::mustSee),
            Codec.INT.optionalFieldOf("interval", 10).forGetter(Target::interval),
            opt("bientity_condition", BiEntityCondition.CODEC).forGetter(Target::bientityCondition),
            opt("condition", EntityCondition.CODEC).forGetter(Target::condition)
        ).apply(i, Target::new));

        @Override public String type() { return "apoli:target"; }

        @Override public int replaces() { return ReplaceableAi.TARGETS; }

        @Override
        public Goal build(Mob mob) {
            return new AiTargetGoal(mob, range, mustSee, interval, bientityCondition);
        }
    }

    public record Retaliate(int priority, Optional<BiEntityCondition> bientityCondition, boolean alertOthers, double alertRange, Optional<EntityCondition> condition) implements Spec {
        static final MapCodec<Retaliate> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.optionalFieldOf("priority", 1).forGetter(Retaliate::priority),
            opt("bientity_condition", BiEntityCondition.CODEC).forGetter(Retaliate::bientityCondition),
            Codec.BOOL.optionalFieldOf("alert_others", false).forGetter(Retaliate::alertOthers),
            Codec.DOUBLE.optionalFieldOf("alert_range", 10.0D).forGetter(Retaliate::alertRange),
            opt("condition", EntityCondition.CODEC).forGetter(Retaliate::condition)
        ).apply(i, Retaliate::new));

        @Override public String type() { return "apoli:retaliate"; }

        @Override public int replaces() { return ReplaceableAi.TARGETS; }

        @Override
        public Goal build(Mob mob) {
            return new AiRetaliateGoal(mob, bientityCondition, alertOthers, alertRange);
        }
    }

    public record Defend(int priority, String protect, Optional<BiEntityCondition> protectCondition, double range,
                         boolean attackers, boolean attacked, int interval, Optional<BiEntityCondition> bientityCondition,
                         Optional<EntityCondition> condition) implements Spec {
        static final MapCodec<Defend> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.optionalFieldOf("priority", 1).forGetter(Defend::priority),
            Codec.STRING.optionalFieldOf("protect", "owner").forGetter(Defend::protect),
            opt("protect_condition", BiEntityCondition.CODEC).forGetter(Defend::protectCondition),
            Codec.DOUBLE.optionalFieldOf("range", 16.0D).forGetter(Defend::range),
            Codec.BOOL.optionalFieldOf("attackers", true).forGetter(Defend::attackers),
            Codec.BOOL.optionalFieldOf("attacked", true).forGetter(Defend::attacked),
            Codec.INT.optionalFieldOf("interval", 10).forGetter(Defend::interval),
            opt("bientity_condition", BiEntityCondition.CODEC).forGetter(Defend::bientityCondition),
            opt("condition", EntityCondition.CODEC).forGetter(Defend::condition)
        ).apply(i, Defend::new));

        @Override public String type() { return "apoli:defend"; }

        @Override public int replaces() { return ReplaceableAi.TARGETS; }

        @Override
        public Goal build(Mob mob) {
            boolean owner = !"nearest".equalsIgnoreCase(protect);
            return new AiDefendGoal(mob, owner, protectCondition, range, attackers, attacked, interval, bientityCondition);
        }
    }

    public record Goto(int priority, double x, double y, double z, double range, double speed, Optional<EntityCondition> condition) implements Spec {
        static final MapCodec<Goto> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.optionalFieldOf("priority", 4).forGetter(Goto::priority),
            Codec.DOUBLE.fieldOf("x").forGetter(Goto::x),
            Codec.DOUBLE.fieldOf("y").forGetter(Goto::y),
            Codec.DOUBLE.fieldOf("z").forGetter(Goto::z),
            Codec.DOUBLE.optionalFieldOf("range", 1.0D).forGetter(Goto::range),
            Codec.DOUBLE.optionalFieldOf("speed", 1.0D).forGetter(Goto::speed),
            opt("condition", EntityCondition.CODEC).forGetter(Goto::condition)
        ).apply(i, Goto::new));

        @Override public String type() { return "apoli:goto"; }

        @Override
        public Goal build(Mob mob) {
            return mob instanceof PlayerPilot p ? new AiGotoGoal(p, x, y, z, range, speed) : null;
        }
    }

    public record Mine(int priority, List<String> blocks, Optional<BlockCondition> blockCondition, int searchRange, int amount,
                       boolean collect, double speed, Optional<EntityCondition> condition) implements Spec {
        static final MapCodec<Mine> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.optionalFieldOf("priority", 5).forGetter(Mine::priority),
            SingleOrList.of(Codec.STRING).optionalFieldOf("blocks", List.of()).forGetter(Mine::blocks),
            opt("block_condition", BlockCondition.CODEC).forGetter(Mine::blockCondition),
            Codec.INT.optionalFieldOf("search_range", 32).forGetter(Mine::searchRange),
            Codec.INT.optionalFieldOf("amount", 0).forGetter(Mine::amount),
            Codec.BOOL.optionalFieldOf("collect", true).forGetter(Mine::collect),
            Codec.DOUBLE.optionalFieldOf("speed", 1.0D).forGetter(Mine::speed),
            opt("condition", EntityCondition.CODEC).forGetter(Mine::condition)
        ).apply(i, Mine::new));

        @Override public String type() { return "apoli:mine"; }

        @Override
        public Goal build(Mob mob) {
            if (!(mob instanceof PlayerPilot p) || (blocks.isEmpty() && blockCondition.isEmpty())) return null;
            BlockSet set = new BlockSet(blocks);
            java.util.function.Predicate<net.minecraft.world.level.block.state.BlockState> states = blocks.isEmpty()
                ? st -> !st.isAir() && st.getFluidState().isEmpty() : set;
            return new AiMineGoal(p, states, blockCondition, Math.min(searchRange, 64), amount, collect, speed);
        }
    }

    public record Collect(int priority, Optional<ItemCondition> itemCondition, double range, double speed, Optional<EntityCondition> condition) implements Spec {
        static final MapCodec<Collect> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.optionalFieldOf("priority", 4).forGetter(Collect::priority),
            opt("item_condition", ItemCondition.CODEC).forGetter(Collect::itemCondition),
            Codec.DOUBLE.optionalFieldOf("range", 16.0D).forGetter(Collect::range),
            Codec.DOUBLE.optionalFieldOf("speed", 1.0D).forGetter(Collect::speed),
            opt("condition", EntityCondition.CODEC).forGetter(Collect::condition)
        ).apply(i, Collect::new));

        @Override public String type() { return "apoli:collect"; }

        @Override
        public Goal build(Mob mob) {
            return mob instanceof PlayerPilot p ? new AiCollectGoal(p, itemCondition, Math.min(range, 64.0D), speed) : null;
        }
    }

    public record Farm(int priority, int range, boolean replant, boolean collect, double speed, Optional<EntityCondition> condition) implements Spec {
        static final MapCodec<Farm> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.optionalFieldOf("priority", 5).forGetter(Farm::priority),
            Codec.INT.optionalFieldOf("range", 16).forGetter(Farm::range),
            Codec.BOOL.optionalFieldOf("replant", true).forGetter(Farm::replant),
            Codec.BOOL.optionalFieldOf("collect", true).forGetter(Farm::collect),
            Codec.DOUBLE.optionalFieldOf("speed", 1.0D).forGetter(Farm::speed),
            opt("condition", EntityCondition.CODEC).forGetter(Farm::condition)
        ).apply(i, Farm::new));

        @Override public String type() { return "apoli:farm"; }

        @Override
        public Goal build(Mob mob) {
            return mob instanceof PlayerPilot p ? new AiFarmGoal(p, Math.min(range, 64), replant, collect, speed) : null;
        }
    }

    public record Explore(int priority, int distance, double speed, Optional<EntityCondition> condition) implements Spec {
        static final MapCodec<Explore> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.optionalFieldOf("priority", 7).forGetter(Explore::priority),
            Codec.INT.optionalFieldOf("distance", 64).forGetter(Explore::distance),
            Codec.DOUBLE.optionalFieldOf("speed", 1.0D).forGetter(Explore::speed),
            opt("condition", EntityCondition.CODEC).forGetter(Explore::condition)
        ).apply(i, Explore::new));

        @Override public String type() { return "apoli:explore"; }

        @Override
        public Goal build(Mob mob) {
            return mob instanceof PlayerPilot p ? new AiExploreGoal(p, Math.min(distance, 256), speed) : null;
        }
    }

    public record Tunnel(int priority, int length, int width, int height, double speed, Optional<EntityCondition> condition) implements Spec {
        static final MapCodec<Tunnel> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.optionalFieldOf("priority", 5).forGetter(Tunnel::priority),
            Codec.INT.optionalFieldOf("length", 32).forGetter(Tunnel::length),
            Codec.INT.optionalFieldOf("width", 1).forGetter(Tunnel::width),
            Codec.INT.optionalFieldOf("height", 2).forGetter(Tunnel::height),
            Codec.DOUBLE.optionalFieldOf("speed", 1.0D).forGetter(Tunnel::speed),
            opt("condition", EntityCondition.CODEC).forGetter(Tunnel::condition)
        ).apply(i, Tunnel::new));

        @Override public String type() { return "apoli:tunnel"; }

        @Override
        public Goal build(Mob mob) {
            return mob instanceof PlayerPilot p ? new AiTunnelGoal(p, length, width, height, speed) : null;
        }
    }

    private static final Map<String, MapCodec<? extends Spec>> GOALS = Map.ofEntries(
        Map.entry("wander", Wander.CODEC), Map.entry("look_around", LookAround.CODEC), Map.entry("look_at", LookAt.CODEC),
        Map.entry("melee_attack", MeleeAttack.CODEC), Map.entry("follow", Follow.CODEC), Map.entry("flee", Flee.CODEC),
        Map.entry("custom", Custom.CODEC), Map.entry("target_action", TargetAction.CODEC), Map.entry("goto", Goto.CODEC),
        Map.entry("mine", Mine.CODEC), Map.entry("collect", Collect.CODEC), Map.entry("farm", Farm.CODEC),
        Map.entry("explore", Explore.CODEC), Map.entry("tunnel", Tunnel.CODEC));

    private static final Map<String, MapCodec<? extends Spec>> TARGETS = Map.of(
        "target", Target.CODEC, "retaliate", Retaliate.CODEC, "defend", Defend.CODEC);

    private static Codec<Spec> dispatch(Map<String, MapCodec<? extends Spec>> types, String label) {
        Codec<String> typeCodec = Codec.STRING.comapFlatMap(
            s -> types.containsKey(key(s)) ? DataResult.success("apoli:" + key(s))
                : DataResult.error(() -> "Unknown mob_ai " + label + " type '" + s + "'. Known: apoli:" + String.join(", apoli:", types.keySet())),
            s -> s);
        return typeCodec.dispatch("type", Spec::type, t -> types.get(key(t)).codec());
    }

    public static final Codec<Spec> GOAL = dispatch(GOALS, "goal");
    public static final Codec<Spec> TARGET = dispatch(TARGETS, "target");
}
