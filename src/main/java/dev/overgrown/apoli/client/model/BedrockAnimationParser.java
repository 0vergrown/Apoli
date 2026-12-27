package dev.overgrown.apoli.client.model;

import com.mojang.serialization.Dynamic;
import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.data.ModelParts;
import dev.overgrown.apoli.data.expr.ExprNode;
import dev.overgrown.apoli.data.expr.ExprNodes;
import dev.overgrown.apoli.data.expr.ExprParseException;
import dev.overgrown.apoli.data.expr.MolangParser;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class BedrockAnimationParser {

    private static final float[] ZERO = {0.0F, 0.0F, 0.0F};
    private static final float[] ONE = {1.0F, 1.0F, 1.0F};
    private static final BedrockAnimation.Sound[] SILENT = new BedrockAnimation.Sound[0];
    private static final String VECTOR = "vector";

    private final ResourceLocation file;
    private final MolangQueries queries = new MolangQueries();
    private String clip = "";

    private BedrockAnimationParser(ResourceLocation file) {
        this.file = file;
    }

    public static <T> Map<String, BedrockAnimation> parse(ResourceLocation id, Dynamic<T> json) {
        Map<Dynamic<T>, Dynamic<T>> declared = members(json.get("animations").result().orElse(null));
        if (declared.isEmpty()) return Map.of();
        BedrockAnimationParser parser = new BedrockAnimationParser(id);
        Map<String, BedrockAnimation> out = new LinkedHashMap<>(declared.size() * 2);
        for (Map.Entry<Dynamic<T>, Dynamic<T>> entry : declared.entrySet()) {
            String name = entry.getKey().asString().result().orElse(null);
            if (name == null) continue;
            parser.clip = name;
            try {
                out.put(name, parser.animation(entry.getValue()));
            } catch (Exception e) {
                Apoli.LOGGER.error("[Apoli] Failed to load animation '{}' from {}: {}", name, id, e.getMessage());
            }
        }
        if (!parser.queries.unknown().isEmpty()) {
            Apoli.LOGGER.warn("[Apoli] The animation file {} uses Molang queries that Apoli doesn't know, so each of them counts as 0: {}",
                id, String.join(", ", parser.queries.unknown()));
        }
        return out;
    }

    private <T> BedrockAnimation animation(Dynamic<T> json) {
        BedrockAnimation.Loop loop = loop(json.get("loop").result().orElse(null));
        List<BedrockAnimation.Bone> bones = new ArrayList<>();
        float longest = 0.0F;
        boolean computed = false;
        for (Map.Entry<Dynamic<T>, Dynamic<T>> entry : members(json.get("bones").result().orElse(null)).entrySet()) {
            String name = entry.getKey().asString().result().orElse(null);
            if (name == null) continue;
            Dynamic<T> channels = entry.getValue();
            BedrockAnimation.Track position = track(channels.get("position").result().orElse(null), ZERO);
            BedrockAnimation.Track rotation = track(channels.get("rotation").result().orElse(null), ZERO);
            BedrockAnimation.Track scale = track(channels.get("scale").result().orElse(null), ONE);
            if (position == null && rotation == null && scale == null) continue;
            for (BedrockAnimation.Track track : new BedrockAnimation.Track[]{position, rotation, scale}) {
                if (track == null) continue;
                longest = Math.max(longest, track.end());
                computed |= track.computed();
            }
            bones.add(new BedrockAnimation.Bone(ModelParts.normalize(name), position, rotation, scale));
        }
        float fallback = longest <= 0.0F && computed ? BedrockAnimation.ENDLESS : longest;
        float length = json.get("animation_length").asNumber().result().map(Number::floatValue).orElse(fallback);
        return new BedrockAnimation(length, loop, bones.toArray(new BedrockAnimation.Bone[0]),
            sounds(json.get("sound_effects").result().orElse(null)));
    }

    private static <T> BedrockAnimation.Loop loop(@Nullable Dynamic<T> json) {
        if (json == null) return BedrockAnimation.Loop.ONCE;
        String named = json.asString().result().orElse(null);
        if (named != null) {
            return switch (named.toLowerCase(Locale.ROOT)) {
                case "loop", "true" -> BedrockAnimation.Loop.LOOP;
                case "hold_on_last_frame", "hold" -> BedrockAnimation.Loop.HOLD;
                default -> BedrockAnimation.Loop.ONCE;
            };
        }
        return json.asBoolean(false) ? BedrockAnimation.Loop.LOOP : BedrockAnimation.Loop.ONCE;
    }

    private <T> BedrockAnimation.Sound[] sounds(@Nullable Dynamic<T> json) {
        Map<Dynamic<T>, Dynamic<T>> declared = members(json);
        if (declared.isEmpty()) return SILENT;
        List<BedrockAnimation.Sound> out = new ArrayList<>(declared.size());
        for (Map.Entry<Dynamic<T>, Dynamic<T>> entry : declared.entrySet()) {
            Float time = time(entry.getKey());
            String effect = entry.getValue().get("effect").asString().result().orElse(null);
            if (time == null || effect == null) continue;
            String[] parts = effect.split("\\|");
            ResourceLocation sound = ResourceLocation.tryParse(parts[0].trim().toLowerCase(Locale.ROOT));
            if (sound == null) {
                Apoli.LOGGER.warn("[Apoli] '{}' in the animation '{}' of {} isn't a sound id, so nothing plays there.", effect, this.clip, this.file);
                continue;
            }
            out.add(new BedrockAnimation.Sound(time, sound, setting(parts, 1), setting(parts, 2)));
        }
        out.sort((a, b) -> Float.compare(a.time(), b.time()));
        return out.toArray(SILENT);
    }

    private static float setting(String[] parts, int index) {
        if (index >= parts.length) return 1.0F;
        try {
            return Float.parseFloat(parts[index].trim());
        } catch (NumberFormatException e) {
            return 1.0F;
        }
    }

    @Nullable
    private <T> BedrockAnimation.Track track(@Nullable Dynamic<T> json, float[] fallback) {
        if (json == null) return null;
        Triple direct = vector(json, fallback);
        if (direct != null) return still(direct, direct);
        Map<Dynamic<T>, Dynamic<T>> entries = members(json);
        if (entries.isEmpty()) return null;
        if (json.get("pre").result().isPresent() || json.get("post").result().isPresent()) {
            return still(side(json, fallback, true), side(json, fallback, false));
        }

        List<Keyframe> keyframes = new ArrayList<>(entries.size());
        for (Map.Entry<Dynamic<T>, Dynamic<T>> entry : entries.entrySet()) {
            Float time = time(entry.getKey());
            if (time == null) continue;
            Dynamic<T> value = entry.getValue();
            Triple both = vector(value, fallback);
            keyframes.add(new Keyframe(time,
                both != null ? both : side(value, fallback, true),
                both != null ? both : side(value, fallback, false),
                easing(value), easingArg(value)));
        }
        if (keyframes.isEmpty()) return null;
        keyframes.sort((a, b) -> Float.compare(a.time, b.time));

        int count = keyframes.size();
        float[] times = new float[count];
        byte[] easing = new byte[count];
        float[] easingArg = new float[count];
        List<Triple> pre = new ArrayList<>(count);
        List<Triple> post = new ArrayList<>(count);
        boolean shaped = false;
        for (int i = 0; i < count; i++) {
            Keyframe frame = keyframes.get(i);
            times[i] = frame.time;
            pre.add(frame.pre);
            post.add(frame.post);
            easing[i] = (byte) frame.easing.ordinal();
            easingArg[i] = frame.arg;
            shaped |= i > 0 && frame.easing != BedrockEasing.LINEAR && frame.easing != BedrockEasing.NONE;
        }
        return new BedrockAnimation.Track(times, values(pre), values(post), shaped ? easing : null, shaped ? easingArg : null);
    }

    private static BedrockAnimation.Track still(Triple pre, Triple post) {
        return new BedrockAnimation.Track(new float[]{0.0F}, values(List.of(pre)), values(List.of(post)), null, null);
    }

    private static BedrockAnimation.Values values(List<Triple> frames) {
        float[] constants = new float[frames.size() * 3];
        ExprNode[] nodes = null;
        for (int i = 0; i < frames.size(); i++) {
            Triple frame = frames.get(i);
            System.arraycopy(frame.constants, 0, constants, i * 3, 3);
            if (frame.nodes == null) continue;
            if (nodes == null) nodes = new ExprNode[constants.length];
            System.arraycopy(frame.nodes, 0, nodes, i * 3, 3);
        }
        return new BedrockAnimation.Values(constants, nodes);
    }

    private static <T> BedrockEasing easing(Dynamic<T> json) {
        String name = json.get("easing").asString().result()
            .or(() -> json.get("lerp_mode").asString().result())
            .orElse(null);
        return name == null ? BedrockEasing.LINEAR : BedrockEasing.byName(name);
    }

    private static <T> float easingArg(Dynamic<T> json) {
        return json.get("easingArgs").result()
            .flatMap(args -> args.asStreamOpt().result())
            .flatMap(stream -> stream.findFirst())
            .flatMap(first -> first.asNumber().result())
            .map(Number::floatValue)
            .orElse(Float.NaN);
    }

    private <T> Triple side(Dynamic<T> json, float[] fallback, boolean pre) {
        Dynamic<T> side = json.get(pre ? "pre" : "post").result()
            .or(() -> json.get(pre ? "post" : "pre").result())
            .orElse(null);
        Triple read = side == null ? null : vector(side, fallback);
        return read == null ? new Triple(fallback.clone(), null) : read;
    }

    @Nullable
    private <T> Triple vector(Dynamic<T> json, float[] fallback) {
        List<Dynamic<T>> array = json.asStreamOpt().result().map(stream -> stream.toList()).orElse(null);
        if (array != null) {
            Triple out = new Triple(fallback.clone(), null);
            for (int axis = 0; axis < 3 && axis < array.size(); axis++) {
                out = out.with(axis, value(array.get(axis)));
            }
            return out;
        }
        if (json.asNumber().result().isPresent() || json.asString().result().isPresent()) {
            ExprNode uniform = value(json);
            return new Triple(fallback.clone(), null).with(0, uniform).with(1, uniform).with(2, uniform);
        }
        Dynamic<T> wrapped = json.get(VECTOR).result().orElse(null);
        return wrapped == null ? null : vector(wrapped, fallback);
    }

    private <T> ExprNode value(Dynamic<T> json) {
        Number number = json.asNumber().result().orElse(null);
        if (number != null) return new ExprNodes.Const(number.doubleValue());
        String raw = json.asString().result().orElse("");
        if (raw.isBlank()) return new ExprNodes.Const(0.0);
        try {
            return MolangParser.parse(raw, this.queries);
        } catch (ExprParseException e) {
            Apoli.LOGGER.warn("[Apoli] The expression '{}' in the animation '{}' of {} can't be read, so it counts as 0: {}",
                raw, this.clip, this.file, e.getMessage());
            return new ExprNodes.Const(0.0);
        }
    }

    @Nullable
    private static <T> Float time(Dynamic<T> key) {
        try {
            return Float.parseFloat(key.asString().result().orElse(""));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static <T> Map<Dynamic<T>, Dynamic<T>> members(@Nullable Dynamic<T> json) {
        return json == null ? Map.of() : json.getMapValues().result().orElse(Map.of());
    }

    private record Keyframe(float time, Triple pre, Triple post, BedrockEasing easing, float arg) {}

    private record Triple(float[] constants, @Nullable ExprNode[] nodes) {
        private Triple with(int axis, ExprNode value) {
            if (value instanceof ExprNodes.Const fixed) {
                this.constants[axis] = (float) fixed.v();
                return this;
            }
            ExprNode[] grown = this.nodes == null ? new ExprNode[3] : this.nodes;
            grown[axis] = value;
            return this.nodes == null ? new Triple(this.constants, grown) : this;
        }
    }
}
