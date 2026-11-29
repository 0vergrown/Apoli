package dev.overgrown.apoli.gui;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

public record GuiOpenData(ResourceLocation power, double[] sliders, double[] values, String[] texts) {
    private static final int MAX_SLIDERS = 256;
    private static final int MAX_VALUES = 8192;

    public static final StreamCodec<RegistryFriendlyByteBuf, GuiOpenData> STREAM_CODEC = StreamCodec.of(
        (buf, data) -> data.write(buf),
        GuiOpenData::read);

    public void write(FriendlyByteBuf buf) {
        buf.writeResourceLocation(power);
        writeDoubles(buf, sliders);
        writeDoubles(buf, values);
        buf.writeVarInt(texts.length);
        for (String text : texts) buf.writeUtf(text);
    }

    public static GuiOpenData read(FriendlyByteBuf buf) {
        ResourceLocation power = buf.readResourceLocation();
        double[] sliders = readDoubles(buf, MAX_SLIDERS);
        double[] values = readDoubles(buf, MAX_VALUES);
        String[] texts = new String[Math.min(buf.readVarInt(), MAX_VALUES)];
        for (int k = 0; k < texts.length; k++) texts[k] = buf.readUtf();
        return new GuiOpenData(power, sliders, values, texts);
    }

    private static void writeDoubles(FriendlyByteBuf buf, double[] values) {
        buf.writeVarInt(values.length);
        for (double value : values) buf.writeDouble(value);
    }

    private static double[] readDoubles(FriendlyByteBuf buf, int limit) {
        double[] values = new double[Math.min(buf.readVarInt(), limit)];
        for (int k = 0; k < values.length; k++) values[k] = buf.readDouble();
        return values;
    }
}
