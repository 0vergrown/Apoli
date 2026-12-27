package dev.overgrown.apoli.action.builtin.bientity;

import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.action.ActionTypes;
import dev.overgrown.apoli.compat.ModCompat;
import dev.overgrown.apoli.compat.walkers.action.ShapeActions;
import dev.overgrown.apoli.action.builtin.entity.AttachRopeAction;
import dev.overgrown.apoli.alias.AliasingOptions;

public final class BiEntityActions {
    private BiEntityActions() {}

    public static void register() {
        ActionTypes.BI_ENTITY.register(Apoli.id("add_velocity"), new AddVelocityAction());
        ActionTypes.BI_ENTITY.register(Apoli.id("damage"), new DamageBiEntityAction());
        ActionTypes.BI_ENTITY.register(Apoli.id("modify_resource"), new ModifyResourceBiEntityAction(),
            AliasingOptions.builder().addTypeAlias(Apoli.id("change_resource"))
                .addTypeAlias("origins:change_resource").build());
        ActionTypes.BI_ENTITY.register(Apoli.id("punch"), new PunchBiEntityAction());
        ActionTypes.BI_ENTITY.register(Apoli.id("use"), new UseBiEntityAction());
        ActionTypes.BI_ENTITY.register(Apoli.id("teleport_to"), new TeleportToBiEntityAction(false));
        ActionTypes.BI_ENTITY.register(Apoli.id("swap"), new TeleportToBiEntityAction(true));
        ActionTypes.BI_ENTITY.register(Apoli.id("explode"), new ExplodeBiEntityAction());
        ActionTypes.BI_ENTITY.register(Apoli.id("mount"), new MountAction());
        ActionTypes.BI_ENTITY.register(Apoli.id("grab"), new GrabAction());
        ActionTypes.BI_ENTITY.register(Apoli.id("possess"), new PossessAction(),
            AliasingOptions.builder().addTypeAlias(Apoli.id("possession")).build());
        ActionTypes.BI_ENTITY.register(Apoli.id("set_in_love"), new SetInLoveAction());
        ActionTypes.BI_ENTITY.register(Apoli.id("aggro_at"), new AggroAtAction());
        ActionTypes.BI_ENTITY.register(Apoli.id("tame"), new TameAction());
        ActionTypes.BI_ENTITY.register(Apoli.id("breed"), new BreedAction());
        ActionTypes.BI_ENTITY.register(Apoli.id("actor_action"), new ActorAction());
        ActionTypes.BI_ENTITY.register(Apoli.id("target_action"), new TargetAction());
        ActionTypes.BI_ENTITY.register(Apoli.id("both"), new BothAction());
        ActionTypes.BI_ENTITY.register(Apoli.id("invert"), new InvertBiEntityAction());
        ActionTypes.BI_ENTITY.register(
            Apoli.id("add_to_entity_set"),
            new AddToEntitySetAction(),
            AliasingOptions.builder().addTypeAlias(Apoli.id("add_to_set")).build()
        );
        ActionTypes.BI_ENTITY.register(
            Apoli.id("remove_from_entity_set"),
            new RemoveFromEntitySetAction(),
            AliasingOptions.builder().addTypeAlias(Apoli.id("remove_from_set")).build()
        );
        ActionTypes.BI_ENTITY.register(
            Apoli.id("from_set"),
            new FromSetAction(),
            AliasingOptions.builder().addTypeAlias(Apoli.id("from_entity_set")).build()
        );
        ActionTypes.BI_ENTITY.register(Apoli.id("disguise"), new DisguiseBiEntityAction());
        ActionTypes.BI_ENTITY.register(Apoli.id("transfer"), new TransferAction());
        ActionTypes.BI_ENTITY.register(Apoli.id("transfer_effects"), new TransferEffectsAction());
        ActionTypes.BI_ENTITY.register(Apoli.id("execute_command"), new ExecuteCommandBiEntityAction());
        ActionTypes.BI_ENTITY.register(Apoli.id("store_power"), new StorePowerAction.BiEntity());
        ActionTypes.BI_ENTITY.register(Apoli.id("attach_rope"), new AttachRopeAction.BiEntity());
        ActionTypes.BI_ENTITY.register(
            Apoli.id("raycast"),
            new RaycastBiEntityAction(),
            AliasingOptions.builder().addTypeAlias(Apoli.id("raycast_between")).build()
        );

        if (ModCompat.SPELL_ENGINE) {
            ActionTypes.BI_ENTITY.register(Apoli.id("cast_spell"), new dev.overgrown.apoli.compat.spellengine.action.CastSpellAction.BiEntity());
        }

        if (ModCompat.WALKERS) {
            ActionTypes.BI_ENTITY.register(Apoli.id("switch_shape"), new ShapeActions.SwitchShapeBiEntity(),
                dev.overgrown.apoli.alias.AliasingOptions.builder()
                    .addTypeAlias(Apoli.id("change_shape"))
                    .addTypeAlias(Apoli.id("morph"))
                    .addTypeAlias("shappoli:switch_shape")
                    .build());
        }

        ActionTypes.BI_ENTITY.register(Apoli.id("script"), new ScriptBiEntityAction());

        ActionTypes.BI_ENTITY.register(Apoli.id("send_action"),
            new dev.overgrown.apoli.action.builtin.meta.SendActionMeta.BiEntity(),
            dev.overgrown.apoli.alias.AliasingOptions.builder().addTypeAlias("shappoli:send_action").build());
    }
}
