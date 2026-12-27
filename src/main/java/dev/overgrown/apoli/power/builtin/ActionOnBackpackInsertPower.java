package dev.overgrown.apoli.power.builtin;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.EntityAction;
import dev.overgrown.apoli.action.ItemAction;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.compat.backpack.BackpackInserts;
import dev.overgrown.apoli.compat.backpack.BackpackView;
import dev.overgrown.apoli.compat.backpack.Backpacks;
import dev.overgrown.apoli.condition.ItemCondition;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.condition.context.ItemCtx;
import dev.overgrown.apoli.power.PowerContainer;
import dev.overgrown.apoli.power.PowerLookup;
import dev.overgrown.apoli.power.PowerType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

public final class ActionOnBackpackInsertPower extends PowerType<ActionOnBackpackInsertPower.Config> {
    public record Config(
        Optional<ItemCondition> itemCondition,
        Optional<ItemCondition> backpackCondition,
        Optional<ItemAction> itemAction,
        Optional<EntityAction> entityAction
    ) {}

    @Override
    public MapCodec<Config> configCodec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            LoggedOptionalField.strict("item_condition", ItemCondition.CODEC).forGetter(Config::itemCondition),
            LoggedOptionalField.strict("backpack_condition", ItemCondition.CODEC).forGetter(Config::backpackCondition),
            LoggedOptionalField.of("item_action", ItemAction.CODEC).forGetter(Config::itemAction),
            LoggedOptionalField.of("entity_action", EntityAction.CODEC).forGetter(Config::entityAction)
        ).apply(i, Config::new));
    }

    @Override
    public void tick(ResourceLocation powerId, Config cfg, PowerContainer holder) {
        if (!Backpacks.PRESENT || !(holder.owner() instanceof ServerPlayer player)) return;
        List<BackpackInserts.Insert> inserts = BackpackInserts.thisTick(player);
        if (inserts.isEmpty() || !PowerLookup.conditionHolds(player, powerId)) return;
        for (int i = 0; i < inserts.size(); i++) onInsert(cfg, player, inserts.get(i));
    }

    private static void onInsert(Config cfg, ServerPlayer player, BackpackInserts.Insert insert) {
        ServerLevel level = player.serverLevel();
        if (cfg.backpackCondition().isPresent()
            && !cfg.backpackCondition().get().test(new ItemCtx(insert.backpack(), level, player))) return;
        BackpackView contents = Backpacks.contents(insert.backpack(), true);
        if (contents == null) return;
        ItemStack stack = contents.getItem(insert.slot());
        if (stack.isEmpty()) return;
        ItemCtx item = new ItemCtx(stack, level, player);
        if (cfg.itemCondition().isPresent() && !cfg.itemCondition().get().test(item)) return;
        if (cfg.itemAction().isPresent()) {
            cfg.itemAction().get().run(item);
            insert.settle(contents);
        }
        cfg.entityAction().ifPresent(action -> action.run(EntityCtx.of(player, level)));
    }
}
