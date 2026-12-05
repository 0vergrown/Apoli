package dev.overgrown.apoli.mobai;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Block checks the server and the player's game both make while following a route, so they agree. */
public final class RouteBlocks {
    private RouteBlocks() {}

    /** Nothing to walk into here: no collision, a ladder or vine, an open door or gate, or a thin layer on the floor. */
    public static boolean open(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || state.is(BlockTags.CLIMBABLE)) return true;
        if (state.getBlock() instanceof DoorBlock && state.getValue(DoorBlock.OPEN)) return true;
        if (state.getBlock() instanceof FenceGateBlock && state.getValue(FenceGateBlock.OPEN)) return true;
        var shape = state.getCollisionShape(level, pos);
        return shape.isEmpty() || shape.max(net.minecraft.core.Direction.Axis.Y) <= 0.1875D;
    }

    /** Something to stand on. */
    public static boolean solid(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) return false;
        var shape = state.getCollisionShape(level, pos);
        return !shape.isEmpty() && shape.max(net.minecraft.core.Direction.Axis.Y) > 0.1875D;
    }

    /** A door or gate that hands can open, still shut. */
    public static boolean shutDoor(BlockState state) {
        if (state.getBlock() instanceof DoorBlock door) return door.type().canOpenByHand() && !state.getValue(DoorBlock.OPEN);
        return state.getBlock() instanceof FenceGateBlock && !state.getValue(FenceGateBlock.OPEN);
    }
}
