package dev.overgrown.apoli.gui;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

public enum GuiTextAlign implements StringRepresentable {
    LEFT("left"),
    CENTER("center"),
    RIGHT("right");

    public static final Codec<GuiTextAlign> CODEC = StringRepresentable.fromEnum(GuiTextAlign::values);

    private final String name;

    GuiTextAlign(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
