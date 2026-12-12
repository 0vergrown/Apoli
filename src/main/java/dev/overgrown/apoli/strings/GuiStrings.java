package dev.overgrown.apoli.strings;

import dev.overgrown.apoli.ApoliNetwork;
import dev.overgrown.apoli.gui.GuiElement;
import dev.overgrown.apoli.gui.GuiLayout;
import dev.overgrown.apoli.gui.GuiMenu;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

public final class GuiStrings {
    private static final String[] NONE = new String[0];
    private static final Map<GuiLayout, String[]> SOURCES = new WeakHashMap<>();
    private static final Map<GuiMenu, Map<String, Component>> SENT = new WeakHashMap<>();

    private GuiStrings() {}

    public static void tick(GuiMenu menu, ServerPlayer owner) {
        String[] sources = SOURCES.computeIfAbsent(menu.layout(), GuiStrings::collect);
        if (sources.length == 0 || !ServerPlayNetworking.canSend(owner, GuiStringsPayload.CHANNEL)) return;
        Map<String, Component> sent = SENT.computeIfAbsent(menu, k -> new HashMap<>());
        Map<String, Component> changed = null;
        for (String source : sources) {
            StringExpression expression = StringExpression.cachedExpression(source);
            Component value = expression == null ? Component.literal("${" + source + "}") : expression.evalComponent(owner);
            if (value.equals(sent.get(source))) continue;
            sent.put(source, value);
            if (changed == null) changed = new HashMap<>();
            changed.put(source, value);
        }
        if (changed != null) ApoliNetwork.sendGuiStrings(owner, new GuiStringsPayload(menu.containerId, changed));
    }

    private static String[] collect(GuiLayout layout) {
        Set<String> found = new LinkedHashSet<>();
        for (GuiElement element : layout.elements()) {
            element.texts(text -> StrInterp.sources(text, found::add));
            for (Component line : element.placement().tooltip()) StrInterp.sources(line, found::add);
            if (element instanceof GuiElement.TextBox box) box.hint().ifPresent(hint -> StrInterp.sources(hint, found::add));
        }
        return found.isEmpty() ? NONE : found.toArray(NONE);
    }
}
