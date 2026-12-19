package dev.overgrown.apoli.enchantment.loot;

import dev.overgrown.apoli.codec.LoggedOptionalField;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.brewing.BrewingCodecs;
import dev.overgrown.apoli.enchantment.IdSet;
import net.minecraft.advancements.critereon.MinMaxBounds;
import net.minecraft.advancements.critereon.StatePropertiesPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;

import java.util.Optional;

public record ModernLocationPredicate(Optional<Position> position, Optional<IdSet<Biome>> biomes, Optional<IdSet<Structure>> structures,
                                      Optional<ResourceKey<Level>> dimension, Optional<Boolean> smokey, Optional<MinMaxBounds.Ints> light,
                                      Optional<BlockTest> block, Optional<FluidTest> fluid, Optional<Boolean> canSeeSky) {
    public static final Codec<ModernLocationPredicate> CODEC = RecordCodecBuilder.create(i -> i.group(
        LoggedOptionalField.strict("position", Position.CODEC).forGetter(ModernLocationPredicate::position),
        LoggedOptionalField.strict("biomes", IdSet.codec(Registries.BIOME)).forGetter(ModernLocationPredicate::biomes),
        LoggedOptionalField.strict("structures", IdSet.codec(Registries.STRUCTURE)).forGetter(ModernLocationPredicate::structures),
        LoggedOptionalField.strict("dimension", ResourceKey.codec(Registries.DIMENSION)).forGetter(ModernLocationPredicate::dimension),
        LoggedOptionalField.strict("smokey", Codec.BOOL).forGetter(ModernLocationPredicate::smokey),
        LoggedOptionalField.strict("light", LightTest.CODEC).forGetter(ModernLocationPredicate::light),
        LoggedOptionalField.strict("block", BlockTest.CODEC).forGetter(ModernLocationPredicate::block),
        LoggedOptionalField.strict("fluid", FluidTest.CODEC).forGetter(ModernLocationPredicate::fluid),
        LoggedOptionalField.strict("can_see_sky", Codec.BOOL).forGetter(ModernLocationPredicate::canSeeSky)
    ).apply(i, ModernLocationPredicate::new));

    public boolean matches(ServerLevel level, double x, double y, double z) {
        if (position.isPresent() && !position.get().matches(x, y, z)) return false;
        if (dimension.isPresent() && dimension.get() != level.dimension()) return false;
        BlockPos pos = BlockPos.containing(x, y, z);
        boolean loaded = level.isLoaded(pos);
        if (biomes.isPresent() && !(loaded && biomes.get().contains(level.getBiome(pos)))) return false;
        if (structures.isPresent() && !(loaded && inStructure(level, pos, structures.get()))) return false;
        if (smokey.isPresent() && !(loaded && smokey.get() == CampfireBlock.isSmokeyPos(level, pos))) return false;
        if (light.isPresent() && !(loaded && light.get().matches(level.getMaxLocalRawBrightness(pos)))) return false;
        if (block.isPresent() && !block.get().matches(level, pos)) return false;
        if (fluid.isPresent() && !fluid.get().matches(level, pos)) return false;
        return canSeeSky.isEmpty() || canSeeSky.get() == level.canSeeSky(pos);
    }

    private static boolean inStructure(ServerLevel level, BlockPos pos, IdSet<Structure> structures) {
        Optional<TagKey<Structure>> tag = structures.tagKey();
        if (tag.isPresent()) return level.structureManager().getStructureWithPieceAt(pos, tag.get()).isValid();
        for (ResourceKey<Structure> key : structures.ids()) {
            if (level.structureManager().getStructureWithPieceAt(pos, key).isValid()) return true;
        }
        return false;
    }

    public record Position(MinMaxBounds.Doubles x, MinMaxBounds.Doubles y, MinMaxBounds.Doubles z) {
        public static final Codec<Position> CODEC = RecordCodecBuilder.create(i -> i.group(
            LoggedOptionalField.strict("x", ModernCodecs.DOUBLES, MinMaxBounds.Doubles.ANY).forGetter(Position::x),
            LoggedOptionalField.strict("y", ModernCodecs.DOUBLES, MinMaxBounds.Doubles.ANY).forGetter(Position::y),
            LoggedOptionalField.strict("z", ModernCodecs.DOUBLES, MinMaxBounds.Doubles.ANY).forGetter(Position::z)
        ).apply(i, Position::new));

        public boolean matches(double px, double py, double pz) {
            return x.matches(px) && y.matches(py) && z.matches(pz);
        }
    }

    public static final class LightTest {
        public static final Codec<MinMaxBounds.Ints> CODEC = RecordCodecBuilder.create(i -> i.group(
            LoggedOptionalField.strict("light", BrewingCodecs.INTS, MinMaxBounds.Ints.ANY).forGetter(bounds -> bounds)
        ).apply(i, bounds -> bounds));

        private LightTest() {}
    }

    public record BlockTest(Optional<IdSet<Block>> blocks, Optional<StatePropertiesPredicate> state, Optional<CompoundTag> nbt) {
        public static final Codec<BlockTest> CODEC = RecordCodecBuilder.create(i -> i.group(
            LoggedOptionalField.strict("blocks", IdSet.codec(Registries.BLOCK)).forGetter(BlockTest::blocks),
            LoggedOptionalField.strict("state", ModernCodecs.STATE).forGetter(BlockTest::state),
            LoggedOptionalField.strict("nbt", ModernCodecs.SNBT).forGetter(BlockTest::nbt)
        ).apply(i, BlockTest::new));

        public boolean matches(ServerLevel level, BlockPos pos) {
            if (!level.isLoaded(pos)) return false;
            BlockState state = level.getBlockState(pos);
            return matches(state) && (nbt.isEmpty() || matchesNbt(level, pos));
        }

        public boolean matches(BlockState blockState) {
            if (blocks.isPresent() && !blocks.get().contains(blockState.getBlockHolder())) return false;
            return state.isEmpty() || state.get().matches(blockState);
        }

        private boolean matchesNbt(ServerLevel level, BlockPos pos) {
            BlockEntity blockEntity = level.getBlockEntity(pos);
            return blockEntity != null && NbtUtils.compareNbt(nbt.get(), blockEntity.saveWithFullMetadata(), true);
        }
    }

    public record FluidTest(Optional<IdSet<Fluid>> fluids, Optional<StatePropertiesPredicate> state) {
        public static final Codec<FluidTest> CODEC = RecordCodecBuilder.create(i -> i.group(
            LoggedOptionalField.strict("fluids", IdSet.codec(Registries.FLUID)).forGetter(FluidTest::fluids),
            LoggedOptionalField.strict("state", ModernCodecs.STATE).forGetter(FluidTest::state)
        ).apply(i, FluidTest::new));

        public boolean matches(ServerLevel level, BlockPos pos) {
            if (!level.isLoaded(pos)) return false;
            FluidState fluidState = level.getFluidState(pos);
            Holder<Fluid> holder = fluidState.holder();
            if (fluids.isPresent() && !fluids.get().contains(holder)) return false;
            return state.isEmpty() || state.get().matches(fluidState);
        }
    }
}
