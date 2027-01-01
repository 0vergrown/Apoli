package dev.overgrown.apoli.client;

import dev.overgrown.apoli.data.TextBar;
import dev.overgrown.apoli.network.payload.TextDisplayS2C;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

@OnlyIn(Dist.CLIENT)
public final class TextOverlayRenderer {
    private TextOverlayRenderer() {}

    private static final int EDGE = 4;
    private static final int LAYOUT_TICKS = 20;
    private static final int INPUT_LINE = 14;
    private static final float ABOVE_CHAT_Z = 200.0f;
    private static final float ABOVE_OPEN_CHAT_Z = 100.0f;

    private static final class Entry {
        long place;
        TextBar bar;
        int x, y, z;
        Component text;
        int fadeIn;
        int fadeOut;
        long shownAt;
        long steadyUntil;
        FormattedCharSequence line;
        int lineWidth;
        long lineAt;
    }

    private static final List<Entry> ENTRIES = new ArrayList<>();
    private static long guiTicks;

    public static void apply(TextDisplayS2C payload) {
        int index = indexOf(payload.place());
        Entry old = index < 0 ? null : ENTRIES.get(index);
        if (payload.text().getString().isEmpty()) {
            if (old != null) ENTRIES.remove(index);
            return;
        }
        Entry entry = old;
        if (old == null || !payload.text().equals(old.text)) {
            entry = new Entry();
            entry.place = payload.place();
            entry.text = payload.text();
            entry.shownAt = guiTicks;
        }
        entry.bar = payload.bar();
        entry.x = payload.x();
        entry.y = payload.y();
        entry.fadeIn = Math.max(0, payload.fadeIn());
        entry.fadeOut = Math.max(0, payload.fadeOut());
        entry.steadyUntil = payload.stay() < 0 ? Long.MAX_VALUE : guiTicks + entry.fadeIn + payload.stay();
        if (old != null && old.z == payload.z()) {
            entry.z = payload.z();
            ENTRIES.set(index, entry);
            return;
        }
        if (old != null) ENTRIES.remove(index);
        entry.z = payload.z();
        int at = ENTRIES.size();
        while (at > 0 && ENTRIES.get(at - 1).z > entry.z) at--;
        ENTRIES.add(at, entry);
    }

    private static int indexOf(long place) {
        for (int i = 0; i < ENTRIES.size(); i++) {
            if (ENTRIES.get(i).place == place) return i;
        }
        return -1;
    }

    public static void clear() {
        ENTRIES.clear();
    }

    public static void relayout() {
        for (int i = 0; i < ENTRIES.size(); i++) ENTRIES.get(i).line = null;
    }

    public static void tick() {
        guiTicks++;
        if (ENTRIES.isEmpty()) return;
        ENTRIES.removeIf(entry -> entry.steadyUntil != Long.MAX_VALUE && guiTicks > entry.steadyUntil + entry.fadeOut);
    }

    public static void renderBehind(GuiGraphics graphics, float partialTick) {
        render(graphics, partialTick, ABOVE_CHAT_Z, Integer.MIN_VALUE, -1);
    }

    public static void render(GuiGraphics graphics, float partialTick) {
        render(graphics, partialTick, ABOVE_CHAT_Z, 0, 0);
    }

    public static void renderInFront(GuiGraphics graphics, float partialTick) {
        render(graphics, partialTick, ABOVE_CHAT_Z, 1, Integer.MAX_VALUE);
    }

    public static void renderOverOpenChat(GuiGraphics graphics) {
        if (ENTRIES.isEmpty()) return;
        graphics.enableScissor(0, 0, graphics.guiWidth(), graphics.guiHeight() - INPUT_LINE);
        render(graphics, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false), ABOVE_OPEN_CHAT_Z, 0, Integer.MAX_VALUE);
        graphics.disableScissor();
    }


    private static void render(GuiGraphics graphics, float partialTick, float depth, int lowest, int highest) {
        if (ENTRIES.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui) return;
        Font font = mc.font;
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        for (int i = 0; i < ENTRIES.size(); i++) {
            Entry entry = ENTRIES.get(i);
            if (entry.z < lowest) continue;
            if (entry.z > highest) return;
            int alpha = (int) (alphaFor(entry, partialTick) * 255.0f);
            if (alpha < 4) continue;
            draw(graphics, font, entry, 0xFFFFFF | alpha << 24, width, height, depth + i);
        }
    }

    private static float alphaFor(Entry entry, float partialTick) {
        float age = (guiTicks - entry.shownAt) + partialTick;
        if (entry.fadeIn > 0 && age < entry.fadeIn) {
            return age / entry.fadeIn;
        }
        if (entry.steadyUntil == Long.MAX_VALUE) return 1.0f;
        float sinceSteadyEnd = (guiTicks - entry.steadyUntil) + partialTick;
        if (sinceSteadyEnd <= 0) return 1.0f;
        if (entry.fadeOut <= 0) return 0.0f;
        return Mth.clamp(1.0f - (sinceSteadyEnd / entry.fadeOut), 0.0f, 1.0f);
    }

    private static void draw(GuiGraphics graphics, Font font, Entry entry, int color, int width, int height, float depth) {
        if (entry.line == null || guiTicks - entry.lineAt >= LAYOUT_TICKS) {
            entry.line = Language.getInstance().getVisualOrder(entry.text);
            entry.lineWidth = font.width(entry.line);
            entry.lineAt = guiTicks;
        }
        TextBar bar = entry.bar;
        graphics.pose().pushPose();
        if (bar == TextBar.TITLE || bar == TextBar.SUBTITLE) {
            float scale = bar == TextBar.TITLE ? 4.0f : 2.0f;
            graphics.pose().translate(width / 2.0f + entry.x, height / 2.0f + entry.y, depth);
            graphics.pose().scale(scale, scale, scale);
            graphics.drawString(font, entry.line, -entry.lineWidth / 2, bar == TextBar.TITLE ? -10 : 5, color, true);
        } else {
            graphics.pose().translate(0.0f, 0.0f, depth);
            graphics.drawString(font, entry.line, left(bar, width, entry.lineWidth) + entry.x,
                top(bar, height) + entry.y, color, true);
        }
        graphics.pose().popPose();
    }

    private static int left(TextBar bar, int width, int lineWidth) {
        return switch (bar) {
            case TOP_LEFT, LEFT, BOTTOM_LEFT -> EDGE;
            case TOP_RIGHT, RIGHT, BOTTOM_RIGHT -> width - lineWidth - EDGE;
            default -> (width - lineWidth) / 2;
        };
    }

    private static int top(TextBar bar, int height) {
        return switch (bar) {
            case TOP_LEFT, TOP_RIGHT -> EDGE;
            case TOP_CENTER -> 24;
            case ACTIONBAR -> height - 68;
            case BOTTOM_LEFT, BOTTOM_RIGHT -> height - 50;
            default -> (height - 9) / 2;
        };
    }
}
