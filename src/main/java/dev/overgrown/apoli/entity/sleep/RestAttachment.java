package dev.overgrown.apoli.entity.sleep;

import dev.overgrown.apoli.Apoli;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

public final class RestAttachment {
    private RestAttachment() {}

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
        DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Apoli.MOD_ID);

    private static final Supplier<AttachmentType<Rest>> TYPE = ATTACHMENT_TYPES.register("bedless_sleep",
        () -> AttachmentType.builder(() -> new Rest(Direction.NORTH, 0L, false)).serialize(Rest.CODEC).build());

    static void register(IEventBus modBus) {
        ATTACHMENT_TYPES.register(modBus);
    }

    static @Nullable Rest get(LivingEntity entity) {
        return entity.getExistingDataOrNull(TYPE);
    }

    static void set(LivingEntity entity, Rest rest) {
        entity.setData(TYPE, rest);
    }

    static void clear(LivingEntity entity) {
        entity.removeData(TYPE);
    }
}
