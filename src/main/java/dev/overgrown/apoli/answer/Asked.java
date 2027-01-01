package dev.overgrown.apoli.answer;

import net.minecraft.resources.ResourceLocation;

import java.util.List;

public record Asked(List<Question> questions, List<ResourceLocation> powers, List<String> tags) {
    public static final Asked NONE = new Asked(List.of(), List.of(), List.of());
}
