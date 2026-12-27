package dev.overgrown.apoli.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.data.IconData;
import dev.overgrown.apoli.network.payload.ShowToastS2C;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.List;

@OnlyIn(Dist.CLIENT)
public final class PowerToast implements Toast {
    private static final int TEXTURE_WIDTH = 160;
    private static final int TEXTURE_HEIGHT = 32;
    private static final int HALF = TEXTURE_HEIGHT / 2;
    private static final int LINE_HEIGHT = 12;
    private static final int MAX_LINES = 12;
    private static final int RIGHT_MARGIN = 5;
    private static final int TITLE_COLOR = 0xFFFFFF00;
    private static final int DESCRIPTION_COLOR = 0xFFFFFFFF;

    private final List<FormattedCharSequence> title;
    private final List<FormattedCharSequence> description;
    private final IconData icon;
    private final int textX;
    private final int height;
    private final long displayTime;
    private final ResourceLocation texture;
    private final boolean sprite;

    private PowerToast(ShowToastS2C payload) {
        Font font = Minecraft.getInstance().font;
        this.icon = payload.icon();
        this.textX = icon.isEmpty() ? 8 : 30;
        int textWidth = width() - textX - RIGHT_MARGIN;
        this.title = first(font.split(payload.title(), textWidth), MAX_LINES);
        this.description = first(font.split(payload.description(), textWidth), MAX_LINES - title.size());
        this.height = 8 + Math.max(2, title.size() + description.size()) * LINE_HEIGHT;
        this.displayTime = payload.duration() * 50L;
        ResourceLocation wanted = payload.texture();
        boolean file = TextureFallbacks.exists(wanted);
        this.sprite = !file;
        this.texture = file || isSprite(wanted) ? wanted : fallback(wanted);
    }

    public static void show(ShowToastS2C payload) {
        Minecraft.getInstance().getToasts().addToast(new PowerToast(payload));
    }

    private static List<FormattedCharSequence> first(List<FormattedCharSequence> lines, int count) {
        return lines.size() <= count ? lines : lines.subList(0, count);
    }

    private static boolean isSprite(ResourceLocation id) {
        return !Minecraft.getInstance().getGuiSprites().getSprite(id).contents().name()
            .equals(MissingTextureAtlasSprite.getLocation());
    }

    private static ResourceLocation fallback(ResourceLocation wanted) {
        Apoli.LOGGER.warn("[Apoli] No toast texture or GUI sprite {}, using {}", wanted, ShowToastS2C.DEFAULT_TEXTURE);
        return ShowToastS2C.DEFAULT_TEXTURE;
    }

    @Override
    public int height() {
        return height;
    }

    @Override
    public Visibility render(GuiGraphics graphics, ToastComponent toasts, long shownFor) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        renderRow(graphics, 0, 0, HALF);
        for (int y = HALF; y < height - HALF; y += HALF) {
            renderRow(graphics, HALF / 2, y, Math.min(HALF, height - HALF - y));
        }
        renderRow(graphics, HALF, height - HALF, HALF);

        Font font = toasts.getMinecraft().font;
        int lines = title.size() + description.size();
        for (int i = 0; i < lines; i++) {
            boolean inTitle = i < title.size();
            int y = lines == 1 ? 12 : i == 0 ? 7 : 6 + i * LINE_HEIGHT;
            graphics.drawString(font, inTitle ? title.get(i) : description.get(i - title.size()), textX, y,
                inTitle ? TITLE_COLOR : DESCRIPTION_COLOR, false);
        }
        if (!icon.isEmpty()) IconRenderer.renderFake(graphics, icon, 8, 8);
        return shownFor >= displayTime * toasts.getNotificationDisplayTimeMultiplier() ? Visibility.HIDE : Visibility.SHOW;
    }

    private void renderRow(GuiGraphics graphics, int v, int y, int rows) {
        if (sprite) {
            graphics.blitSprite(texture, TEXTURE_WIDTH, TEXTURE_HEIGHT, 0, v, 0, y, TEXTURE_WIDTH, rows);
        } else {
            graphics.blit(texture, 0, y, 0.0F, v, TEXTURE_WIDTH, rows, TEXTURE_WIDTH, TEXTURE_HEIGHT);
        }
    }
}
