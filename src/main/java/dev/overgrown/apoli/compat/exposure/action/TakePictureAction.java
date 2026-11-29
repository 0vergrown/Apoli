package dev.overgrown.apoli.compat.exposure.action;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.action.BiEntityAction;
import dev.overgrown.apoli.action.EntityAction;
import dev.overgrown.apoli.codec.IdCodecs;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.compat.exposure.PictureConfigs;
import dev.overgrown.apoli.compat.exposure.PictureItems;
import dev.overgrown.apoli.compat.exposure.PictureLens;
import dev.overgrown.apoli.compat.exposure.PicturePowers;
import dev.overgrown.apoli.compat.exposure.PictureRequests;
import dev.overgrown.apoli.compat.exposure.Pictures;
import dev.overgrown.apoli.condition.BiEntityCondition;
import dev.overgrown.apoli.condition.context.BiEntityCtx;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.Expression;
import dev.overgrown.apoli.data.ItemSlot;
import dev.overgrown.apoli.data.Space;
import dev.overgrown.apoli.data.Vector;
import dev.overgrown.apoli.data.expr.ExprContext;
import io.github.mortuusars.exposure.Exposure;
import io.github.mortuusars.exposure.ExposureServer;
import io.github.mortuusars.exposure.data.Filter;
import io.github.mortuusars.exposure.network.Packets;
import io.github.mortuusars.exposure.network.packet.clientbound.CaptureStartS2CP;
import io.github.mortuusars.exposure.util.PointOfView;
import io.github.mortuusars.exposure.world.camera.ExposureType;
import io.github.mortuusars.exposure.world.camera.capture.CaptureParameters;
import io.github.mortuusars.exposure.world.camera.film.properties.FilmProperties;
import io.github.mortuusars.exposure.world.camera.frame.EntitiesInFrame;
import io.github.mortuusars.exposure.world.camera.frame.EntityInFrame;
import io.github.mortuusars.exposure.world.camera.frame.Frame;
import io.github.mortuusars.exposure.world.camera.frame.Photographer;
import io.github.mortuusars.exposure.world.entity.CameraHolder;
import io.github.mortuusars.exposure.world.item.FilmRollItem;
import io.github.mortuusars.exposure.world.item.camera.CameraItem;
import io.github.mortuusars.exposure.world.level.storage.ExposureIdentifier;
import net.minecraft.commands.arguments.selector.EntitySelectorParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public final class TakePictureAction implements ActionType<EntityCtx, TakePictureAction.Cfg> {
    private static final double SELFIE_DISTANCE = 1.8;
    private static final double WALL_GAP = 0.2;
    private static final double INSIDE = 0.1;
    private static final int MAX_PICTURES = 64;
    private static final int TIMEOUT_TICKS = 200;
    private static final int TIMEOUT_PER_PICTURE = 60;
    public static final String INDEX = "picture_index";

    public enum Film implements StringRepresentable {
        COLOR("color", ExposureType.COLOR),
        BLACK_AND_WHITE("black_and_white", ExposureType.BLACK_AND_WHITE);

        public static final Codec<Film> CODEC = StringRepresentable.fromEnum(Film::values);

        private final String name;
        private final ExposureType type;

        Film(String name, ExposureType type) {
            this.name = name;
            this.type = type;
        }

        public ExposureType type() {
            return type;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public enum Result implements StringRepresentable {
        PHOTOGRAPH("photograph"), STACKED_PHOTOGRAPHS("stacked_photographs"), FILM("film"), NONE("none");

        public static final Codec<Result> CODEC = StringRepresentable.fromEnum(Result::values);

        private final String name;

        Result(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public record View(Optional<String> entity, Optional<Expression> x, Optional<Expression> y, Optional<Expression> z,
                       Optional<ResourceLocation> dimension, Optional<Vector> offset, Space space,
                       Optional<Expression> pitch, Optional<Expression> yaw, boolean facingEntity, boolean selfie) {
        static final MapCodec<View> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.STRING.optionalFieldOf("entity").forGetter(View::entity),
            LoggedOptionalField.strict("x", Expression.DOUBLE_OR_EXPR).forGetter(View::x),
            LoggedOptionalField.strict("y", Expression.DOUBLE_OR_EXPR).forGetter(View::y),
            LoggedOptionalField.strict("z", Expression.DOUBLE_OR_EXPR).forGetter(View::z),
            IdCodecs.ID.optionalFieldOf("dimension").forGetter(View::dimension),
            LoggedOptionalField.strict("offset", Vector.CODEC).forGetter(View::offset),
            Space.CODEC.optionalFieldOf("space", Space.WORLD).forGetter(View::space),
            LoggedOptionalField.strict("pitch", Expression.FLOAT_OR_EXPR).forGetter(View::pitch),
            LoggedOptionalField.strict("yaw", Expression.FLOAT_OR_EXPR).forGetter(View::yaw),
            Codec.BOOL.optionalFieldOf("facing_entity", false).forGetter(View::facingEntity),
            Codec.BOOL.optionalFieldOf("selfie", false).forGetter(View::selfie)
        ).apply(i, View::new));

        View with(Change change) {
            return new View(change.entity().or(() -> entity), change.x().or(() -> x), change.y().or(() -> y), change.z().or(() -> z),
                change.dimension().or(() -> dimension), change.offset().or(() -> offset), change.space().orElse(space),
                change.pitch().or(() -> pitch), change.yaw().or(() -> yaw), change.facingEntity().orElse(facingEntity),
                change.selfie().orElse(selfie));
        }

        boolean placed() {
            return x.isPresent() || y.isPresent() || z.isPresent() || dimension.isPresent();
        }

        boolean moved() {
            return placed() || offset.isPresent() || pitch.isPresent() || yaw.isPresent() || facingEntity || selfie;
        }
    }

    public record Style(Film film, Optional<ResourceLocation> filter, Expression fov, boolean flash,
                        Optional<Integer> size, Result result, boolean needsCamera,
                        Optional<ItemSlot> slot, boolean instant) {
        static final MapCodec<Style> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            LoggedOptionalField.of("film", Film.CODEC, Film.COLOR).forGetter(Style::film),
            IdCodecs.ID.optionalFieldOf("filter").forGetter(Style::filter),
            LoggedOptionalField.of("fov", Expression.FLOAT_OR_EXPR, Expression.constant(70)).forGetter(Style::fov),
            Codec.BOOL.optionalFieldOf("flash", false).forGetter(Style::flash),
            LoggedOptionalField.of("size", Codec.intRange(1, 2048)).forGetter(Style::size),
            LoggedOptionalField.of("result", Result.CODEC, Result.PHOTOGRAPH).forGetter(Style::result),
            Codec.BOOL.optionalFieldOf("needs_camera", false).forGetter(Style::needsCamera),
            LoggedOptionalField.of("slot", ItemSlot.CODEC).forGetter(Style::slot),
            Codec.BOOL.optionalFieldOf("instant", true).forGetter(Style::instant)
        ).apply(i, Style::new));

        Style with(Change change) {
            return new Style(change.film().orElse(film), change.filter().or(() -> filter), change.fov().orElse(fov),
                change.flash().orElse(flash), size, result, needsCamera, slot, instant);
        }

        boolean givesEarly() {
            return instant && (result == Result.PHOTOGRAPH || result == Result.STACKED_PHOTOGRAPHS);
        }
    }

    public record Change(Optional<String> entity, Optional<Expression> x, Optional<Expression> y, Optional<Expression> z,
                         Optional<ResourceLocation> dimension, Optional<Vector> offset, Optional<Space> space,
                         Optional<Expression> pitch, Optional<Expression> yaw, Optional<Boolean> facingEntity,
                         Optional<Boolean> selfie, Optional<Film> film, Optional<ResourceLocation> filter,
                         Optional<Expression> fov, Optional<Boolean> flash) {
        static final Codec<Change> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.optionalFieldOf("entity").forGetter(Change::entity),
            LoggedOptionalField.strict("x", Expression.DOUBLE_OR_EXPR).forGetter(Change::x),
            LoggedOptionalField.strict("y", Expression.DOUBLE_OR_EXPR).forGetter(Change::y),
            LoggedOptionalField.strict("z", Expression.DOUBLE_OR_EXPR).forGetter(Change::z),
            LoggedOptionalField.strict("dimension", IdCodecs.ID).forGetter(Change::dimension),
            LoggedOptionalField.strict("offset", Vector.CODEC).forGetter(Change::offset),
            LoggedOptionalField.strict("space", Space.CODEC).forGetter(Change::space),
            LoggedOptionalField.strict("pitch", Expression.FLOAT_OR_EXPR).forGetter(Change::pitch),
            LoggedOptionalField.strict("yaw", Expression.FLOAT_OR_EXPR).forGetter(Change::yaw),
            LoggedOptionalField.strict("facing_entity", Codec.BOOL).forGetter(Change::facingEntity),
            LoggedOptionalField.strict("selfie", Codec.BOOL).forGetter(Change::selfie),
            LoggedOptionalField.strict("film", Film.CODEC).forGetter(Change::film),
            LoggedOptionalField.strict("filter", IdCodecs.ID).forGetter(Change::filter),
            LoggedOptionalField.strict("fov", Expression.FLOAT_OR_EXPR).forGetter(Change::fov),
            LoggedOptionalField.strict("flash", Codec.BOOL).forGetter(Change::flash)
        ).apply(i, Change::new));
    }

    public record Hooks(Optional<BiEntityAction> bientityAction, Optional<BiEntityCondition> bientityCondition,
                        Optional<EntityAction> successAction, Optional<EntityAction> failAction) {
        static final MapCodec<Hooks> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            LoggedOptionalField.strict("bientity_action", BiEntityAction.CODEC).forGetter(Hooks::bientityAction),
            LoggedOptionalField.strict("bientity_condition", BiEntityCondition.CODEC).forGetter(Hooks::bientityCondition),
            LoggedOptionalField.strict("success_action", EntityAction.CODEC).forGetter(Hooks::successAction),
            LoggedOptionalField.strict("fail_action", EntityAction.CODEC).forGetter(Hooks::failAction)
        ).apply(i, Hooks::new));
    }

    public record Cfg(View view, Style style, Hooks hooks, Optional<List<Change>> pictures, Expression count) {}

    private record Taking(String id, Frame frame, List<LivingEntity> subjects, ServerPlayer renderer,
                          CaptureParameters parameters) {}

    private record Shot(ServerLevel level, Vec3 eye, Vec3 feet, float yaw, float pitch) {
        Vec3 direction() {
            return Vec3.directionFromRotation(Mth.clamp(pitch, -89.0F, 89.0F), yaw);
        }
    }

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            View.CODEC.forGetter(Cfg::view),
            Style.CODEC.forGetter(Cfg::style),
            Hooks.CODEC.forGetter(Cfg::hooks),
            LoggedOptionalField.strict("pictures", Change.CODEC.listOf()).forGetter(Cfg::pictures),
            LoggedOptionalField.of("count", Expression.INT_OR_EXPR, Expression.constant(1)).forGetter(Cfg::count)
        ).apply(i, Cfg::new));
    }

    @Override
    public void run(Cfg cfg, EntityCtx ctx) {
        Entity holder = ctx.entity();
        if (holder == null || !(holder.level() instanceof ServerLevel level)) return;
        List<Change> changes = cfg.pictures().orElse(List.of());
        int count = Math.min(changes.isEmpty() ? cfg.count().evalInt(holder) : changes.size(), MAX_PICTURES);
        int slot = ExprContext.slot(INDEX);
        List<Taking> takings = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            View view = changes.isEmpty() ? cfg.view() : cfg.view().with(changes.get(index));
            Style style = changes.isEmpty() ? cfg.style() : cfg.style().with(changes.get(index));
            double previous = ExprContext.push(slot, index);
            try {
                Taking taking = prepare(view, style, holder, level.getServer());
                if (taking != null) takings.add(taking);
            } finally {
                ExprContext.pop(slot, previous);
            }
        }
        if (takings.isEmpty()) fail(cfg, holder);
        else new Roll(cfg, holder, takings).take();
    }

    private static void fail(Cfg cfg, Entity holder) {
        if (!holder.isRemoved()) cfg.hooks().failAction().ifPresent(action -> action.run(new EntityCtx(holder, holder.level())));
    }

    private static @Nullable Taking prepare(View view, Style style, Entity holder, MinecraftServer server) {
        Entity source = view.entity().isEmpty() ? holder : select(holder, view.entity().get());
        if (source == null) return null;
        if (!view.placed() && source != holder && PicturePowers.prevents(source, holder, PictureConfigs.Prevent::takenFrom)) {
            return null;
        }
        Shot shot = shot(view, holder, source, server);
        if (shot == null) return null;

        ItemStack camera = ItemStack.EMPTY;
        if (style.needsCamera() || style.result() == Result.FILM) {
            if (!(holder instanceof Player player)) return null;
            camera = PictureItems.camera(player.getInventory(), style.result() == Result.FILM);
            if (camera.isEmpty()) return null;
        }
        ServerPlayer renderer = renderer(view, holder, source, shot, server);
        if (renderer == null) return null;

        FilmProperties film = film(style, camera);
        double fov = Mth.clamp(style.fov().eval(holder), 1.0, 150.0);
        boolean flash = style.flash() && flash(shot);
        Marker marker = new Marker(EntityType.MARKER, shot.level());
        marker.setPos(shot.eye());
        List<LivingEntity> subjects = EntitiesInFrame.get(marker, new PointOfView(shot.eye(), shot.direction()), fov).stream()
            .filter(subject -> !PicturePowers.prevents(subject, holder, PictureConfigs.Prevent::subject)).toList();

        PictureLens lens = PictureLens.of(shot.eye(), shot.yaw(), shot.pitch(), fov, 1.0);

        String id = ExposureIdentifier.createId(renderer);
        CaptureParameters parameters = new CaptureParameters.Builder(id)
            .setFov(fov)
            .setFilter(style.filter().map(filter -> shader(shot.level(), filter)).orElse(null))
            .setFilmProperties(film)
            .extraData(CaptureParameters.FLASH, flash)
            .extraData(data -> data.put(Pictures.VIEW, viewTag(view, holder, source, shot)))
            .build();
        Frame frame = Frame.create()
            .setIdentifier(ExposureIdentifier.id(id))
            .setType(film.type())
            .setPhotographer(holder instanceof Player ? new Photographer((CameraHolder) (Object) holder) : Photographer.EMPTY)
            .setEntitiesInFrame(subjects.stream().limit(Pictures.MAX_SUBJECTS).map(subject ->
                EntityInFrame.of(marker, subject, data -> Pictures.addSubject(subject, data))).toList())
            .updateExtraData(data -> {
                Pictures.addPlace(shot.level(), view.moved() ? shot.eye() : shot.feet(), shot.yaw(), shot.pitch(), data);
                Pictures.addCenter(shot.level(), shot.eye(), shot.direction(), marker, data);
                lens.save(data, subjects);
                if (view.selfie()) data.putBoolean("selfie", true);
                if (flash) data.putBoolean("flash", true);
            })
            .toImmutable();

        return new Taking(id, frame, subjects, renderer, parameters);
    }

    private static final class Roll {
        private final Cfg cfg;
        private final Entity holder;
        private final List<Taking> takings;
        private final List<Taking> taken = new ArrayList<>();
        private int waiting;

        private Roll(Cfg cfg, Entity holder, List<Taking> takings) {
            this.cfg = cfg;
            this.holder = holder;
            this.takings = takings;
            this.waiting = takings.size();
        }

        private void take() {
            int timeout = TIMEOUT_TICKS;
            for (Taking taking : takings) {
                PictureRequests.expect(taking.renderer(), taking.id(), timeout, () -> {
                    taken.add(taking);
                    done();
                }, () -> {
                    if (cfg.style().givesEarly()) takeBack(photographer(), taking.frame());
                    done();
                });
                timeout += TIMEOUT_PER_PICTURE;
            }
            if (cfg.style().givesEarly()) give(cfg.style(), holder, takings);
            for (Taking taking : takings) {
                ExposureServer.frameHistory().add(holder, taking.frame());
                Packets.sendToClient(new CaptureStartS2CP(Pictures.TEMPLATE, taking.parameters()), taking.renderer());
            }
        }

        private @Nullable Entity photographer() {
            return holder.isRemoved() && holder.getServer() != null
                ? Pictures.find(holder.getServer(), holder.getUUID()) : holder;
        }

        private void done() {
            if (--waiting > 0) return;
            if (taken.isEmpty()) {
                fail(cfg, holder);
                return;
            }
            Entity photographer = photographer();
            if (photographer == null) return;
            List<Taking> pictures = takings.stream().filter(taken::contains).toList();
            if (!cfg.style().givesEarly()) give(cfg.style(), photographer, pictures);
            Set<LivingEntity> subjects = new LinkedHashSet<>();
            for (Taking picture : pictures) subjects.addAll(picture.subjects());
            for (LivingEntity subject : subjects) {
                if (subject.isRemoved()) continue;
                BiEntityCtx ctx = new BiEntityCtx(photographer, subject, photographer.level());
                if (cfg.hooks().bientityCondition().isPresent() && !cfg.hooks().bientityCondition().get().test(ctx)) continue;
                cfg.hooks().bientityAction().ifPresent(action -> action.run(ctx));
            }
            EntityCtx self = new EntityCtx(photographer, photographer.level());
            cfg.hooks().successAction().ifPresent(action -> action.run(self));
            for (Taking picture : pictures) {
                PicturePowers.onPicture(photographer,
                    picture.subjects().stream().filter(subject -> !subject.isRemoved()).toList(), picture.frame());
            }
        }
    }

    private static void give(Style style, Entity holder, List<Taking> pictures) {
        List<Frame> frames = pictures.stream().map(Taking::frame).toList();
        if (style.result() == Result.PHOTOGRAPH) {
            for (Frame frame : frames) give(style, holder, PictureItems.photograph(frame));
        } else if (style.result() == Result.STACKED_PHOTOGRAPHS) {
            for (ItemStack stack : PictureItems.stacked(frames)) give(style, holder, stack);
        } else if (style.result() == Result.FILM && holder instanceof Player player) {
            for (Frame frame : frames) {
                ItemStack camera = PictureItems.camera(player.getInventory(), true);
                if (camera.getItem() instanceof CameraItem item) item.addFrameToFilm(camera, frame);
            }
        }
    }

    private static void give(Style style, Entity holder, ItemStack item) {
        SlotAccess access = style.slot().map(slot -> Pictures.slot(holder, slot)).orElse(SlotAccess.NULL);
        if (access != SlotAccess.NULL && access.get().isEmpty() && access.set(item)) return;
        if (holder instanceof Player player) player.getInventory().placeItemBackInInventory(item);
    }

    private static void takeBack(@Nullable Entity holder, Frame frame) {
        if (!(holder instanceof Player player)) return;
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack left = PictureItems.without(inventory.getItem(slot), frame);
            if (left == null) continue;
            inventory.setItem(slot, left);
            return;
        }
    }

    private static @Nullable Entity select(Entity holder, String selector) {
        try {
            List<? extends Entity> found = new EntitySelectorParser(new StringReader(selector), true).parse()
                .findEntities(holder.createCommandSourceStack().withPermission(4).withSuppressedOutput());
            return found.isEmpty() ? null : found.get(0);
        } catch (CommandSyntaxException e) {
            return null;
        }
    }

    private static @Nullable Shot shot(View view, Entity holder, Entity source, MinecraftServer server) {
        if (!(source.level() instanceof ServerLevel level)) return null;
        if (view.dimension().isPresent()) {
            level = server.getLevel(ResourceKey.create(Registries.DIMENSION, view.dimension().get()));
            if (level == null) return null;
        }
        Vec3 eye = source.getEyePosition();
        if (view.placed()) {
            Vec3 base = source.position();
            eye = new Vec3(at(view.x(), holder, base.x), at(view.y(), holder, base.y), at(view.z(), holder, base.z));
        }
        float yaw = (float) at(view.yaw(), holder, source.getViewYRot(1.0F));
        float pitch = (float) at(view.pitch(), holder, source.getViewXRot(1.0F));
        if (view.offset().isPresent()) {
            Vector offset = view.offset().get();
            eye = eye.add(view.space().toGlobal(source, new Vec3(offset.x(), offset.y(), offset.z())));
        }
        if (view.selfie()) {
            eye = inFront(level, source, eye, Vec3.directionFromRotation(pitch, yaw));
            yaw += 180.0F;
            pitch = -pitch;
        }
        if (view.facingEntity()) {
            Vec3 to = source.getBoundingBox().getCenter().lerp(source.getEyePosition(), 0.5).subtract(eye);
            yaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90.0F;
            pitch = (float) -(Mth.atan2(to.y, to.horizontalDistance()) * Mth.RAD_TO_DEG);
        }
        return new Shot(level, eye, source.position(), Mth.wrapDegrees(yaw), Mth.clamp(pitch, -90.0F, 90.0F));
    }

    private static double at(Optional<Expression> expression, Entity holder, double fallback) {
        return expression.isPresent() ? expression.get().eval(holder) : fallback;
    }

    private static Vec3 inFront(ServerLevel level, Entity source, Vec3 eye, Vec3 direction) {
        HitResult hit = level.clip(new ClipContext(eye, eye.add(direction.scale(SELFIE_DISTANCE)),
            ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, source));
        double distance = hit.getType() == HitResult.Type.MISS ? SELFIE_DISTANCE
            : Math.max(0.5, hit.getLocation().distanceTo(eye) - WALL_GAP);
        return eye.add(direction.scale(distance));
    }

    private static @Nullable ServerPlayer renderer(View view, Entity holder, Entity source, Shot shot, MinecraftServer server) {
        if (!view.placed() && source instanceof ServerPlayer player) return player;
        double range = (Math.max(2, server.getPlayerList().getViewDistance()) - 1) * 16.0;
        if (holder instanceof ServerPlayer player && inRange(player, shot, range)) return player;
        ServerPlayer closest = null;
        for (ServerPlayer player : shot.level().players()) {
            if (!inRange(player, shot, range)) continue;
            if (closest == null || player.distanceToSqr(shot.eye()) < closest.distanceToSqr(shot.eye())) closest = player;
        }
        return closest;
    }

    private static boolean inRange(ServerPlayer player, Shot shot, double range) {
        if (player.level() != shot.level() || player.hasDisconnected()) return false;
        return Math.max(Math.abs(player.getX() - shot.eye().x), Math.abs(player.getZ() - shot.eye().z)) <= range;
    }

    private static FilmProperties film(Style style, ItemStack camera) {
        if (style.result() == Result.FILM && camera.getItem() instanceof CameraItem item) return item.getFilmProperties(camera);
        FilmRollItem roll = style.film() == Film.COLOR ? Exposure.Items.COLOR_FILM.get() : Exposure.Items.BLACK_AND_WHITE_FILM.get();
        FilmProperties film = roll.getFilmProperties(new ItemStack(roll));
        return style.size().isEmpty() ? film
            : new FilmProperties(film.type(), style.size(), film.colorPalette(), film.ditherMode(), film.style());
    }

    private static @Nullable ResourceLocation shader(ServerLevel level, ResourceLocation id) {
        Filter filter = level.registryAccess().registryOrThrow(Exposure.Registries.FILTER).get(id);
        return filter == null ? null : filter.shader();
    }

    private static boolean flash(Shot shot) {
        BlockPos pos = BlockPos.containing(shot.eye());
        if (!shot.level().getBlockState(pos).isAir()) return false;
        shot.level().setBlock(pos, Exposure.Blocks.FLASH.get().defaultBlockState(), Block.UPDATE_ALL_IMMEDIATE);
        return true;
    }

    private static CompoundTag viewTag(View view, Entity holder, Entity source, Shot shot) {
        CompoundTag tag = new CompoundTag();
        if (view.moved()) {
            tag.putDouble("x", shot.eye().x);
            tag.putDouble("y", shot.eye().y);
            tag.putDouble("z", shot.eye().z);
            tag.putFloat("yaw", shot.yaw());
            tag.putFloat("pitch", shot.pitch());
        } else {
            tag.putInt("entity", source.getId());
        }
        tag.putIntArray("hidden", shot.level().getEntitiesOfClass(LivingEntity.class,
                new net.minecraft.world.phys.AABB(shot.eye(), shot.eye()).inflate(128.0),
                entity -> PicturePowers.prevents(entity, holder, PictureConfigs.Prevent::hide)
                    || view.moved() && entity.getBoundingBox().inflate(INSIDE).contains(shot.eye()))
            .stream().mapToInt(Entity::getId).toArray());
        return tag;
    }
}
