package dev.overgrown.apoli.power.builtin;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.condition.ItemCondition;
import dev.overgrown.apoli.condition.context.ItemCtx;
import dev.overgrown.apoli.power.PowerLookup;
import dev.overgrown.apoli.power.PowerType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

public final class PreventBackpackUpgradePower extends PowerType<PreventBackpackUpgradePower.Config> {
    public static final ResourceLocation CANONICAL = Apoli.id("prevent_backpack_upgrade");

    public enum Stage implements StringRepresentable {
        INSTALL("install"),
        USE("use"),
        BOTH("both");

        public static final Codec<Stage> CODEC = StringRepresentable.fromEnum(Stage::values);

        private final String name;

        Stage(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public record Config(
        Optional<ItemCondition> itemCondition,
        Optional<ItemCondition> backpackCondition,
        Stage prevent
    ) {
        private boolean stops(Stage stage, Player player, ItemStack backpack, ItemStack upgrade) {
            if (prevent != Stage.BOTH && prevent != stage) return false;
            if (itemCondition.isPresent()
                && !itemCondition.get().test(new ItemCtx(upgrade, player.level(), player))) return false;
            return backpackCondition.isEmpty()
                || backpackCondition.get().test(new ItemCtx(backpack, player.level(), player));
        }
    }

    @Override
    public MapCodec<Config> configCodec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            LoggedOptionalField.strict("item_condition", ItemCondition.CODEC).forGetter(Config::itemCondition),
            LoggedOptionalField.strict("backpack_condition", ItemCondition.CODEC).forGetter(Config::backpackCondition),
            LoggedOptionalField.of("prevent", Stage.CODEC, Stage.BOTH).forGetter(Config::prevent)
        ).apply(i, Config::new));
    }

    public static boolean stopsInstalling(Player player, ItemStack backpack, ItemStack upgrade) {
        return PowerLookup.anyActive(player, CANONICAL, Config.class,
            cfg -> cfg.stops(Stage.INSTALL, player, backpack, upgrade));
    }

    public static boolean stopsWorking(Player player, ItemStack backpack, ItemStack upgrade) {
        return PowerLookup.anyActive(player, CANONICAL, Config.class,
            cfg -> cfg.stops(Stage.USE, player, backpack, upgrade));
    }
}
