package dev.overgrown.apoli.power.builtin;

import com.mojang.datafixers.util.Either;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.condition.BiEntityCondition;
import dev.overgrown.apoli.condition.EntityCondition;
import dev.overgrown.apoli.condition.ItemCondition;
import dev.overgrown.apoli.condition.context.BiEntityCtx;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.condition.context.ItemCtx;
import dev.overgrown.apoli.data.ItemStackData;
import dev.overgrown.apoli.power.ApoliIds;
import dev.overgrown.apoli.power.ApoliPowers;
import dev.overgrown.apoli.power.Power;
import dev.overgrown.apoli.power.PowerLookup;
import dev.overgrown.apoli.power.PowerType;
import dev.overgrown.apoli.power.PowerTypeUsage;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentPredicate;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public final class ModifyTradePower extends PowerType<ModifyTradePower.Config> {
    public record Config(Optional<BiEntityCondition> bientityCondition, List<Trade> trades, boolean replace,
                         Optional<ItemCondition> sellCondition, Optional<ItemCondition> buyCondition, Restock restock) {
        boolean hides(MerchantOffer offer, ServerLevel level, Player player) {
            if (!replace) return false;
            if (sellCondition.isPresent() && !sellCondition.get().test(new ItemCtx(offer.getResult(), level, player))) return false;
            return buyCondition.isEmpty() || buyCondition.get().test(new ItemCtx(offer.getBaseCostA(), level, player));
        }
    }

    public enum Mode implements StringRepresentable {
        JOB_SITE("job_site"),
        INTERVAL("interval"),
        NEVER("never");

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

    public record Restock(Mode mode, int interval, Optional<EntityCondition> condition, boolean reroll) {
        static final int DAY = 24000;
        static final Restock DEFAULT = new Restock(Mode.JOB_SITE, DAY, Optional.empty(), false);

        private static final Codec<Restock> OBJECT = RecordCodecBuilder.create(i -> i.group(
            Mode.CODEC.optionalFieldOf("mode").forGetter(restock -> Optional.of(restock.mode)),
            Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("interval").forGetter(restock -> Optional.of(restock.interval)),
            LoggedOptionalField.strict("condition", EntityCondition.CODEC).forGetter(Restock::condition),
            Codec.BOOL.optionalFieldOf("reroll", false).forGetter(Restock::reroll)
        ).apply(i, (mode, interval, condition, reroll) -> new Restock(
            mode.orElse(interval.isPresent() ? Mode.INTERVAL : Mode.JOB_SITE), interval.orElse(DAY), condition, reroll)));

        static final Codec<Restock> CODEC = Codec.either(Mode.CODEC, OBJECT).xmap(
            either -> either.map(mode -> new Restock(mode, DAY, Optional.empty(), false), restock -> restock),
            Either::right);

        boolean allows(AbstractVillager merchant, ServerLevel level) {
            return condition.isEmpty() || condition.get().test(EntityCtx.of(merchant, level));
        }
    }

    public record Trade(TradeItem buy, Optional<TradeItem> buyB, TradeItem sell, int maxUses, int xp,
                        float priceMultiplier) {
        static final Codec<Trade> CODEC = RecordCodecBuilder.create(i -> i.group(
            TradeItem.CODEC.fieldOf("buy").forGetter(Trade::buy),
            TradeItem.CODEC.optionalFieldOf("buy_b").forGetter(Trade::buyB),
            TradeItem.CODEC.fieldOf("sell").forGetter(Trade::sell),
            Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("max_uses", 12).forGetter(Trade::maxUses),
            Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("xp", 1).forGetter(Trade::xp),
            Codec.floatRange(0.0F, Float.MAX_VALUE).optionalFieldOf("price_multiplier", 0.05F).forGetter(Trade::priceMultiplier)
        ).apply(i, Trade::new));

        @Nullable
        MerchantOffer roll(ServerLevel level, AbstractVillager merchant) {
            ItemStack cost = buy.roll(level, merchant);
            ItemStack result = sell.roll(level, merchant);
            if (cost.isEmpty() || result.isEmpty()) return null;
            Optional<ItemCost> second = buyB.map(item -> item.roll(level, merchant))
                .filter(stack -> !stack.isEmpty())
                .map(ModifyTradePower::cost);
            return new MerchantOffer(cost(cost), second, result, maxUses, xp, priceMultiplier);
        }
    }

    public record TradeItem(Optional<ItemStackData> stack, Optional<ResourceLocation> lootTable) {
        private static final Codec<ResourceLocation> LOOT_TABLE = ResourceLocation.CODEC.fieldOf("loot_table").codec();

        static final Codec<TradeItem> CODEC = new Codec<>() {
            @Override
            public <T> DataResult<Pair<TradeItem, T>> decode(DynamicOps<T> ops, T input) {
                boolean table = ops.getMap(input).result().map(map -> map.get("loot_table") != null).orElse(false);
                return table
                    ? LOOT_TABLE.decode(ops, input).map(p -> p.mapFirst(id -> new TradeItem(Optional.empty(), Optional.of(id))))
                    : ItemStackData.CODEC.decode(ops, input).map(p -> p.mapFirst(data -> new TradeItem(Optional.of(data), Optional.empty())));
            }

            @Override
            public <T> DataResult<T> encode(TradeItem item, DynamicOps<T> ops, T prefix) {
                return item.lootTable.isPresent()
                    ? LOOT_TABLE.encode(item.lootTable.get(), ops, prefix)
                    : ItemStackData.CODEC.encode(item.stack.orElseThrow(), ops, prefix);
            }
        };

        ItemStack roll(ServerLevel level, AbstractVillager merchant) {
            if (stack.isPresent()) return stack.get().stack().copy();
            if (lootTable.isEmpty()) return ItemStack.EMPTY;
            LootTable table = level.getServer().reloadableRegistries()
                .getLootTable(ResourceKey.create(Registries.LOOT_TABLE, lootTable.get()));
            LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, merchant.position())
                .withParameter(LootContextParams.THIS_ENTITY, merchant)
                .create(LootContextParamSets.GIFT);
            List<ItemStack> rolled = table.getRandomItems(params);
            return rolled.isEmpty() ? ItemStack.EMPTY : rolled.get(0);
        }
    }

    private static final String SAVE_KEY = "apoli:extra_trades";
    private static final String RESTOCK_KEY = "apoli:trade_restocks";
    private static final PowerTypeUsage.Handle HELD = PowerTypeUsage.handle(ApoliIds.MODIFY_TRADE);

    @Override
    public MapCodec<Config> configCodec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            LoggedOptionalField.strict("bientity_condition", BiEntityCondition.CODEC).forGetter(Config::bientityCondition),
            Trade.CODEC.listOf().optionalFieldOf("trades", List.of()).forGetter(Config::trades),
            Codec.BOOL.optionalFieldOf("replace", true).forGetter(Config::replace),
            LoggedOptionalField.strict("sell_condition", ItemCondition.CODEC).forGetter(Config::sellCondition),
            LoggedOptionalField.strict("buy_condition", ItemCondition.CODEC).forGetter(Config::buyCondition),
            Restock.CODEC.optionalFieldOf("restock", Restock.DEFAULT).forGetter(Config::restock)
        ).apply(i, Config::new));
    }

    public interface Merchant {
        Map<ResourceLocation, MerchantOffers> apoli$rolledTrades();

        Map<ResourceLocation, MerchantOffers> apoli$mutableRolledTrades();

        Map<ResourceLocation, Long> apoli$restockTimes();

        Map<ResourceLocation, Long> apoli$mutableRestockTimes();

        boolean apoli$showsTrades();

        boolean apoli$lostShownTrades();
    }

    @Nullable
    public static List<MerchantOffer> view(AbstractVillager merchant, Player player, List<MerchantOffer> own) {
        return view(merchant, player, own, true);
    }

    public static boolean opensEmpty(AbstractVillager merchant, Player player) {
        List<MerchantOffer> shown = view(merchant, player, List.of(), false);
        return shown != null && !shown.isEmpty();
    }

    public static boolean needsRestock(AbstractVillager merchant) {
        Map<ResourceLocation, MerchantOffers> rolled = ((Merchant) merchant).apoli$rolledTrades();
        if (rolled.isEmpty() || !(merchant.level() instanceof ServerLevel level)) return false;
        for (Map.Entry<ResourceLocation, MerchantOffers> entry : rolled.entrySet()) {
            MerchantOffers offers = entry.getValue();
            if (!restocksAtJobSite(entry.getKey(), merchant, level)) continue;
            for (int i = 0; i < offers.size(); i++) {
                if (offers.get(i).needsRestock()) return true;
            }
        }
        return false;
    }

    public static void forJobSite(AbstractVillager merchant, Consumer<MerchantOffer> action) {
        Map<ResourceLocation, MerchantOffers> rolled = ((Merchant) merchant).apoli$rolledTrades();
        if (rolled.isEmpty() || !(merchant.level() instanceof ServerLevel level)) return;
        MerchantOffers listed = merchant.getOffers();
        for (Map.Entry<ResourceLocation, MerchantOffers> entry : rolled.entrySet()) {
            if (!restocksAtJobSite(entry.getKey(), merchant, level)) continue;
            MerchantOffers offers = entry.getValue();
            for (int i = 0; i < offers.size(); i++) {
                MerchantOffer offer = offers.get(i);
                if (!listedSame(listed, offer)) action.accept(offer);
            }
        }
    }

    public static void restockAtJobSite(AbstractVillager merchant) {
        Map<ResourceLocation, MerchantOffers> rolled = ((Merchant) merchant).apoli$rolledTrades();
        if (rolled.isEmpty() || !(merchant.level() instanceof ServerLevel level)) return;
        MerchantOffers listed = merchant.getOffers();
        for (Map.Entry<ResourceLocation, MerchantOffers> entry : rolled.entrySet()) {
            Config cfg = config(entry.getKey());
            Restock restock = cfg != null ? cfg.restock() : Restock.DEFAULT;
            if (restock.mode() != Mode.JOB_SITE || !restock.allows(merchant, level)) continue;
            MerchantOffers offers = entry.getValue();
            if (cfg != null && restock.reroll() && !anyListed(listed, offers)) {
                entry.setValue(roll(cfg, level, merchant));
                continue;
            }
            for (int i = 0; i < offers.size(); i++) {
                MerchantOffer offer = offers.get(i);
                if (!listedSame(listed, offer)) offer.resetUses();
            }
        }
    }

    private static boolean restocksAtJobSite(ResourceLocation powerId, AbstractVillager merchant, ServerLevel level) {
        Config cfg = config(powerId);
        Restock restock = cfg != null ? cfg.restock() : Restock.DEFAULT;
        return restock.mode() == Mode.JOB_SITE && restock.allows(merchant, level);
    }

    @Nullable
    private static Config config(ResourceLocation powerId) {
        Power power = ApoliPowers.get(powerId);
        return power != null && power.config() instanceof Config cfg ? cfg : null;
    }

    private static boolean anyListed(List<MerchantOffer> listed, MerchantOffers offers) {
        for (int i = 0; i < offers.size(); i++) {
            if (listedSame(listed, offers.get(i))) return true;
        }
        return false;
    }

    private static boolean listedSame(List<MerchantOffer> listed, MerchantOffer offer) {
        for (int i = 0; i < listed.size(); i++) {
            if (listed.get(i) == offer) return true;
        }
        return false;
    }

    @Nullable
    private static List<MerchantOffer> view(AbstractVillager merchant, Player player, List<MerchantOffer> own, boolean playerPowers) {
        if (!HELD.isHeld() || !(merchant.level() instanceof ServerLevel level)) return null;
        boolean merchantHolds = PowerLookup.holdsType(merchant, ApoliIds.MODIFY_TRADE);
        boolean playerHolds = playerPowers && PowerLookup.holdsType(player, ApoliIds.MODIFY_TRADE);
        if (!merchantHolds && !playerHolds) return null;
        BiEntityCtx ctx = BiEntityCtx.of(player, merchant, level);
        Map<ResourceLocation, Config> applying = new LinkedHashMap<>();
        BiConsumer<ResourceLocation, Config> collect = (powerId, cfg) -> {
            if (cfg.bientityCondition().isEmpty() || cfg.bientityCondition().get().test(ctx)) applying.putIfAbsent(powerId, cfg);
        };
        if (merchantHolds) PowerLookup.forEachEntry(merchant, ApoliIds.MODIFY_TRADE, Config.class, collect);
        if (playerHolds) PowerLookup.forEachEntry(player, ApoliIds.MODIFY_TRADE, Config.class, collect);
        if (applying.isEmpty()) return null;
        List<MerchantOffer> shown = new ArrayList<>(own.size() + 4);
        for (MerchantOffer offer : own) {
            if (!hidden(applying, offer, level, player)) shown.add(offer);
        }
        Map<ResourceLocation, MerchantOffers> rolled = ((Merchant) merchant).apoli$mutableRolledTrades();
        long now = level.getGameTime();
        applying.forEach((powerId, cfg) -> shown.addAll(stocked(merchant, level, rolled, powerId, cfg, now)));
        return shown;
    }

    private static MerchantOffers stocked(AbstractVillager merchant, ServerLevel level,
                                          Map<ResourceLocation, MerchantOffers> rolled, ResourceLocation powerId,
                                          Config cfg, long now) {
        Restock restock = cfg.restock();
        MerchantOffers offers = rolled.get(powerId);
        if (offers == null) {
            offers = roll(cfg, level, merchant);
            rolled.put(powerId, offers);
            if (restock.mode() == Mode.INTERVAL) ((Merchant) merchant).apoli$mutableRestockTimes().put(powerId, now);
            return offers;
        }
        if (restock.mode() != Mode.INTERVAL) return offers;
        Long last = ((Merchant) merchant).apoli$restockTimes().get(powerId);
        if (last != null && now - last < restock.interval()) return offers;
        if (!restock.allows(merchant, level)) return offers;
        ((Merchant) merchant).apoli$mutableRestockTimes().put(powerId, now);
        if (restock.reroll()) {
            offers = roll(cfg, level, merchant);
            rolled.put(powerId, offers);
            return offers;
        }
        for (int i = 0; i < offers.size(); i++) {
            MerchantOffer offer = offers.get(i);
            offer.updateDemand();
            offer.resetUses();
        }
        return offers;
    }

    private static boolean hidden(Map<ResourceLocation, Config> applying, MerchantOffer offer, ServerLevel level, Player player) {
        for (Config cfg : applying.values()) {
            if (cfg.hides(offer, level, player)) return true;
        }
        return false;
    }

    private static MerchantOffers roll(Config cfg, ServerLevel level, AbstractVillager merchant) {
        MerchantOffers offers = new MerchantOffers();
        for (Trade trade : cfg.trades()) {
            MerchantOffer offer = trade.roll(level, merchant);
            if (offer != null) offers.add(offer);
        }
        return offers;
    }

    @SuppressWarnings("unchecked")
    private static ItemCost cost(ItemStack stack) {
        DataComponentPatch patch = stack.getComponentsPatch();
        if (patch.isEmpty()) return new ItemCost(stack.getItemHolder(), stack.getCount(), DataComponentPredicate.EMPTY);
        DataComponentMap.Builder components = DataComponentMap.builder();
        for (Map.Entry<DataComponentType<?>, Optional<?>> entry : patch.entrySet()) {
            entry.getValue().ifPresent(value -> components.set((DataComponentType<Object>) entry.getKey(), value));
        }
        return new ItemCost(stack.getItemHolder(), stack.getCount(), DataComponentPredicate.allOf(components.build()));
    }

    public static void save(AbstractVillager merchant, CompoundTag tag) {
        Merchant holder = (Merchant) merchant;
        Map<ResourceLocation, MerchantOffers> rolled = holder.apoli$rolledTrades();
        if (!rolled.isEmpty()) {
            RegistryOps<Tag> ops = merchant.registryAccess().createSerializationContext(NbtOps.INSTANCE);
            CompoundTag saved = new CompoundTag();
            rolled.forEach((powerId, offers) -> MerchantOffers.CODEC.encodeStart(ops, offers).result()
                .ifPresent(encoded -> saved.put(powerId.toString(), encoded)));
            tag.put(SAVE_KEY, saved);
        }
        Map<ResourceLocation, Long> times = holder.apoli$restockTimes();
        if (!times.isEmpty()) {
            CompoundTag saved = new CompoundTag();
            times.forEach((powerId, time) -> saved.putLong(powerId.toString(), time));
            tag.put(RESTOCK_KEY, saved);
        }
    }

    public static Map<ResourceLocation, MerchantOffers> load(AbstractVillager merchant, CompoundTag tag) {
        Map<ResourceLocation, MerchantOffers> rolled = new LinkedHashMap<>();
        if (!tag.contains(SAVE_KEY, Tag.TAG_COMPOUND)) return rolled;
        RegistryOps<Tag> ops = merchant.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        CompoundTag saved = tag.getCompound(SAVE_KEY);
        for (String key : saved.getAllKeys()) {
            ResourceLocation powerId = ResourceLocation.tryParse(key);
            if (powerId == null) continue;
            MerchantOffers.CODEC.parse(ops, saved.get(key)).result().ifPresent(offers -> rolled.put(powerId, offers));
        }
        return rolled;
    }

    public static Map<ResourceLocation, Long> loadRestockTimes(CompoundTag tag) {
        Map<ResourceLocation, Long> times = new LinkedHashMap<>();
        if (!tag.contains(RESTOCK_KEY, Tag.TAG_COMPOUND)) return times;
        CompoundTag saved = tag.getCompound(RESTOCK_KEY);
        for (String key : saved.getAllKeys()) {
            ResourceLocation powerId = ResourceLocation.tryParse(key);
            if (powerId != null) times.put(powerId, saved.getLong(key));
        }
        return times;
    }
}
