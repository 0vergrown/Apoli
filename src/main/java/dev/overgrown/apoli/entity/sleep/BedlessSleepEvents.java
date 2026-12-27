package dev.overgrown.apoli.entity.sleep;

import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;

public final class BedlessSleepEvents {
    private BedlessSleepEvents() {}

    public static void register() {
        RestAttachment.init();
        EntitySleepEvents.MODIFY_SLEEPING_DIRECTION.register((entity, pos, direction) -> {
            Direction facing = BedlessSleep.facing(entity);
            return facing != null ? facing : direction;
        });
        EntitySleepEvents.ALLOW_SETTING_SPAWN.register((player, pos) -> BedlessSleep.maySetSpawnPoint(player));
        EntitySleepEvents.ALLOW_SLEEP_TIME.register((player, pos, allowed) -> force(player));
        EntitySleepEvents.ALLOW_NEARBY_MONSTERS.register((player, pos, allowed) -> force(player));
    }

    private static InteractionResult force(Player player) {
        return BedlessSleep.forced(player) ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }
}
