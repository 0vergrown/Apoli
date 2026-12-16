package dev.overgrown.apoli.action.builtin.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.condition.context.EntityCtx;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

public class ExecuteTowardsSunAction implements ActionType<EntityCtx, ExecuteTowardsSunAction.Cfg> {
    public record Cfg(String command) {}

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec((i) -> i.group(
                        Codec.STRING.fieldOf("command").forGetter(ExecuteTowardsSunAction.Cfg::command))
                .apply(i, ExecuteTowardsSunAction.Cfg::new));
    }

    @Override
    public void run(Cfg cfg, EntityCtx entityCtx) {
        Entity player = entityCtx.entity();
        Level level = player.level();

        if (level.isClientSide()) return;

        float sunAngle = level.getTimeOfDay(1.0F) * Mth.TWO_PI;

        Vec3 sunDir = new Vec3(
                -Math.sin(sunAngle),
                Math.cos(sunAngle),
                0.0
        ).normalize();

        Vec3 norm = sunDir.normalize();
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