package dev.overgrown.apoli.strings;

import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ServerChatEvent;

public final class StringChat {
    private static final ThreadLocal<String> MESSAGE = new ThreadLocal<>();

    private StringChat() {}

    public static String message() {
        String current = MESSAGE.get();
        return current == null ? "" : current;
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, ServerChatEvent.class,
            event -> MESSAGE.set(event.getRawText()));
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, ServerChatEvent.class,
            event -> MESSAGE.remove());
    }
}
