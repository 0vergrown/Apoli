package dev.overgrown.apoli.entity.sleep;

import dev.overgrown.apoli.Apoli;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

public final class RestAttachment {
    private RestAttachment() {}

    private static final AttachmentType<Rest> TYPE = AttachmentRegistry.<Rest>builder()
        .persistent(Rest.CODEC)
        .buildAndRegister(Apoli.id("bedless_sleep"));

    static void init() {}

    static @Nullable Rest get(LivingEntity entity) {
        return entity.getAttached(TYPE);
    }

    static void set(LivingEntity entity, Rest rest) {
        entity.setAttached(TYPE, rest);
    }

    static void clear(LivingEntity entity) {
        if (entity.hasAttached(TYPE)) entity.removeAttached(TYPE);
    }
}
