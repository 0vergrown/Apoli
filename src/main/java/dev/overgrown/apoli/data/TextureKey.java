package dev.overgrown.apoli.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import dev.overgrown.apoli.codec.IdCodecs;
import dev.overgrown.apoli.power.builtin.ReplaceTexturePower;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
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
    private static final Pattern NAMESPACE = Pattern.compile("^[a-z0-9_.-]+:");

    private final String raw;
    private final Kind kind;
    @Nullable private final ResourceLocation id;
    @Nullable private final Pattern pattern;
    @Nullable private final IdOrTag<Item> item;
    @Nullable private final IdOrTag<Block> block;

    private TextureKey(String raw, Kind kind, @Nullable ResourceLocation id, @Nullable Pattern pattern,
                       @Nullable IdOrTag<Item> item, @Nullable IdOrTag<Block> block) {
        this.raw = raw;
        this.kind = kind;
        this.id = id;
        this.pattern = pattern;
        this.item = item;
        this.block = block;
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
        return IdCodecs.readId(s.trim()).map(TextureKey::shorten);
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
            return IdCodecs.readTag(key).map(tag -> new TextureKey(raw, Kind.TAG, tag, null,
                IdOrTag.tag(Registries.ITEM, tag), IdOrTag.tag(Registries.BLOCK, tag)));
        }
        if (REGEX.matcher(key).find()) {
            // Without a namespace the whole pattern is in minecraft's, alternatives included.
            String regex = NAMESPACE.matcher(key).find() ? key : "minecraft:(?:" + key + ")";
            try {
                return DataResult.success(new TextureKey(raw, Kind.PATTERN, null, Pattern.compile(regex), null, null));
            } catch (PatternSyntaxException e) {
                return DataResult.error(() -> "Not a valid pattern: " + raw + " (" + e.getDescription() + ")");
            }
        }
        return IdCodecs.readId(key).map(id -> id.getPath().indexOf('/') >= 0
            ? new TextureKey(raw, Kind.TEXTURE, shorten(id), null, null, null)
            : new TextureKey(raw, Kind.OWNER, id, null, IdOrTag.id(id), IdOrTag.id(id)));
    }

    /** For PATTERN keys: how many groups a replacement can use. */
    public int groups() {
        return pattern == null ? 0 : pattern.matcher("").groupCount();
    }

    /** For TEXTURE and PATTERN keys: the replacement for this texture, or null when the key doesn't match it. */
    @Nullable
    public ResourceLocation replace(ResourceLocation texture, ReplaceTexturePower.Target target) {
        if (kind == Kind.TEXTURE) return texture.equals(id) ? target.single().orElse(null) : null;
        if (kind != Kind.PATTERN) return null;
        Matcher m = pattern.matcher(texture.toString());
        if (!m.matches()) return null;
        if (target.template().isEmpty()) return target.single().orElse(null);
        // The pattern matched the whole id, so the template with its groups filled in is the whole replacement.
        StringBuilder out = new StringBuilder();
        m.appendReplacement(out, target.template().get());
        return parseId(out.toString()).result().orElse(null);
    }

    /** For OWNER and TAG keys: whether this key names the item. */
    @SuppressWarnings("deprecation")
    public boolean names(Item item) {
        return this.item != null && this.item.matches(item.builtInRegistryHolder());
    }

    /** For OWNER and TAG keys: whether this key names the block. */
    public boolean names(BlockState state) {
        return block != null && block.matches(state.getBlockHolder());
    }

    public boolean byTexture() {
        return kind == Kind.TEXTURE || kind == Kind.PATTERN;
    }
}
