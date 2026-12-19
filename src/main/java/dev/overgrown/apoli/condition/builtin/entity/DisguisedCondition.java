package dev.overgrown.apoli.condition.builtin.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.condition.ConditionType;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.IdOrTag;
import dev.overgrown.apoli.entity.disguise.DisguiseManager;
import dev.overgrown.apoli.strings.StrFill;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

import java.util.Optional;
import java.util.UUID;

public final class DisguisedCondition implements ConditionType<EntityCtx, DisguisedCondition.Cfg> {
    public record Cfg(
        Optional<IdOrTag<EntityType<?>>> entityType,
        Optional<String> playerName,
        Optional<UUID> playerUuid
    ) {}

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            IdOrTag.<EntityType<?>>codec(Registries.ENTITY_TYPE).optionalFieldOf("entity_type").forGetter(Cfg::entityType),
            Codec.STRING.optionalFieldOf("player_name").forGetter(Cfg::playerName),
            UUIDUtil.STRING_CODEC.optionalFieldOf("player_uuid").forGetter(Cfg::playerUuid)
        ).apply(i, Cfg::new));
    }

    @Override
    public boolean test(Cfg cfg, EntityCtx ctx) {
        Entity entity = ctx.raw();
        if (cfg.entityType.isEmpty() && cfg.playerName.isEmpty() && cfg.playerUuid.isEmpty()) {
            return DisguiseManager.isDisguised(entity);
        }
        String name = cfg.playerName.isPresent() ? StrFill.text(cfg.playerName.get(), entity) : null;
        return DisguiseManager.isDisguisedAs(entity, cfg.entityType.orElse(null), cfg.playerUuid.orElse(null), name);
    }
}
