package dev.overgrown.apoli.data.message;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import dev.overgrown.apoli.data.TextComponent;
import dev.overgrown.apoli.strings.StrFill;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record DeathMessage(Component text, int arguments) {
    private static final Pattern ARGUMENT = Pattern.compile("%(?:(\\d{1,2})\\$)?s");
    private static final int VICTIM_AND_KILLER = 2;
    private static final int KILLER_WITH_WEAPON = 3;

    public static final Codec<DeathMessage> CODEC = TextComponent.CODEC.comapFlatMap(DeathMessage::read, DeathMessage::text);

    private static DataResult<DeathMessage> read(Component text) {
        int arguments = arguments(text);
        if (arguments > KILLER_WITH_WEAPON) {
            return DataResult.error(() -> "a death message has three arguments: %1$s is the entity that died, "
                + "%2$s the killer and %3$s the killer's weapon, so there is no %" + arguments + "$s");
        }
        return DataResult.success(new DeathMessage(text, arguments));
    }

    public @Nullable Component fill(Entity holder, LivingEntity victim, @Nullable Entity killer) {
        if (arguments >= VICTIM_AND_KILLER && killer == null) return null;
        ItemStack weapon = killer instanceof LivingEntity living ? living.getMainHandItem() : ItemStack.EMPTY;
        if (arguments >= KILLER_WITH_WEAPON && weapon.isEmpty()) return null;
        return format(StrFill.component(text, holder), new Object[]{
            victim.getDisplayName(),
            killer == null ? Component.empty() : killer.getDisplayName(),
            weapon.isEmpty() ? Component.empty() : weapon.getDisplayName()
        });
    }

    private static Component format(Component text, Object[] names) {
        ComponentContents contents = text.getContents();
        MutableComponent formatted;
        if (contents instanceof PlainTextContents plain && plain.text().indexOf('%') >= 0) {
            formatted = Component.translatableWithFallback(plain.text(), plain.text(), names);
        } else if (contents instanceof TranslatableContents translated && translated.getArgs().length == 0) {
            formatted = MutableComponent.create(
                new TranslatableContents(translated.getKey(), translated.getFallback(), names));
        } else {
            formatted = MutableComponent.create(contents);
        }
        formatted.setStyle(text.getStyle());
        for (Component sibling : text.getSiblings()) formatted.append(format(sibling, names));
        return formatted;
    }

    private static int arguments(Component text) {
        ComponentContents contents = text.getContents();
        int highest = 0;
        if (contents instanceof PlainTextContents plain) {
            highest = arguments(plain.text());
        } else if (contents instanceof TranslatableContents translated && translated.getArgs().length == 0
            && translated.getFallback() != null) {
            highest = arguments(translated.getFallback());
        }
        for (Component sibling : text.getSiblings()) highest = Math.max(highest, arguments(sibling));
        return highest;
    }

    private static int arguments(String format) {
        Matcher matcher = ARGUMENT.matcher(format);
        int highest = 0;
        int next = 0;
        while (matcher.find()) {
            String index = matcher.group(1);
            highest = Math.max(highest, index == null ? ++next : Integer.parseInt(index));
        }
        return highest;
    }
}
