package dev.overgrown.apoli.strings;

import dev.overgrown.apoli.Apoli;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.EntityAction;
import dev.overgrown.apoli.attribution.PowerCause;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.power.ApoliPowers;
import dev.overgrown.apoli.power.Power;
import dev.overgrown.apoli.power.PowerContainer;
import dev.overgrown.apoli.power.PowerContainerImpl;
import dev.overgrown.apoli.power.PowerType;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import com.mojang.serialization.DynamicOps;
import net.minecraft.core.HolderLookup;

import com.google.common.collect.MapMaker;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class StringResourcePower extends PowerType<StringResourcePower.Cfg> {
    public static final ResourceLocation ID = Apoli.id("string_resource");

    private static final String TEXT = "text";
    private static final String COMPONENT = "component";
    private static final int MAX_ACTION_DEPTH = 64;
    private static final Map<Tag, Object> DECODED = new MapMaker().weakKeys().makeMap();
    private static final ThreadLocal<int[]> DEPTH = ThreadLocal.withInitial(() -> new int[1]);

    public record Cfg(int minLength, int maxLength, StringExpression startValue,
                      Optional<EntityAction> onChange, Optional<EntityAction> onInvalid) {}

    private static final MapCodec<Cfg> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("min_length", 0).forGetter(Cfg::minLength),
        Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("max_length", Integer.MAX_VALUE).forGetter(Cfg::maxLength),
        StringExpression.CODEC.optionalFieldOf("start_value", StringExpression.EMPTY).forGetter(Cfg::startValue),
        LoggedOptionalField.of("on_change", EntityAction.CODEC).forGetter(Cfg::onChange),
        LoggedOptionalField.of("on_invalid", EntityAction.CODEC).forGetter(Cfg::onInvalid)
    ).apply(i, Cfg::new));

    @Override
    public MapCodec<Cfg> configCodec() {
        return CODEC;
    }

    @Override
    public boolean syncsAuxNbt() {
        return true;
    }

    @Override
    public void onAdded(ResourceLocation powerId, Cfg cfg, PowerContainer holder, ResourceLocation source) {
        if (!(holder instanceof PowerContainerImpl impl) || impl.getAuxNbt(powerId) != null) return;
        Entity owner = holder.rawOwner();
        Object start = owner == null && !cfg.startValue().isConstant() ? "" : cfg.startValue().eval(owner);
        store(impl, powerId, encode(trim(start, cfg.maxLength()), owner == null ? null : owner.registryAccess()));
    }

    @Override
    public void onRemoved(ResourceLocation powerId, Cfg cfg, PowerContainer holder, ResourceLocation source) {
        if (holder instanceof PowerContainerImpl impl && !holder.hasPower(powerId)) impl.removeAux(powerId);
    }

    public static @Nullable Cfg config(ResourceLocation powerId) {
        Power power = ApoliPowers.get(powerId);
        return power != null && power.config() instanceof Cfg cfg ? cfg : null;
    }

    public static @Nullable Object valueOf(@Nullable Entity entity, ResourceLocation powerId) {
        Object held = entity == null ? null : read(entity, powerId);
        if (held != null) return held;
        Cfg cfg = config(powerId);
        if (cfg == null) return null;
        ResourceLocation parent = ApoliPowers.parentOf(powerId);
        if (entity == null || parent == null || !cfg.startValue().isConstant()) return "";
        PowerContainer holder = PowerContainer.of(entity);
        return holder != null && holder.hasPower(parent) && !holder.hasPower(powerId) ? trim(cfg.startValue().eval(entity), cfg.maxLength()) : "";
    }

    public static @Nullable String textOf(@Nullable Entity entity, String source) {
        if (source.indexOf(':') <= 0) return null;
        ResourceLocation id = ResourceLocation.tryParse(source.trim());
        Object value = id == null ? null : valueOf(entity, id);
        return value == null ? null : Strs.plain(value);
    }

    public static @Nullable Object read(Entity entity, ResourceLocation powerId) {
        if (entity.level().isClientSide) {
            return FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT ? dev.overgrown.apoli.strings.client.ClientStringResources.read(entity, powerId) : null;
        }
        return read(PowerContainer.of(entity), powerId);
    }

    private static void store(PowerContainerImpl impl, ResourceLocation powerId, CompoundTag tag) {
        if (impl.rawOwner() instanceof ServerPlayer) impl.setAuxNbt(powerId, tag);
        else impl.storeAuxNbt(powerId, tag);
    }

    public static @Nullable Object read(@Nullable PowerContainer holder, ResourceLocation powerId) {
        if (holder == null || !holder.hasPower(powerId) || config(powerId) == null) return null;
        if (!(holder instanceof PowerContainerImpl impl)) {
            Entity owner = holder.rawOwner();
            return owner != null && owner.level().isClientSide ? read(owner, powerId) : null;
        }
        Object value = decode(impl.getAuxNbt(powerId), impl.rawOwner() == null ? null : impl.rawOwner().registryAccess());
        return value == null ? "" : value;
    }

    public static boolean set(Entity entity, ResourceLocation powerId, Object value) {
        PowerContainer holder = PowerContainer.of(entity);
        if (!(holder instanceof PowerContainerImpl impl) || !holder.hasPower(powerId)) return false;
        Cfg cfg = config(powerId);
        if (cfg == null) return false;
        Object trimmed = trim(value, cfg.maxLength());
        int[] depth = DEPTH.get();
        if (depth[0] >= MAX_ACTION_DEPTH) return false;
        depth[0]++;
        boolean attributed = PowerCause.powerId() == null && PowerCause.push(entity, powerId);
        try {
            if (Strs.plain(trimmed).length() < cfg.minLength()) {
                cfg.onInvalid().ifPresent(action -> action.run(new EntityCtx(entity, entity.level())));
                return false;
            }
            if (Objects.equals(decode(impl.getAuxNbt(powerId), entity.registryAccess()), trimmed)) return false;
            store(impl, powerId, encode(trimmed, entity.registryAccess()));
            cfg.onChange().ifPresent(action -> action.run(new EntityCtx(entity, entity.level())));
            return true;
        } finally {
            if (attributed) PowerCause.pop();
            depth[0]--;
        }
    }

    private static Object trim(Object value, int maxLength) {
        String plain = Strs.plain(value);
        int limit = Math.min(maxLength, Strs.MAX_LENGTH);
        if (plain.length() <= limit) return value instanceof Component ? value : plain;
        int end = limit;
        if (end > 0 && Character.isHighSurrogate(plain.charAt(end - 1))) end--;
        return plain.substring(0, end);
    }

    private static DynamicOps<Tag> ops(@Nullable HolderLookup.Provider registries) {
        return registries == null ? NbtOps.INSTANCE : registries.createSerializationContext(NbtOps.INSTANCE);
    }

    private static CompoundTag encode(Object value, @Nullable HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        if (value instanceof Component component) {
            Optional<Tag> encoded = ComponentSerialization.CODEC.encodeStart(ops(registries), component).result();
            if (encoded.isPresent()) {
                tag.put(COMPONENT, encoded.get());
                return tag;
            }
        }
        tag.putString(TEXT, Strs.plain(value));
        return tag;
    }

    public static @Nullable Object decode(@Nullable CompoundTag tag, @Nullable HolderLookup.Provider registries) {
        if (tag == null) return null;
        if (tag.contains(TEXT)) return tag.getString(TEXT);
        Tag component = tag.get(COMPONENT);
        if (component == null) return null;
        Object cached = DECODED.get(component);
        if (cached != null) return cached;
        Component parsed = ComponentSerialization.CODEC.parse(ops(registries), component).result().orElse(null);
        if (parsed != null) DECODED.put(component, parsed);
        return parsed;
    }
}
