package dev.overgrown.apoli.client.render;

import dev.overgrown.apoli.client.summon.CloneCapeLayer;
import dev.overgrown.apoli.data.BodyAttachments;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.entity.layers.ArrowLayer;
import net.minecraft.client.renderer.entity.layers.BeeStingerLayer;
import net.minecraft.client.renderer.entity.layers.BreezeWindLayer;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import net.minecraft.client.renderer.entity.layers.CarriedBlockLayer;
import net.minecraft.client.renderer.entity.layers.CatCollarLayer;
import net.minecraft.client.renderer.entity.layers.CreeperPowerLayer;
import net.minecraft.client.renderer.entity.layers.CrossedArmsItemLayer;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.layers.Deadmau5EarsLayer;
import net.minecraft.client.renderer.entity.layers.DolphinCarryingItemLayer;
import net.minecraft.client.renderer.entity.layers.DrownedOuterLayer;
import net.minecraft.client.renderer.entity.layers.ElytraLayer;
import net.minecraft.client.renderer.entity.layers.EnergySwirlLayer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.layers.FoxHeldItemLayer;
import net.minecraft.client.renderer.entity.layers.HorseArmorLayer;
import net.minecraft.client.renderer.entity.layers.HorseMarkingLayer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.IronGolemCrackinessLayer;
import net.minecraft.client.renderer.entity.layers.IronGolemFlowerLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.LlamaDecorLayer;
import net.minecraft.client.renderer.entity.layers.MushroomCowMushroomLayer;
import net.minecraft.client.renderer.entity.layers.PandaHoldsItemLayer;
import net.minecraft.client.renderer.entity.layers.ParrotOnShoulderLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.layers.SaddleLayer;
import net.minecraft.client.renderer.entity.layers.SheepFurLayer;
import net.minecraft.client.renderer.entity.layers.ShulkerHeadLayer;
import net.minecraft.client.renderer.entity.layers.SkeletonClothingLayer;
import net.minecraft.client.renderer.entity.layers.SlimeOuterLayer;
import net.minecraft.client.renderer.entity.layers.SnowGolemHeadLayer;
import net.minecraft.client.renderer.entity.layers.SpinAttackEffectLayer;
import net.minecraft.client.renderer.entity.layers.StuckInBodyLayer;
import net.minecraft.client.renderer.entity.layers.TropicalFishPatternLayer;
import net.minecraft.client.renderer.entity.layers.VillagerProfessionLayer;
import net.minecraft.client.renderer.entity.layers.WitchItemLayer;
import net.minecraft.client.renderer.entity.layers.WitherArmorLayer;
import net.minecraft.client.renderer.entity.layers.WolfArmorLayer;
import net.minecraft.client.renderer.entity.layers.WolfCollarLayer;
import net.minecraft.world.entity.EquipmentSlot;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Environment(EnvType.CLIENT)
public final class FeatureRenderers {

    public static final int WORN = 0;
    public static final int HELD = 1;
    public static final int OWN = 2;

    public record Feature(String[] keys, int kind, int parts) {}

    private static final String[] ARMOR_HEAD = {"armor_head"};
    private static final String[] ARMOR_CHEST = {"armor_chest"};
    private static final String[] ARMOR_LEGS = {"armor_legs"};
    private static final String[] ARMOR_FEET = {"armor_feet"};
    private static final String[][] HELD_ITEMS = {
        {"right_item", "off_hand_item", "items"}, {"right_item", "main_hand_item", "items"},
        {"left_item", "off_hand_item", "items"}, {"left_item", "main_hand_item", "items"}
    };
    private static final Map<String, Class<?>[]> MAPPINGS = new LinkedHashMap<>();

    private static final ClassValue<Feature> FEATURES = new ClassValue<>() {
        @Override
        protected Feature computeValue(Class<?> type) {
            List<String> keys = new ArrayList<>(3);
            for (Map.Entry<String, Class<?>[]> entry : MAPPINGS.entrySet()) {
                if (isAny(type, entry.getValue())) keys.add(entry.getKey());
            }
            for (Class<?> named = type; named != null && named != RenderLayer.class; named = named.getSuperclass()) {
                keys.add(named.getName());
            }
            return new Feature(keys.toArray(String[]::new), kindOf(type), partsOf(type));
        }
    };

    private FeatureRenderers() {}

    public static Feature of(Class<?> layerClass) {
        return FEATURES.get(layerClass);
    }

    private static boolean isAny(Class<?> type, Class<?>... wanted) {
        for (Class<?> one : wanted) {
            if (one.isAssignableFrom(type)) return true;
        }
        return false;
    }

    private static boolean holdsOneItem(Class<?> type) {
        return isAny(type, CrossedArmsItemLayer.class, FoxHeldItemLayer.class, PandaHoldsItemLayer.class,
            DolphinCarryingItemLayer.class);
    }

    private static int kindOf(Class<?> type) {
        if (ItemInHandLayer.class.isAssignableFrom(type) || holdsOneItem(type)) return HELD;
        if (isAny(type, HumanoidArmorLayer.class, CloneCapeLayer.class)) return WORN;
        return type.getName().startsWith("dev.overgrown.apoli.") ? OWN : WORN;
    }

    private static int partsOf(Class<?> type) {
        if (isAny(type, CapeLayer.class, CloneCapeLayer.class)) return BodyAttachments.CLOAK;
        if (ElytraLayer.class.isAssignableFrom(type)) return BodyAttachments.ELYTRA;
        if (CustomHeadLayer.class.isAssignableFrom(type)) return BodyAttachments.HEAD_ITEM;
        return holdsOneItem(type) ? BodyAttachments.ITEMS : 0;
    }

    private static void map(String name, Class<?>... types) {
        MAPPINGS.put(name, types);
    }

    static {
        map("armor", HumanoidArmorLayer.class);
        map("cape", CapeLayer.class, CloneCapeLayer.class);
        map("cat_collar", CatCollarLayer.class);
        map("creeper_power", CreeperPowerLayer.class);
        map("deadmau5", Deadmau5EarsLayer.class);
        map("dolphin_held_item", DolphinCarryingItemLayer.class);
        map("drowned_overlay", DrownedOuterLayer.class);
        map("elytra", ElytraLayer.class);
        map("enderman_block", CarriedBlockLayer.class);
        map("energy_swirl_overlay", EnergySwirlLayer.class);
        map("eyes", EyesLayer.class);
        map("fox_held_item", FoxHeldItemLayer.class);
        map("head", CustomHeadLayer.class);
        map("head_item", CustomHeadLayer.class);
        map("held_item", ItemInHandLayer.class);
        map("horse_armor", HorseArmorLayer.class);
        map("horse_marking", HorseMarkingLayer.class);
        map("iron_golem_crack", IronGolemCrackinessLayer.class);
        map("iron_golem_flower", IronGolemFlowerLayer.class);
        map("llama_decor", LlamaDecorLayer.class);
        map("mooshroom_mushroom", MushroomCowMushroomLayer.class);
        map("panda_held_item", PandaHoldsItemLayer.class);
        map("saddle", SaddleLayer.class);
        map("sheep_wool", SheepFurLayer.class);
        map("shoulder_parrot", ParrotOnShoulderLayer.class);
        map("shulker_head", ShulkerHeadLayer.class);
        map("skeleton_clothing", SkeletonClothingLayer.class);
        map("slime_overlay", SlimeOuterLayer.class);
        map("snowman_pumpkin", SnowGolemHeadLayer.class);
        map("stuck_arrows", ArrowLayer.class);
        map("stuck_objects", StuckInBodyLayer.class);
        map("stuck_stingers", BeeStingerLayer.class);
        map("trident_riptide", SpinAttackEffectLayer.class);
        map("tropical_fish_color", TropicalFishPatternLayer.class);
        map("villager_clothing", VillagerProfessionLayer.class);
        map("villager_held_item", CrossedArmsItemLayer.class);
        map("witch_item", WitchItemLayer.class);
        map("wither_armor", WitherArmorLayer.class);
        map("wolf_armor", WolfArmorLayer.class);
        map("wolf_collar", WolfCollarLayer.class);
        map("breeze_wind", BreezeWindLayer.class);
    }

    @Nullable
    public static String[] armorSlotKeys(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> ARMOR_HEAD;
            case CHEST -> ARMOR_CHEST;
            case LEGS -> ARMOR_LEGS;
            case FEET -> ARMOR_FEET;
            default -> null;
        };
    }

    public static int armorSlotPart(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> BodyAttachments.ARMOR_HEAD;
            case CHEST -> BodyAttachments.ARMOR_CHEST;
            case LEGS -> BodyAttachments.ARMOR_LEGS;
            case FEET -> BodyAttachments.ARMOR_FEET;
            default -> 0;
        };
    }

    public static String[] heldItemKeys(boolean left, boolean mainHand) {
        return HELD_ITEMS[(left ? 2 : 0) + (mainHand ? 1 : 0)];
    }

    public static java.util.Set<String> names() {
        return java.util.Collections.unmodifiableSet(MAPPINGS.keySet());
    }
}
