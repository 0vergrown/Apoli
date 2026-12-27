package dev.overgrown.apoli.strings;

import java.util.Map;
import java.util.function.BooleanSupplier;

public final class StringChat {
    private record Typed(String message, Map<String, Object> arguments) {}

    private static final Typed NOTHING = new Typed("", Map.of());
    private static final ThreadLocal<Typed> CURRENT = new ThreadLocal<>();

    private StringChat() {}

    public static String message() {
        return current().message();
    }

    public static Object argument(String name) {
        return current().arguments().getOrDefault(name, "");
    }

    public static boolean with(String message, BooleanSupplier handler) {
        return with(message, Map.of(), handler);
    }

    public static boolean with(String message, Map<String, Object> arguments, BooleanSupplier handler) {
        Typed previous = CURRENT.get();
        CURRENT.set(new Typed(message, arguments));
        try {
            return handler.getAsBoolean();
        } finally {
            if (previous == null) CURRENT.remove();
            else CURRENT.set(previous);
        }
    }

    private static Typed current() {
        Typed current = CURRENT.get();
        return current == null ? NOTHING : current;
    }
}
