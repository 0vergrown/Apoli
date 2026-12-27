package dev.overgrown.apoli.action.builtin.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.codec.IdCodecs;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.compat.ModCompat;
import dev.overgrown.apoli.compat.geckolib.GeckoLibCompat;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.EquipmentSlot;
import dev.overgrown.apoli.ApoliNetwork;
import dev.overgrown.apoli.network.payload.TriggerAnimationS2C;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

import java.util.Optional;

public final class TriggerAnimationAction implements ActionType<EntityCtx, TriggerAnimationAction.Cfg> {
    public record Cfg(
        Optional<String> trigger,
        Optional<String> controller,
        Optional<ResourceLocation> power,
        Optional<EquipmentSlot> equipmentSlot,
        boolean stop
    ) {
        private DataResult<Cfg> checked() {
            return this.stop || this.trigger.isPresent()
                ? DataResult.success(this)
                : DataResult.error(() -> "'trigger' is missing. It names the animation to play and may only be left out when 'stop' is true");
        }
    }

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.<Cfg>mapCodec(i -> i.group(
            LoggedOptionalField.of("trigger", Codec.STRING).forGetter(Cfg::trigger),
            LoggedOptionalField.of("controller", Codec.STRING).forGetter(Cfg::controller),
            LoggedOptionalField.of("power", IdCodecs.ID).forGetter(Cfg::power),
            LoggedOptionalField.of("equipment_slot", EquipmentSlot.CODEC).forGetter(Cfg::equipmentSlot),
            LoggedOptionalField.of("stop", Codec.BOOL, false).forGetter(Cfg::stop)
        ).apply(i, Cfg::new)).flatXmap(Cfg::checked, Cfg::checked);
    }

    @Override
    public void run(Cfg cfg, EntityCtx ctx) {
        Entity entity = ctx.entity();
        if (entity.level().isClientSide()) return;
        String trigger = cfg.trigger.orElse(null);
        String controller = cfg.controller.orElse(null);
        if (cfg.equipmentSlot.isEmpty()) {
            ApoliNetwork.broadcastAnimationTrigger(entity,
                new TriggerAnimationS2C(entity.getId(), trigger, controller, cfg.power.orElse(null), cfg.stop));
        } else if (ModCompat.GECKOLIB && cfg.power.isEmpty()) {
            GeckoLibCompat.trigger(entity, cfg.equipmentSlot.get().vanilla(), controller, trigger, cfg.stop);
        }
    }
}
