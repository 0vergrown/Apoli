package dev.overgrown.apoli.gui;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

public enum GuiSpace implements StringRepresentable {
    PANEL("panel"),
    SCREEN("screen");

    public static final Codec<GuiSpace> CODEC = StringRepresentable.fromEnum(GuiSpace::values);

    private final String name;

    GuiSpace(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
