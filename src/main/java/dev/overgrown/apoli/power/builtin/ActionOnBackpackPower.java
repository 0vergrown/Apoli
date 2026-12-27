package dev.overgrown.apoli.power.builtin;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.BiEntityAction;
import dev.overgrown.apoli.action.EntityAction;
import dev.overgrown.apoli.action.ItemAction;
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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

public final class ActionOnBackpackPower extends PowerType<ActionOnBackpackPower.Config> {

    public enum Trigger implements StringRepresentable {
        OPEN("open"),
        CLOSE("close");

        public static final Codec<Trigger> CODEC = StringRepresentable.fromEnum(Trigger::values);

        private final String name;

        Trigger(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public record Config(
        Trigger trigger,
        Optional<ItemCondition> itemCondition,
        Optional<BiEntityCondition> bientityCondition,
        Optional<ItemAction> itemAction,
        Optional<EntityAction> entityAction,
        Optional<BiEntityAction> bientityAction
    ) {}

    @Override
    public MapCodec<Config> configCodec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            LoggedOptionalField.of("trigger", Trigger.CODEC, Trigger.OPEN).forGetter(Config::trigger),
            LoggedOptionalField.strict("item_condition", ItemCondition.CODEC).forGetter(Config::itemCondition),
            LoggedOptionalField.strict("bientity_condition", BiEntityCondition.CODEC).forGetter(Config::bientityCondition),
            LoggedOptionalField.of("item_action", ItemAction.CODEC).forGetter(Config::itemAction),
            LoggedOptionalField.of("entity_action", EntityAction.CODEC).forGetter(Config::entityAction),
            LoggedOptionalField.of("bientity_action", BiEntityAction.CODEC).forGetter(Config::bientityAction)
        ).apply(i, Config::new));
    }

    @Override
    public void tick(ResourceLocation powerId, Config cfg, PowerContainer holder) {
        if (!Backpacks.PRESENT || !(holder.owner() instanceof ServerPlayer player)) return;
        BackpackMenus.Change change = BackpackMenus.change(player);
        if (change == null) return;
        BackpackMenus.Shown shown = cfg.trigger() == Trigger.OPEN ? change.opened() : change.closed();
        ItemStack backpack = shown.backpack();
        if (backpack.isEmpty() || !PowerLookup.conditionHolds(player, powerId)) return;

        ServerLevel level = player.serverLevel();
        Player owner = shown.owner();
        if (cfg.bientityCondition().isPresent()
            && (owner == null || !cfg.bientityCondition().get().test(BiEntityCtx.of(player, owner, level)))) return;
        ItemCtx item = new ItemCtx(backpack, level, player);
        if (cfg.itemCondition().isPresent() && !cfg.itemCondition().get().test(item)) return;

        cfg.itemAction().ifPresent(action -> action.run(item));
        cfg.entityAction().ifPresent(action -> action.run(EntityCtx.of(player, level)));
        if (owner != null) cfg.bientityAction().ifPresent(action -> action.run(BiEntityCtx.of(player, owner, level)));
    }
}
