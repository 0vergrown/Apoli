package dev.overgrown.apoli.mobai;

import dev.overgrown.apoli.mobai.route.Route;
import dev.overgrown.apoli.mobai.route.RouteFinder;
import dev.overgrown.apoli.mobai.route.RouteGoal;
import dev.overgrown.apoli.mobai.route.RouteRules;
import dev.overgrown.apoli.mobai.route.RouteWorld;
import dev.overgrown.apoli.mobai.route.Step;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * A player's navigation: routes come from {@link RouteFinder}, which knows the moves a player can make (sprinting,
 * gap jumps, ladders, swimming, and, when allowed, breaking and placing blocks). Goals use it like any navigation.
 * The route is followed by {@link PlayerAi}, which sends it to the player's game to steer.
 */
public final class PlayerNavigation extends GroundPathNavigation implements Repathable {
    /** Routes searched per server tick, across all players. */
    private static final int SEARCHES_PER_TICK = 4;
    private static long searchTick;
    private static int searches;
    private static int nextId;

    private final PlayerPilot pilot;
    private long lastSearch = -100L;
    private int lastIndex = -1;
    private int still;
    private long failedAt = Long.MIN_VALUE;
    /** After a search that used up its nodes and found nothing: where it went from and to, and when to try again. */
    @Nullable
    private BlockPos failFrom, failTo;
    private long retryAt;
    private int backoff;

    PlayerNavigation(PlayerPilot pilot, Level level) {
        super(pilot, level);
        this.pilot = pilot;
        setCanFloat(true);
    }

    /** A path made of route steps: node i is where the feet end after step i. */
    public static final class RoutePath extends Path {
        public final Route route;
        public final int id;
        final RouteGoal goal;
        final BlockPos target;
        final int accuracy;
        final long foundAt;

        RoutePath(Route route, RouteGoal goal, BlockPos target, int accuracy, long foundAt) {
            super(nodes(route), target, route.reached);
            this.route = route;
            this.goal = goal;
            this.target = target;
            this.accuracy = accuracy;
            this.foundAt = foundAt;
            this.id = ++nextId;
        }

        private static List<Node> nodes(Route r) {
            List<Node> list = new ArrayList<>(r.size());
            for (Step s : r.steps) list.add(new Node(s.x, s.y, s.z));
            return list;
        }

        public int index() {
            return getNextNodeIndex();
        }

        public boolean leadsTo(RouteGoal g) {
            return goal == g;
        }

        @Nullable
        public Step step() {
            int i = getNextNodeIndex();
            return i < route.size() ? route.steps.get(i) : null;
        }
    }

    /** When a search last found no way at all. */
    public long failedAt() {
        return failedAt;
    }

    @Nullable
    public RoutePath route() {
        return path instanceof RoutePath rp && !rp.isDone() ? rp : null;
    }

    @Override
    protected boolean canUpdatePath() {
        return pilot.player != null || super.canUpdatePath();
    }

    @Override
    @Nullable
    public BlockPos getTargetPos() {
        return path instanceof RoutePath rp ? rp.target : super.getTargetPos();
    }

    @Override
    @Nullable
    protected Path createPath(Set<BlockPos> targets, int regionOffset, boolean offsetUpward, int accuracy, float followRange) {
        ServerPlayer player = pilot.player;
        if (player == null) return super.createPath(targets, regionOffset, offsetUpward, accuracy, followRange);
        if (targets.isEmpty()) return null;
        BlockPos target = targets.iterator().next();
        RoutePath current = route();
        long now = level.getGameTime();
        // Keep the route while it still leads to (nearly) the same place: goals ask again every few ticks.
        if (current != null && current.accuracy == accuracy && (targets.contains(current.target)
            || (now - current.foundAt < 10 && current.target.distManhattan(target) <= 2)
            || (current.route.reached && current.target.closerThan(target, 1.5D) && now - current.foundAt < 40))) {
            return current;
        }
        double range = Math.max(0, accuracy);
        RouteGoal goal;
        if (targets.size() == 1) {
            goal = RouteGoal.near(target.getX() + 0.5D, target.getY(), target.getZ() + 0.5D, range);
        } else {
            List<RouteGoal> all = new ArrayList<>();
            for (BlockPos t : targets) all.add(RouteGoal.near(t.getX() + 0.5D, t.getY(), t.getZ() + 0.5D, range));
            goal = anyOf(all);
        }
        return find(goal, target, accuracy, current);
    }

    /** A route to wherever the goal says, for the player goals; null when none was found (or none could be searched yet). */
    @Nullable
    public RoutePath createRoute(RouteGoal goal, BlockPos target) {
        RoutePath current = route();
        if (current != null && current.goal == goal) return current;
        return find(goal, target, 0, current);
    }

    public boolean moveTo(RouteGoal goal, BlockPos target, double speed) {
        Path p = createRoute(goal, target);
        return p != null && moveTo(p, speed);
    }

    @Nullable
    private RoutePath find(RouteGoal goal, BlockPos target, int accuracy, @Nullable RoutePath fallback) {
        ServerPlayer player = pilot.player;
        long now = level.getGameTime();
        if (searchTick != now) {
            searchTick = now;
            searches = 0;
        }
        // One search per player every few ticks, and only a few in all each tick.
        if (searches >= SEARCHES_PER_TICK || now - lastSearch < 4) return fallback;
        BlockPos feet = feet(player);
        // A long search just found nothing from about here to about there: give it a while before trying again.
        boolean sameAsFailed = failFrom != null && failFrom.distManhattan(feet) <= 2 && failTo.distManhattan(target) <= 2;
        if (sameAsFailed && now < retryAt) return fallback;
        searches++;
        lastSearch = now;
        if (goal.isEnd(feet.getX(), feet.getY(), feet.getZ())) {
            return new RoutePath(new Route(feet.getX(), feet.getY(), feet.getZ(), List.of(), true), goal, target, accuracy, now);
        }
        MobPathingPower.Config cfg = MobPathingPower.config(pilot);
        ResolvedPath resolved = cfg == null ? null : ResolvedPath.of(pilot);
        RouteRules rules = rules(player, cfg, resolved);
        PlayerRouteWorld world = new PlayerRouteWorld(player, resolved, cfg == null ? java.util.Optional.empty() : cfg.neverBreak());
        Route r;
        try {
            level.getProfiler().push("apoli_route");
            r = RouteFinder.find(world, rules, goal, feet.getX(), feet.getY(), feet.getZ());
        } finally {
            level.getProfiler().pop();
        }
        if (r == null) {
            failedAt = now;
            if (rules.exhausted) {
                backoff = sameAsFailed ? Math.min(100, backoff * 2) : 20;
                failFrom = feet;
                failTo = target.immutable();
                retryAt = now + backoff;
            }
            return null;
        }
        failFrom = null;
        failTo = null;
        lastIndex = -1;
        still = 0;
        return new RoutePath(r, goal, target, accuracy, now);
    }

    static RouteRules rules(ServerPlayer player, @Nullable MobPathingPower.Config cfg, @Nullable ResolvedPath resolved) {
        RouteRules rules = new RouteRules();
        if (cfg != null) {
            rules.breakBlocks = cfg.allowBreak();
            rules.placeBlocks = cfg.allowPlace();
            rules.parkour = cfg.allowParkour();
            rules.sprint = cfg.allowSprint();
            if (resolved != null && resolved.drop >= 0) rules.maxFall = resolved.drop;
            if (rules.placeBlocks) rules.throwaway = throwaway(player, cfg.throwaway());
        }
        if (player.getAbilities().invulnerable) rules.maxFall = Math.max(rules.maxFall, 64);
        if (player.getFoodData().getFoodLevel() <= 6) rules.sprint = false;
        return rules;
    }

    /** How many placeable blocks of the throwaway list the player carries (any amount in creative). */
    static int throwaway(ServerPlayer player, List<Item> items) {
        int n = 0;
        var inv = player.getInventory();
        for (int i = 0; i < 36; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && items.contains(s.getItem())) n += s.getCount();
        }
        return n > 0 && player.getAbilities().instabuild ? 64 : n;
    }

    /** Where the route starts: the block the feet are in, or the one they will land in when in the air. */
    static BlockPos feet(ServerPlayer player) {
        int x = Mth.floor(player.getX()), y = Mth.floor(player.getY() + 0.5D), z = Mth.floor(player.getZ());
        if (!player.onGround() && !player.isInWater() && !player.onClimbable()) {
            for (int i = 0; i < 4; i++) {
                if (RouteBlocks.solid(player.level(), new BlockPos(x, y - 1, z))) break;
                y--;
            }
        }
        return new BlockPos(x, y, z);
    }

    private static RouteGoal anyOf(List<RouteGoal> goals) {
        return new RouteGoal() {
            @Override
            public boolean isEnd(int x, int y, int z) {
                for (RouteGoal g : goals) if (g.isEnd(x, y, z)) return true;
                return false;
            }

            @Override
            public double heuristic(int x, int y, int z) {
                double best = Double.MAX_VALUE;
                for (RouteGoal g : goals) best = Math.min(best, g.heuristic(x, y, z));
                return best;
            }
        };
    }

    @Override
    public boolean moveTo(@Nullable Path path, double speed) {
        if (pilot.player == null || !(path instanceof RoutePath)) return super.moveTo(path, speed);
        if (path != this.path) {
            this.path = path;
            lastIndex = -1;
            still = 0;
        }
        this.speedModifier = speed;
        return !path.isDone();
    }

    /** Tracks progress along the route from where the player's feet are; finding the next steps is the player's game's job. */
    @Override
    public void tick() {
        ServerPlayer player = pilot.player;
        if (player == null) {
            super.tick();
            return;
        }
        tick++;
        if (!(path instanceof RoutePath rp)) {
            if (path != null) path = null;
            return;
        }
        if (rp.isDone()) {
            // A route that only got closer: carry on from its end.
            if (!rp.route.reached && level.getGameTime() - rp.foundAt > 5) {
                RoutePath next = find(rp.goal, rp.target, rp.accuracy, null);
                if (next != null && next.route.size() > 0) path = next;
            }
            return;
        }
        int fx = Mth.floor(player.getX()), fy = Mth.floor(player.getY() + 0.5D), fz = Mth.floor(player.getZ());
        boolean footing = player.onGround() || player.isInWater() || player.onClimbable();
        int i = rp.route.locate(rp.getNextNodeIndex(), fx, fy, fz, footing);
        rp.setNextNodeIndex(i);
        if (rp.isDone()) return;
        if (i != lastIndex) {
            lastIndex = i;
            still = 0;
        } else if (!PlayerWork.busy(player)) {
            still++;
        }
        // Knocked off the route, or stuck on one step for a while: look again from here.
        boolean off = rp.route.distanceSq(player.getX(), player.getY(), player.getZ()) > 9.0D;
        if (off || still > 80) {
            RoutePath next = find(rp.goal, rp.target, rp.accuracy, null);
            if (next != null) {
                path = next;
            } else if (still > 160) {
                stop();
            }
            if (still > 80) still = 40;
        }
    }

    @Override
    public void apoli$repath() {
        if (path instanceof RoutePath rp && !rp.isDone()) {
            RoutePath next = find(rp.goal, rp.target, rp.accuracy, null);
            if (next != null) path = next;
        }
    }

    @Override
    public boolean isStuck() {
        return pilot.player == null ? super.isStuck() : still > 120;
    }

    @Override
    public void stop() {
        super.stop();
        lastIndex = -1;
        still = 0;
    }

    /** Flags for the route world, for goals that want to look at a block the same way routes do. */
    static boolean passable(int flags) {
        return (flags & (RouteWorld.PASS | RouteWorld.OPENABLE)) != 0;
    }
}
