package dev.overgrown.apoli.client.render;

import dev.overgrown.apoli.data.BodyAttachments;
import dev.overgrown.apoli.data.BodyPart;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

record PartWords(int limb, int attachment, boolean face) {
    private static final PartWords NOTHING = new PartWords(-1, 0, false);
    private static final PartWords SPIKES = new PartWords(-1, 0, false);
    private static final Set<String> HEAD = Set.of("head", "heads", "skull", "neck");
    private static final Set<String> BODY = Set.of("body", "torso", "thorax", "abdomen", "belly", "waist", "jacket");
    private static final Set<String> ARM = Set.of("arm", "arms", "hand", "hands", "forearm", "elbow", "wrist", "fist",
        "sleeve", "sleeves");
    private static final Set<String> LEG = Set.of("leg", "legs", "foot", "feet", "thigh", "shin", "knee", "hoof", "haunch",
        "paw", "tentacle", "tentacles", "pants");
    private static final Set<String> FACE = Set.of("eye", "eyes", "eyebrow", "eyebrows", "brow", "jaw", "mouth", "tongue",
        "tooth", "teeth", "tusk", "tusks", "whisker", "whiskers", "antenna", "antennae", "tendril", "beard", "hat",
        "helmet", "hood");
    private static final Set<String> SNOUT = Set.of("snout", "nose", "muzzle", "beak");
    private static final Set<String> EAR = Set.of("ear", "ears");
    private static final Set<String> HORN = Set.of("horn", "horns", "antler", "antlers");
    private static final Set<String> SPIKE = Set.of("spike", "spikes");

    static PartWords of(@Nullable String name) {
        if (name == null || name.isEmpty()) return NOTHING;
        Set<String> words = split(name);
        boolean right = words.contains("right");
        boolean left = words.contains("left");
        if (right == left) {
            right = true;
            left = true;
        }
        if (words.contains("base") && words.contains("plate")) return new PartWords(0, 0, false);
        if (any(words, HEAD)) return new PartWords(BodyPart.LIMB_HEAD, 0, false);
        if (any(words, ARM)) return new PartWords(sides(right, left, BodyPart.LIMB_RIGHT_ARM, BodyPart.LIMB_LEFT_ARM), 0, false);
        if (any(words, LEG) || endsInLeg(words)) return new PartWords(sides(right, left, BodyPart.LIMB_RIGHT_LEG, BodyPart.LIMB_LEFT_LEG), 0, false);
        if (words.contains("wing") || words.contains("wings")) {
            return new PartWords(0, sides(right, left, BodyAttachments.RIGHT_WING, BodyAttachments.LEFT_WING), false);
        }
        if (words.contains("tail") || words.contains("tails")) return new PartWords(0, BodyAttachments.TAIL, false);
        if (any(words, EAR)) {
            return new PartWords(-1, sides(right, left, BodyAttachments.RIGHT_EAR, BodyAttachments.LEFT_EAR), true);
        }
        if (any(words, HORN)) return new PartWords(-1, BodyAttachments.HORNS, true);
        if (any(words, SNOUT)) return new PartWords(-1, BodyAttachments.SNOUT, true);
        if (any(words, FACE)) return new PartWords(-1, 0, true);
        if (any(words, BODY)) return new PartWords(BodyPart.LIMB_BODY, 0, false);
        return any(words, SPIKE) ? SPIKES : NOTHING;
    }

    boolean adorns() {
        return face || this == SPIKES;
    }

    private static int sides(boolean right, boolean left, int rightBit, int leftBit) {
        return (right ? rightBit : 0) | (left ? leftBit : 0);
    }

    private static boolean any(Set<String> words, Set<String> known) {
        for (String word : words) {
            if (known.contains(word)) return true;
        }
        return false;
    }

    private static boolean endsInLeg(Set<String> words) {
        for (String word : words) {
            if (word.endsWith("leg") || word.endsWith("legs")) return true;
        }
        return false;
    }

    private static Set<String> split(String name) {
        Set<String> words = new HashSet<>();
        StringBuilder word = new StringBuilder();
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            boolean starts = Character.isUpperCase(c) && i > 0 && Character.isLowerCase(name.charAt(i - 1));
            if (starts || !Character.isLetter(c)) end(word, words);
            if (Character.isLetter(c)) word.append(c);
        }
        end(word, words);
        return words;
    }

    private static void end(StringBuilder word, Set<String> words) {
        if (word.length() == 0) return;
        String text = word.toString().toLowerCase(Locale.ROOT);
        word.setLength(0);
        for (String side : new String[]{"right", "left"}) {
            if (text.length() > side.length() && text.startsWith(side)) {
                words.add(side);
                text = text.substring(side.length());
            }
        }
        words.add(text);
    }
}
