package dev.overgrown.apoli.action.builtin.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.Expression;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

public class ExecuteTowardsMoonAction implements ActionType<EntityCtx, ExecuteTowardsMoonAction.Cfg> {
    public record Cfg(String command) {}

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec((i) -> i.group(
                        Codec.STRING.fieldOf("command").forGetter(ExecuteTowardsMoonAction.Cfg::command))
                .apply(i, ExecuteTowardsMoonAction.Cfg::new));
    }

    @Override
    public void run(Cfg cfg, EntityCtx entityCtx) {
        Entity player = entityCtx.entity();
        Level level = player.level();

        if (level.isClientSide()) return;

        float celestialAngle = level.getTimeOfDay(1.0F) * Mth.TWO_PI;
        double moonAngle = celestialAngle + Math.PI;

        Vec3 moonDir = new Vec3(
                -Math.sin(moonAngle),
                Math.cos(moonAngle),
                0.0
        ).normalize();

        Vec3 norm = moonDir.normalize();
        double horiNorm = Math.hypot(norm.x, norm.z);

        float yaw = (float) (Mth.atan2(-norm.x, norm.z) * (180.0 / Math.PI));
        float pitch = (float) (Mth.atan2(-norm.y, horiNorm) * (180.0 / Math.PI));

        MinecraftServer server = player.getServer();
        if (player.getServer() != null) {
            CommandSourceStack opSource = player.createCommandSourceStack()
                    .withPermission(4)
                    .withSuppressedOutput()
                    .withPosition(player.position())
                    .withAnchor(EntityAnchorArgument.Anchor.EYES)
                    .withRotation(new Vec2(pitch, yaw));

            server.getCommands().performPrefixedCommand(opSource, cfg.command);
        }
    }
}