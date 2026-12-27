package dev.overgrown.apoli.action.builtin.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.alias.AliasingMapCodec;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.Expression;
import dev.overgrown.apoli.data.SoundSpec;
import dev.overgrown.apoli.sound.SoundVariants;
import dev.overgrown.apoli.sound.Sounds;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class PlaySoundAction implements ActionType<EntityCtx, PlaySoundAction.Cfg> {
    public enum Category implements StringRepresentable {
        MASTER("master", SoundSource.MASTER),
        MUSIC("music", SoundSource.MUSIC),
        RECORD("record", SoundSource.RECORDS),
        WEATHER("weather", SoundSource.WEATHER),
        BLOCK("block", SoundSource.BLOCKS),
        HOSTILE("hostile", SoundSource.HOSTILE),
        NEUTRAL("neutral", SoundSource.NEUTRAL),
        PLAYERS("players", SoundSource.PLAYERS),
        AMBIENT("ambient", SoundSource.AMBIENT),
        VOICE("voice", SoundSource.VOICE);

        public static final Codec<Category> CODEC = StringRepresentable.fromEnum(Category::values);
        private final String name;
        private final SoundSource vanilla;
        Category(String n, SoundSource v) {
            this.name = n; this.vanilla = v;
        }

        @Override
        public String getSerializedName() {
            return name;
        }

        public SoundSource vanilla() {
            return vanilla;
        }
    }

    public record Cfg(List<SoundSpec> sounds, Optional<Category> category, Expression volume, Expression pitch,
                      boolean followEntity, Optional<Boolean> global, boolean internal, Optional<Expression> index) {
        public boolean isGlobal() {
            return global.orElse(followEntity);
        }
    }

    @Override
    public MapCodec<Cfg> codec() {
        return AliasingMapCodec.wrap(RecordCodecBuilder.<Cfg>mapCodec(i -> i.group(
            SoundSpec.LIST_OR_SINGLE.fieldOf("sound").forGetter(Cfg::sounds),
            LoggedOptionalField.of("category", Category.CODEC).forGetter(Cfg::category),
            LoggedOptionalField.of("volume", Expression.FLOAT_OR_EXPR, Expression.constant(1.0)).forGetter(Cfg::volume),
            LoggedOptionalField.of("pitch", Expression.FLOAT_OR_EXPR, Expression.constant(1.0)).forGetter(Cfg::pitch),
            Codec.BOOL.optionalFieldOf("follow_entity", false).forGetter(Cfg::followEntity),
            Codec.BOOL.optionalFieldOf("global").forGetter(Cfg::global),
            Codec.BOOL.optionalFieldOf("internal", false).forGetter(Cfg::internal),
            LoggedOptionalField.of("index", Expression.INT_OR_EXPR).forGetter(Cfg::index)
        ).apply(i, Cfg::new)), Map.of("sounds", "sound"));
    }

    @Override
    public void run(Cfg cfg, EntityCtx ctx) {
        Entity e = ctx.raw();
        Player except = cfg.internal && e instanceof Player player ? player : null;
        List<SoundSpec> sounds = cfg.sounds;
        for (int i = 0; i < sounds.size(); i++) play(cfg, sounds.get(i), ctx, e, except);
    }

    private static void play(Cfg cfg, SoundSpec spec, EntityCtx ctx, Entity e, @Nullable Player except) {
        ResourceLocation sound = spec.sound();
        int index = spec.indexOr(cfg.index, e);
        SoundEvent event;
        if (cfg.isGlobal()) {
            event = SoundEvent.createFixedRangeEvent(index >= 0 ? SoundVariants.encode(sound, index) : sound, Float.MAX_VALUE);
        } else {
            event = index >= 0 ? Sounds.variant(sound, index) : Sounds.event(sound);
        }

        Optional<Category> category = spec.category().isPresent() ? spec.category() : cfg.category;
        SoundSource source = category.isPresent() ? category.get().vanilla() : e.getSoundSource();
        float volume = spec.volumeOr(cfg.volume, e);
        float pitch = spec.pitchOr(cfg.pitch, e);

        if (cfg.followEntity) {
            ctx.level().playSound(except, e, event, source, volume, pitch);
        } else {
            ctx.level().playSound(except, e.getX(), e.getY(), e.getZ(), event, source, volume, pitch);
        }
    }
}
