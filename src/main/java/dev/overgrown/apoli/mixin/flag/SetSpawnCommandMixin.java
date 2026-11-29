package dev.overgrown.apoli.mixin.flag;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.overgrown.apoli.power.builtin.PreventSpawnPointPower;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.server.commands.SetSpawnCommand;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

@Mixin(SetSpawnCommand.class)
public abstract class SetSpawnCommandMixin {

    @WrapMethod(method = "setSpawn")
    private static int apoli$preventSpawnPoint(CommandSourceStack source, Collection<ServerPlayer> targets, BlockPos pos,
                                               float angle, Operation<Integer> original) {
        List<ServerPlayer> allowed = new ArrayList<>(targets);
        allowed.removeIf(player -> PreventSpawnPointPower.blocksCommand(player, source.getLevel().dimension(), pos));
        int[] result = new int[1];
        PreventSpawnPointPower.allow(() -> result[0] = original.call(source, allowed, pos, angle));
        return result[0];
    }
}
