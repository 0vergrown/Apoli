package dev.overgrown.apoli.client.retexture;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * What is being drawn right now on the render thread: an entity, an item with its own renderer, or a block entity.
 * Textures picked while one of these draws can then use swaps with conditions. The render hooks set it around the
 * draw call and put the previous value back after, so nested draws (an item frame's item) work.
 */
public final class DrawContext {
    private DrawContext() {}

    @Nullable static Entity entity;
    @Nullable static ItemStack stack;
    @Nullable static BlockState state;
    @Nullable static BlockPos pos;

    @Nullable
    public static Entity pushEntity(Entity e) {
        Entity old = entity;
        entity = e;
        return old;
    }

    public static void popEntity(@Nullable Entity old) {
        entity = old;
    }

    @Nullable
    public static ItemStack pushStack(ItemStack s) {
        ItemStack old = stack;
        stack = s;
        return old;
    }

    public static void popStack(@Nullable ItemStack old) {
        stack = old;
    }

    /** Returns the previous block, to hand back to popBlock. */
    @Nullable
    public static Object[] pushBlock(BlockState s, BlockPos p) {
        Object[] old = state == null ? null : new Object[] {state, pos};
        state = s;
        pos = p;
        return old;
    }

    public static void popBlock(@Nullable Object[] old) {
        state = old == null ? null : (BlockState) old[0];
        pos = old == null ? null : (BlockPos) old[1];
    }

    static boolean any() {
        return (entity != null || stack != null || state != null) && RenderSystem.isOnRenderThread();
    }
}
