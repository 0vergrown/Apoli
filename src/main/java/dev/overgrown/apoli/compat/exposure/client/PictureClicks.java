package dev.overgrown.apoli.compat.exposure.client;

import dev.overgrown.apoli.compat.exposure.PictureClickPower;
import dev.overgrown.apoli.compat.exposure.PictureLens;
import dev.overgrown.apoli.compat.exposure.Pictures;
import dev.overgrown.apoli.compat.exposure.mixin.PhotographScreenAccessor;
import dev.overgrown.apoli.network.payload.PictureClickC2S;
import dev.overgrown.apoli.network.payload.PictureUnchangedC2S;
import dev.overgrown.apoli.power.PowerLookup;
import io.github.mortuusars.exposure.client.gui.screen.PhotographScreen;
import io.github.mortuusars.exposure.world.camera.frame.Frame;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

public final class PictureClicks {
    // The picture inside of the photograph's paper.
    private static final double BORDER = 0.0625;
    private static final double INSIDE = 0.875;
    private static final double PAPER_HEIGHT = 0.8;
    private static final double MOVED = 3.0;
    private static final int OUTLINE = 0xFFFFFFFF;

    private static int pressed = -1;
    private static double pressX;
    private static double pressY;

    private PictureClicks() {}

    public static void init() {
        ScreenEvents.AFTER_INIT.register((minecraft, opened, width, height) -> {
            if (!(opened instanceof PhotographScreen screen)) return;
            ScreenMouseEvents.beforeMouseClick(screen).register((shown, x, y, button) -> press(screen, x, y, button));
            ScreenMouseEvents.beforeMouseRelease(screen).register((shown, x, y, button) -> release(screen, x, y, button));
            ScreenEvents.afterRender(screen).register((shown, graphics, x, y, delta) -> render(screen, graphics, x, y));
        });
    }

    private record Area(double left, double top, double size) {
        static Area of(PhotographScreen screen) {
            PhotographScreenAccessor shown = (PhotographScreenAccessor) screen;
            double scale = shown.apoli$zoom().get() * screen.height * PAPER_HEIGHT;
            return new Area(shown.apoli$x() + screen.width / 2.0 + scale * (BORDER - 0.5),
                shown.apoli$y() + screen.height / 2.0 + scale * (BORDER - 0.5), scale * INSIDE);
        }

        double x(double mouse) {
            return (mouse - left) / size;
        }

        double y(double mouse) {
            return (mouse - top) / size;
        }
    }

    private static @Nullable Frame frame(PhotographScreen screen) {
        return Pictures.frame(screen.getCurrentPhotograph().getItemStack());
    }

    private static void press(PhotographScreen screen, double x, double y, int button) {
        pressed = screen.getChildAt(x, y).isEmpty() ? button : -1;
        pressX = x;
        pressY = y;
    }

    private static void release(PhotographScreen screen, double x, double y, int button) {
        boolean clicked = pressed == button && Math.abs(x - pressX) <= MOVED && Math.abs(y - pressY) <= MOVED;
        pressed = -1;
        Minecraft minecraft = Minecraft.getInstance();
        if (!clicked || !PictureClickPower.Button.known(button)
            || !PowerLookup.holdsType(minecraft.player, PictureClickPower.CANONICAL)) return;
        Frame frame = frame(screen);
        if (frame == null || PictureLens.of(frame) == null) return;
        Area area = Area.of(screen);
        double pictureX = area.x(pressX);
        double pictureY = area.y(pressY);
        if (pictureX < 0.0 || pictureX > 1.0 || pictureY < 0.0 || pictureY > 1.0) return;
        frame.identifier().getId().ifPresent(id -> send(new PictureClickC2S(id, (float) pictureX, (float) pictureY, button)));
    }

    private static void send(PictureClickC2S click) {
        if (click.picture().length() > PictureClickC2S.MAX_LENGTH) return;
        if (!ClientPlayNetworking.canSend(PictureClickC2S.CHANNEL)) return;
        FriendlyByteBuf buf = PacketByteBufs.create();
        click.write(buf);
        ClientPlayNetworking.send(PictureClickC2S.CHANNEL, buf);
    }

    static boolean sendUnchanged(String id) {
        if (id.length() > PictureClickC2S.MAX_LENGTH) return false;
        if (!ClientPlayNetworking.canSend(PictureUnchangedC2S.CHANNEL)) return false;
        FriendlyByteBuf buf = PacketByteBufs.create();
        new PictureUnchangedC2S(id).write(buf);
        ClientPlayNetworking.send(PictureUnchangedC2S.CHANNEL, buf);
        return true;
    }

    private static void render(PhotographScreen screen, GuiGraphics graphics, int mouseX, int mouseY) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!PowerLookup.holdsType(minecraft.player, PictureClickPower.CANONICAL)) return;
        Frame frame = frame(screen);
        if (frame == null) return;
        Area area = Area.of(screen);
        for (PictureLens.Subject subject : PictureClickPower.outlined(minecraft.player, frame)) {
            if (!subject.contains(area.x(mouseX), area.y(mouseY))) continue;
            int left = Mth.floor(area.left() + subject.left() * area.size());
            int top = Mth.floor(area.top() + subject.top() * area.size());
            int right = Mth.ceil(area.left() + subject.right() * area.size());
            int bottom = Mth.ceil(area.top() + subject.bottom() * area.size());
            graphics.pose().pushPose();
            graphics.pose().translate(0.0F, 0.0F, 200.0F);
            graphics.renderOutline(left, top, right - left, bottom - top, OUTLINE);
            graphics.pose().popPose();
            return;
        }
    }
}
