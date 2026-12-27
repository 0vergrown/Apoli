package dev.overgrown.apoli.condition.builtin.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.compat.backpack.BackpackTier;
import dev.overgrown.apoli.compat.backpack.Backpacks;
import dev.overgrown.apoli.condition.ConditionType;
import dev.overgrown.apoli.condition.ItemCondition;
import dev.overgrown.apoli.condition.context.ItemCtx;
import dev.overgrown.apoli.data.ColorCodecs;
import dev.overgrown.apoli.data.Comparison;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

public final class BackpackItemCondition implements ConditionType<ItemCtx, BackpackItemCondition.Cfg> {
    private static final int RGB = 0xFFFFFF;

    public record Cfg(
        Optional<List<BackpackTier>> tier,
        Optional<ItemCondition> upgradeCondition,
        Optional<ItemCondition> itemCondition,
        Optional<Integer> mainColor,
        Optional<Integer> accentColor,
        Comparison comparison,
        double compareTo
    ) {
        private boolean readsFill() {
            return comparison != Comparison.GREATER_EQUAL || compareTo > 0;
        }
    }

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            LoggedOptionalField.strict("tier", BackpackTier.ONE_OR_MORE).forGetter(Cfg::tier),
            LoggedOptionalField.strict("upgrade_condition", ItemCondition.CODEC).forGetter(Cfg::upgradeCondition),
            LoggedOptionalField.strict("item_condition", ItemCondition.CODEC).forGetter(Cfg::itemCondition),
            LoggedOptionalField.strict("main_color", ColorCodecs.ARGB).forGetter(Cfg::mainColor),
            LoggedOptionalField.strict("accent_color", ColorCodecs.ARGB).forGetter(Cfg::accentColor),
            LoggedOptionalField.of("comparison", Comparison.CODEC, Comparison.GREATER_EQUAL).forGetter(Cfg::comparison),
            LoggedOptionalField.of("compare_to", Codec.DOUBLE, 0.0).forGetter(Cfg::compareTo)
        ).apply(i, Cfg::new));
    }

    @Override
    public boolean test(Cfg cfg, ItemCtx ctx) {
        ItemStack stack = ctx.stack();
        if (!Backpacks.isBackpack(stack)) return false;
        if (cfg.tier().isPresent()) {
            BackpackTier tier = BackpackTier.of(stack);
            if (tier == null || !cfg.tier().get().contains(tier)) return false;
        }
        if (cfg.mainColor().isPresent()
            && ((Backpacks.mainColor(stack) ^ cfg.mainColor().get()) & RGB) != 0) return false;
        if (cfg.accentColor().isPresent()
            && ((Backpacks.accentColor(stack) ^ cfg.accentColor().get()) & RGB) != 0) return false;
        if (cfg.upgradeCondition().isPresent()
            && !Backpacks.hasUpgrade(stack, upgrade -> passes(cfg.upgradeCondition().get(), upgrade, ctx))) return false;
        if (cfg.readsFill()) {
            long now = ctx.level() == null ? 0L : ctx.level().getGameTime();
            if (!cfg.comparison().compare(Backpacks.fill(stack, now), cfg.compareTo())) return false;
        }
        return cfg.itemCondition().isEmpty()
            || Backpacks.holds(stack, held -> passes(cfg.itemCondition().get(), held, ctx));
    }

    private static boolean passes(ItemCondition condition, ItemStack stack, ItemCtx ctx) {
        return condition.test(new ItemCtx(stack, ctx.level(), ctx.holder()));
    }
}
