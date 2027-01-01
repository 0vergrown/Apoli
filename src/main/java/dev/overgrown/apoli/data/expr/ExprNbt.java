package dev.overgrown.apoli.data.expr;

import dev.overgrown.apoli.data.ItemSlot;
import dev.overgrown.apoli.data.NbtPathValue;
import dev.overgrown.apoli.data.NbtSources;
import dev.overgrown.apoli.data.SlotStacks;
import dev.overgrown.apoli.power.PowerContainer;
import net.minecraft.commands.arguments.NbtPathArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class ExprNbt {
    private ExprNbt() {}

    @FunctionalInterface
    public interface Root {
        @Nullable Tag find(@Nullable Entity entity, @Nullable PowerContainer container, @Nullable Level level, double value);
    }

    public record Query(Root root, NbtPathArgument.NbtPath path, int aggregator, boolean needsContainer, boolean needsPeer) {
        public double number(@Nullable Entity entity, @Nullable PowerContainer container, @Nullable Level level, double value) {
            return NbtPathValue.read(root.find(entity, container, level, value), path, aggregator);
        }

        public Object textOrNumber(@Nullable Entity entity, @Nullable PowerContainer container, @Nullable Level level) {
            return NbtPathValue.readTextOrNumber(root.find(entity, container, level, 0), path, aggregator);
        }
    }

    public static boolean isName(String name) {
        return name.equals("nbt") || name.equals("data");
    }

    public static ExprVars.ResolvedVar query(List<String> args, String name, int at) throws ExprParseException {
        Query query = parse(args, name, at);
        return new ExprVars.ResolvedVar(query::number, query.needsContainer(), query.needsPeer());
    }

    public static Query parse(List<String> args, String name, int at) throws ExprParseException {
        if (args.isEmpty() || args.get(0).isEmpty()) {
            throw new ExprParseException(name + "[source, path] expects an NBT path", at);
        }
        Root root = (e, c, l, v) -> NbtSources.ofEntity(e);
        boolean needsPeer = false;
        boolean needsContainer = false;
        int index = 0;

        if (args.size() > 1) {
            String head = args.get(0);
            switch (head) {
                case "self", "entity", "holder" -> index = 1;
                case "target" -> {
                    root = (e, c, l, v) -> NbtSources.ofEntity(peerOr(ExprPeer.TARGET, e));
                    needsPeer = true;
                    index = 1;
                }
                case "actor" -> {
                    root = (e, c, l, v) -> NbtSources.ofEntity(peerOr(ExprPeer.ACTOR, e));
                    needsPeer = true;
                    index = 1;
                }
                case "block" -> {
                    if (args.size() < 5) {
                        throw new ExprParseException(name + "[block, x, y, z, path] expects three coordinates", at);
                    }
                    ExprParser.Nested x = ExprParser.compileNested(args.get(1), name, at);
                    ExprParser.Nested y = ExprParser.compileNested(args.get(2), name, at);
                    ExprParser.Nested z = ExprParser.compileNested(args.get(3), name, at);
                    root = (e, c, l, v) -> NbtSources.ofBlock(ExprVars.levelOf(e, l), BlockPos.containing(
                        x.node().eval(e, c, l, v), y.node().eval(e, c, l, v), z.node().eval(e, c, l, v)));
                    needsContainer = x.needsContainer() || y.needsContainer() || z.needsContainer();
                    needsPeer = x.needsPeer() || y.needsPeer() || z.needsPeer();
                    index = 4;
                }
                case "storage" -> {
                    if (args.size() < 3) {
                        throw new ExprParseException(name + "[storage, id, path] expects a storage id", at);
                    }
                    ResourceLocation storage = ResourceLocation.tryParse(args.get(1));
                    if (storage == null) {
                        throw new ExprParseException("'" + args.get(1) + "' is not a valid storage id", at);
                    }
                    root = (e, c, l, v) -> NbtSources.ofStorage(ExprVars.levelOf(e, l), storage);
                    index = 2;
                }
                default -> {
                    ItemSlot slot = ItemSlot.parse(head).result().orElse(null);
                    if (slot != null) {
                        root = (e, c, l, v) -> NbtSources.ofStack(SlotStacks.get(e, slot), ExprVars.levelOf(e, l));
                        index = 1;
                    } else if (args.size() != 2 || NbtPathValue.aggregatorOf(args.get(1)) < 0) {
                        throw new ExprParseException("'" + head + "' is not an NBT source "
                            + "(self, target, actor, block, storage or an item slot)", at);
                    }
                }
            }
        }

        if (index >= args.size()) {
            throw new ExprParseException(name + "[source, path] expects an NBT path", at);
        }
        if (args.size() - index > 2) {
            throw new ExprParseException(name + "[...] takes a source, a path and an aggregator, "
                + "but got " + args.size() + " arguments", at);
        }
        String pathSource = args.get(index);
        int aggregator = NbtPathValue.FIRST;
        if (index + 1 < args.size()) {
            aggregator = NbtPathValue.aggregatorOf(args.get(index + 1));
            if (aggregator < 0) {
                throw new ExprParseException("'" + args.get(index + 1)
                    + "' is not an NBT aggregator (first, sum, max, min, count)", at);
            }
        }
        NbtPathArgument.NbtPath path = NbtPathValue.parse(pathSource);
        if (path == null) throw new ExprParseException("'" + pathSource + "' is not a valid NBT path", at);
        return new Query(root, path, aggregator, needsContainer, needsPeer);
    }

    private static @Nullable Entity peerOr(int slot, @Nullable Entity fallback) {
        Entity bound = ExprPeer.frame()[slot];
        return bound != null ? bound : fallback;
    }
}
