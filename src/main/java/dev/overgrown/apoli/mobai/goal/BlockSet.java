package dev.overgrown.apoli.mobai.goal;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/** Block ids and #tags, as a goal's "blocks" field lists them. Ids nobody registered are ignored. */
public final class BlockSet implements Predicate<BlockState> {
    private final List<String> raw;
    private Set<Block> blocks;
    private List<TagKey<Block>> tags;

    public BlockSet(List<String> raw) {
        this.raw = List.copyOf(raw);
    }

    public List<String> raw() {
        return raw;
    }

    public boolean isEmpty() {
        return raw.isEmpty();
    }

    private void resolve() {
        if (blocks != null) return;
        Set<Block> b = new HashSet<>();
        List<TagKey<Block>> t = new ArrayList<>();
        for (String s : raw) {
            if (s.startsWith("#")) {
                ResourceLocation id = ResourceLocation.tryParse(s.substring(1));
                if (id != null) t.add(TagKey.create(Registries.BLOCK, id));
            } else {
                ResourceLocation id = ResourceLocation.tryParse(s);
                if (id != null) BuiltInRegistries.BLOCK.getOptional(id).ifPresent(b::add);
            }
        }
        tags = t;
        blocks = b;
    }

    @Override
    public boolean test(BlockState state) {
        resolve();
        if (blocks.contains(state.getBlock())) return true;
        for (TagKey<Block> tag : tags) if (state.is(tag)) return true;
        return false;
    }
}
