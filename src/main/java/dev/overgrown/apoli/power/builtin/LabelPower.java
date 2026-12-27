package dev.overgrown.apoli.power.builtin;

import dev.overgrown.apoli.action.EntityAction;
import dev.overgrown.apoli.condition.BiEntityCondition;
import dev.overgrown.apoli.condition.EntityCondition;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.entity.LabelManager;
import dev.overgrown.apoli.power.ApoliPowers;
import dev.overgrown.apoli.power.Power;
import dev.overgrown.apoli.power.PowerContainer;
import dev.overgrown.apoli.power.PowerType;
import dev.overgrown.apoli.strings.StrFill;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;

import java.util.Optional;

public abstract class LabelPower<C extends LabelPower.Settings> extends PowerType<C> {
    public interface Settings {
        int tickRate();

        int priority();

        Optional<EntityCondition> entityCondition();

        Optional<BiEntityCondition> bientityCondition();

        Optional<EntityAction> beforeParseAction();

        Optional<EntityAction> afterParseAction();
    }

    protected abstract Component content(C cfg, LivingEntity owner);

    protected void changed(LivingEntity owner) {
        LabelManager.broadcast(owner);
    }

    @Override
    public void tick(ResourceLocation powerId, C cfg, PowerContainer holder) {
        LivingEntity owner = holder.owner();
        if (owner == null || !(owner.level() instanceof ServerLevel level)) return;
        int rate = Math.max(1, cfg.tickRate());

        if (owner.tickCount % rate != Math.floorMod(powerId.hashCode() + owner.getId(), rate)) return;

        Power power = ApoliPowers.get(powerId);
        EntityCtx ctx = new EntityCtx(owner, level);
        if (power == null || (power.condition().isPresent() && !power.condition().get().test(ctx))) {
            if (LabelManager.setText(owner, powerId, null)) changed(owner);
            return;
        }

        cfg.beforeParseAction().ifPresent(a -> a.run(ctx));
        if (LabelManager.setText(owner, powerId, content(cfg, owner))) {
            cfg.afterParseAction().ifPresent(a -> a.run(ctx));
            changed(owner);
        }
    }

    @Override
    public void onSuppressed(ResourceLocation powerId, C cfg, PowerContainer holder) {
        clear(powerId, holder);
    }

    @Override
    public void onRemoved(ResourceLocation powerId, C cfg, PowerContainer holder, ResourceLocation source) {
        if (!holder.hasPower(powerId)) clear(powerId, holder);
    }

    private void clear(ResourceLocation powerId, PowerContainer holder) {
        LivingEntity owner = holder.owner();
        if (owner == null || owner.level().isClientSide()) return;
        if (LabelManager.setText(owner, powerId, null)) changed(owner);
    }

    protected static Component resolve(Component raw, LivingEntity owner) {
        Component text = StrFill.component(raw, owner);
        try {
            return ComponentUtils.updateForEntity(
                owner.createCommandSourceStack().withPermission(2).withSuppressedOutput(),
                text, owner, 0);
        } catch (Exception e) {
            return text;
        }
    }
}
