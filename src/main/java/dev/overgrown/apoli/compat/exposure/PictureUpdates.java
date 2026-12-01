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
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Takes the image of a picture again, from the same place. It's saved over the old one, so the item and its subjects
// stay as they are.
public final class PictureUpdates {
    private static final String CAPTURE = "apoli_capture";
    private static final String SHUTTER_SPEED = "shutter_speed";
    private static final double INSIDE = 0.1;
    private static final double HIDE_RANGE = 128.0;
    private static final int TIMEOUT_TICKS = 200;
    private static final int TIMEOUT_PER_PICTURE = 60;
    private static final Map<String, List<Request>> WAITING = new LinkedHashMap<>();

    private PictureUpdates() {}

    private record Request(int due, @Nullable Entity holder, Frame frame, Runnable success, Runnable fail) {}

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
        String id = frame.identifier().getId().orElse(null);
        if (id == null) {
            fail.run();
            return;
        }
        WAITING.computeIfAbsent(id, key -> new ArrayList<>())
            .add(new Request(server.getTickCount() + Math.max(0, delay), holder, frame, success, fail));
    }

    public static void update(@Nullable Entity holder, MinecraftServer server, Frame frame, int delay) {
        update(holder, server, frame, delay, () -> {}, () -> {});
    }

    // Requests for the same picture are one image, taken once the one before it is done.
    public static void tick(MinecraftServer server) {
        if (WAITING.isEmpty()) return;
        Map<String, List<Request>> due = new LinkedHashMap<>();
        for (Iterator<Map.Entry<String, List<Request>>> entries = WAITING.entrySet().iterator(); entries.hasNext(); ) {
            Map.Entry<String, List<Request>> entry = entries.next();
            if (PictureRequests.waitsFor(entry.getKey())) continue;
            List<Request> ready = entry.getValue().stream().filter(request -> server.getTickCount() >= request.due()).toList();
            if (ready.isEmpty()) continue;
            entry.getValue().removeAll(ready);
            if (entry.getValue().isEmpty()) entries.remove();
            due.put(entry.getKey(), ready);
        }
        due.forEach((id, requests) -> take(server, id, requests));
    }

    private static void take(MinecraftServer server, String id, List<Request> requests) {
        Request request = requests.get(requests.size() - 1);
        Entity holder = request.holder();
        PictureLens lens = PictureLens.of(request.frame());
        ServerLevel level = lens == null ? null : Pictures.level(server, request.frame());
        ServerPlayer renderer = level == null ? null : renderer(holder, level, lens.eye());
        if (renderer == null) {
            requests.forEach(failed -> failed.fail().run());
            return;
        }
        CompoundTag view = new CompoundTag();
        view.putDouble("x", lens.eye().x);
        view.putDouble("y", lens.eye().y);
        view.putDouble("z", lens.eye().z);
        view.putFloat("yaw", lens.yaw());
        view.putFloat("pitch", lens.pitch());
        view.putIntArray("hidden", hidden(level, lens.eye(), holder, true));
        view.putBoolean(Pictures.UPDATE, true);
        CaptureParameters parameters = parameters(id, request.frame(), lens)
            .extraData(data -> data.put(Pictures.VIEW, view)).build();
        PictureRequests.expect(renderer, id, TIMEOUT_TICKS + TIMEOUT_PER_PICTURE * PictureRequests.count(), () -> changed(id),
            () -> requests.forEach(updated -> updated.success().run()), () -> requests.forEach(failed -> failed.fail().run()));
        Packets.sendToClient(new CaptureStartS2CP(Pictures.TEMPLATE, parameters), renderer);
    }

    // Saving an image sends this too, but Exposure's client only drops the old image the second time.
    private static void changed(String id) {
        Packets.sendToAllClients(new ExposureDataChangedS2CP(id));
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

    public static void clear() {
        WAITING.clear();
    }
}
