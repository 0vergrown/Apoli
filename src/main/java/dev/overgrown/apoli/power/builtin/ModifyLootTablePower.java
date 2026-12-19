package dev.overgrown.apoli.power.builtin;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.codec.IdCodecs;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.codec.ServerOnly;
import dev.overgrown.apoli.condition.BiEntityCondition;
import dev.overgrown.apoli.condition.BlockCondition;
import dev.overgrown.apoli.condition.ItemCondition;
import dev.overgrown.apoli.condition.context.BiEntityCtx;
import dev.overgrown.apoli.condition.context.BlockCtx;
import dev.overgrown.apoli.condition.context.ItemCtx;
import dev.overgrown.apoli.loot.LegacyReplacement;
import dev.overgrown.apoli.loot.LootCodecs;
import dev.overgrown.apoli.loot.LootModification;
import dev.overgrown.apoli.loot.LootSelector;
import dev.overgrown.apoli.loot.LootTablePattern;
import dev.overgrown.apoli.loot.LootTargets;
import dev.overgrown.apoli.loot.PoolModification;
import dev.overgrown.apoli.power.PowerLookup;
import dev.overgrown.apoli.power.PowerType;
import dev.overgrown.apoli.power.PowerTypeUsage;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public final class ModifyLootTablePower extends PowerType<ModifyLootTablePower.Config> {
    public static final ResourceLocation CANONICAL = Apoli.id("modify_loot_table");
    public static final PowerTypeUsage.Handle HELD = PowerTypeUsage.handle(CANONICAL);

    private static final Comparator<Config> BY_PRIORITY = Comparator.comparingInt(Config::priority);
    private static final ThreadLocal<List<Config>> CONFIGS = ThreadLocal.withInitial(() -> new ArrayList<>(2));
    private static final Codec<List<LegacyReplacement>> LEGACY = Codec.unboundedMap(Codec.STRING, Codec.STRING)
        .comapFlatMap(LegacyReplacement::compile, LegacyReplacement::toMap);
    private static final Codec<Either<ResourceLocation, List<LegacyReplacement>>> REPLACE = Codec.either(IdCodecs.ID, LEGACY);

    public record Config(
        List<LootTablePattern> lootTable,
        Optional<Either<ResourceLocation, List<LegacyReplacement>>> replace,
        List<LootPool> addPools,
        List<PoolModification> modifyPools,
        List<LootSelector> removePools,
        List<LootItemFunction> addFunctions,
        Optional<BiEntityCondition> bientityCondition,
        Optional<BlockCondition> blockCondition,
        Optional<ItemCondition> itemCondition,
        int priority,
        LootTargets targets
    ) {
        public Config(List<LootTablePattern> lootTable,
                      Optional<Either<ResourceLocation, List<LegacyReplacement>>> replace,
                      List<LootPool> addPools,
                      List<PoolModification> modifyPools,
                      List<LootSelector> removePools,
                      List<LootItemFunction> addFunctions,
                      Optional<BiEntityCondition> bientityCondition,
                      Optional<BlockCondition> blockCondition,
                      Optional<ItemCondition> itemCondition,
                      int priority) {
            this(lootTable, replace, addPools, modifyPools, removePools, addFunctions, bientityCondition, blockCondition,
                itemCondition, priority, new LootTargets(
                    lootTable,
                    replace.flatMap(either -> either.right()).orElse(List.of()),
                    new LootModification(replace.flatMap(either -> either.left()).orElse(null),
                        addPools, modifyPools, removePools, addFunctions)));
        }

        private boolean changesTables() {
            return this.replace.map(either -> either.left().isPresent()).orElse(false) || !this.addPools.isEmpty()
                || !this.modifyPools.isEmpty() || !this.removePools.isEmpty() || !this.addFunctions.isEmpty();
        }
    }

    @Override
    public MapCodec<Config> configCodec() {
        return ServerOnly.of(RecordCodecBuilder.<Config>mapCodec(i -> i.group(
            LootCodecs.list("loot_table", LootTablePattern.CODEC).forGetter(Config::lootTable),
            LoggedOptionalField.strict("replace", REPLACE).forGetter(Config::replace),
            LootCodecs.list("add_pools", LootCodecs.POOL).forGetter(Config::addPools),
            LootCodecs.list("modify_pools", PoolModification.CODEC).forGetter(Config::modifyPools),
            LootCodecs.list("remove_pools", LootSelector.CODEC).forGetter(Config::removePools),
            LootCodecs.list("add_functions", LootCodecs.FUNCTION).forGetter(Config::addFunctions),
            LoggedOptionalField.strict("bientity_condition", BiEntityCondition.CODEC).forGetter(Config::bientityCondition),
            LoggedOptionalField.strict("block_condition", BlockCondition.CODEC).forGetter(Config::blockCondition),
            LoggedOptionalField.strict("item_condition", ItemCondition.CODEC).forGetter(Config::itemCondition),
            Codec.INT.optionalFieldOf("priority", 0).forGetter(Config::priority)
        ).apply(i, Config::new)).flatXmap(ModifyLootTablePower::validate, DataResult::success));
    }

    private static DataResult<Config> validate(Config config) {
        if (config.lootTable().isEmpty() && config.changesTables()) {
            return DataResult.error(() -> "Set 'loot_table' to the loot table this power changes, or a list or pattern of them. "
                + "Only the older 'replace' object, which maps patterns to tables, works without it.");
        }
        return DataResult.success(config);
    }

    @Nullable
    public static LootTable modify(LootTable table, ResourceLocation key, LootContext context) {
        Entity target = context.getParamOrNull(LootContextParams.THIS_ENTITY);
        Entity holder = holderOf(context, target);
        if (holder == null) return null;
        List<Config> configs = CONFIGS.get();
        configs.clear();
        PowerLookup.collect(holder, CANONICAL, Config.class, configs);
        if (configs.isEmpty()) return null;
        if (configs.size() > 1) configs.sort(BY_PRIORITY);
        LootTable current = table;
        for (int i = 0; i < configs.size(); i++) {
            Config cfg = configs.get(i);
            LootTargets.Plan plan = cfg.targets().planFor(key);
            if (!plan.isEmpty() && applies(cfg, holder, target, context)) current = plan.apply(current, key, context);
        }
        configs.clear();
        return current == table ? null : current;
    }

    @Nullable
    private static Entity holderOf(LootContext context, @Nullable Entity target) {
        if (target instanceof FishingHook hook) return hook.getOwner();
        DamageSource source = context.getParamOrNull(LootContextParams.DAMAGE_SOURCE);
        if (source != null) return source.getEntity() != null ? source.getEntity() : target;
        if (target instanceof Piglin piglin) {
            Optional<Player> player = piglin.getBrain().getMemory(MemoryModuleType.NEAREST_VISIBLE_PLAYER);
            return player.isPresent() ? player.get() : piglin;
        }
        return target;
    }

    private static boolean applies(Config cfg, Entity holder, @Nullable Entity target, LootContext context) {
        ServerLevel level = context.getLevel();
        if (cfg.itemCondition().isPresent()) {
            ItemStack tool = context.getParamOrNull(LootContextParams.TOOL);
            ItemCtx ctx = new ItemCtx(tool == null ? ItemStack.EMPTY : tool, level, holder instanceof LivingEntity living ? living : null);
            if (!cfg.itemCondition().get().test(ctx)) return false;
        }
        if (cfg.blockCondition().isPresent()) {
            Vec3 origin = context.getParamOrNull(LootContextParams.ORIGIN);
            if (origin == null) return false;
            BlockPos pos = BlockPos.containing(origin);
            BlockState state = context.getParamOrNull(LootContextParams.BLOCK_STATE);
            if (!cfg.blockCondition().get().test(new BlockCtx(pos, state != null ? state : level.getBlockState(pos), level, holder))) {
                return false;
            }
        }
        return cfg.bientityCondition().isEmpty() || cfg.bientityCondition().get().test(BiEntityCtx.of(holder, target, level));
    }
}
