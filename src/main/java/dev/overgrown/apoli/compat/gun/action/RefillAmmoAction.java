package dev.overgrown.apoli.compat.gun.action;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.compat.gun.GunBridge;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.condition.context.ItemCtx;
import net.minecraft.world.entity.LivingEntity;

import java.util.Optional;

// Fills a gun's magazine, or adds "amount" rounds without going over its size.
public record RefillAmmoAction(Optional<Integer> amount) {
    private static final MapCodec<RefillAmmoAction> CODEC =
        LoggedOptionalField.strict("amount", Codec.intRange(1, Integer.MAX_VALUE)).xmap(RefillAmmoAction::new, RefillAmmoAction::amount);

    private int rounds() {
        return amount.orElse(Integer.MAX_VALUE);
    }

    public static final class Entity implements ActionType<EntityCtx, RefillAmmoAction> {
        @Override
        public MapCodec<RefillAmmoAction> codec() {
            return CODEC;
        }

        @Override
        public void run(RefillAmmoAction cfg, EntityCtx ctx) {
            if (!(ctx.raw() instanceof LivingEntity living) || living.level().isClientSide()) return;
            GunBridge.refill(living.getMainHandItem(), cfg.rounds(), living);
        }
    }

    public static final class Item implements ActionType<ItemCtx, RefillAmmoAction> {
        @Override
        public MapCodec<RefillAmmoAction> codec() {
            return CODEC;
        }

        @Override
        public void run(RefillAmmoAction cfg, ItemCtx ctx) {
            if (ctx.level() != null && !ctx.level().isClientSide()) GunBridge.refill(ctx.stack(), cfg.rounds(), ctx.holder());
        }
    }
}
