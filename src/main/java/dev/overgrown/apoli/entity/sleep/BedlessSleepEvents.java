package dev.overgrown.apoli.entity.sleep;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.CanContinueSleepingEvent;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.event.entity.player.PlayerSetSpawnEvent;
import org.jetbrains.annotations.Nullable;

public final class BedlessSleepEvents {
    private BedlessSleepEvents() {}

    public static void register(IEventBus modBus) {
        RestAttachment.register(modBus);
        NeoForge.EVENT_BUS.addListener(BedlessSleepEvents::onTrySleeping);
        NeoForge.EVENT_BUS.addListener(BedlessSleepEvents::onContinueSleeping);
        NeoForge.EVENT_BUS.addListener(BedlessSleepEvents::onSetSpawn);
    }

    private static void onTrySleeping(CanPlayerSleepEvent event) {
        if (BedlessSleep.active(event.getEntity())) event.setProblem(problem(event.getEntity(), event.getPos()));
    }

    private static void onContinueSleeping(CanContinueSleepingEvent event) {
        if (event.getProblem() == Player.BedSleepingProblem.NOT_POSSIBLE_HERE && BedlessSleep.active(event.getEntity())
            || event.getProblem() == Player.BedSleepingProblem.NOT_POSSIBLE_NOW && BedlessSleep.forced(event.getEntity())) {
            event.setContinueSleeping(true);
        }
    }

    private static void onSetSpawn(PlayerSetSpawnEvent event) {
        if (BedlessSleep.keepsSpawnPoint(event.getEntity())) event.setCanceled(true);
    }

    private static @Nullable Player.BedSleepingProblem problem(ServerPlayer player, BlockPos pos) {
        Level level = player.level();
        boolean forced = BedlessSleep.forced(player);
        if (player.isSleeping() || !player.isAlive()) return Player.BedSleepingProblem.OTHER_PROBLEM;
        if (!forced && !level.dimensionType().natural()) return Player.BedSleepingProblem.NOT_POSSIBLE_HERE;
        if (BedlessSleep.maySetSpawnPoint(player)) {
            player.setRespawnPosition(level.dimension(), pos, player.getYRot(), true, true);
        }
        if (forced) return null;
        if (level.isDay()) return Player.BedSleepingProblem.NOT_POSSIBLE_NOW;
        return player.isCreative() || !monstersNear(player, pos) ? null : Player.BedSleepingProblem.NOT_SAFE;
    }

    private static boolean monstersNear(ServerPlayer player, BlockPos pos) {
        AABB area = AABB.ofSize(Vec3.atBottomCenterOf(pos), 16.0, 10.0, 16.0);
        return !player.level().getEntitiesOfClass(Monster.class, area, monster -> monster.isPreventingPlayerRest(player)).isEmpty();
    }
}
