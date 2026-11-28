package dev.overgrown.apoli.compat.gun.condition;

import com.mojang.serialization.MapCodec;
import dev.overgrown.apoli.codec.IdCodecs;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.codec.SingleOrList;
import dev.overgrown.apoli.compat.gun.GunBridge;
import dev.overgrown.apoli.condition.ConditionType;
import dev.overgrown.apoli.condition.context.ItemCtx;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Optional;

public final class GunAmmoCondition implements ConditionType<ItemCtx, GunAmmoCondition.Cfg> {
    public record Cfg(Optional<List<ResourceLocation>> ammo) {}

    private static final MapCodec<Cfg> CODEC = LoggedOptionalField.strict("ammo", SingleOrList.of(IdCodecs.ID))
        .xmap(Cfg::new, Cfg::ammo);

    @Override
    public MapCodec<Cfg> codec() {
        return CODEC;
    }

    @Override
    public boolean test(Cfg cfg, ItemCtx ctx) {
        ResourceLocation ammo = GunBridge.ammoId(ctx.stack());
        return ammo != null && (cfg.ammo().isEmpty() || cfg.ammo().get().contains(ammo));
    }
}
