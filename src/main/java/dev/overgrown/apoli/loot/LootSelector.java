package dev.overgrown.apoli.loot;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import org.jetbrains.annotations.Nullable;

public record LootSelector(int index, @Nullable EntryMatcher matcher) {
    public static final Codec<LootSelector> CODEC = Codec.either(Codec.INT, EntryMatcher.CODEC).comapFlatMap(
        LootSelector::read,
        selector -> selector.matcher == null ? Either.left(selector.index) : Either.right(selector.matcher));

    private static DataResult<LootSelector> read(Either<Integer, EntryMatcher> either) {
        if (either.left().isPresent()) {
            int index = either.left().get();
            if (index < 0) return DataResult.error(() -> "An index can't be negative, got " + index + ". Indexes count from 0.");
            return DataResult.success(new LootSelector(index, null));
        }
        return DataResult.success(new LootSelector(-1, either.right().orElseThrow()));
    }

    public boolean isIndex() {
        return this.matcher == null;
    }
}
