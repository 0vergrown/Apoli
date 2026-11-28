package dev.overgrown.apoli.compat.gun.condition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.codec.IdCodecs;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.codec.SingleOrList;
import dev.overgrown.apoli.compat.gun.GunBridge;
import dev.overgrown.apoli.compat.gun.GunFilter;
import dev.overgrown.apoli.condition.ConditionType;
import dev.overgrown.apoli.condition.context.ItemCtx;
import dev.overgrown.apoli.data.Comparison;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;

public final class GunItemCondition implements ConditionType<ItemCtx, GunItemCondition.Cfg> {
    public record Cfg(GunFilter filter, Optional<List<String>> fireMode, Optional<Comparison> comparison, int compareTo,
                      Optional<List<ResourceLocation>> attachment, Optional<List<String>> attachmentType) {}

    private static final List<String> FIRE_MODES = List.of("auto", "semi", "burst");
    private static final Codec<String> FIRE_MODE = Codec.STRING.comapFlatMap(
        mode -> FIRE_MODES.contains(mode) ? DataResult.success(mode)
            : DataResult.error(() -> "Unknown fire mode '" + mode + "', expected auto, semi or burst"),
        Function.identity());

    private static final MapCodec<Cfg> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        GunFilter.MAP_CODEC.forGetter(Cfg::filter),
        LoggedOptionalField.strict("fire_mode", SingleOrList.of(FIRE_MODE)).forGetter(Cfg::fireMode),
        LoggedOptionalField.strict("comparison", Comparison.CODEC).forGetter(Cfg::comparison),
        LoggedOptionalField.of("compare_to", Codec.INT, 0).forGetter(Cfg::compareTo),
        LoggedOptionalField.strict("attachment", SingleOrList.of(IdCodecs.ID)).forGetter(Cfg::attachment),
        LoggedOptionalField.strict("attachment_type", SingleOrList.of(Codec.STRING)).forGetter(Cfg::attachmentType)
    ).apply(i, Cfg::new));

    @Override
    public MapCodec<Cfg> codec() {
        return CODEC;
    }

    @Override
    public boolean test(Cfg cfg, ItemCtx ctx) {
        ItemStack stack = ctx.stack();
        ResourceLocation gun = GunBridge.gunId(stack);
        if (gun == null || !cfg.filter().test(gun)) return false;
        if (cfg.fireMode().isPresent()) {
            String mode = GunBridge.fireMode(stack);
            if (mode == null || !cfg.fireMode().get().contains(mode)) return false;
        }
        if (cfg.comparison().isPresent() && !cfg.comparison().get().compare(GunBridge.rounds(stack), cfg.compareTo())) return false;
        for (ResourceLocation attachment : cfg.attachment().orElse(List.of())) {
            if (!GunBridge.hasAttachment(stack, attachment)) return false;
        }
        for (String type : cfg.attachmentType().orElse(List.of())) {
            if (!GunBridge.hasAttachmentType(stack, type)) return false;
        }
        return true;
    }
}
