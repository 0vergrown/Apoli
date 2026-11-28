package dev.overgrown.apoli.compat.gun;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.BiEntityAction;
import dev.overgrown.apoli.action.BlockAction;
import dev.overgrown.apoli.action.EntityAction;
import dev.overgrown.apoli.action.ItemAction;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.condition.BiEntityCondition;
import dev.overgrown.apoli.condition.BlockCondition;
import dev.overgrown.apoli.data.AttributeModifier;
import dev.overgrown.apoli.data.AttributeModifierHelper;
import dev.overgrown.apoli.data.TextComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;

import java.util.List;
import java.util.Optional;

public final class GunConfigs {
    private GunConfigs() {}

    public record Damage(GunFilter filter, Optional<Boolean> headshot, Optional<AttributeModifier> modifier,
                         Optional<List<AttributeModifier>> modifiers, Optional<BiEntityCondition> bientityCondition) {
        public static final MapCodec<Damage> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            GunFilter.MAP_CODEC.forGetter(Damage::filter),
            LoggedOptionalField.strict("headshot", Codec.BOOL).forGetter(Damage::headshot),
            AttributeModifier.CODEC.optionalFieldOf("modifier").forGetter(Damage::modifier),
            AttributeModifier.LIST_OR_SINGLE.optionalFieldOf("modifiers").forGetter(Damage::modifiers),
            LoggedOptionalField.strict("bientity_condition", BiEntityCondition.CODEC).forGetter(Damage::bientityCondition)
        ).apply(i, Damage::new));
    }

    public record Headshot(GunFilter filter, Optional<AttributeModifier> modifier, Optional<List<AttributeModifier>> modifiers,
                           Optional<BiEntityCondition> bientityCondition) {
        public static final MapCodec<Headshot> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            GunFilter.MAP_CODEC.forGetter(Headshot::filter),
            AttributeModifier.CODEC.optionalFieldOf("modifier").forGetter(Headshot::modifier),
            AttributeModifier.LIST_OR_SINGLE.optionalFieldOf("modifiers").forGetter(Headshot::modifiers),
            LoggedOptionalField.strict("bientity_condition", BiEntityCondition.CODEC).forGetter(Headshot::bientityCondition)
        ).apply(i, Headshot::new));
    }

    public record Stat(GunFilter filter, Optional<AttributeModifier> modifier, Optional<List<AttributeModifier>> modifiers) {
        public static final MapCodec<Stat> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            GunFilter.MAP_CODEC.forGetter(Stat::filter),
            AttributeModifier.CODEC.optionalFieldOf("modifier").forGetter(Stat::modifier),
            AttributeModifier.LIST_OR_SINGLE.optionalFieldOf("modifiers").forGetter(Stat::modifiers)
        ).apply(i, Stat::new));
    }

    public record Fire(GunFilter filter, Optional<EntityAction> entityAction, Optional<ItemAction> itemAction) {
        public static final MapCodec<Fire> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            GunFilter.MAP_CODEC.forGetter(Fire::filter),
            LoggedOptionalField.of("entity_action", EntityAction.CODEC).forGetter(Fire::entityAction),
            LoggedOptionalField.of("item_action", ItemAction.CODEC).forGetter(Fire::itemAction)
        ).apply(i, Fire::new));
    }

    public record BlockHit(GunFilter filter, Optional<BlockAction> blockAction, Optional<EntityAction> entityAction,
                           Optional<BlockCondition> blockCondition) {
        public static final MapCodec<BlockHit> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            GunFilter.MAP_CODEC.forGetter(BlockHit::filter),
            LoggedOptionalField.of("block_action", BlockAction.CODEC).forGetter(BlockHit::blockAction),
            LoggedOptionalField.of("entity_action", EntityAction.CODEC).forGetter(BlockHit::entityAction),
            LoggedOptionalField.strict("block_condition", BlockCondition.CODEC).forGetter(BlockHit::blockCondition)
        ).apply(i, BlockHit::new));
    }

    // Message is shown above the hotbar when something is blocked.
    public record Prevent(GunFilter filter, Optional<Component> message) {
        public static final MapCodec<Prevent> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            GunFilter.MAP_CODEC.forGetter(Prevent::filter),
            LoggedOptionalField.of("message", TextComponent.CODEC).forGetter(Prevent::message)
        ).apply(i, Prevent::new));
    }

    public record Hit(GunFilter filter, Optional<Boolean> headshot, Optional<BiEntityAction> bientityAction,
                      Optional<BiEntityCondition> bientityCondition) {
        public static final MapCodec<Hit> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            GunFilter.MAP_CODEC.forGetter(Hit::filter),
            LoggedOptionalField.strict("headshot", Codec.BOOL).forGetter(Hit::headshot),
            LoggedOptionalField.of("bientity_action", BiEntityAction.CODEC).forGetter(Hit::bientityAction),
            LoggedOptionalField.strict("bientity_condition", BiEntityCondition.CODEC).forGetter(Hit::bientityCondition)
        ).apply(i, Hit::new));
    }

    public enum ReloadPhase implements StringRepresentable {
        START("start"),
        FINISH("finish");

        public static final Codec<ReloadPhase> CODEC = StringRepresentable.fromEnum(ReloadPhase::values);
        private final String name;

        ReloadPhase(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public record Reload(GunFilter filter, ReloadPhase when, Optional<EntityAction> entityAction, Optional<ItemAction> itemAction) {
        public static final MapCodec<Reload> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            GunFilter.MAP_CODEC.forGetter(Reload::filter),
            LoggedOptionalField.of("when", ReloadPhase.CODEC, ReloadPhase.START).forGetter(Reload::when),
            LoggedOptionalField.of("entity_action", EntityAction.CODEC).forGetter(Reload::entityAction),
            LoggedOptionalField.of("item_action", ItemAction.CODEC).forGetter(Reload::itemAction)
        ).apply(i, Reload::new));
    }

    public record ModifyGun(GunFilter filter, List<AttributeModifier> inaccuracy, List<AttributeModifier> aimInaccuracy,
                            List<AttributeModifier> aimTime, List<AttributeModifier> bulletSpeed, List<AttributeModifier> armorIgnore,
                            List<AttributeModifier> knockback, List<AttributeModifier> pierce, List<AttributeModifier> effectiveRange,
                            List<AttributeModifier> weight, float ammoSaveChance) {
        public static final MapCodec<ModifyGun> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            GunFilter.MAP_CODEC.forGetter(ModifyGun::filter),
            stat("inaccuracy").forGetter(ModifyGun::inaccuracy),
            stat("aim_inaccuracy").forGetter(ModifyGun::aimInaccuracy),
            stat("aim_time").forGetter(ModifyGun::aimTime),
            stat("bullet_speed").forGetter(ModifyGun::bulletSpeed),
            stat("armor_ignore").forGetter(ModifyGun::armorIgnore),
            stat("knockback").forGetter(ModifyGun::knockback),
            stat("pierce").forGetter(ModifyGun::pierce),
            stat("effective_range").forGetter(ModifyGun::effectiveRange),
            stat("weight").forGetter(ModifyGun::weight),
            LoggedOptionalField.of("ammo_save_chance", Codec.floatRange(0.0F, 1.0F), 0.0F).forGetter(ModifyGun::ammoSaveChance)
        ).apply(i, ModifyGun::new));

        private static MapCodec<List<AttributeModifier>> stat(String name) {
            return AttributeModifier.LIST_OR_SINGLE.optionalFieldOf(name, List.of());
        }
    }
}
