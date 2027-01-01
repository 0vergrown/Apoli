package dev.overgrown.apoli.rope;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.codec.IdCodecs;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

import static dev.overgrown.apoli.rope.RopeConstants.ROPE_WIDTH;

public record RopeLook(ResourceLocation texture, float width, boolean emissive, Optional<Float> slack) {

    public static final MapCodec<RopeLook> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        IdCodecs.ID.optionalFieldOf("texture", Apoli.id("textures/rope/rope.png")).forGetter(RopeLook::texture),
        Codec.FLOAT.optionalFieldOf("width", ROPE_WIDTH).forGetter(RopeLook::width),
        Codec.BOOL.optionalFieldOf("emissive", false).forGetter(RopeLook::emissive),
        Codec.FLOAT.optionalFieldOf("slack").forGetter(RopeLook::slack)
    ).apply(i, RopeLook::new));

    public RopeLook {
        width = Math.max(0f, width);
        slack = slack.map(value -> Math.max(0f, value));
    }

    public double drawnLength(double gap, double length) {
        return slack.isPresent() ? gap * (1 + slack.get()) : length;
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeResourceLocation(texture);
        buf.writeFloat(width);
        buf.writeBoolean(emissive);
        buf.writeFloat(slack.orElse(-1f));
    }

    public static RopeLook read(FriendlyByteBuf buf) {
        ResourceLocation texture = buf.readResourceLocation();
        float width = buf.readFloat();
        boolean emissive = buf.readBoolean();
        float slack = buf.readFloat();
        return new RopeLook(texture, width, emissive, slack < 0 ? Optional.empty() : Optional.of(slack));
    }
}
