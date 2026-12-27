package dev.overgrown.apoli.action.builtin.bientity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.action.BiEntityAction;
import dev.overgrown.apoli.codec.IdCodecs;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.condition.BiEntityCondition;
import dev.overgrown.apoli.condition.context.BiEntityCtx;
import dev.overgrown.apoli.data.SetIteration;
import dev.overgrown.apoli.power.PowerContainer;
import dev.overgrown.apoli.power.builtin.EntitySetPower;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class FromSetAction implements ActionType<BiEntityCtx, FromSetAction.Cfg> {
    public record Cfg(
        ResourceLocation set,
        BiEntityAction bientityAction,
        Optional<BiEntityCondition> bientityCondition,
        Optional<SetIteration> iterate,
        int limit,
        boolean reverse,
        boolean includeOffline
    ) {}

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            IdCodecs.ID.fieldOf("set").forGetter(Cfg::set),
            BiEntityAction.CODEC.fieldOf("bientity_action").forGetter(Cfg::bientityAction),
            LoggedOptionalField.strict("bientity_condition", BiEntityCondition.CODEC).forGetter(Cfg::bientityCondition),
            SetIteration.CODEC.optionalFieldOf("iterate").forGetter(Cfg::iterate),
            Codec.INT.optionalFieldOf("limit", 0).forGetter(Cfg::limit),
            Codec.BOOL.optionalFieldOf("reverse", false).forGetter(Cfg::reverse),
            Codec.BOOL.optionalFieldOf("include_offline", false).forGetter(Cfg::includeOffline)
        ).apply(i, Cfg::new));
    }

    @Override
    public void run(Cfg cfg, BiEntityCtx ctx) {
        if (ctx.actor() == null || !(ctx.level() instanceof ServerLevel level)) return;
        if (EntitySetPower.resolveCfg(cfg.set) == null) return;
        List<UUID> found = find(cfg, ctx.actor());
        int processed = 0;
        for (int i = 0; i < found.size(); i++) {
            Entity actor = EntitySetPower.resolveEntity(level.getServer(), found.get(i), cfg.includeOffline);
            if (actor == null) continue;
            BiEntityCtx replaced = new BiEntityCtx(actor, ctx.target(), level);
            if (cfg.bientityCondition.isPresent() && !cfg.bientityCondition.get().test(replaced)) continue;
            cfg.bientityAction.run(replaced);
            if (cfg.limit > 0 && ++processed >= cfg.limit) return;
        }
    }

    private static List<UUID> find(Cfg cfg, Entity actor) {
        SetIteration iterate = cfg.iterate.orElse(null);
        List<UUID> owners = iterate == SetIteration.MEMBERS ? List.of()
            : EntitySetPower.ownersContaining(actor, cfg.set, cfg.reverse);
        List<UUID> members = iterate == SetIteration.OWNERS ? List.of() : members(cfg, actor);
        if (members.isEmpty()) return owners;
        if (owners.isEmpty()) return members;
        Set<UUID> both = new LinkedHashSet<>(owners);
        both.addAll(members);
        return new ArrayList<>(both);
    }

    private static List<UUID> members(Cfg cfg, Entity actor) {
        PowerContainer container = PowerContainer.of(actor);
        return container == null || !container.hasPower(cfg.set) ? List.of()
            : EntitySetPower.iterationOrder(actor, cfg.set, cfg.reverse);
    }
}
