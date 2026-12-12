package dev.overgrown.apoli.client.gui;

import dev.overgrown.apoli.data.Expression;
import dev.overgrown.apoli.gui.GuiMenu;
import dev.overgrown.apoli.gui.GuiTokens;
import dev.overgrown.apoli.power.PowerResources;
import dev.overgrown.apoli.strings.client.ClientGuiStrings;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@OnlyIn(Dist.CLIENT)
public final class GuiText {
    private static final Map<String, Optional<Expression>> PARSED = new HashMap<>();

    private GuiText() {}

    public static Component resolve(Component text, GuiScreen screen) {
        return resolve(text, screen, Double.NaN);
    }

    public static Component resolve(Component text, GuiScreen screen, double own) {
        return tokens(ClientGuiStrings.substitute(text, screen.getMenu().containerId), screen, own);
    }

    private static Component tokens(Component text, GuiScreen screen, double own) {
        if (!GuiTokens.any(text.getString())) return text;
        MutableComponent out = Component.empty();
        text.visit((style, chunk) -> {
            String shown = GuiTokens.replace(chunk, token -> value(token, screen, own));
            out.append(Component.literal(shown).withStyle(style));
            return Optional.empty();
        }, Style.EMPTY);
        return out;
    }

    @Nullable
    private static String value(String token, GuiScreen screen, double own) {
        GuiMenu menu = screen.getMenu();
        if (token.equals(GuiTokens.PLAYER)) return menu.player().getName().getString();
        if (token.equals(GuiTokens.SLIDER)) return Double.isNaN(own) ? null : PowerResources.format(own);
        if (GuiTokens.named(token, GuiTokens.SLIDER_PREFIX)) {
            double value = screen.sliderValue(token.substring(GuiTokens.SLIDER_PREFIX.length()));
            return Double.isNaN(value) ? null : PowerResources.format(value);
        }
        if (GuiTokens.named(token, GuiTokens.TEXT_PREFIX)) {
            return menu.text(token.substring(GuiTokens.TEXT_PREFIX.length())).orElse(null);
        }
        Optional<Expression> expression = PARSED.computeIfAbsent(token, GuiText::parse);
        return expression.isPresent() ? PowerResources.format(menu.value(expression.get())) : null;
    }

    private static Optional<Expression> parse(String token) {
        try {
            return Optional.of(Expression.of(token));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
