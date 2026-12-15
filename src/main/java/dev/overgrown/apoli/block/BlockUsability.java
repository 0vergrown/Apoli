package dev.overgrown.apoli.block;

import dev.overgrown.apoli.mixin.block.TrapDoorBlockTypeAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.CaveVinesBlock;
import net.minecraft.world.level.block.CaveVinesPlantBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FletchingTableBlock;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.piston.MovingPistonBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Set;

public final class BlockUsability {
    private enum Use { NEVER, ALWAYS, BY_STATE }

    private static final Set<Class<?>> STATE_GATED = Set.of(
        DoorBlock.class, TrapDoorBlock.class, FenceBlock.class, MovingPistonBlock.class, RedStoneWireBlock.class,
        SweetBerryBushBlock.class, CaveVinesBlock.class, CaveVinesPlantBlock.class, CandleBlock.class, BeehiveBlock.class);

    private static final Method[] USE_METHODS = {
        find(InteractionResult.class, BlockState.class, Level.class, BlockPos.class, Player.class, BlockHitResult.class),
        find(ItemInteractionResult.class, ItemStack.class, BlockState.class, Level.class, BlockPos.class, Player.class,
            InteractionHand.class, BlockHitResult.class)
    };

    private static final ClassValue<Use> USES = new ClassValue<>() {
        @Override
        protected Use computeValue(Class<?> type) {
            return classify(type);
        }
    };

    private BlockUsability() {}

    public static boolean canBeUsed(BlockState state) {
        Block block = state.getBlock();
        return switch (USES.get(block.getClass())) {
            case NEVER -> false;
            case ALWAYS -> true;
            case BY_STATE -> byState(block, state);
        };
    }

    private static boolean byState(Block block, BlockState state) {
        if (block instanceof DoorBlock door) return door.type().canOpenByHand();
        if (block instanceof TrapDoorBlock) return ((TrapDoorBlockTypeAccessor) block).apoli$getType().canOpenByHand();
        if (block instanceof SweetBerryBushBlock) return state.getValue(SweetBerryBushBlock.AGE) > 1;
        if (block instanceof CaveVines) return CaveVines.hasGlowBerries(state);
        if (block instanceof CandleBlock) return state.getValue(CandleBlock.LIT);
        if (block instanceof BeehiveBlock) return state.getValue(BeehiveBlock.HONEY_LEVEL) >= BeehiveBlock.MAX_HONEY_LEVELS;
        if (block instanceof RedStoneWireBlock) return isDotOrCross(state);
        return false;
    }

    private static boolean isDotOrCross(BlockState state) {
        boolean north = state.getValue(RedStoneWireBlock.NORTH).isConnected();
        return state.getValue(RedStoneWireBlock.EAST).isConnected() == north
            && state.getValue(RedStoneWireBlock.SOUTH).isConnected() == north
            && state.getValue(RedStoneWireBlock.WEST).isConnected() == north;
    }

    private static Use classify(Class<?> type) {
        Use use = Use.NEVER;
        for (Method method : USE_METHODS) {
            if (method == null) continue;
            Class<?> owner = declaringClass(type, method);
            if (owner == BlockBehaviour.class || owner == FletchingTableBlock.class) continue;
            if (!STATE_GATED.contains(owner)) return Use.ALWAYS;
            use = Use.BY_STATE;
        }
        return use;
    }

    private static Class<?> declaringClass(Class<?> type, Method method) {
        for (Class<?> current = type; current != null && current != BlockBehaviour.class; current = current.getSuperclass()) {
            if (declares(current, method)) return current;
        }
        return BlockBehaviour.class;
    }

    private static boolean declares(Class<?> type, Method method) {
        try {
            for (Method candidate : type.getDeclaredMethods()) {
                if (!Modifier.isStatic(candidate.getModifiers()) && candidate.getName().equals(method.getName())
                    && Arrays.equals(candidate.getParameterTypes(), method.getParameterTypes())) return true;
            }
        } catch (LinkageError ignored) {
        }
        return false;
    }

    private static Method find(Class<?> returnType, Class<?>... parameters) {
        for (Method method : BlockBehaviour.class.getDeclaredMethods()) {
            if (method.getReturnType() == returnType && !Modifier.isStatic(method.getModifiers())
                && Arrays.equals(method.getParameterTypes(), parameters)) return method;
        }
        return null;
    }
}
