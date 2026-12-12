package dev.overgrown.apoli.strings;

import dev.overgrown.apoli.data.expr.ExprPeer;
import dev.overgrown.apoli.power.ApoliPowers;
import dev.overgrown.apoli.power.Power;
import dev.overgrown.apoli.power.PowerContainer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class StrVars {
    private static final String ACTOR_PREFIX = "actor_";
    private static final String TARGET_PREFIX = "target_";
    private static final Map<String, StrVar> VARS = new HashMap<>();
    private static final ThreadLocal<int[]> NAME_DEPTH = ThreadLocal.withInitial(() -> new int[1]);

    private StrVars() {}

    @FunctionalInterface
    public interface StrVar {
        Object get(@Nullable Entity entity, @Nullable Level level);
    }

    public record Resolved(StrVar var, boolean usesPeer) {}

    public static void register(String name, StrVar var) {
        VARS.put(name, var);
    }

    public static @Nullable Resolved resolve(String name) {
        StrVar known = VARS.get(name);
        if (known != null) return new Resolved(known, false);
        boolean target = name.startsWith(TARGET_PREFIX);
        if (!target && !name.startsWith(ACTOR_PREFIX)) return null;
        StrVar base = VARS.get(name.substring(target ? TARGET_PREFIX.length() : ACTOR_PREFIX.length()));
        if (base == null) return null;
        int slot = target ? ExprPeer.TARGET : ExprPeer.ACTOR;
        return new Resolved((entity, level) -> {
            Entity bound = ExprPeer.frame()[slot];
            return base.get(bound != null ? bound : entity, level);
        }, true);
    }

    private static String itemId(@Nullable Entity entity, boolean main) {
        if (!(entity instanceof LivingEntity living)) return "";
        ItemStack stack = main ? living.getMainHandItem() : living.getOffhandItem();
        return stack.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    private static Object itemName(@Nullable Entity entity, boolean main) {
        if (!(entity instanceof LivingEntity living)) return "";
        ItemStack stack = main ? living.getMainHandItem() : living.getOffhandItem();
        return stack.isEmpty() ? "" : stack.getHoverName();
    }

    private static List<String> powerIds(@Nullable Entity entity, boolean subPowers) {
        PowerContainer container = entity == null ? null : PowerContainer.of(entity);
        if (container == null) return List.of();
        List<String> ids = new ArrayList<>();
        for (ResourceLocation id : container.allPowers()) {
            if (subPowers || !ApoliPowers.isSubPower(id)) ids.add(id.toString());
        }
        ids.sort(null);
        return ids;
    }

    public static Object powerNames(@Nullable Entity entity, @Nullable Level level) {
        PowerContainer container = entity == null ? null : PowerContainer.of(entity);
        return container == null ? "" : powerNames(container.allPowers(), true, entity);
    }

    public static Object powerNames(Iterable<ResourceLocation> powers, boolean sort, @Nullable Entity entity) {
        List<ResourceLocation> ids = new ArrayList<>();
        for (ResourceLocation id : powers) {
            Power power = ApoliPowers.get(id);
            if (power == null || power.hidden() || ApoliPowers.isSubPower(id) || ids.contains(id)) continue;
            if (power.name().isPresent() || Language.getInstance().has(Power.translationKey(id, "name"))) ids.add(id);
        }
        if (ids.isEmpty()) return "";
        if (sort) ids.sort(null);
        int[] depth = NAME_DEPTH.get();
        MutableComponent out = Component.empty();
        depth[0]++;
        try {
            for (int i = 0; i < ids.size(); i++) {
                if (i > 0) out.append(", ");
                Component name = ApoliPowers.get(ids.get(i)).displayName(ids.get(i));
                out.append(depth[0] > 1 ? name : StrFill.component(name, entity));
            }
        } finally {
            depth[0]--;
        }
        return out;
    }

    static {
        register("name", (e, l) -> e == null ? "" : e.getName());
        register("display_name", (e, l) -> e == null ? "" : e.getDisplayName());
        register("uuid", (e, l) -> e == null ? "" : e.getStringUUID());
        register("type", (e, l) -> e == null ? "" : BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString());
        register("dimension", (e, l) -> {
            Level at = e != null ? e.level() : l;
            return at == null ? "" : at.dimension().location().toString();
        });
        register("biome", (e, l) -> e == null ? "" : e.level().getBiome(e.blockPosition()).unwrapKey()
            .map(key -> key.location().toString()).orElse(""));
        register("message", (e, l) -> StringChat.message());
        register("mainhand_item", (e, l) -> itemId(e, true));
        register("offhand_item", (e, l) -> itemId(e, false));
        register("mainhand_name", (e, l) -> itemName(e, true));
        register("offhand_name", (e, l) -> itemName(e, false));
        register("powers", (e, l) -> String.join(", ", powerIds(e, false)));
        register("all_powers", (e, l) -> String.join(", ", powerIds(e, true)));
        register("power_names", StrVars::powerNames);
    }
}
