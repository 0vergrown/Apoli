package dev.overgrown.apoli.mobai;

import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedCrossbowAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

final class GoalCategories {
    private GoalCategories() {}

    static final class Matcher {
        private static final String[] NONE = new String[0];

        private final String category;
        private final String[] names;
        private final String[] suffixes;

        private Matcher(String category, String[] names, String[] suffixes) {
            this.category = category;
            this.names = names;
            this.suffixes = suffixes;
        }

        static Matcher of(String entry) {
            if (!isClassName(entry)) return new Matcher(entry.toLowerCase(Locale.ROOT), NONE, NONE);
            String[] group = ALIASES.get(simple(entry));
            if (group == null) return new Matcher(null, new String[]{entry}, new String[]{"." + entry, "$" + entry});
            String[] suffixes = new String[group.length * 2];
            for (int i = 0; i < group.length; i++) {
                suffixes[i * 2] = "." + group[i];
                suffixes[i * 2 + 1] = "$" + group[i];
            }
            return new Matcher(null, new String[]{entry}, suffixes);
        }

        boolean goal(Goal goal) {
            return category == null ? byClass(goal) : matchesGoal(category, goal);
        }

        boolean target(Goal goal) {
            return category == null ? byClass(goal) : matchesTarget(category, goal);
        }

        private boolean byClass(Goal goal) {
            String name = goal.getClass().getName();
            for (String n : names) if (name.equals(n)) return true;
            for (String s : suffixes) if (name.endsWith(s)) return true;
            return false;
        }
    }

    private static boolean isClassName(String s) {
        return s.indexOf('.') >= 0 || s.indexOf('$') >= 0;
    }

    private static boolean named(Goal goal, String... parts) {
        String name = goal.getClass().getName();
        for (String p : parts) if (name.contains(p)) return true;
        return false;
    }

    static boolean matchesGoal(String category, Goal goal) {
        return switch (category) {
            case "all", "goals" -> true;
            case "wander" -> goal instanceof RandomStrollGoal || named(goal, "Wander", "Stroll");
            case "look_around" -> goal instanceof RandomLookAroundGoal || named(goal, "LookAround", "RandomLook");
            case "look_at" -> goal instanceof LookAtPlayerGoal || named(goal, "LookAt", "LookAtPlayer");
            case "melee" -> goal instanceof MeleeAttackGoal || named(goal, "Melee");
            case "ranged" -> goal instanceof RangedBowAttackGoal || goal instanceof RangedAttackGoal || goal instanceof RangedCrossbowAttackGoal
                || named(goal, "Bow", "Crossbow", "Ranged", "Projectile");
            case "follow_owner" -> goal instanceof FollowOwnerGoal || named(goal, "FollowOwner");
            case "panic" -> goal instanceof PanicGoal || named(goal, "Panic", "EscapeDanger");
            case "flee" -> goal instanceof AvoidEntityGoal || named(goal, "Flee", "Avoid");
            case "swim" -> goal instanceof FloatGoal || named(goal, "Swim", "Float");
            default -> false;
        };
    }

    static boolean matchesTarget(String category, Goal goal) {
        return switch (category) {
            case "all", "targets" -> true;
            case "revenge" -> goal instanceof HurtByTargetGoal || named(goal, "Revenge", "HurtBy");
            default -> false;
        };
    }

    private static String simple(String className) {
        int i = Math.max(className.lastIndexOf('.'), className.lastIndexOf('/'));
        return i >= 0 ? className.substring(i + 1) : className;
    }

    private static final String[][] GROUPS = {
        {"RandomStrollGoal", "WanderAroundGoal", "class_1379"},
        {"WaterAvoidingRandomStrollGoal", "WanderAroundFarGoal", "class_1394"},
        {"RandomLookAroundGoal", "LookAroundGoal", "class_1376"},
        {"LookAtPlayerGoal", "LookAtEntityGoal", "class_1361"},
        {"MeleeAttackGoal", "class_1366"},
        {"RangedBowAttackGoal", "BowAttackGoal", "class_1380"},
        {"RangedCrossbowAttackGoal", "CrossbowAttackGoal", "class_1383"},
        {"RangedAttackGoal", "ProjectileAttackGoal", "class_1381"},
        {"FollowOwnerGoal", "class_1350"},
        {"PanicGoal", "EscapeDangerGoal", "class_1374"},
        {"AvoidEntityGoal", "FleeEntityGoal", "class_1338"},
        {"FloatGoal", "SwimGoal", "class_1347"},
        {"HurtByTargetGoal", "RevengeGoal", "class_1399"},
        {"NearestAttackableTargetGoal", "ActiveTargetGoal", "class_1400"},
        {"OwnerHurtByTargetGoal", "TrackOwnerAttackerGoal", "class_1403"},
        {"OwnerHurtTargetGoal", "AttackWithOwnerGoal", "class_1406"},
        {"SitWhenOrderedToGoal", "SitGoal", "class_1386"},
        {"TemptGoal", "class_1391"},
        {"BreedGoal", "AnimalMateGoal", "class_1341"},
        {"FollowParentGoal", "class_1353"},
        {"LeapAtTargetGoal", "PounceAtTargetGoal", "class_1359"},
        {"ZombieAttackGoal", "class_1396"}
    };
    private static final Map<String, String[]> ALIASES = aliases();
    private static Map<String, String[]> aliases() {
        Map<String, String[]> map = new HashMap<>();
        for (String[] group : GROUPS) for (String name : group) map.put(name, group);
        return Map.copyOf(map);
    }
}
