package dev.overgrown.apoli.power.builtin;

import com.mojang.serialization.MapCodec;
import dev.overgrown.apoli.power.ApoliIds;
import dev.overgrown.apoli.power.PowerLookup;
import dev.overgrown.apoli.power.PowerType;
import dev.overgrown.apoli.shared.EmptyCfg;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;

public final class InstantRespawnPower extends PowerType<EmptyCfg> {
    @Override
    public MapCodec<EmptyCfg> configCodec() {
        return MapCodec.unit(EmptyCfg.INSTANCE);
    }

    public static void beforeDeath(ServerPlayer player) {
        if (player.connection == null) return;
        boolean immediate = player.level().getGameRules().getBoolean(GameRules.RULE_DO_IMMEDIATE_RESPAWN)
            || PowerLookup.hasActive(player, ApoliIds.INSTANT_RESPAWN);
        player.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.IMMEDIATE_RESPAWN,
            immediate ? 1.0F : 0.0F));
    }
}
