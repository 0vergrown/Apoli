package dev.overgrown.apoli.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;

import java.util.Set;

public class TimeZoneData {
    private static final Set<String> VALID_TIMEZONES = Set.of(java.util.TimeZone.getAvailableIDs());

    public static final Codec<java.util.TimeZone> TIME_ZONE = Codec.STRING.comapFlatMap(
            id -> {
                if (VALID_TIMEZONES.contains(id) || id.startsWith("GMT")) {
                    return DataResult.success(java.util.TimeZone.getTimeZone(id));
                }
                return DataResult.error(() -> "Unknown TimeZone: \"" + id + "\"");
            },
            java.util.TimeZone::getID
    );
}
