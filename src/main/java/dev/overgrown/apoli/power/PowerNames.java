package dev.overgrown.apoli.power;

import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.Locale;

public final class PowerNames {
    private PowerNames() {}

    public static Component of(ResourceLocation powerId) {
        ResourceLocation id = powerId;
        for (int depth = 0; id != null && depth < 8; depth++) {
            Power power = ApoliPowers.get(id);
            if (power != null && isNamed(id, power)) return power.displayName(id);
            ResourceLocation parent = ApoliPowers.parentOf(id);
            if (parent == null) break;
            id = parent;
        }
        return Component.literal(readable(id.getPath()));
    }

    private static boolean isNamed(ResourceLocation id, Power power) {
        return power.name().isPresent() || Language.getInstance().has(Power.translationKey(id, "name"));
    }

    private static String readable(String path) {
        StringBuilder out = new StringBuilder(path.length());
        for (String word : path.substring(path.lastIndexOf('/') + 1).split("_")) {
            if (word.isEmpty()) continue;
            if (!out.isEmpty()) out.append(' ');
            out.append(word.substring(0, 1).toUpperCase(Locale.ROOT)).append(word, 1, word.length());
        }
        return out.isEmpty() ? path : out.toString();
    }
}
