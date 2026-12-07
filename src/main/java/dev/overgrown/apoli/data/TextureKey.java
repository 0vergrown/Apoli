package dev.overgrown.apoli.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import dev.overgrown.apoli.power.builtin.ReplaceTexturePower;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * A key of apoli:replace_texture's "textures". An id with a "/" is a texture ("block/stone",
 * "minecraft:textures/entity/zombie/zombie.png"); one without is an item or block; "#" starts a tag; and a key with
 * regex characters is a pattern over texture ids, whose groups the replacement can use as $1, $2, ...
 */
public final class TextureKey {
    public enum Kind { TEXTURE, PATTERN, OWNER, TAG }

    private static final Pattern REGEX = Pattern.compile("[\\\\^$|?*+()\\[\\]{}]");

    private final String raw;
    private final Kind kind;
    @Nullable private final ResourceLocation id;
    @Nullable private final Pattern pattern;

    private TextureKey(String raw, Kind kind, @Nullable ResourceLocation id, @Nullable Pattern pattern) {
        this.raw = raw;
        this.kind = kind;
        this.id = id;
        this.pattern = pattern;
    }

    public String raw() {
        return raw;
    }

    public Kind kind() {
        return kind;
    }

    /** Texture ids written either way ("block/stone" or "textures/block/stone.png") are read the short way. */
    public static final Codec<ResourceLocation> ID_CODEC = Codec.STRING.comapFlatMap(TextureKey::parseId, ResourceLocation::toString);

    public static DataResult<ResourceLocation> parseId(String s) {
        ResourceLocation id = ResourceLocation.tryParse(s.trim());
        return id == null ? DataResult.error(() -> "Not a texture id: " + s) : DataResult.success(shorten(id));
    }

    public static ResourceLocation shorten(ResourceLocation id) {
        String path = id.getPath();
        if (path.startsWith("textures/")) path = path.substring("textures/".length());
        if (path.endsWith(".png")) path = path.substring(0, path.length() - 4);
        return path.equals(id.getPath()) ? id : ResourceLocation.fromNamespaceAndPath(id.getNamespace(), path);
    }

    public static ResourceLocation fullPath(ResourceLocation shortId) {
        return ResourceLocation.fromNamespaceAndPath(shortId.getNamespace(), "textures/" + shortId.getPath() + ".png");
    }

    public static DataResult<TextureKey> parse(String raw) {
        String key = raw.trim();
        if (key.startsWith("#")) {
            ResourceLocation tag = ResourceLocation.tryParse(key.substring(1));
            return tag == null ? DataResult.error(() -> "Not a tag: " + raw) : DataResult.success(new TextureKey(raw, Kind.TAG, tag, null));
        }
        if (REGEX.matcher(key).find()) {
            String regex = key.indexOf(':') >= 0 ? key : "minecraft:" + key;
            try {
                return DataResult.success(new TextureKey(raw, Kind.PATTERN, null, Pattern.compile(regex)));
            } catch (PatternSyntaxException e) {
                return DataResult.error(() -> "Not a valid pattern: " + raw + " (" + e.getDescription() + ")");
            }
        }
        ResourceLocation id = ResourceLocation.tryParse(key);
        if (id == null) return DataResult.error(() -> "Not a texture, item or block id: " + raw);
        return DataResult.success(id.getPath().indexOf('/') >= 0
            ? new TextureKey(raw, Kind.TEXTURE, shorten(id), null)
            : new TextureKey(raw, Kind.OWNER, id, null));
    }

    /** For TEXTURE and PATTERN keys: the replacement for this texture, or null when the key doesn't match it. */
    @Nullable
    public ResourceLocation replace(ResourceLocation texture, ReplaceTexturePower.Target target) {
        if (kind == Kind.TEXTURE) return texture.equals(id) ? target.single().orElse(null) : null;
        if (kind != Kind.PATTERN) return null;
        Matcher m = pattern.matcher(texture.toString());
        if (!m.matches()) return null;
        if (target.template().isEmpty()) return target.single().orElse(null);
        try {
            // The pattern matched the whole id, so this swaps all of it for the template with its groups filled in.
            return parseId(m.replaceFirst(target.template().get())).result().orElse(null);
        } catch (RuntimeException e) {
            // A group the pattern doesn't have ($3 with two groups).
            return null;
        }
    }

    /** For OWNER and TAG keys: whether this key names the item. */
    @SuppressWarnings("deprecation")
    public boolean names(Item item) {
        if (kind == Kind.OWNER) return BuiltInRegistries.ITEM.getKey(item).equals(id);
        if (kind == Kind.TAG) return item.builtInRegistryHolder().is(TagKey.create(Registries.ITEM, id));
        return false;
    }

    /** For OWNER and TAG keys: whether this key names the block. */
    public boolean names(BlockState state) {
        if (kind == Kind.OWNER) return BuiltInRegistries.BLOCK.getKey(state.getBlock()).equals(id);
        if (kind == Kind.TAG) return state.is(TagKey.create(Registries.BLOCK, id));
        return false;
    }

    public boolean names(Block block) {
        return names(block.defaultBlockState());
    }

    public boolean byTexture() {
        return kind == Kind.TEXTURE || kind == Kind.PATTERN;
    }
}
