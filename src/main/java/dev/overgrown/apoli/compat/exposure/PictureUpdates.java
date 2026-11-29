package dev.overgrown.apoli.compat.exposure;

import io.github.mortuusars.exposure.Exposure;
import io.github.mortuusars.exposure.network.Packets;
import io.github.mortuusars.exposure.network.packet.clientbound.CaptureStartS2CP;
import io.github.mortuusars.exposure.network.packet.clientbound.ExposureDataChangedS2CP;
import io.github.mortuusars.exposure.world.camera.ColorChannel;
import io.github.mortuusars.exposure.world.camera.ExposureType;
import io.github.mortuusars.exposure.world.camera.capture.CaptureParameters;
import io.github.mortuusars.exposure.world.camera.film.properties.FilmProperties;
import io.github.mortuusars.exposure.world.camera.frame.Frame;
import io.github.mortuusars.exposure.world.item.FilmRollItem;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

// Takes the image of a picture again, from the same place. It's saved over the old one, so the item and its subjects
// stay as they are.
public final class PictureUpdates {
    private static final String CAPTURE = "apoli_capture";
    private static final String SHUTTER_SPEED = "shutter_speed";
    private static final double INSIDE = 0.1;
    private static final double HIDE_RANGE = 128.0;
    private static final int TIMEOUT_TICKS = 200;
    private static final int RETRY_TICKS = 5;
    private static final List<Waiting> WAITING = new ArrayList<>();

    private PictureUpdates() {}

    private record Waiting(int tick, Runnable update) {}

    public static void save(CompoundTag data, CaptureParameters parameters) {
        CompoundTag capture = new CompoundTag();
        FilmProperties.CODEC.encodeStart(NbtOps.INSTANCE, parameters.filmProperties()).result()
            .ifPresent(film -> capture.put("film", film));
        parameters.filter().ifPresent(filter -> capture.putString("filter", filter.toString()));
        parameters.singleChannel().ifPresent(channel -> capture.putString("channel", channel.getSerializedName()));
        Tag shutter = parameters.extraData().get(SHUTTER_SPEED);
        if (shutter != null) capture.put(SHUTTER_SPEED, shutter.copy());
        data.put(CAPTURE, capture);
    }

    private static CaptureParameters.Builder parameters(String id, Frame frame, PictureLens lens) {
        CompoundTag capture = frame.extraData().getCompound(CAPTURE);
        CaptureParameters.Builder builder = new CaptureParameters.Builder(id).setFov(lens.fov());
        FilmProperties film = FilmProperties.CODEC.parse(NbtOps.INSTANCE, capture.getCompound("film")).result().orElse(null);
        builder.setFilmProperties(film == null || !capture.contains("film") ? film(frame) : film);
        if (capture.contains("filter")) builder.setFilter(ResourceLocation.tryParse(capture.getString("filter")));
        if (capture.contains("channel")) {
            for (ColorChannel channel : ColorChannel.values()) {
                if (channel.getSerializedName().equals(capture.getString("channel"))) builder.setChromaticChannel(channel);
            }
        }
        Tag shutter = capture.get(SHUTTER_SPEED);
        if (shutter != null) builder.extraData(data -> data.put(SHUTTER_SPEED, shutter.copy()));
        return builder;
    }

    private static FilmProperties film(Frame frame) {
        FilmRollItem roll = frame.type() == ExposureType.BLACK_AND_WHITE
            ? Exposure.Items.BLACK_AND_WHITE_FILM.get() : Exposure.Items.COLOR_FILM.get();
        return roll.getFilmProperties(new ItemStack(roll));
    }

    public static void update(@Nullable Entity holder, MinecraftServer server, Frame frame, int delay,
                              Runnable success, Runnable fail) {
        if (delay <= 0) take(holder, server, frame, success, fail);
        else WAITING.add(new Waiting(server.getTickCount() + delay, () -> take(holder, server, frame, success, fail)));
    }

    public static void update(@Nullable Entity holder, MinecraftServer server, Frame frame, int delay) {
        update(holder, server, frame, delay, () -> {}, () -> {});
    }

    private static void take(@Nullable Entity holder, MinecraftServer server, Frame frame, Runnable success, Runnable fail) {
        String id = frame.identifier().getId().orElse(null);
        PictureLens lens = PictureLens.of(frame);
        ServerLevel level = id == null || lens == null ? null : Pictures.level(server, frame);
        ServerPlayer renderer = level == null ? null : renderer(holder, level, lens.eye());
        if (renderer == null) {
            fail.run();
            return;
        }
        if (PictureRequests.waitsFor(id)) {
            update(holder, server, frame, RETRY_TICKS, success, fail);
            return;
        }
        CompoundTag view = new CompoundTag();
        view.putDouble("x", lens.eye().x);
        view.putDouble("y", lens.eye().y);
        view.putDouble("z", lens.eye().z);
        view.putFloat("yaw", lens.yaw());
        view.putFloat("pitch", lens.pitch());
        view.putIntArray("hidden", hidden(level, lens.eye(), holder, true));
        CaptureParameters parameters = parameters(id, frame, lens).extraData(data -> data.put(Pictures.VIEW, view)).build();
        PictureRequests.expect(renderer, id, TIMEOUT_TICKS, () -> {
            // Saving an image sends this too, but Exposure's client only drops the old image the second time.
            Packets.sendToAllClients(new ExposureDataChangedS2CP(id));
            success.run();
        }, fail);
        Packets.sendToClient(new CaptureStartS2CP(Pictures.TEMPLATE, parameters), renderer);
    }

    public static @Nullable ServerPlayer renderer(@Nullable Entity holder, ServerLevel level, Vec3 eye) {
        double range = (Math.max(2, level.getServer().getPlayerList().getViewDistance()) - 1) * 16.0;
        if (holder instanceof ServerPlayer player && inRange(player, level, eye, range)) return player;
        ServerPlayer closest = null;
        for (ServerPlayer player : level.players()) {
            if (!inRange(player, level, eye, range)) continue;
            if (closest == null || player.distanceToSqr(eye) < closest.distanceToSqr(eye)) closest = player;
        }
        return closest;
    }

    private static boolean inRange(ServerPlayer player, ServerLevel level, Vec3 eye, double range) {
        if (player.level() != level || player.hasDisconnected()) return false;
        return Math.max(Math.abs(player.getX() - eye.x), Math.abs(player.getZ() - eye.z)) <= range;
    }

    public static int[] hidden(ServerLevel level, Vec3 eye, @Nullable Entity holder, boolean moved) {
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, eye).inflate(HIDE_RANGE),
                entity -> PicturePowers.prevents(entity, holder, PictureConfigs.Prevent::hide)
                    || moved && entity.getBoundingBox().inflate(INSIDE).contains(eye))
            .stream().mapToInt(Entity::getId).toArray();
    }

    public static void tick(MinecraftServer server) {
        if (WAITING.isEmpty()) return;
        List<Waiting> ready = WAITING.stream().filter(waiting -> server.getTickCount() >= waiting.tick()).toList();
        WAITING.removeAll(ready);
        ready.forEach(waiting -> waiting.update().run());
    }

    public static void clear() {
        WAITING.clear();
    }
}
