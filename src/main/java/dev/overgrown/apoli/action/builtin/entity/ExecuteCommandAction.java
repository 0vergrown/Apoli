package dev.overgrown.apoli.action.builtin.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.CelestialBody;
import dev.overgrown.apoli.data.MacroArguments;
import dev.overgrown.apoli.strings.StrFill;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.phys.Vec2;

import java.util.Optional;

public final class ExecuteCommandAction implements ActionType<EntityCtx, ExecuteCommandAction.Cfg> {
    public record Cfg(String command, Optional<MacroArguments> arguments, Optional<CelestialBody> facing) {}

    private final Optional<CelestialBody> defaultFacing;

    public ExecuteCommandAction() {
        this.defaultFacing = Optional.empty();
    }

    public ExecuteCommandAction(CelestialBody defaultFacing) {
        this.defaultFacing = Optional.of(defaultFacing);
    }

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.STRING.fieldOf("command").forGetter(Cfg::command),
            MacroArguments.FIELD.forGetter(Cfg::arguments),
            LoggedOptionalField.strict("facing", CelestialBody.CODEC)
                .xmap(facing -> facing.isPresent() ? facing : defaultFacing, facing -> facing)
                .forGetter(Cfg::facing)
        ).apply(i, Cfg::new));
    }

    @Override
    public void run(Cfg cfg, EntityCtx ctx) {
        MinecraftServer server = ctx.level().getServer();
        if (server == null) return;
        String command = StrFill.text(cfg.command, ctx.raw(), ctx.level());
        if (cfg.arguments.isPresent()) {
            command = MacroArguments.expand(command, cfg.arguments.get().resolve(server, ctx.raw(), null), ctx.raw());
        } else {
            command = MacroArguments.expandAmbient(command, ctx.raw());
        }
        if (command == null) return;
        dev.overgrown.apoli.dev.DevMode.echoCommand(ctx.raw(), command);
        CommandSourceStack source = ctx.raw().createCommandSourceStack()
            .withPermission(4)
            .withSuppressedOutput();
        if (cfg.facing.isPresent()) {
            CelestialBody body = cfg.facing.get();
            float x = body.directionX(ctx.level());
            float y = body.directionY(ctx.level());
            source = source.withRotation(new Vec2(CelestialBody.xRot(x, y), CelestialBody.yRot(x))).withAnchor(EntityAnchorArgument.Anchor.EYES);
        }
        server.getCommands().performPrefixedCommand(source, command);
    }
}
