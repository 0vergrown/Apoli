package dev.overgrown.apoli.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.overgrown.apoli.attribution.DamageShare;
import dev.overgrown.apoli.network.payload.DamagePowersS2C;
import dev.overgrown.apoli.power.PowerNames;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

@Environment(EnvType.CLIENT)
public final class DamageNumberPowers {
    private static final int SHOWN = 4;
    private static final int WAITING_LIMIT = 64;
    private static final int WAITING_TICKS = 5;
    private static final int DEALT = 0xFFD37F;
    private static final int RAISED = 0x7FE07F;
    private static final int LOWERED = 0xFF7F7F;
    private static final int MORE = 0xBFBFBF;
    private static final float SCALE = 0.6F;
    private static final float FADE_IN_TICKS = 5;
    private static final float TOWARDS_VIEWER = 0.35F;
    private static final Vector3f OFFSET = new Vector3f();

    private static final Int2ObjectMap<Waiting> WAITING = new Int2ObjectOpenHashMap<>();
    private static final Int2ObjectMap<Label> NEWEST = new Int2ObjectOpenHashMap<>();
    private static @Nullable Label current;

    private DamageNumberPowers() {}

    public record Line(Component text, Component shadow, int color) {}

    public static final class Label {
        private final List<Line> lines;
        private boolean replaced;

        private Label(List<Line> lines) {
            this.lines = lines;
        }
    }

    private record Waiting(int tick, List<Line> lines) {}

    public static void receive(DamagePowersS2C payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || !ApoliClientConfig.get().damageNumberPowers()) return;
        if (payload.fightOver()) {
            minecraft.player.displayClientMessage(summary(payload), false);
            return;
        }
        if (WAITING.size() >= WAITING_LIMIT) WAITING.clear();
        WAITING.put(payload.entityId(), new Waiting(minecraft.player.tickCount, lines(payload.shares())));
    }

    public static void begin(Entity entity) {
        Waiting waiting = WAITING.remove(entity.getId());
        Entity viewer = Minecraft.getInstance().player;
        current = waiting == null || viewer == null || Math.abs(viewer.tickCount - waiting.tick()) > WAITING_TICKS
            ? null : new Label(waiting.lines());
        Label before = NEWEST.remove(entity.getId());
        if (before != null) before.replaced = true;
        if (current == null) return;
        if (NEWEST.size() >= WAITING_LIMIT) NEWEST.clear();
        NEWEST.put(entity.getId(), current);
    }

    public static void end() {
        current = null;
    }

    public static @Nullable Label current() {
        return current;
    }

    public static void clear() {
        WAITING.clear();
        NEWEST.clear();
        current = null;
    }

    private static List<Line> lines(List<DamageShare> shares) {
        List<Line> lines = new ArrayList<>(Math.min(shares.size(), SHOWN + 1));
        boolean alone = shares.size() == 1;
        int shown = shares.size() > SHOWN ? SHOWN - 1 : shares.size();
        for (int i = 0; i < shown; i++) {
            DamageShare share = shares.get(i);
            MutableComponent text = Component.empty().append(PowerNames.of(share.power()));
            if (!share.dealt()) text.append(" " + signed(share.amount()));
            else if (!alone) text.append(" " + number(Math.abs(share.amount())));
            lines.add(line(text, share.dealt() ? DEALT : share.amount() > 0 ? RAISED : LOWERED));
        }
        if (shown < shares.size()) {
            lines.add(line(Component.translatable("apoli.damage_powers.more", shares.size() - shown), MORE));
        }
        return lines;
    }

    private static Line line(Component text, int color) {
        return new Line(text, Component.literal(text.getString()), color);
    }

    private static Component summary(DamagePowersS2C payload) {
        List<Component> parts = new ArrayList<>(payload.shares().size());
        for (DamageShare share : payload.shares()) {
            Component name = Component.empty().append(PowerNames.of(share.power()));
            Component part = share.amount() < 0 || payload.damage() <= 0
                ? Component.translatable("apoli.damage_powers.lowered", name, signed(share.amount()))
                : Component.translatable("apoli.damage_powers.share", name,
                    share.dealt() ? number(share.amount()) : signed(share.amount()),
                    number(100 * share.amount() / payload.damage(), 0));
            parts.add(part);
        }
        return Component.translatable("apoli.damage_powers.summary", number(payload.damage()),
            ComponentUtils.formatList(parts, part -> part)).withStyle(ChatFormatting.GRAY);
    }

    private static String signed(float amount) {
        return amount > 0 ? "+" + number(amount) : number(amount);
    }

    private static String number(float amount) {
        return number(amount, 1);
    }

    private static String number(float amount, int decimals) {
        if (!Float.isFinite(amount)) return Float.toString(amount);
        int kept = decimals > 0 && Math.abs(amount) < 0.1F ? 2 : decimals;
        BigDecimal rounded = new BigDecimal(amount).setScale(kept, RoundingMode.HALF_UP).stripTrailingZeros();
        return rounded.toPlainString();
    }

    public static void draw(Label label, PoseStack pose, MultiBufferSource buffer, int light, float age) {
        if (label.replaced) return;
        List<Line> lines = label.lines;
        Font font = Minecraft.getInstance().font;
        int alpha = Mth.clamp((int) (255 * Math.min(1, age / FADE_IN_TICKS)), 4, 255) << 24;
        pose.pushPose();
        float distance = pose.last().pose().getTranslation(OFFSET).length();
        if (distance > TOWARDS_VIEWER) pose.last().pose().scaleLocal(1 - TOWARDS_VIEWER / distance);
        pose.translate(-1, 10, -0.03);
        pose.scale(SCALE, SCALE, 1);
        for (int i = 0; i < lines.size(); i++) {
            Line line = lines.get(i);
            float x = 0.5F - font.width(line.text()) / 2F;
            float y = i * font.lineHeight;
            font.drawInBatch(line.text(), x, y, alpha | line.color(), false,
                pose.last().pose(), buffer, Font.DisplayMode.NORMAL, 0, light);
            pose.translate(1, 1, 0.03);
            font.drawInBatch(line.shadow(), x, y, alpha | (line.color() & 0xFCFCFC) >> 2, false,
                pose.last().pose(), buffer, Font.DisplayMode.NORMAL, 0, light);
            pose.translate(-1, -1, -0.03);
        }
        pose.popPose();
    }
}
