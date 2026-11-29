package dev.overgrown.apoli.compat.exposure;

import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.action.builtin.entity.ChangeSlotAction;
import dev.overgrown.apoli.data.ItemSlot;
import io.github.mortuusars.exposure.util.UnixTimestamp;
import io.github.mortuusars.exposure.world.camera.frame.EntityInFrame;
import io.github.mortuusars.exposure.world.camera.frame.Frame;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class Pictures {
    public static final ResourceLocation TEMPLATE = Apoli.id("picture");
    public static final String VIEW = "apoli_view";
    public static final String UPDATE = "update";
    public static final int MAX_SUBJECTS = 16;
    private static final double CENTER_DISTANCE = 100.0;
    private static final String SUBJECT = "apoli_uuid";
    private static final String CENTER = "apoli_center";
    private static final String PLAYER = "minecraft:player";

    private Pictures() {}

    public record Center(BlockPos block, Direction face) {
        public BlockPos beside() {
            return face == Direction.DOWN ? block.below(2) : block.relative(face);
        }
    }

    public static SlotAccess slot(Entity entity, ItemSlot slot) {
        return ChangeSlotAction.accessFor(entity, slot);
    }

    public static @Nullable Frame frameIn(Entity entity, ItemSlot slot) {
        SlotAccess access = slot(entity, slot);
        return access == SlotAccess.NULL ? null : frame(access.get());
    }

    public static @Nullable Frame frame(ItemStack stack) {
        return frame(stack, 0);
    }

    public static @Nullable Frame frame(ItemStack stack, int index) {
        List<Frame> frames = stack.isEmpty() ? List.of() : PictureItems.frames(stack);
        Frame frame = index < 0 || index >= frames.size() ? null : frames.get(index);
        return frame == null || frame.identifier().isEmpty() ? null : frame;
    }

    public static List<Frame> frames(ItemStack stack, boolean all, int index) {
        if (all) return frames(stack);
        Frame frame = frame(stack, index);
        return frame == null ? List.of() : List.of(frame);
    }

    public static List<Frame> frames(ItemStack stack) {
        return stack.isEmpty() ? List.of()
            : PictureItems.frames(stack).stream().filter(frame -> !frame.identifier().isEmpty()).toList();
    }

    public static void addSubject(Entity subject, CompoundTag data) {
        data.putUUID(SUBJECT, subject.getUUID());
    }

    public static void addCenter(Level level, Vec3 eye, Vec3 direction, Entity camera, CompoundTag data) {
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(direction.normalize().scale(CENTER_DISTANCE)),
            ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, camera));
        if (hit.getType() != HitResult.Type.BLOCK) return;
        CompoundTag center = new CompoundTag();
        center.putLong("pos", hit.getBlockPos().asLong());
        center.putInt("face", hit.getDirection().get3DDataValue());
        data.put(CENTER, center);
    }

    public static void addPlace(ServerLevel level, Vec3 pos, float yaw, float pitch, CompoundTag data) {
        ListTag position = new ListTag();
        position.add(DoubleTag.valueOf(pos.x));
        position.add(DoubleTag.valueOf(pos.y));
        position.add(DoubleTag.valueOf(pos.z));
        data.put("pos", position);
        data.putFloat("yaw", yaw);
        data.putFloat("pitch", pitch);
        data.putString("dimension", level.dimension().location().toString());
        data.putLong("timestamp", UnixTimestamp.Seconds.now());
        data.putInt("day_time", (int) level.getDayTime());
        level.getBiome(BlockPos.containing(pos)).unwrapKey()
            .ifPresent(biome -> data.putString("biome", biome.location().toString()));
    }

    public static Optional<Center> center(Frame frame) {
        CompoundTag data = frame.extraData();
        if (!data.contains(CENTER, Tag.TAG_COMPOUND)) return Optional.empty();
        CompoundTag center = data.getCompound(CENTER);
        return Optional.of(new Center(BlockPos.of(center.getLong("pos")), Direction.from3DDataValue(center.getInt("face"))));
    }

    public static Optional<Vec3> position(Frame frame) {
        ListTag pos = frame.extraData().getList("pos", Tag.TAG_DOUBLE);
        return pos.size() < 3 ? Optional.empty() : Optional.of(new Vec3(pos.getDouble(0), pos.getDouble(1), pos.getDouble(2)));
    }

    public static Optional<Vec3> subjectPosition(Frame frame) {
        return frame.entitiesInFrame().stream().min(Comparator.comparingInt(EntityInFrame::distance))
            .map(subject -> Vec3.atBottomCenterOf(subject.pos()));
    }

    public static @Nullable ServerLevel level(MinecraftServer server, Frame frame) {
        ResourceLocation id = ResourceLocation.tryParse(frame.extraData().getString("dimension"));
        return id == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
    }

    public static float yaw(Frame frame) {
        return frame.extraData().getFloat("yaw");
    }

    public static float pitch(Frame frame) {
        return frame.extraData().getFloat("pitch");
    }

    public static boolean selfie(Frame frame) {
        return frame.extraData().getBoolean("selfie");
    }

    public static boolean flash(Frame frame) {
        return frame.extraData().getBoolean("flash");
    }

    public static long age(Frame frame) {
        CompoundTag data = frame.extraData();
        return data.contains("timestamp", Tag.TAG_ANY_NUMERIC)
            ? Math.max(0L, UnixTimestamp.Seconds.now() - data.getLong("timestamp")) : 0L;
    }

    public static List<Entity> subjects(MinecraftServer server, Frame frame) {
        List<EntityInFrame> pictured = new ArrayList<>(frame.entitiesInFrame());
        pictured.sort(Comparator.comparingInt(EntityInFrame::distance));
        List<Entity> found = new ArrayList<>(pictured.size());
        for (EntityInFrame subject : pictured) {
            Entity entity = find(server, subject);
            if (entity != null && !entity.isRemoved() && !found.contains(entity)) found.add(entity);
        }
        return found;
    }

    private static @Nullable Entity find(MinecraftServer server, EntityInFrame subject) {
        CompoundTag data = subject.extraData();
        if (data.hasUUID(SUBJECT)) return find(server, data.getUUID(SUBJECT));
        return subject.id().toString().equals(PLAYER) ? server.getPlayerList().getPlayerByName(subject.name()) : null;
    }

    public static @Nullable Entity find(MinecraftServer server, UUID uuid) {
        ServerPlayer player = server.getPlayerList().getPlayer(uuid);
        if (player != null) return player;
        for (ServerLevel level : server.getAllLevels()) {
            Entity entity = level.getEntity(uuid);
            if (entity != null) return entity;
        }
        return null;
    }

    public static boolean shows(Frame frame, Entity entity) {
        for (EntityInFrame subject : frame.entitiesInFrame()) {
            CompoundTag data = subject.extraData();
            if (data.hasUUID(SUBJECT) ? data.getUUID(SUBJECT).equals(entity.getUUID())
                : subject.id().toString().equals(PLAYER) && subject.name().equals(entity.getScoreboardName())
                    && entity instanceof net.minecraft.world.entity.player.Player) {
                return true;
            }
        }
        return false;
    }
}
