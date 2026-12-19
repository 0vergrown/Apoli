package dev.overgrown.apoli.loot;

import com.mojang.serialization.DataResult;
import dev.overgrown.apoli.codec.IdCodecs;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record LegacyReplacement(LootTablePattern pattern, String template, @Nullable ResourceLocation fixed) {
    private static final Pattern GROUP_REFERENCE = Pattern.compile("\\$(\\d+|\\{[A-Za-z][A-Za-z0-9]*\\})");

    public static DataResult<List<LegacyReplacement>> compile(Map<String, String> raw) {
        List<LegacyReplacement> out = new ArrayList<>(raw.size());
        for (Map.Entry<String, String> entry : raw.entrySet()) {
            DataResult<LootTablePattern> pattern = LootTablePattern.read(entry.getKey());
            if (pattern.error().isPresent()) return DataResult.error(() -> pattern.error().get().message());
            String template = entry.getValue();
            if (template.indexOf('$') < 0) {
                DataResult<ResourceLocation> fixed = IdCodecs.readId(template);
                if (fixed.error().isPresent()) return DataResult.error(() -> fixed.error().get().message());
                out.add(new LegacyReplacement(pattern.result().orElseThrow(), template, fixed.result().orElseThrow()));
                continue;
            }
            if (ResourceLocation.tryParse(GROUP_REFERENCE.matcher(template).replaceAll("x")) == null) {
                return DataResult.error(() -> "'" + template + "' is not a valid loot table id. Ids look like 'namespace:path', "
                    + "and '$1', '$2' and so on stand for the groups the pattern captured.");
            }
            out.add(new LegacyReplacement(pattern.result().orElseThrow(), template, null));
        }
        return DataResult.success(List.copyOf(out));
    }

    public static Map<String, String> toMap(List<LegacyReplacement> replacements) {
        Map<String, String> out = new LinkedHashMap<>(replacements.size());
        for (int i = 0; i < replacements.size(); i++) {
            LegacyReplacement replacement = replacements.get(i);
            out.put(replacement.pattern.raw(), replacement.template);
        }
        return out;
    }

    public boolean matches(String id) {
        return this.pattern.matches(id);
    }

    @Nullable
    public ResourceLocation resolve(String id, ResourceLocation table) {
        if (this.fixed != null) return this.fixed;
        Matcher matcher = this.pattern.pattern().matcher(id);
        if (!matcher.matches()) {
            LootWarnings.badReplacement(this.pattern.raw(), table, "the id matched the pattern as plain text, so there are no groups to fill in");
            return null;
        }
        StringBuilder out = new StringBuilder(this.template.length() + id.length());
        try {
            matcher.appendReplacement(out, this.template);
        } catch (IndexOutOfBoundsException | IllegalArgumentException e) {
            LootWarnings.badReplacement(this.pattern.raw(), table, e.getMessage());
            return null;
        }
        String replaced = out.toString();
        ResourceLocation parsed = ResourceLocation.tryParse(replaced);
        if (parsed == null) LootWarnings.badReplacement(this.pattern.raw(), table, "\"" + replaced + "\" is not a valid id");
        return parsed;
    }
}
