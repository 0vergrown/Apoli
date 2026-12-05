package dev.overgrown.apoli.mobai.goal;

import dev.overgrown.apoli.mobai.PlayerPilot;
import dev.overgrown.apoli.mobai.PlayerWork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Optional;
import java.util.function.Predicate;

/**
 * Harvests grown crops (wheat, carrots, potatoes, beetroots, nether wart, pumpkins and melons off their stems, sugar cane
 * above the bottom block), replants what it harvests, plants empty farmland and soul sand from the player's seeds, and
 * picks up the harvest.
 */
public final class AiFarmGoal extends AiMineGoal {
    private final boolean replant;

    public AiFarmGoal(PlayerPilot pilot, int range, boolean replant, boolean collect, double speed) {
        super(pilot, AiFarmGoal::farmBlock, Optional.empty(), range, 0, collect, speed);
        this.replant = replant;
    }

    private static boolean farmBlock(BlockState s) {
        return s.getBlock() instanceof CropBlock || s.getBlock() instanceof NetherWartBlock || s.is(Blocks.PUMPKIN)
            || s.is(Blocks.MELON) || s.is(Blocks.SUGAR_CANE) || s.getBlock() instanceof FarmBlock || s.is(Blocks.SOUL_SAND);
    }

    private static Predicate<ItemStack> seedsFor(BlockState soil) {
        if (soil.is(Blocks.SOUL_SAND)) return st -> st.is(Items.NETHER_WART);
        return st -> st.getItem() instanceof BlockItem bi && bi.getBlock() instanceof CropBlock;
    }

    private boolean has(Predicate<ItemStack> items) {
        ServerPlayer p = player();
        if (p == null) return false;
        var inv = p.getInventory();
        for (int i = 0; i < 36; i++) if (items.test(inv.getItem(i))) return true;
        return false;
    }

    @Override
    boolean fits(BlockPos pos, BlockState state) {
        Level level = pilot.level();
        if (state.getBlock() instanceof CropBlock crop) return crop.isMaxAge(state);
        if (state.getBlock() instanceof NetherWartBlock) return state.getValue(NetherWartBlock.AGE) >= 3;
        if (state.is(Blocks.SUGAR_CANE)) return level.getBlockState(pos.below()).is(Blocks.SUGAR_CANE);
        if (state.is(Blocks.PUMPKIN) || state.is(Blocks.MELON)) {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockState n = level.getBlockState(pos.relative(d));
                if (n.getBlock() instanceof AttachedStemBlock && n.getValue(AttachedStemBlock.FACING) == d.getOpposite()) return true;
            }
            return false;
        }
        // Soil: worth planting when nothing grows on it and there are seeds for it.
        return level.getBlockState(pos.above()).isAir() && has(seedsFor(state));
    }

    @Override
    PlayerWork.Result act(ServerPlayer p, BlockPos pos) {
        BlockState state = p.level().getBlockState(pos);
        if (state.getBlock() instanceof FarmBlock || state.is(Blocks.SOUL_SAND)) return PlayerWork.useOnTop(p, pos, seedsFor(state));
        return PlayerWork.breakBlock(p, pos);
    }

    @Override
    void done(ServerPlayer p, BlockPos pos, BlockState was) {
        if (!replant || !(was.getBlock() instanceof CropBlock || was.getBlock() instanceof NetherWartBlock)) return;
        Item seed = was.getBlock().asItem();
        if (seed == Items.AIR) return;
        PlayerWork.useOnTop(p, pos.below(), st -> st.is(seed));
    }
}
