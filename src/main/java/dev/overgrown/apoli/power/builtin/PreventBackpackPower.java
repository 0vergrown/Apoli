package dev.overgrown.apoli.power.builtin;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.action.EntityAction;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.compat.backpack.BackpackMenus;
import dev.overgrown.apoli.compat.backpack.Backpacks;
import dev.overgrown.apoli.condition.BiEntityCondition;
import dev.overgrown.apoli.condition.ItemCondition;
import dev.overgrown.apoli.condition.context.BiEntityCtx;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.condition.context.ItemCtx;
import dev.overgrown.apoli.power.PowerContainer;
import dev.overgrown.apoli.power.PowerLookup;
import dev.overgrown.apoli.power.PowerType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public final class PreventBackpackPower extends PowerType<PreventBackpackPower.Config> {
    public static final ResourceLocation CANONICAL = Apoli.id("prevent_backpack");

    public record Config(
        Optional<ItemCondition> itemCondition,
        Optional<BiEntityCondition> bientityCondition,
        Optional<EntityAction> entityAction
    ) {
        private boolean stops(Player player, ItemStack backpack, @Nullable Player owner) {
            if (bientityCondition.isPresent()
                && (owner == null || !bientityCondition.get().test(BiEntityCtx.of(player, owner, player.level())))) return false;
            return itemCondition.isEmpty() || itemCondition.get().test(new ItemCtx(backpack, player.level(), player));
        }
    }

    @Override
    public MapCodec<Config> configCodec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            LoggedOptionalField.strict("item_condition", ItemCondition.CODEC).forGetter(Config::itemCondition),
            LoggedOptionalField.strict("bientity_condition", BiEntityCondition.CODEC).forGetter(Config::bientityCondition),
            LoggedOptionalField.of("entity_action", EntityAction.CODEC).forGetter(Config::entityAction)
        ).apply(i, Config::new));
    }

    @Override
    public void tick(ResourceLocation powerId, Config cfg, PowerContainer holder) {
        if (!Backpacks.PRESENT || !(holder.owner() instanceof ServerPlayer player)
            || player.containerMenu == player.inventoryMenu) return;
        BackpackMenus.Shown shown = BackpackMenus.shownTo(player);
        if (shown.backpack().isEmpty() || !cfg.stops(player, shown.backpack(), shown.owner())
            || !PowerLookup.conditionHolds(player, powerId)) return;
        player.closeContainer();
        cfg.entityAction().ifPresent(action -> action.run(EntityCtx.of(player, player.level())));
    }

    public static boolean stops(Player player, ItemStack backpack, @Nullable Player owner) {
        return PowerLookup.anyActive(player, CANONICAL, Config.class, cfg -> cfg.stops(player, backpack, owner));
    }

    public static void onStopped(Player player, ItemStack backpack, @Nullable Player owner) {
        PowerLookup.forEach(player, CANONICAL, Config.class, cfg -> {
            if (cfg.entityAction().isEmpty() || !cfg.stops(player, backpack, owner)) return;
            cfg.entityAction().get().run(EntityCtx.of(player, player.level()));
        });
    }
}
