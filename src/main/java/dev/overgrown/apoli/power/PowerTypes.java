package dev.overgrown.apoli.power;

import dev.overgrown.apoli.mobai.MobAiPower;
import dev.overgrown.apoli.mobai.MobPathingPower;
import com.mojang.serialization.Codec;
import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.alias.AliasDefault;
import dev.overgrown.apoli.alias.AliasingOptions;
import dev.overgrown.apoli.compat.ModCompat;
import dev.overgrown.apoli.compat.create.CreateGogglesPower;
import dev.overgrown.apoli.compat.walkers.power.ShapePowers;
import dev.overgrown.apoli.compat.accessory.power.ActionOnAccessoryChangePower;
import dev.overgrown.apoli.compat.accessory.power.ModifyAccessorySlotsPower;
import dev.overgrown.apoli.compat.accessory.power.PreventAccessoryEquipPower;
import dev.overgrown.apoli.compat.accessory.power.PreventAccessoryUnequipPower;
import dev.overgrown.apoli.compat.hardcorerevival.power.ActionOnKnockoutPower;
import dev.overgrown.apoli.compat.hardcorerevival.power.ActionOnRevivePower;
import dev.overgrown.apoli.compat.icarus.WingsPower;
import dev.overgrown.apoli.power.builtin.*;


public final class PowerTypes {

    private static final AttributePower ATTRIBUTE = new AttributePower();
    public static final ActionOnKeyPressPower ACTION_ON_KEY_PRESS = new ActionOnKeyPressPower();
    public static final ActionOnUsePower ACTION_ON_USE = new ActionOnUsePower();
    public static final PreventUsePower PREVENT_USE = new PreventUsePower();
    public static final ActionOnHitPower ACTION_ON_HIT = new ActionOnHitPower();
    public static final ActionWhenHitPower ACTION_WHEN_HIT = new ActionWhenHitPower();
    public static final ModifyDamagePower MODIFY_DAMAGE = new ModifyDamagePower();

    private PowerTypes() {}

    public static void bootstrap() {
        LegacyPowerShapes.registerBuiltin();
        PowerTypeRegistry.register(Apoli.id("creative_flight"), new CreativeFlightPower());
        PowerTypeRegistry.register(
            Apoli.id("action_over_time"),
            new ActionOverTimePower(),
            AliasingOptions.builder()
                .addTypeAlias(Apoli.id("damage_over_time"))
                .addTypeAlias(Apoli.id("burn"))
                .addTypeAlias(Apoli.id("exhaust"))
                .addTypeAlias(Apoli.id("freeze"))
                .build()
        );
        PowerTypeRegistry.register(
            Apoli.id("action_on_key_press"),
            ACTION_ON_KEY_PRESS,
            AliasingOptions.builder().addTypeAlias(Apoli.id("active_self")).build()
        );
        PowerTypeRegistry.register(
            Apoli.id("action_on_key_sequence"),
            new ActionOnKeySequencePower(),
            AliasingOptions.builder().addTypeAlias("sync:action_on_key_sequence").build()
        );
        PowerTypeRegistry.register(
            Apoli.id("action_on_scroll_wheel"),
            new ActionOnScrollWheelPower(),
            AliasingOptions.builder().addTypeAlias(Apoli.id("action_on_scroll")).build()
        );
        PowerTypeRegistry.register(Apoli.id("entity_set"), new EntitySetPower());
        PowerTypeRegistry.register(Apoli.id("status_bar_texture"), new StatusBarTexturePower());
        PowerTypeRegistry.register(Apoli.id("modify_type_tag"), new ModifyTypeTagPower(),
            AliasingOptions.builder().addTypeAlias(Apoli.id("entity_group")).build());
        PowerTypeRegistry.register(Apoli.id("function"), new FunctionPower());
        PowerTypeRegistry.register(Apoli.id("multiple"), new MultiplePower());
        PowerTypeRegistry.register(Apoli.id("resource"), new ResourcePower());
        PowerTypeRegistry.register(Apoli.id("cooldown"), new CooldownPower());
        PowerTypeRegistry.register(
            Apoli.id("attribute"),
            ATTRIBUTE,
            AliasingOptions.builder()
                .addTypeAlias(Apoli.id("conditioned_attribute"))
                .addTypeAlias(Apoli.id("modify_attribute"))
                .build()
        );
        PowerTypeRegistry.register(
            Apoli.id("action_on_use"),
            ACTION_ON_USE,
            AliasingOptions.builder()
                .addTypeAlias(Apoli.id("action_on_entity_use"))
                .addTypeAlias(Apoli.id("action_on_being_used"))
                .build()
        );
        PowerTypeRegistry.registerAliasDefaults(Apoli.id("action_on_being_used"), targetUsed(true));
        PowerTypeRegistry.registerAliasDefaults(Apoli.id("action_on_entity_use"), targetUsed(false));

        PowerTypeRegistry.register(
            Apoli.id("modify_damage"),
            MODIFY_DAMAGE,
            AliasingOptions.builder()
                .addTypeAlias(Apoli.id("modify_damage_dealt"))
                .addTypeAlias(Apoli.id("modify_damage_taken"))
                .build()
        );
        PowerTypeRegistry.registerAliasDefaults(Apoli.id("modify_damage_dealt"), targetUsed(false));
        PowerTypeRegistry.registerAliasDefaults(Apoli.id("modify_damage_taken"), targetUsed(true));

        PowerTypeRegistry.register(
            Apoli.id("action_on_hit"),
            ACTION_ON_HIT,
            AliasingOptions.builder()
                .addTypeAlias(Apoli.id("self_action_on_hit"))
                .addTypeAlias(Apoli.id("target_action_on_hit"))
                .build()
        );
        PowerTypeRegistry.registerAliasDefaults(Apoli.id("self_action_on_hit"), entityActionTarget("self"));
        PowerTypeRegistry.registerAliasDefaults(Apoli.id("target_action_on_hit"), entityActionTarget("target"));

        PowerTypeRegistry.register(
            Apoli.id("action_when_hit"),
            ACTION_WHEN_HIT,
            AliasingOptions.builder()
                .addTypeAlias(Apoli.id("self_action_when_hit"))
                .addTypeAlias(Apoli.id("attacker_action_when_hit"))
                .addTypeAlias(Apoli.id("action_when_damage_taken"))
                .build()
        );
        PowerTypeRegistry.registerAliasDefaults(Apoli.id("self_action_when_hit"), entityActionTarget("self"));
        PowerTypeRegistry.registerAliasDefaults(Apoli.id("action_when_damage_taken"), entityActionTarget("self"));
        PowerTypeRegistry.registerAliasDefaults(Apoli.id("attacker_action_when_hit"), entityActionTarget("attacker"));

        PowerTypeRegistry.register(
            Apoli.id("simple"),
            new SimplePower(),
            AliasingOptions.builder()
                .addTypeAlias(Apoli.id("dummy"))
                .addTypeAlias(Apoli.id("nothing"))
                .build()
        );
        PowerTypeRegistry.register(Apoli.id("disable_regen"), new DisableRegenPower());
        PowerTypeRegistry.register(Apoli.id("prevent_teleport"), new PreventTeleportPower());
        PowerTypeRegistry.register(
            Apoli.id("invulnerability"),
            new InvulnerabilityPower(),
            AliasingOptions.builder().addTypeAlias(Apoli.id("fire_immunity")).build()
        );
        PowerTypeRegistry.registerAliasDefaults(Apoli.id("fire_immunity"), AliasDefault.of(
            "damage_condition",
            dev.overgrown.apoli.condition.DamageCondition.CODEC,
            new dev.overgrown.apoli.condition.DamageCondition(
                Apoli.id("in_tag"),
                new dev.overgrown.apoli.condition.builtin.damage.InTagDamageCondition.Cfg(
                    net.minecraft.tags.DamageTypeTags.IS_FIRE))));
        PowerTypeRegistry.register(Apoli.id("climbing"), new ClimbingPower());
        PowerTypeRegistry.register(Apoli.id("grounded"), new GroundedPower());
        PowerTypeRegistry.register(
            Apoli.id("restrict_armor"),
            new RestrictArmorPower(),
            AliasingOptions.builder().addTypeAlias(Apoli.id("conditioned_restrict_armor")).build()
        );
        PowerTypeRegistry.register(
            Apoli.id("disable_slot"),
            new DisableSlotPower(),
            AliasingOptions.builder().addTypeAlias(Apoli.id("restrict_slot")).build()
        );
        PowerTypeRegistry.register(
            Apoli.id("entity_glow"),
            new EntityGlowPower(),
            AliasingOptions.builder().addTypeAlias(Apoli.id("self_glow")).build()
        );
        PowerTypeRegistry.registerAliasDefaults(Apoli.id("self_glow"), selfGlowTarget(true));
        PowerTypeRegistry.register(
            Apoli.id("modify_entity_render"),
            new ModifyEntityRenderPower(),
            AliasingOptions.builder().addTypeAlias(Apoli.id("perceive_as")).build()
        );

        PowerTypeRegistry.register(Apoli.id("elytra_flight"), new ElytraFlightPower());
        PowerTypeRegistry.register(Apoli.id("invisibility"), new InvisibilityPower());
        PowerTypeRegistry.register(SeeInvisiblePower.CANONICAL, new SeeInvisiblePower());
        PowerTypeRegistry.register(Apoli.id("swimming"), new SwimmingPower());
        PowerTypeRegistry.register(Apoli.id("walk_on_fluid"), new WalkOnFluidPower());
        PowerTypeRegistry.register(Apoli.id("phasing"), new PhasingPower());

        PowerTypeRegistry.register(
            Apoli.id("modify_cursor_speed"),
            new ModifyCursorSpeedPower(),
            AliasingOptions.builder()
                .addTypeAlias(Apoli.id("modify_mouse_sensitivity"))
                .addTypeAlias(Apoli.id("modify_mouse_speed"))
                .addTypeAlias(Apoli.id("modify_look_sensitivity"))
                .build()
        );

        PowerTypeRegistry.register(Apoli.id("modify_block_render"), new ModifyBlockRenderPower());
        PowerTypeRegistry.register(Apoli.id("block_glow"), new dev.overgrown.apoli.power.builtin.BlockGlowPower());
        PowerTypeRegistry.register(Apoli.id("modify_break_speed"), new ModifyBreakSpeedPower());
        PowerTypeRegistry.register(Apoli.id("modify_death_message"), new ModifyDeathMessagePower());
        PowerTypeRegistry.register(Apoli.id("modify_enchantment_level"), new ModifyEnchantmentLevelPower());
        PowerTypeRegistry.register(Apoli.id("modify_exhaustion"), new ModifyExhaustionPower());
        PowerTypeRegistry.register(Apoli.id("modify_falling"), new ModifyFallingPower());
        PowerTypeRegistry.register(Apoli.id("modify_harvest"), new ModifyHarvestPower());
        PowerTypeRegistry.register(Apoli.id("modify_healing"), new ModifyHealingPower());
        PowerTypeRegistry.register(Apoli.id("modify_jump"), new ModifyJumpPower());
        PowerTypeRegistry.register(Apoli.id("modify_block_stuck_speed"), new ModifyBlockStuckSpeedPower());
        PowerTypeRegistry.register(Apoli.id("scare_mobs"), new ScareMobsPower());
        PowerTypeRegistry.register(Apoli.id("water_breathing"), new WaterBreathingPower());
        PowerTypeRegistry.register(Apoli.id("modify_player_spawn"), new ModifyPlayerSpawnPower());
        PowerTypeRegistry.register(Apoli.id("modify_projectile_damage"), new ModifyProjectileDamagePower());
        PowerTypeRegistry.register(Apoli.id("modify_resource_change"), new ModifyResourceChangePower());
        PowerTypeRegistry.register(Apoli.id("modify_slipperiness"), new ModifySlipperinessPower());
        PowerTypeRegistry.register(Apoli.id("modify_use_slowdown"), new ModifyUseSlowdownPower());
        PowerTypeRegistry.register(Apoli.id("modify_swim_speed"), new ModifySwimSpeedPower());
        PowerTypeRegistry.register(Apoli.id("modify_velocity"), new ModifyVelocityPower());
        PowerTypeRegistry.register(Apoli.id("velocity_immunity"), new VelocityImmunityPower());
        PowerTypeRegistry.register(Apoli.id("modify_xp_gain"), new ModifyXpGainPower());

        PowerTypeRegistry.register(
            Apoli.id("prevent_use"),
            PREVENT_USE,
            AliasingOptions.builder()
                .addTypeAlias(Apoli.id("prevent_entity_use"))
                .addTypeAlias(Apoli.id("prevent_being_used"))
                .build()
        );
        PowerTypeRegistry.registerAliasDefaults(Apoli.id("prevent_entity_use"), PreventUsePower.targetUsed(false));
        PowerTypeRegistry.registerAliasDefaults(Apoli.id("prevent_being_used"), PreventUsePower.targetUsed(true));

        PowerTypeRegistry.register(Apoli.id("prevent_block_place"), new PreventBlockPlacePower());
        PowerTypeRegistry.register(Apoli.id("prevent_block_selection"), new PreventBlockSelectionPower());
        PowerTypeRegistry.register(Apoli.id("prevent_block_use"), new PreventBlockUsePower());
        PowerTypeRegistry.register(Apoli.id("prevent_death"), new PreventDeathPower());
        PowerTypeRegistry.register(
            Apoli.id("prevent_totem_pop"),
            new PreventTotemPopPower(),
            AliasingOptions.builder()
                .addTypeAlias(Apoli.id("prevent_totem_of_undying_use"))
                .addTypeAlias(Apoli.id("prevent_totem_of_undying"))
                .build()
        );
        PowerTypeRegistry.register(Apoli.id("prevent_elytra_flight"), new PreventElytraFlightPower());
        PowerTypeRegistry.register(Apoli.id("prevent_entity_collision"), new PreventEntityCollisionPower());
        PowerTypeRegistry.register(Apoli.id("prevent_entity_render"), new PreventEntityRenderPower());
        PowerTypeRegistry.register(Apoli.id("prevent_feature_render"), new PreventFeatureRenderPower());
        PowerTypeRegistry.register(Apoli.id("prevent_game_event"), new PreventGameEventPower());
        PowerTypeRegistry.register(Apoli.id("prevent_item_pickup"), new PreventItemPickupPower());
        PowerTypeRegistry.register(Apoli.id("prevent_item_use"), new PreventItemUsePower());
        PowerTypeRegistry.register(Apoli.id("prevent_sleep"), new PreventSleepPower());
        PowerTypeRegistry.register(Apoli.id("prevent_spawn_point"), new PreventSpawnPointPower());
        PowerTypeRegistry.register(Apoli.id("prevent_key_press"), new PreventKeyPressPower());
        PowerTypeRegistry.register(Apoli.id("prevent_sprinting"), new PreventSprintingPower());
        PowerTypeRegistry.register(Apoli.id("scale"), new ScalePower(),
            AliasingOptions.builder().renameField("scale_type", "scale_types").build());
        PowerTypeRegistry.register(Apoli.id("solid_hitbox"), new SolidHitboxPower());

        PowerTypeRegistry.register(
                Apoli.id("sprinting"),
                new SprintingPower(),
                AliasingOptions.builder()
                        .addTypeAlias(Apoli.id("force_sprint"))
                        .addTypeAlias(Apoli.id("forced_sprinting"))
                        .build()
        );

        PowerTypeRegistry.register(Apoli.id("action_on_block_break"), new ActionOnBlockBreakPower());
        PowerTypeRegistry.register(Apoli.id("action_on_block_place"), new ActionOnBlockPlacePower());
        PowerTypeRegistry.register(Apoli.id("action_on_block_use"), new ActionOnBlockUsePower());
        PowerTypeRegistry.register(Apoli.id("action_on_callback"), new ActionOnCallbackPower());
        PowerTypeRegistry.register(Apoli.id("action_on_death"), new ActionOnDeathPower());
        PowerTypeRegistry.register(
            Apoli.id("action_on_kill"),
            new ActionOnKillPower(),
            AliasingOptions.builder().addTypeAlias(Apoli.id("self_action_on_kill")).build()
        );
        PowerTypeRegistry.registerAliasDefaults(Apoli.id("self_action_on_kill"), entityActionTarget("self"));
        PowerTypeRegistry.register(
            Apoli.id("action_on_totem_pop"),
            new ActionOnTotemPopPower(),
            AliasingOptions.builder().addTypeAlias(Apoli.id("action_on_totem_of_undying_pop")).build()
        );
        PowerTypeRegistry.register(Apoli.id("action_on_item_pickup"), new ActionOnItemPickupPower());
        PowerTypeRegistry.register(Apoli.id("action_on_tame"), new ActionOnTamePower());
        PowerTypeRegistry.register(Apoli.id("action_on_breed"), new ActionOnBreedPower());
        PowerTypeRegistry.register(Apoli.id("modify_projectile_divergence"), new ModifyProjectileDivergencePower());
        PowerTypeRegistry.register(Apoli.id("modify_enchantability"), new ModifyEnchantabilityPower());
        PowerTypeRegistry.register(Apoli.id("infinite_trades"), new InfiniteTradesPower());
        PowerTypeRegistry.register(
            Apoli.id("modify_trade"),
            new ModifyTradePower(),
            AliasingOptions.builder().addTypeAlias(Apoli.id("extra_trades")).build()
        );
        PowerTypeRegistry.registerAliasDefaults(Apoli.id("extra_trades"), AliasDefault.of("replace", Codec.BOOL, false));
        PowerTypeRegistry.register(Apoli.id("modify_anvil"), new ModifyAnvilPower());
        PowerTypeRegistry.register(Apoli.id("prevent_level_event"), new PreventLevelEventPower());
        PowerTypeRegistry.register(Apoli.id("action_on_item_use"), new ActionOnItemUsePower());
        PowerTypeRegistry.register(Apoli.id("action_on_land"), new ActionOnLandPower());
        PowerTypeRegistry.register(Apoli.id("action_on_collision"), new ActionOnCollisionPower());
        PowerTypeRegistry.register(Apoli.id("replace_sound_emission"), new ReplaceSoundEmissionPower());
        PowerTypeRegistry.register(Apoli.id("replace_sound_reception"), new ReplaceSoundReceptionPower());
        PowerTypeRegistry.register(Apoli.id("replace_texture"), new ReplaceTexturePower());
        PowerTypeRegistry.register(Apoli.id("action_on_wake_up"), new ActionOnWakeUpPower());

        PowerTypeRegistry.register(Apoli.id("shaking"), new ShakingPower());

        PowerTypeRegistry.register(Apoli.id("effect_immunity"), new EffectImmunityPower());
        PowerTypeRegistry.register(Apoli.id("milk_immunity"), new MilkImmunityPower());
        PowerTypeRegistry.register(MobPathingPower.ID, new MobPathingPower());
        PowerTypeRegistry.register(MobAiPower.ID, new MobAiPower());
        PowerTypeRegistry.register(
            Apoli.id("ignore_fluid"),
            new IgnoreFluidPower(),
            AliasingOptions.builder().addTypeAlias(Apoli.id("ignore_water")).build()
        );
        PowerTypeRegistry.register(Apoli.id("keep_inventory"), new KeepInventoryPower());
        PowerTypeRegistry.register(Apoli.id("instant_respawn"), new InstantRespawnPower());
        PowerTypeRegistry.register(Apoli.id("starting_equipment"), new StartingEquipmentPower());
        PowerTypeRegistry.register(
            Apoli.id("modify_loot_table"),
            new ModifyLootTablePower(),
            AliasingOptions.builder().addTypeAlias(Apoli.id("replace_loot_table")).build()
        );
        PowerTypeRegistry.register(Apoli.id("stacking_status_effect"), new StackingStatusEffectPower());
        PowerTypeRegistry.register(Apoli.id("toggle"), new TogglePower());
        PowerTypeRegistry.register(Apoli.id("prevent_powers"), new PreventPowersPower());

        PowerTypeRegistry.register(Apoli.id("model_color"), new ModelColorPower());
        PowerTypeRegistry.register(Apoli.id("modify_model_parts"), new ModifyModelPartsPower());
        PowerTypeRegistry.register(
            Apoli.id("custom_model_render"),
            new dev.overgrown.apoli.power.builtin.CustomModelRenderPower(),
            AliasingOptions.builder()
                .addTypeAlias(Apoli.id("energy_swirl"))
                .build()
        );
        PowerTypeRegistry.registerAliasFieldRenames(Apoli.id("energy_swirl"),
            java.util.Map.of("size", "scale", "speed", "scroll_speed"));
        PowerTypeRegistry.registerAliasDefaults(Apoli.id("energy_swirl"),
            AliasDefault.of("render_as_overlay", Codec.BOOL, true),
            AliasDefault.of("render_type", dev.overgrown.apoli.data.RenderMode.CODEC, dev.overgrown.apoli.data.RenderMode.ENERGY_SWIRL),
            AliasDefault.of("texture_location", Codec.STRING, "minecraft:textures/entity/wither/wither_armor.png"),
            AliasDefault.of("scroll_speed", Codec.FLOAT, 0.01F),
            AliasDefault.of("red", Codec.FLOAT, 0.5F),
            AliasDefault.of("green", Codec.FLOAT, 0.5F),
            AliasDefault.of("blue", Codec.FLOAT, 0.5F));
        PowerTypeRegistry.register(Apoli.id("modify_hearing_range"), new ModifyHearingRangePower());
        PowerTypeRegistry.register(Apoli.id("action_on_sending_message"), new ActionOnSendingMessagePower());
        PowerTypeRegistry.register(Apoli.id("overlay"), new OverlayPower());
        PowerTypeRegistry.register(Apoli.id("shader"), new ShaderPower());
        PowerTypeRegistry.register(Apoli.id("tooltip"), new TooltipPower());
        PowerTypeRegistry.register(Apoli.id("particle"), new ParticlePower());
        PowerTypeRegistry.register(Apoli.id("pose"), new PosePower());
        PowerTypeRegistry.register(Apoli.id("modify_player_model"), new ModifyPlayerModelPower());
        PowerTypeRegistry.register(Apoli.id("show_both_arms"), new ShowBothArmsPower());
        PowerTypeRegistry.register(Apoli.id("emissive"), new EmissivePower());
        PowerTypeRegistry.register(Apoli.id("modify_label_render"), new ModifyLabelRenderPower(),
            dev.overgrown.apoli.alias.AliasingOptions.builder()
                .addTypeAlias("sync:modify_label_render")
                .build());
        PowerTypeRegistry.register(Apoli.id("modify_jade_label"), new ModifyJadeLabelPower(),
            dev.overgrown.apoli.alias.AliasingOptions.builder()
                .addTypeAlias(Apoli.id("modify_jade_tooltip"))
                .build());

        PowerTypeRegistry.register(Apoli.id("inventory"), new InventoryPower());
        PowerTypeRegistry.register(Apoli.id("backpack"), new BackpackPower());
        PowerTypeRegistry.register(Apoli.id("action_on_backpack"), new ActionOnBackpackPower());
        PowerTypeRegistry.register(Apoli.id("action_on_backpack_insert"), new ActionOnBackpackInsertPower());
        PowerTypeRegistry.register(PreventBackpackPower.CANONICAL, new PreventBackpackPower());
        PowerTypeRegistry.register(PreventBackpackUpgradePower.CANONICAL, new PreventBackpackUpgradePower());
        PowerTypeRegistry.register(Apoli.id("gui"), new dev.overgrown.apoli.power.builtin.GuiPower());
        PowerTypeRegistry.register(Apoli.id("furnace"), new FurnacePower());
        PowerTypeRegistry.register(Apoli.id("brewing_stand"), new BrewingStandPower());
        PowerTypeRegistry.register(Apoli.id("power_storage"),
            new dev.overgrown.apoli.power.builtin.PowerStoragePower());
        PowerTypeRegistry.register(Apoli.id("recipe"), new RecipePower());
        PowerTypeRegistry.register(Apoli.id("modify_crafting"), new ModifyCraftingPower());
        PowerTypeRegistry.register(Apoli.id("modify_grindstone"), new ModifyGrindstonePower());
        PowerTypeRegistry.register(Apoli.id("item_on_item"), new ItemOnItemPower());
        PowerTypeRegistry.register(Apoli.id("edible_item"), new EdibleItemPower());
        PowerTypeRegistry.register(Apoli.id("modify_food"), new dev.overgrown.apoli.power.builtin.ModifyFoodPower());

        PowerTypeRegistry.register(Apoli.id("fire_projectile"), new FireProjectilePower());
        PowerTypeRegistry.register(Apoli.id("modify_tick_rate"), new dev.overgrown.apoli.power.builtin.ModifyTickRatePower());
        PowerTypeRegistry.register(Apoli.id("action_on_mouse_movement"),
            new dev.overgrown.apoli.power.builtin.ActionOnMouseMovementPower());
        PowerTypeRegistry.register(Apoli.id("game_event_listener"), new GameEventListenerPower());

        PowerTypeRegistry.register(Apoli.id("create_goggles"), new CreateGogglesPower());

        if (ModCompat.ICARUS) {
            PowerTypeRegistry.register(Apoli.id("wings"), new WingsPower());
        }

        if (ModCompat.anyAccessory()) {
            PowerTypeRegistry.register(Apoli.id("action_on_accessory_change"), new ActionOnAccessoryChangePower(),
                AliasingOptions.builder().addTypeAlias(Apoli.id("action_on_trinket_change")).build());
            PowerTypeRegistry.register(Apoli.id("prevent_accessory_equip"), new PreventAccessoryEquipPower(),
                AliasingOptions.builder().addTypeAlias(Apoli.id("prevent_trinket_equip")).build());
            PowerTypeRegistry.register(Apoli.id("prevent_accessory_unequip"), new PreventAccessoryUnequipPower(),
                AliasingOptions.builder().addTypeAlias(Apoli.id("prevent_trinket_unequip")).build());
            PowerTypeRegistry.register(Apoli.id("modify_accessory_slots"), new ModifyAccessorySlotsPower(),
                AliasingOptions.builder()
                    .addTypeAlias(Apoli.id("modify_trinket_slot"))
                    .addTypeAlias(Apoli.id("modify_trinket_slots"))
                    .build());
        }

        if (ModCompat.HARDCORE_REVIVAL) {
            PowerTypeRegistry.register(Apoli.id("action_on_knockout"), new ActionOnKnockoutPower());
            PowerTypeRegistry.register(Apoli.id("action_on_revive"), new ActionOnRevivePower());
        }

        if (ModCompat.SPELL_ENGINE) {
            PowerTypeRegistry.register(Apoli.id("action_on_spell_cast"), new dev.overgrown.apoli.compat.spellengine.power.ActionOnSpellCastPower());
            PowerTypeRegistry.register(Apoli.id("action_on_spell_hit"), new dev.overgrown.apoli.compat.spellengine.power.ActionOnSpellHitPower());
            PowerTypeRegistry.register(Apoli.id("action_when_hit_by_spell"), new dev.overgrown.apoli.compat.spellengine.power.ActionWhenHitBySpellPower());
            PowerTypeRegistry.register(Apoli.id("prevent_spell_cast"), new dev.overgrown.apoli.compat.spellengine.power.PreventSpellCastPower());
            PowerTypeRegistry.register(Apoli.id("bypass_spell_requirements"), new dev.overgrown.apoli.compat.spellengine.power.BypassSpellRequirementsPower());
            PowerTypeRegistry.register(Apoli.id("spells"), new dev.overgrown.apoli.compat.spellengine.power.SpellsPower());
            PowerTypeRegistry.register(Apoli.id("modify_spell"), new dev.overgrown.apoli.compat.spellengine.power.ModifySpellPower());
        }

        if (ModCompat.EXPOSURE) {
            dev.overgrown.apoli.compat.exposure.PicturePowers.registerPowers();
        }

        if (ModCompat.anyGunMod()) {
            dev.overgrown.apoli.compat.gun.GunPowers.registerPowers();
        }

        PowerTypeRegistry.register(Apoli.id("script"), new ScriptPower());
        PowerTypeRegistry.register(Apoli.id("receive_action"), new ReceiveActionPower(),
            AliasingOptions.builder().addTypeAlias("shappoli:receive_action").build());
        PowerTypeRegistry.register(Apoli.id("receive_condition"), new ReceiveConditionPower(),
            AliasingOptions.builder().addTypeAlias("shappoli:receive_condition").build());
        PowerTypeRegistry.register(Apoli.id("modify_air_speed"), new ModifyAirSpeedPower());
        PowerTypeRegistry.register(Apoli.id("attribute_modify_transfer"), new AttributeModifyTransferPower());
        PowerTypeRegistry.register(Apoli.id("modify_status_effect_amplifier"), new ModifyStatusEffectPower());
        PowerTypeRegistry.register(Apoli.id("modify_status_effect_duration"), new ModifyStatusEffectPower());
        PowerTypeRegistry.register(Apoli.id("night_vision"), new NightVisionPower(),
            AliasingOptions.builder().addTypeAlias(Apoli.id("toggle_night_vision")).build());
        PowerTypeRegistry.register(
            Apoli.id("fluid_vision"),
            new FluidVisionPower(),
            AliasingOptions.builder()
                .addTypeAlias(Apoli.id("lava_vision"))
                .renameField("s", "start")
                .renameField("v", "end")
                .build()
        );
        PowerTypeRegistry.registerAliasDefaults(Apoli.id("lava_vision"), AliasDefault.of(
            "fluid", com.mojang.serialization.Codec.STRING, "lava"));
        PowerTypeRegistry.register(Apoli.id("modify_camera"), new ModifyCameraPower());
        PowerTypeRegistry.register(Apoli.id("modify_fov"), new ModifyFovPower());
        PowerTypeRegistry.register(Apoli.id("zoom"), new ZoomPower());
        PowerTypeRegistry.register(Apoli.id("modify_camera_submersion"), new ModifyCameraSubmersionPower(),
            AliasingOptions.builder().addTypeAlias(Apoli.id("modify_camera_submersion_type")).build());

        if (ModCompat.WALKERS) {
            PowerTypeRegistry.register(Apoli.id("action_on_shape_change"), new ShapePowers.ActionOnShapeChange(),
                AliasingOptions.builder()
                    .addTypeAlias(Apoli.id("action_on_morph"))
                    .addTypeAlias("shappoli:action_on_shape_change")
                    .addTypeAlias("shappoli:action_on_morph")
                    .build());
            PowerTypeRegistry.register(Apoli.id("action_on_shape_ability_use"), new ShapePowers.ActionOnShapeAbilityUse(),
                AliasingOptions.builder().addTypeAlias("shappoli:action_on_shape_ability_use").build());
            PowerTypeRegistry.register(Apoli.id("prevent_shape_change"), new ShapePowers.PreventShapeChange(),
                AliasingOptions.builder()
                    .addTypeAlias(Apoli.id("prevent_morph"))
                    .addTypeAlias("shappoli:prevent_shape_change")
                    .addTypeAlias("shappoli:prevent_morph")
                    .build());
            PowerTypeRegistry.register(Apoli.id("prevent_shape_ability_use"), new ShapePowers.PreventShapeAbilityUse(),
                AliasingOptions.builder().addTypeAlias("shappoli:prevent_shape_ability_use").build());
        }

        PowerTypeRegistry.register(Apoli.id("prevent_entity_selection"), new PreventEntitySelectionPower(), AliasingOptions.builder().addTypeAlias("apugli:prevent_entity_selection").build());

        PowerTypeRegistry.register(Apoli.id("prevent_bee_anger"), new PreventBeeAngerPower());
        PowerTypeRegistry.register(Apoli.id("mobs_ignore"), new MobsIgnorePower(), AliasingOptions.builder().addTypeAlias("sync:mobs_ignore").build());

        PowerTypeRegistry.register(Apoli.id("modify_bounciness"), new ModifyBouncinessPower(), AliasingOptions.builder().addTypeAlias(Apoli.id("modify_block_bounciness")).build());

        PowerTypeRegistry.register(Apoli.id("modify_fog"), new ModifyFogPower(), AliasingOptions.builder().addTypeAlias(Apoli.id("blindness")).build());

        PowerTypeRegistry.register(Apoli.id("action_on_advancement"), new ActionOnAdvancementPower());
    }

    private static AliasDefault<Boolean> selfGlowTarget(boolean value) {
        return AliasDefault.of("self_glow_target", Codec.BOOL, value);
    }

    private static AliasDefault<Boolean> targetUsed(boolean value) {
        return AliasDefault.of("target_used", Codec.BOOL, value);
    }

    private static AliasDefault<String> entityActionTarget(String side) {
        return AliasDefault.of("entity_action_target", Codec.STRING, side);
    }
}
