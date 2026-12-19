package dev.overgrown.apoli.strings.client;

import dev.overgrown.apoli.strings.StrInterp;
import dev.overgrown.apoli.strings.StringExpression;
import dev.overgrown.apoli.strings.Strs;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

@Environment(EnvType.CLIENT)
public final class ViewerStrings {
    private static final int MEMO_LIMIT = 256;
    private static final Map<Component, Component> MEMO = new IdentityHashMap<>();
    private static boolean filling;

    private ViewerStrings() {}

    public static Component fill(Component text) {
        if (text == null || filling) return text;
        Minecraft mc = Minecraft.getInstance();
        if (!mc.isSameThread() || !StrInterp.hasTemplate(text)) return text;
        Component hit = MEMO.get(text);
        if (hit != null) return hit;
        LocalPlayer player = mc.player;
        Component out;
        filling = true;
        try {
            out = StringExpression.interpolate(text, player, player == null ? null : player.level());
        } finally {
            filling = false;
        }
        if (MEMO.size() >= MEMO_LIMIT) MEMO.clear();
        MEMO.put(text, out);
        return out;
    }

    public static @Nullable Component value(String source) {
        if (filling) return null;
        StringExpression parsed = StringExpression.cachedExpression(source);
        if (parsed == null) return null;
        LocalPlayer player = Minecraft.getInstance().player;
        filling = true;
        try {
            return Strs.component(parsed.eval(player, player == null ? null : player.level()));
        } finally {
            filling = false;
        }
    }

    public static void clear() {
        MEMO.clear();
    }

    public static List<Component> fill(List<Component> texts) {
        List<Component> out = null;
        for (int i = 0; i < texts.size(); i++) {
            Component filled = fill(texts.get(i));
            if (filled == texts.get(i)) continue;
            if (out == null) out = new ArrayList<>(texts);
            out.set(i, filled);
        }
        return out == null ? texts : out;
    }
}
