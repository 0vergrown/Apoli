package dev.overgrown.apoli.loot;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;

import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

public record LootTablePattern(String raw, Pattern pattern) {
    public static final Codec<LootTablePattern> CODEC = Codec.STRING.comapFlatMap(LootTablePattern::read, LootTablePattern::raw);

    public static DataResult<LootTablePattern> read(String raw) {
        try {
            return DataResult.success(new LootTablePattern(raw, Pattern.compile(raw)));
        } catch (PatternSyntaxException e) {
            return DataResult.error(() -> "Invalid regular expression \"" + raw + "\": " + e.getDescription());
        }
    }

    public boolean matches(String id) {
        return this.raw.equals(id) || this.pattern.matcher(id).matches();
    }
}
