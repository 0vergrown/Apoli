package dev.overgrown.apoli.power.builtin;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.codec.IdCodecs;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.codec.SingleOrList;
import dev.overgrown.apoli.compat.backpack.BackpackTier;
import dev.overgrown.apoli.compat.backpack.Backpacks;
import dev.overgrown.apoli.compat.backpack.OwnBackpacks;
import dev.overgrown.apoli.condition.ItemCondition;
import dev.overgrown.apoli.data.ColorCodecs;
import dev.overgrown.apoli.data.Key;
import dev.overgrown.apoli.data.TextComponent;
import dev.overgrown.apoli.gui.ApoliMenus;
import dev.overgrown.apoli.power.ApoliPowers;
import dev.overgrown.apoli.power.Power;
import dev.overgrown.apoli.power.PowerContainer;
import dev.overgrown.apoli.power.PowerContainerImpl;
import dev.overgrown.apoli.power.PowerLookup;
import dev.overgrown.apoli.power.PowerType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class BackpackPower extends PowerType<BackpackPower.Config> {
    private static final int MOST_SLOTS = 144;
    private static final int MOST_UPGRADE_SLOTS = 10;

    public record Config(
        Optional<Component> title,
        BackpackTier tier,
        Optional<Integer> slots,
        Optional<Integer> upgradeSlots,
        Optional<Integer> mainColor,
        Optional<Integer> accentColor,
        List<ResourceLocation> upgrades,
        boolean worn,
        boolean dropOnDeath,
        Optional<ItemCondition> dropOnDeathFilter,
        boolean recoverable,
        Key key
    ) {}

    @Override
    public MapCodec<Config> configCodec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            LoggedOptionalField.of("title", TextComponent.CODEC).forGetter(Config::title),
            LoggedOptionalField.of("tier", BackpackTier.CODEC, BackpackTier.LEATHER).forGetter(Config::tier),
            LoggedOptionalField.of("slots", Codec.intRange(1, MOST_SLOTS)).forGetter(Config::slots),
            LoggedOptionalField.of("upgrade_slots", Codec.intRange(0, MOST_UPGRADE_SLOTS)).forGetter(Config::upgradeSlots),
            LoggedOptionalField.of("main_color", ColorCodecs.ARGB).forGetter(Config::mainColor),
            LoggedOptionalField.of("accent_color", ColorCodecs.ARGB).forGetter(Config::accentColor),
            LoggedOptionalField.of("upgrades", SingleOrList.of(IdCodecs.ID), List.of()).forGetter(Config::upgrades),
            LoggedOptionalField.of("worn", Codec.BOOL, true).forGetter(Config::worn),
            LoggedOptionalField.of("drop_on_death", Codec.BOOL, false).forGetter(Config::dropOnDeath),
            LoggedOptionalField.strict("drop_on_death_filter", ItemCondition.CODEC).forGetter(Config::dropOnDeathFilter),
            LoggedOptionalField.of("recoverable", Codec.BOOL, true).forGetter(Config::recoverable),
            LoggedOptionalField.of("key", Key.CODEC, Key.DEFAULT_PRIMARY).forGetter(Config::key)
        ).apply(i, Config::new));
    }

    @Override
    public void tick(ResourceLocation powerId, Config cfg, PowerContainer holder) {
        if (!Backpacks.PRESENT || !(holder instanceof PowerContainerImpl container)
            || !(holder.owner() instanceof ServerPlayer player)) return;
        OwnBackpacks.tick(player, container, powerId, cfg, PowerLookup.conditionHolds(player, powerId));
    }

    @Override
    public void onSuppressed(ResourceLocation powerId, Config cfg, PowerContainer holder) {
        if (Backpacks.PRESENT && holder.owner() instanceof ServerPlayer player) OwnBackpacks.deactivate(player, powerId);
    }

    @Override
    public void onRemoved(ResourceLocation powerId, Config cfg, PowerContainer holder, ResourceLocation source) {
        if (holder.allPowers().contains(powerId)) return;
        if (Backpacks.PRESENT && holder instanceof PowerContainerImpl container
            && holder.owner() instanceof ServerPlayer player) OwnBackpacks.remove(player, container, powerId, cfg);
    }

    public static boolean open(ResourceLocation powerId, ServerPlayer player) {
        if (!Backpacks.PRESENT || !(PowerContainer.of(player) instanceof PowerContainerImpl container)) return false;
        if (!container.hasPower(powerId) || container.isSuppressed(powerId)) return false;
        Power power = ApoliPowers.get(powerId);
        if (power == null || !(power.config() instanceof Config cfg)) return false;
        if (!PowerLookup.conditionHolds(player, powerId)) return false;
        ApoliMenus.open(player, () -> OwnBackpacks.open(player, container, powerId, cfg));
        return true;
    }

    public static void dropOnDeath(ResourceLocation powerId, Config cfg, LivingEntity dead) {
        List<InventoryPower.DeathDrop> drops = new ArrayList<>();
        OwnBackpacks.deathDrops(dead, powerId, cfg, true, drops);
        for (int i = 0; i < drops.size(); i++) dead.spawnAtLocation(drops.get(i).stack());
    }
}
