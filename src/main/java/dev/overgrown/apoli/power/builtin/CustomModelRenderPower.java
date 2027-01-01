package dev.overgrown.apoli.power.builtin;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.data.EquipmentSlot;
import dev.overgrown.apoli.data.Expression;
import dev.overgrown.apoli.data.ModelAnimation;
import dev.overgrown.apoli.data.BodyPart;
import dev.overgrown.apoli.data.RenderMode;
import dev.overgrown.apoli.data.Vector;
import dev.overgrown.apoli.power.PowerContainer;
import dev.overgrown.apoli.power.ApoliPowers;
import dev.overgrown.apoli.power.Power;
import dev.overgrown.apoli.power.PowerLookup;
import dev.overgrown.apoli.power.PowerType;
import dev.overgrown.apoli.codec.IdCodecs;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class CustomModelRenderPower extends PowerType<CustomModelRenderPower.Config> {
    public static final ResourceLocation CANONICAL = Apoli.id("custom_model_render");

    public enum Mode implements StringRepresentable {
        TEXTURE("texture"),
        GEOMETRY("geometry");

        public static final Codec<Mode> CODEC = StringRepresentable.fromEnum(Mode::values);
        private final String name;

        Mode(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public record Config(
        Mode mode,
        Optional<ResourceLocation> wideTexture,
        Optional<ResourceLocation> slimTexture,
        Optional<ResourceLocation> model,
        Optional<ResourceLocation> texture,
        boolean renderAsOverlay,
        boolean hideCape,
        List<EquipmentSlot> hiddenSlots,
        RenderMode renderType,
        List<BodyPart> bodyParts,
        Expression red,
        Expression green,
        Expression blue,
        Expression alpha,
        boolean showFirstPerson,
        float scale,
        Optional<ModelAnimation> animations,
        float scrollSpeed,
        boolean bindBodyParts,
        Vector offset,
        Optional<Boolean> visibleWhileInvisible
    ) {
        @Nullable
        public ResourceLocation wide() {
            return wideTexture.or(() -> texture).orElse(null);
        }

        @Nullable
        public ResourceLocation slim() {
            return slimTexture.or(() -> wideTexture).or(() -> texture).orElse(null);
        }
    }

    public record ResolvedLayer(
        ResourceLocation wide,
        ResourceLocation slim,
        RenderMode mode,
        List<BodyPart> bodyParts,
        float red,
        float green,
        float blue,
        float alpha,
        boolean showFirstPerson,
        float scale,
        float scrollSpeed,
        boolean visibleWhileInvisible
    ) {
        public ResourceLocation texture(boolean slimModel) {
            return slimModel ? slim : wide;
        }

        public boolean wholeModel() {
            return bodyParts.isEmpty();
        }
    }

    public record GeometryRender(
        ResourceLocation model,
        ResourceLocation texture,
        RenderMode mode,
        List<BodyPart> bodyParts,
        float red,
        float green,
        float blue,
        float alpha,
        boolean showFirstPerson,
        float scale,
        boolean renderAsOverlay,
        Optional<ModelAnimation> animations,
        float scrollSpeed,
        boolean bindBodyParts,
        Vector offset,
        boolean visibleWhileInvisible
    ) {
        public boolean sameShape(GeometryRender other) {
            return showFirstPerson == other.showFirstPerson
                && renderAsOverlay == other.renderAsOverlay
                && bindBodyParts == other.bindBodyParts
                && visibleWhileInvisible == other.visibleWhileInvisible
                && scale == other.scale
                && scrollSpeed == other.scrollSpeed
                && mode == other.mode
                && model.equals(other.model)
                && texture.equals(other.texture)
                && offset.equals(other.offset)
                && bodyParts.equals(other.bodyParts)
                && animations.equals(other.animations);
        }
    }

    private record Base(
        Mode mode,
        Optional<ResourceLocation> wideTexture,
        Optional<ResourceLocation> slimTexture,
        Optional<ResourceLocation> model,
        Optional<ResourceLocation> texture,
        boolean renderAsOverlay,
        boolean hideCape,
        List<EquipmentSlot> hiddenSlots,
        RenderMode renderType,
        List<BodyPart> bodyParts,
        Expression red,
        Expression green,
        Expression blue,
        Expression alpha,
        boolean showFirstPerson,
        float scale
    ) {}

    private record Extras(Optional<ModelAnimation> animations, float scrollSpeed, boolean bindBodyParts, Vector offset,
                          Optional<Boolean> visibleWhileInvisible) {}

    private static final MapCodec<Base> BASE_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
        Mode.CODEC.optionalFieldOf("mode", Mode.TEXTURE).forGetter(Base::mode),
        dev.overgrown.apoli.data.TextureRef.ID_CODEC.optionalFieldOf("wide_texture_location").forGetter(Base::wideTexture),
        dev.overgrown.apoli.data.TextureRef.ID_CODEC.optionalFieldOf("slim_texture_location").forGetter(Base::slimTexture),
        IdCodecs.ID.optionalFieldOf("model_location").forGetter(Base::model),
        dev.overgrown.apoli.data.TextureRef.ID_CODEC.optionalFieldOf("texture_location").forGetter(Base::texture),
        Codec.BOOL.optionalFieldOf("render_as_overlay", false).forGetter(Base::renderAsOverlay),
        Codec.BOOL.optionalFieldOf("hide_cape", false).forGetter(Base::hideCape),
        EquipmentSlot.CODEC.listOf().optionalFieldOf("hidden_slots", List.of()).forGetter(Base::hiddenSlots),
        RenderMode.CODEC.optionalFieldOf("render_type", RenderMode.TRANSLUCENT).forGetter(Base::renderType),
        BodyPart.LIST_CODEC.optionalFieldOf("body_parts", List.of()).forGetter(Base::bodyParts),
        LoggedOptionalField.of("red", Expression.FLOAT_OR_EXPR, Expression.constant(1.0)).forGetter(Base::red),
        LoggedOptionalField.of("green", Expression.FLOAT_OR_EXPR, Expression.constant(1.0)).forGetter(Base::green),
        LoggedOptionalField.of("blue", Expression.FLOAT_OR_EXPR, Expression.constant(1.0)).forGetter(Base::blue),
        LoggedOptionalField.of("alpha", Expression.FLOAT_OR_EXPR, Expression.constant(1.0)).forGetter(Base::alpha),
        Codec.BOOL.optionalFieldOf("show_first_person", false).forGetter(Base::showFirstPerson),
        Codec.FLOAT.optionalFieldOf("scale", 1.0F).forGetter(Base::scale)
    ).apply(instance, Base::new));

    private static final MapCodec<Extras> EXTRAS_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
        LoggedOptionalField.of("animations", ModelAnimation.CODEC).forGetter(Extras::animations),
        LoggedOptionalField.of("scroll_speed", Codec.FLOAT, 0.0F).forGetter(Extras::scrollSpeed),
        LoggedOptionalField.of("bind_body_parts", Codec.BOOL, true).forGetter(Extras::bindBodyParts),
        LoggedOptionalField.of("offset", Vector.CODEC, Vector.ZERO).forGetter(Extras::offset),
        LoggedOptionalField.of("visible_while_invisible", Codec.BOOL).forGetter(Extras::visibleWhileInvisible)
    ).apply(instance, Extras::new));

    private static final MapCodec<Config> CONFIG_CODEC =
        Codec.mapPair(BASE_CODEC, EXTRAS_CODEC)
            .xmap(
                pair -> merge(pair.getFirst(), pair.getSecond()),
                config -> com.mojang.datafixers.util.Pair.of(split(config),
                    new Extras(config.animations(), config.scrollSpeed(), config.bindBodyParts(), config.offset(),
                        config.visibleWhileInvisible()))
            );

    private static Config merge(Base base, Extras extras) {
        return new Config(base.mode(), base.wideTexture(), base.slimTexture(), base.model(), base.texture(),
            base.renderAsOverlay(), base.hideCape(), base.hiddenSlots(), base.renderType(), base.bodyParts(),
            base.red(), base.green(), base.blue(), base.alpha(), base.showFirstPerson(), base.scale(),
            extras.animations(), extras.scrollSpeed(), extras.bindBodyParts(), extras.offset(),
            extras.visibleWhileInvisible());
    }

    private static Base split(Config config) {
        return new Base(config.mode(), config.wideTexture(), config.slimTexture(), config.model(), config.texture(),
            config.renderAsOverlay(), config.hideCape(), config.hiddenSlots(), config.renderType(), config.bodyParts(),
            config.red(), config.green(), config.blue(), config.alpha(), config.showFirstPerson(), config.scale());
    }

    @Override
    public boolean shownToOthers() {
        return true;
    }

    @Override
    public MapCodec<Config> configCodec() {
        return CONFIG_CODEC;
    }

    private static boolean hiddenByEquipment(LivingEntity entity, List<EquipmentSlot> slots) {
        for (int i = 0; i < slots.size(); i++) {
            if (!entity.getItemBySlot(slots.get(i).vanilla()).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    public static Config firstReplace(@Nullable LivingEntity entity) {
        if (entity == null) return null;
        PowerContainer container = PowerContainer.of(entity);
        if (container == null || container.isEmpty()) return null;
        List<ResourceLocation> powers = container.powersOfType(CANONICAL);
        if (powers.isEmpty()) return null;
        dev.overgrown.apoli.condition.context.EntityCtx ctx = null;
        for (int i = 0, n = powers.size(); i < n; i++) {
            ResourceLocation powerId = powers.get(i);
            if (container.isSuppressed(powerId)) continue;
            Power power = ApoliPowers.get(powerId);
            if (power == null || !(power.config() instanceof Config cfg)) continue;
            if (cfg.mode() != Mode.TEXTURE || cfg.renderAsOverlay() || cfg.wide() == null) continue;
            if (power.condition().isPresent()) {
                if (ctx == null) ctx = dev.overgrown.apoli.condition.context.EntityCtx.of(entity, entity.level());
                if (!power.condition().get().test(ctx)) continue;
            }
            if (hiddenByEquipment(entity, cfg.hiddenSlots())) continue;
            return cfg;
        }
        return null;
    }

    public static boolean replacesModel(@Nullable LivingEntity entity,
                                        java.util.function.Predicate<ResourceLocation> loaded) {
        if (entity == null) return false;
        PowerContainer container = PowerContainer.of(entity);
        if (container == null || container.isEmpty()) return false;
        List<ResourceLocation> powers = container.powersOfType(CANONICAL);
        if (powers.isEmpty()) return false;
        dev.overgrown.apoli.condition.context.EntityCtx ctx = null;
        for (int i = 0, n = powers.size(); i < n; i++) {
            ResourceLocation powerId = powers.get(i);
            if (container.isSuppressed(powerId)) continue;
            Power power = ApoliPowers.get(powerId);
            if (power == null || !(power.config() instanceof Config cfg)) continue;
            if (cfg.mode() != Mode.GEOMETRY || cfg.renderAsOverlay() || cfg.model().isEmpty() || cfg.texture().isEmpty()) continue;
            if (power.condition().isPresent()) {
                if (ctx == null) ctx = dev.overgrown.apoli.condition.context.EntityCtx.of(entity, entity.level());
                if (!power.condition().get().test(ctx)) continue;
            }
            if (hiddenByEquipment(entity, cfg.hiddenSlots())) continue;
            if (loaded.test(cfg.model().get())) return true;
        }
        return false;
    }

    public static boolean replacesSkin(@Nullable LivingEntity entity) {
        boolean[] hit = {false};
        PowerLookup.forEach(entity, CANONICAL, Config.class, cfg -> {
            if (hit[0] || cfg.renderAsOverlay() || hiddenByEquipment(entity, cfg.hiddenSlots())) {
                return;
            }
            hit[0] = cfg.mode() == Mode.TEXTURE
                ? cfg.wide() != null
                : cfg.model().isPresent() && cfg.texture().isPresent();
        });
        return hit[0];
    }

    public static boolean shouldHideCape(@Nullable LivingEntity entity) {
        boolean[] hide = {false};
        PowerLookup.forEach(entity, CANONICAL, Config.class, cfg -> {
            if (cfg.hideCape()) {
                hide[0] = true;
            }
        });
        return hide[0];
    }

    public static List<ResolvedLayer> collectTextureOverlays(@Nullable LivingEntity entity) {
        if (!PowerLookup.hasActive(entity, CANONICAL)) return List.of();
        List<ResolvedLayer> out = new ArrayList<>();
        PowerLookup.forEach(entity, CANONICAL, Config.class, cfg -> {
            if (cfg.mode() != Mode.TEXTURE || !cfg.renderAsOverlay()) {
                return;
            }
            ResourceLocation wide = cfg.wide();
            if (wide == null || hiddenByEquipment(entity, cfg.hiddenSlots())) {
                return;
            }
            ResourceLocation slim = cfg.slim();
            out.add(new ResolvedLayer(wide, slim != null ? slim : wide, cfg.renderType(), cfg.bodyParts(),
                channel(cfg.red(), entity), channel(cfg.green(), entity), channel(cfg.blue(), entity),
                channel(cfg.alpha(), entity), cfg.showFirstPerson(), cfg.scale(), cfg.scrollSpeed(),
                cfg.visibleWhileInvisible().orElse(false)));
        });
        return out;
    }

    public static List<GeometryRender> collectGeometry(@Nullable Entity entity) {
        if (!PowerLookup.hasActive(entity, CANONICAL)) return List.of();
        List<GeometryRender> out = new ArrayList<>();
        List<ResourceLocation> ids = new ArrayList<>();
        PowerLookup.forEachEntry(entity, CANONICAL, Config.class, (id, cfg) -> {
            if (cfg.mode() != Mode.GEOMETRY || cfg.model().isEmpty() || cfg.texture().isEmpty()) {
                return;
            }
            if (entity instanceof LivingEntity living && hiddenByEquipment(living, cfg.hiddenSlots())) {
                return;
            }
            int at = out.size();
            while (at > 0 && isBelow(cfg.renderAsOverlay(), id, out.get(at - 1).renderAsOverlay(), ids.get(at - 1))) at--;
            ids.add(at, id);
            out.add(at, toRender(cfg, entity));
        });
        return out;
    }

    private static boolean isBelow(boolean overlay, ResourceLocation id, boolean otherOverlay, ResourceLocation otherId) {
        return overlay == otherOverlay ? id.compareTo(otherId) < 0 : otherOverlay;
    }

    private static float channel(Expression value, @Nullable Entity entity) {
        return Mth.clamp((float) value.eval(entity), 0.0F, 1.0F);
    }

    private static GeometryRender toRender(Config cfg, @Nullable Entity entity) {
        return new GeometryRender(cfg.model().get(), cfg.texture().get(), cfg.renderType(), cfg.bodyParts(),
            channel(cfg.red(), entity), channel(cfg.green(), entity), channel(cfg.blue(), entity),
            channel(cfg.alpha(), entity), cfg.showFirstPerson(), cfg.scale(), cfg.renderAsOverlay(),
            cfg.animations(), cfg.scrollSpeed(), cfg.bindBodyParts(), cfg.offset(), cfg.visibleWhileInvisible().orElse(true));
    }

    public static List<ResourceLocation> geometryPowerIds(@Nullable Entity entity) {
        if (entity == null) return List.of();
        PowerContainer container = PowerContainer.of(entity);
        if (container == null || container.isEmpty()) return List.of();
        List<ResourceLocation> powers = container.powersOfType(CANONICAL);
        List<ResourceLocation> found = null;
        for (int i = 0; i < powers.size(); i++) {
            ResourceLocation powerId = powers.get(i);
            if (container.isSuppressed(powerId)) continue;
            if (geometryConfig(powerId) == null) continue;
            if (found == null) found = new java.util.ArrayList<>(2);
            found.add(powerId);
        }
        return found == null ? List.of() : found;
    }

    @Nullable
    public static GeometryRender geometryOf(@Nullable ResourceLocation powerId, @Nullable Entity entity) {
        Config cfg = geometryConfig(powerId);
        return cfg == null ? null : toRender(cfg, entity);
    }

    @Nullable
    private static Config geometryConfig(@Nullable ResourceLocation powerId) {
        if (powerId == null) return null;
        Power power = ApoliPowers.get(powerId);
        if (power == null || !(power.config() instanceof Config cfg)) return null;
        return cfg.mode() != Mode.GEOMETRY || cfg.model().isEmpty() || cfg.texture().isEmpty() ? null : cfg;
    }
}
