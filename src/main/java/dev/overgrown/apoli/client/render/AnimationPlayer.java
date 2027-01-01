package dev.overgrown.apoli.client.render;

import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.client.model.BedrockAnimation;
import dev.overgrown.apoli.client.model.CustomModel;
import dev.overgrown.apoli.data.ModelAnimation;
import dev.overgrown.apoli.power.builtin.CustomModelRenderPower.GeometryRender;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class AnimationPlayer {

    private static final float DEG_TO_RAD = (float) (Math.PI / 180.0);
    private static final String ROOT_BONE = "root";
    private static final ThreadLocal<float[]> SCRATCH = ThreadLocal.withInitial(() -> new float[3]);
    private static final ThreadLocal<AnimationPose> POSE = ThreadLocal.withInitial(AnimationPose::new);
    private static final ThreadLocal<AnimationPose> LAYERS = ThreadLocal.withInitial(AnimationPose::new);
    private static final ThreadLocal<List<ModelPart>> PARTS = ThreadLocal.withInitial(() -> new ArrayList<>(2));
    private static final Map<ResourceLocation, Set<String>> WARNED = new HashMap<>();

    private AnimationPlayer() {}

    public static void clearWarnings() {
        WARNED.clear();
    }

    static float partialTick() {
        return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
    }

    public static void apply(Entity entity, GeometryRender render, CustomModel model, float partialTick) {
        apply(entity, track(entity, render), model, partialTick);
    }

    public static void apply(Entity entity, @Nullable AnimationPlayback.Track first, CustomModel model, float partialTick) {
        if (first == null) return;
        if (first.next() != null) {
            apply(model, layers(entity, first, partialTick));
        } else if (first.advance(entity, partialTick)) {
            if (first.shownClip() != null) {
                apply(model, first.shownClip(), first.shownTime(), entity);
            } else {
                apply(model, shown(entity, first));
            }
        }
    }

    public static void apply(HumanoidModel<?> model, Entity entity, ModelAnimation animations,
                             ResourceLocation slot, float partialTick) {
        AnimationPlayback.Track first = AnimationPlayback.resolve(entity, slot, animations);
        if (first == null) return;
        if (first.next() != null) {
            apply(model, layers(entity, first, partialTick));
        } else if (first.advance(entity, partialTick)) {
            apply(model, shown(entity, first));
        }
    }

    private static AnimationPose shown(Entity entity, AnimationPlayback.Track track) {
        AnimationPose pose = POSE.get();
        track.show(pose, entity);
        return pose;
    }

    private static AnimationPose layers(Entity entity, AnimationPlayback.Track first, float partialTick) {
        AnimationPose layers = LAYERS.get();
        layers.clear();
        for (AnimationPlayback.Track track = first; track != null; track = track.next()) {
            if (track.advance(entity, partialTick)) layers.layer(shown(entity, track), track.additive());
        }
        return layers;
    }

    public static void apply(CustomModel model, BedrockAnimation animation, float time, @Nullable Entity subject) {
        BedrockAnimation.Bone[] bones = animation.bones();
        float[] scratch = SCRATCH.get();
        for (int i = 0; i < bones.length; i++) {
            BedrockAnimation.Bone bone = bones[i];
            CustomModel.Bone[] bound = model.bones(bone.name);
            if (bound.length == 0) continue;
            if (bone.position != null) {
                bone.position.sample(time, subject, scratch, 0);
                for (int j = 0; j < bound.length; j++) {
                    move(bound[j].part, scratch, 0);
                }
            }
            if (bone.rotation != null) {
                bone.rotation.sample(time, subject, scratch, 0);
                for (int j = 0; j < bound.length; j++) {
                    turn(bound[j].part, scratch, 0);
                }
            }
            if (bone.scale != null) {
                bone.scale.sample(time, subject, scratch, 0);
                for (int j = 0; j < bound.length; j++) {
                    stretch(bound[j].part, scratch, 0);
                }
            }
        }
    }

    @Nullable
    public static AnimationPlayback.Track track(Entity entity, GeometryRender render) {
        if (render.animations().isEmpty()) return null;
        ModelAnimation animations = render.animations().get();
        AnimationPlayback.Track track = AnimationPlayback.resolve(entity, render.model(), animations);
        if (track == null && !animations.hasTriggers() && warnOnce(render.model(), "")) {
            Apoli.LOGGER.warn("[Apoli] None of the animation entries for the custom model '{}' passed, so it rests in its bind pose "
                + "until one does. If one of them should always play, give the last entry no condition.", render.model());
        }
        return track;
    }

    @Nullable
    public static BedrockAnimation animation(ModelAnimation.Entry entry) {
        BedrockAnimation animation = AnimationManager.get(entry.animation(), entry.name().orElse(null));
        if (animation != null && animation.length() <= 0.0F) {
            String still = entry.name().orElse("");
            if (warnOnce(entry.animation(), "static:" + still)) {
                Apoli.LOGGER.warn("[Apoli] The animation '{}'{} holds a single pose and never moves — every channel is one value with no timecode, "
                    + "and the file declares no 'animation_length'. Apoli is applying that pose. If you meant it to move, the clip needs keyframes at "
                    + "more than one time in Blockbench.",
                    entry.animation(), still.isEmpty() ? "" : " ('" + still + "')");
            }
        }
        return animation;
    }

    static void warnFinished(ModelAnimation.Entry entry) {
        String clip = entry.name().orElse("");
        if (!warnOnce(entry.animation(), clip)) return;
        Apoli.LOGGER.warn("[Apoli] The animation '{}'{} has finished and does not loop, so the model rests in its bind pose "
            + "while its entry stays chosen. It plays again the next time the entry is chosen after its condition stops passing. "
            + "Blockbench writes no loop flag for a 'Play Once' animation, so set the clip to Loop, or put \"loop\": true or "
            + "\"loop\": \"hold_on_last_frame\" on the animations entry.",
            entry.animation(), clip.isEmpty() ? "" : " ('" + clip + "')");
    }

    private static boolean warnOnce(ResourceLocation id, String detail) {
        return WARNED.computeIfAbsent(id, key -> new HashSet<>(2)).add(detail);
    }

    private static void apply(CustomModel model, AnimationPose pose) {
        float[] values = pose.values();
        for (int i = 0; i < pose.size(); i++) {
            CustomModel.Bone[] bound = model.bones(pose.bone(i).name);
            for (int j = 0; j < bound.length; j++) {
                offset(bound[j].part, pose, values, i);
            }
        }
    }

    private static void apply(HumanoidModel<?> model, AnimationPose pose) {
        float[] values = pose.values();
        List<ModelPart> parts = PARTS.get();
        for (int i = 0; i < pose.size(); i++) {
            BedrockAnimation.Bone bone = pose.bone(i);
            parts.clear();
            if (ROOT_BONE.equals(bone.part.key())) {
                if (!pose.moves(i, AnimationPose.POSITION)) continue;
                ModelPartLookup.allPartsInto(model, parts);
                for (int j = 0; j < parts.size(); j++) {
                    move(parts.get(j), values, i * AnimationPose.STRIDE);
                }
                continue;
            }
            ModelPartLookup.ownPartsInto(model, bone.part, parts);
            for (int j = 0; j < parts.size(); j++) {
                offset(parts.get(j), pose, values, i);
            }
        }
        parts.clear();
    }

    private static void move(ModelPart part, float[] values, int at) {
        part.x += values[at];
        part.y -= values[at + 1];
        part.z += values[at + 2];
    }

    private static void offset(ModelPart part, AnimationPose pose, float[] values, int bone) {
        int at = bone * AnimationPose.STRIDE;
        if (pose.moves(bone, AnimationPose.POSITION)) move(part, values, at);
        if (pose.moves(bone, AnimationPose.ROTATION)) turn(part, values, at + 3);
        if (pose.moves(bone, AnimationPose.SCALE)) stretch(part, values, at + 6);
    }

    private static void turn(ModelPart part, float[] values, int at) {
        part.xRot += values[at] * DEG_TO_RAD;
        part.yRot += values[at + 1] * DEG_TO_RAD;
        part.zRot += values[at + 2] * DEG_TO_RAD;
    }

    private static void stretch(ModelPart part, float[] values, int at) {
        part.xScale *= values[at];
        part.yScale *= values[at + 1];
        part.zScale *= values[at + 2];
    }
}
