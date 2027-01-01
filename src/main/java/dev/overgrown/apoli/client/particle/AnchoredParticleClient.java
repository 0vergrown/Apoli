package dev.overgrown.apoli.client.particle;

import dev.overgrown.apoli.client.render.ModelPartAnimator;
import dev.overgrown.apoli.compat.replay.ReplayProgress;
import dev.overgrown.apoli.data.BodyPart;
import dev.overgrown.apoli.data.BodyParts;
import dev.overgrown.apoli.data.ModelPartAnchor;
import dev.overgrown.apoli.data.ParticlePlacement;
import dev.overgrown.apoli.data.Space;
import dev.overgrown.apoli.data.Vector;
import dev.overgrown.apoli.network.payload.AnchoredParticlesS2C;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Optional;

@OnlyIn(Dist.CLIENT)
public final class AnchoredParticleClient {
    private static final int MAX_PENDING = 256;
    private static final ArrayDeque<AnchoredParticlesS2C> PENDING = new ArrayDeque<>();
    private static int undrawn;

    private AnchoredParticleClient() {}

    public static void enqueue(AnchoredParticlesS2C payload) {
        if (ReplayProgress.rushing()) return;
        if (PENDING.size() >= MAX_PENDING) PENDING.pollFirst();
        PENDING.addLast(payload);
    }

    public static void forget() {
        PENDING.clear();
    }

    public static void tickUndrawn() {
        if (++undrawn > 1) spawnPending();
    }

    public static void beginFrame() {
        undrawn = 0;
        spawnPending();
    }

    private static void spawnPending() {
        RenderedPoses.nextFrame();
        if (PENDING.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            PENDING.clear();
            RenderedPoses.clear();
            return;
        }
        AnchoredParticlesS2C payload;
        while ((payload = PENDING.pollFirst()) != null) {
            spawn(level, payload);
        }
    }

    private static void spawn(ClientLevel level, AnchoredParticlesS2C payload) {
        Entity entity = level.getEntity(payload.entityId());
        if (entity == null) return;
        float partialTick = ModelPartAnimator.partialTick(entity);
        BodyPart part = BodyParts.lookupOrCustom(payload.part());
        Optional<Space> space = payload.spaceValue();
        Vec3 base = entity.getPosition(partialTick);
        ModelPartAnchor.Frame frame = RenderedPoses.frameOf(entity, part, base, partialTick);
        Vec3 origin = ParticlePlacement.origin(base, entity, frame, space,
            payload.offsetX(), payload.offsetY(), payload.offsetZ());
        Vec3 velocity = ParticlePlacement.velocity(entity, frame, space,
            new Vec3(payload.velocityX(), payload.velocityY(), payload.velocityZ()));
        ParticlePlacement.spawn(level, level.random, payload.particle(), payload.force(), origin, velocity,
            payload.count(), new Vector(payload.spreadX(), payload.spreadY(), payload.spreadZ()), payload.speed(),
            entity, frame, space);
    }
}
