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
import dev.overgrown.apoli.data.EnchantmentLevels;
import dev.overgrown.apoli.data.Expression;
import dev.overgrown.apoli.power.builtin.FunctionWarnings;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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

    private record Choice(Enchantment enchantment, Expression level) {}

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

        Map<Enchantment, Integer> before = EnchantmentHelper.getEnchantments(stack);
        Map<Enchantment, Integer> levels = cfg.replace ? new LinkedHashMap<>() : new LinkedHashMap<>(before);

        List<Choice> pool = pool(cfg, stack, levels.keySet());
        for (int left = random ? count : pool.size(); left > 0 && !pool.isEmpty(); left--) {
            Choice choice = pool.remove(random ? level.getRandom().nextInt(pool.size()) : 0);
            Enchantment enchantment = choice.enchantment;
            int current = levels.getOrDefault(enchantment, 0);
            int given = Mth.clamp(choice.level.evalInt(ctx.holder(), current), -MAX_LEVEL, MAX_LEVEL);
            int result = Math.min(cfg.addLevels ? current + given : given, MAX_LEVEL);
            if (result > 0) levels.put(enchantment, result);
            else levels.remove(enchantment);
            if (random) pool.removeIf(other -> other.enchantment == enchantment);
            if (cfg.compatibleOnly && result > 0) pool.removeIf(other -> conflicts(other.enchantment, enchantment));
        }

        if (levels.equals(before)) return;
        if (stack.is(Items.BOOK) && !levels.isEmpty() && enchantBook(ctx, stack, levels)) return;
        EnchantmentLevels.write(stack, levels);
    }

    private static List<Choice> pool(Cfg cfg, ItemStack stack, Set<Enchantment> present) {
        List<Choice> pool = new ArrayList<>(cfg.enchantments.size());
        for (EnchantmentEntry entry : cfg.enchantments) {
            Enchantment enchantment = entry.enchantment().resolve();
            if (enchantment == null) {
                warnUnknown(entry.enchantment().id());
                continue;
            }
            if (cfg.compatibleOnly && !fits(stack, enchantment, present)) continue;
            pool.add(new Choice(enchantment, entry.level()));
        }
        return pool;
    }

    private static boolean fits(ItemStack stack, Enchantment enchantment, Set<Enchantment> present) {
        if (!stack.is(Items.BOOK) && !stack.is(Items.ENCHANTED_BOOK) && !enchantment.canEnchant(stack)) return false;
        for (Enchantment other : present) {
            if (conflicts(enchantment, other)) return false;
        }
        return true;
    }

    private static boolean conflicts(Enchantment one, Enchantment other) {
        return one != other && !one.isCompatibleWith(other);
    }

    private static boolean enchantBook(ItemCtx ctx, ItemStack book, Map<Enchantment, Integer> levels) {
        int count = book.getCount();
        ItemStack enchanted = new ItemStack(Items.ENCHANTED_BOOK, count);
        if (book.hasTag()) enchanted.setTag(book.getTag().copy());
        enchanted.removeTagKey("Enchantments");
        EnchantmentLevels.write(enchanted, levels);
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
