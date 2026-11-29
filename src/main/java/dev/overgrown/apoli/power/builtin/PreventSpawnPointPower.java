package dev.overgrown.apoli.power.builtin;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.codec.SingleOrList;
import dev.overgrown.apoli.data.TextComponent;
import dev.overgrown.apoli.power.PowerLookup;
import dev.overgrown.apoli.power.PowerType;
import dev.overgrown.apoli.power.PowerTypeGate;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

public final class PreventSpawnPointPower extends PowerType<PreventSpawnPointPower.Config> {
    public static final ResourceLocation CANONICAL = Apoli.id("prevent_spawn_point");
    private static final PowerTypeGate IN_USE = new PowerTypeGate(CANONICAL);

    // Above 0 while a spawn point is set that was already checked or isn't a new one. Server thread only.
    private static int allowing;

    public enum Source implements StringRepresentable {
        BED("bed"),
        RESPAWN_ANCHOR("respawn_anchor"),
        COMMAND("command"),
        OTHER("other");

        public static final Codec<Source> CODEC = StringRepresentable.fromEnum(Source::values);
        private final String name;

        Source(String name) {
            this.name = name;
        }

        @Override
        public @NotNull String getSerializedName() {
            return name;
        }
    }

    public record Config(Optional<List<Source>> source, Optional<Component> message) {
        private boolean blocks(Source from) {
            return source.isEmpty() || source.get().isEmpty() || source.get().contains(from);
        }
    }

    @Override
    public MapCodec<Config> configCodec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            LoggedOptionalField.strict("source", SingleOrList.of(Source.CODEC)).forGetter(Config::source),
            LoggedOptionalField.strict("message", TextComponent.CODEC).forGetter(Config::message)
        ).apply(i, Config::new));
    }

    public static void allow(Runnable setter) {
        allowing++;
        try {
            setter.run();
        } finally {
            allowing--;
        }
    }

    public static boolean blocks(ServerPlayer player, ResourceKey<Level> dimension, @Nullable BlockPos pos) {
        if (pos == null || allowing > 0 || !IN_USE.inUse()) return false;
        return blocks(player, dimension, pos, sourceAt(player, dimension, pos));
    }

    public static boolean blocksCommand(ServerPlayer player, ResourceKey<Level> dimension, BlockPos pos) {
        return IN_USE.inUse() && blocks(player, dimension, pos, Source.COMMAND);
    }

    private static boolean blocks(ServerPlayer player, ResourceKey<Level> dimension, BlockPos pos, Source from) {
        Config config = null;
        for (Config active : PowerLookup.active(player, CANONICAL, Config.class)) {
            if (!active.blocks(from)) continue;
            if (config == null || config.message().isEmpty()) config = active;
        }
        if (config == null) return false;
        boolean same = pos.equals(player.getRespawnPosition()) && dimension.equals(player.getRespawnDimension());
        // A bed says why it can't be slept in after this, so it's shown once that is done.
        if (!same) config.message().ifPresent(message -> player.server.tell(new TickTask(player.server.getTickCount(),
            () -> player.displayClientMessage(message, true))));
        return true;
    }

    private static Source sourceAt(ServerPlayer player, ResourceKey<Level> dimension, BlockPos pos) {
        ServerLevel level = player.server.getLevel(dimension);
        if (level == null || !level.isLoaded(pos)) return Source.OTHER;
        BlockState state = level.getBlockState(pos);
        if (state.is(BlockTags.BEDS)) return Source.BED;
        return state.getBlock() instanceof RespawnAnchorBlock ? Source.RESPAWN_ANCHOR : Source.OTHER;
    }
}
