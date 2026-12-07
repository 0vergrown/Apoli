package dev.overgrown.apoli.client.retexture;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public final class DrawContext {
    private DrawContext() {}

    static int generation;

    @Nullable static Entity entity;
    @Nullable static ItemStack stack;
    @Nullable static BlockState state;
    @Nullable static BlockPos pos;

    @Nullable
    public static Entity pushEntity(Entity e) {
        Entity old = entity;
        entity = e;
        generation++;
        return old;
    }

    public static void popEntity(@Nullable Entity old) {
        entity = old;
        generation++;
    }

    @Nullable
    public static ItemStack pushStack(ItemStack s) {
        ItemStack old = stack;
        stack = s;
        generation++;
        return old;
    }

    public static void popStack(@Nullable ItemStack old) {
        stack = old;
        generation++;
    }

    @Nullable
    public static Object[] pushBlock(BlockState s, BlockPos p) {
        Object[] old = state == null ? null : new Object[] {state, pos};
        state = s;
        pos = p;
        generation++;
        return old;
    }

    public static void popBlock(@Nullable Object[] old) {
        state = old == null ? null : (BlockState) old[0];
        pos = old == null ? null : (BlockPos) old[1];
        generation++;
    }

    static boolean any() {
        return (entity != null || stack != null || state != null) && RenderSystem.isOnRenderThread();
    }
}
