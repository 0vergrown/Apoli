package dev.overgrown.apoli.action.builtin.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.codec.SingleOrList;
import dev.overgrown.apoli.condition.context.ItemCtx;
import dev.overgrown.apoli.data.EnchantmentEntry;
import dev.overgrown.apoli.data.Expression;
import dev.overgrown.apoli.power.builtin.FunctionWarnings;
import net.fabricmc.fabric.api.item.v1.EnchantingContext;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public final class EnchantItemAction implements ActionType<ItemCtx, EnchantItemAction.Cfg> {
    private static final int MAX_LEVEL = 255;

    public record Cfg(
        List<EnchantmentEntry> enchantments,
        Optional<Expression> count,
        boolean compatibleOnly,
        boolean replace,
        boolean addLevels
    ) {}

    private record Choice(Holder<Enchantment> enchantment, Expression level) {}

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            SingleOrList.of(EnchantmentEntry.CODEC).fieldOf("enchantments").forGetter(Cfg::enchantments),
            LoggedOptionalField.strict("count", Expression.INT_OR_EXPR).forGetter(Cfg::count),
            Codec.BOOL.optionalFieldOf("compatible_only", false).forGetter(Cfg::compatibleOnly),
            Codec.BOOL.optionalFieldOf("replace", false).forGetter(Cfg::replace),
            Codec.BOOL.optionalFieldOf("add_levels", false).forGetter(Cfg::addLevels)
        ).apply(i, Cfg::new));
    }

    @Override
    public void run(Cfg cfg, ItemCtx ctx) {
        ItemStack stack = ctx.stack();
        Level level = ctx.level();
        if (stack == null || stack.isEmpty() || level == null) return;
        int listed = cfg.enchantments.size();
        int count = cfg.count.isPresent() ? cfg.count.get().evalInt(ctx.holder(), listed) : listed;
        boolean random = count < listed;
        if (random && level.isClientSide()) return;

        ItemEnchantments before = EnchantmentHelper.getEnchantmentsForCrafting(stack);
        ItemEnchantments.Mutable levels = new ItemEnchantments.Mutable(before);
        if (cfg.replace) levels.removeIf(enchantment -> true);

        List<Choice> pool = pool(cfg, level, stack, levels.keySet());
        for (int left = random ? count : pool.size(); left > 0 && !pool.isEmpty(); left--) {
            Choice choice = pool.remove(random ? level.getRandom().nextInt(pool.size()) : 0);
            Holder<Enchantment> enchantment = choice.enchantment;
            int current = levels.getLevel(enchantment);
            int given = Mth.clamp(choice.level.evalInt(ctx.holder(), current), -MAX_LEVEL, MAX_LEVEL);
            int result = cfg.addLevels ? current + given : given;
            levels.set(enchantment, result);
            if (random) pool.removeIf(other -> other.enchantment.equals(enchantment));
            if (cfg.compatibleOnly && result > 0) pool.removeIf(other -> conflicts(other.enchantment, enchantment));
        }

        ItemEnchantments after = levels.toImmutable();
        if (after.equals(before)) return;
        if (stack.is(Items.BOOK) && !after.isEmpty() && enchantBook(ctx, stack, after)) return;
        EnchantmentHelper.setEnchantments(stack, after);
    }

    private static List<Choice> pool(Cfg cfg, Level level, ItemStack stack, Set<Holder<Enchantment>> present) {
        List<Choice> pool = new ArrayList<>(cfg.enchantments.size());
        for (EnchantmentEntry entry : cfg.enchantments) {
            Holder<Enchantment> enchantment = entry.enchantment().resolve(level);
            if (enchantment == null) {
                warnUnknown(entry.enchantment().id());
                continue;
            }
            if (cfg.compatibleOnly && !fits(stack, enchantment, present)) continue;
            pool.add(new Choice(enchantment, entry.level()));
        }
        return pool;
    }

    private static boolean fits(ItemStack stack, Holder<Enchantment> enchantment, Set<Holder<Enchantment>> present) {
        if (!stack.is(Items.BOOK) && !stack.is(Items.ENCHANTED_BOOK)
            && !stack.canBeEnchantedWith(enchantment, EnchantingContext.ACCEPTABLE)) return false;
        for (Holder<Enchantment> other : present) {
            if (conflicts(enchantment, other)) return false;
        }
        return true;
    }

    private static boolean conflicts(Holder<Enchantment> one, Holder<Enchantment> other) {
        return !one.equals(other) && !Enchantment.areCompatible(one, other);
    }

    private static boolean enchantBook(ItemCtx ctx, ItemStack book, ItemEnchantments levels) {
        int count = book.getCount();
        ItemStack enchanted = book.transmuteCopy(Items.ENCHANTED_BOOK);
        enchanted.set(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        EnchantmentHelper.setEnchantments(enchanted, levels);
        if (!ctx.replace(enchanted)) return false;
        enchanted.setCount(count);
        return true;
    }

    private static void warnUnknown(ResourceLocation id) {
        if (FunctionWarnings.first(id, "enchant")) {
            Apoli.LOGGER.warn("[Apoli] apoli:enchant refers to unknown enchantment '{}'.", id);
        }
    }
}
