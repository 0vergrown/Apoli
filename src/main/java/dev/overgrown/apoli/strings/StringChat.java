package dev.overgrown.apoli.strings;

import java.util.function.BooleanSupplier;

public final class StringChat {
    private static final ThreadLocal<String> MESSAGE = new ThreadLocal<>();

    private StringChat() {}

    public static String message() {
        String current = MESSAGE.get();
        return current == null ? "" : current;
    }

    public static boolean with(String message, BooleanSupplier handler) {
        String previous = MESSAGE.get();
        MESSAGE.set(message);
        try {
            return handler.getAsBoolean();
        } finally {
            if (previous == null) MESSAGE.remove();
            else MESSAGE.set(previous);
        }
    }
}
