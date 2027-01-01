package dev.overgrown.apoli.access;

import com.mojang.blaze3d.vertex.PoseStack;

public interface BodyEditFollow {

    void apoli$followBodyEdit(PoseStack poseStack);

    void apoli$beforeBodyEdit();

    void apoli$afterBodyEdit();
}
