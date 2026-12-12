package dev.overgrown.apoli.data.expr;

public final class ScreenMetrics {
    private ScreenMetrics() {}

    public interface Source {
        boolean available();

        double guiScale();

        double guiWidth();

        double guiHeight();

        double windowWidth();

        double windowHeight();
    }

    private static Source source;

    public static void setSource(Source source) {
        ScreenMetrics.source = source;
    }

    static double guiScale() {
        Source current = source;
        return current != null && current.available() ? current.guiScale() : 1.0;
    }

    static double guiWidth() {
        Source current = source;
        return current != null && current.available() ? current.guiWidth() : 0.0;
    }

    static double guiHeight() {
        Source current = source;
        return current != null && current.available() ? current.guiHeight() : 0.0;
    }

    static double windowWidth() {
        Source current = source;
        return current != null && current.available() ? current.windowWidth() : 0.0;
    }

    static double windowHeight() {
        Source current = source;
        return current != null && current.available() ? current.windowHeight() : 0.0;
    }
}
