package dev.overgrown.apoli.compat.exposure;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.ApoliNetwork;
import dev.overgrown.apoli.action.BiEntityAction;
import dev.overgrown.apoli.action.BlockAction;
import dev.overgrown.apoli.action.EntityAction;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.compat.exposure.action.PictureAction;
import dev.overgrown.apoli.condition.BiEntityCondition;
import dev.overgrown.apoli.condition.BlockCondition;
import dev.overgrown.apoli.condition.ItemCondition;
import dev.overgrown.apoli.condition.context.BiEntityCtx;
import dev.overgrown.apoli.condition.context.BlockCtx;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.condition.context.ItemCtx;
import dev.overgrown.apoli.data.Expression;
import dev.overgrown.apoli.data.HudRender;
import dev.overgrown.apoli.network.payload.PowerActivatedS2C;
import dev.overgrown.apoli.power.HudRendered;
import dev.overgrown.apoli.power.PowerContainer;
import dev.overgrown.apoli.power.PowerLookup;
import dev.overgrown.apoli.power.PowerResources;
import dev.overgrown.apoli.power.PowerType;
import dev.overgrown.apoli.power.PowerTypeRegistry;
import io.github.mortuusars.exposure.world.camera.frame.Frame;
import io.github.mortuusars.exposure.world.item.PhotographItem;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundContainerClosePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.UUID;

public final class PictureClickPower extends PowerType<PictureClickPower.Config> {
    public static final ResourceLocation CANONICAL = dev.overgrown.apoli.Apoli.id("action_on_picture_click");
    private static final double MAX_RANGE = 256.0;
    private static final double BEHIND = 1.0;

    public enum Button implements StringRepresentable {
        LEFT("left"), RIGHT("right"), MIDDLE("middle");

        public static final Codec<Button> CODEC = StringRepresentable.fromEnum(Button::values);

        private final String name;

        Button(String name) {
            this.name = name;
        }

        public static boolean known(int button) {
            return button >= 0 && button < values().length;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public record Clicked(Optional<BiEntityAction> bientityAction, Optional<BiEntityCondition> bientityCondition,
                          Optional<BlockAction> blockAction, Optional<BlockCondition> blockCondition,
                          Optional<EntityAction> entityAction, Optional<ItemCondition> itemCondition) {
        static final MapCodec<Clicked> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            LoggedOptionalField.strict("bientity_action", BiEntityAction.CODEC).forGetter(Clicked::bientityAction),
            LoggedOptionalField.strict("bientity_condition", BiEntityCondition.CODEC).forGetter(Clicked::bientityCondition),
            LoggedOptionalField.strict("block_action", BlockAction.CODEC).forGetter(Clicked::blockAction),
            LoggedOptionalField.strict("block_condition", BlockCondition.CODEC).forGetter(Clicked::blockCondition),
            LoggedOptionalField.strict("entity_action", EntityAction.CODEC).forGetter(Clicked::entityAction),
            LoggedOptionalField.strict("item_condition", ItemCondition.CODEC).forGetter(Clicked::itemCondition)
        ).apply(i, Clicked::new));
    }

    public record Config(Clicked clicked, Button button, Expression range, boolean sameDimension, boolean outline,
                         boolean close, Expression cooldown, HudRender hudRender,
                         PictureAction.Update update) implements HudRendered {
        public boolean forEntities() {
            return clicked.bientityAction().isPresent() || clicked.bientityCondition().isPresent();
        }

        public boolean forBlocks() {
            return clicked.blockAction().isPresent() || clicked.blockCondition().isPresent();
        }
    }

    private record StateKey(UUID entity, ResourceLocation powerId) {}

    private record Click(ServerPlayer player, ItemStack photograph, Frame frame, PictureLens lens, ServerLevel level,
                         double x, double y) {}

    private final Map<StateKey, Integer> cooldowns = new HashMap<>();

    @Override
    public MapCodec<Config> configCodec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            Clicked.CODEC.forGetter(Config::clicked),
            LoggedOptionalField.of("button", Button.CODEC, Button.LEFT).forGetter(Config::button),
            LoggedOptionalField.of("range", Expression.DOUBLE_OR_EXPR, Expression.constant(100)).forGetter(Config::range),
            Codec.BOOL.optionalFieldOf("same_dimension", false).forGetter(Config::sameDimension),
            Codec.BOOL.optionalFieldOf("outline", true).forGetter(Config::outline),
            Codec.BOOL.optionalFieldOf("close", false).forGetter(Config::close),
            Expression.INT_OR_EXPR.optionalFieldOf("cooldown", Expression.constant(0)).forGetter(Config::cooldown),
            HudRender.CODEC.optionalFieldOf("hud_render", HudRender.DONT_RENDER).forGetter(Config::hudRender),
            PictureAction.Update.CODEC.forGetter(Config::update)
        ).apply(i, Config::new));
    }

    // Only where the player clicked comes from the client.
    public static void click(ServerPlayer player, String id, double x, double y, int button) {
        if (!Button.known(button) || !(x >= 0.0 && x <= 1.0 && y >= 0.0 && y <= 1.0)) return;
        if (player.isSpectator() || !PowerLookup.holdsType(player, CANONICAL)) return;
        if (!(PowerTypeRegistry.get(CANONICAL) instanceof PictureClickPower type)) return;
        ItemStack photograph = photograph(player, id);
        Frame frame = photograph.isEmpty() ? null : Pictures.frame(photograph);
        PictureLens lens = frame == null ? null : PictureLens.of(frame);
        ServerLevel level = lens == null ? null : Pictures.level(player.server, frame);
        if (level == null) return;
        Click click = new Click(player, photograph, frame, lens, level, x, y);
        boolean[] close = {false};
        PowerLookup.forEachEntry(player, CANONICAL, Config.class, (powerId, cfg) -> {
            if (cfg.button().ordinal() != button) return;
            StateKey key = new StateKey(player.getUUID(), powerId);
            if (type.cooldowns.getOrDefault(key, 0) > 0 || !use(cfg, click)) return;
            cfg.update().after(player, player.server, frame);
            if (cfg.close()) close[0] = true;
            PowerContainer container = PowerContainer.of(player);
            int ticks = container == null ? 0 : Math.max(PowerResources.cooldownTicks(cfg.cooldown(), container), 0);
            if (ticks <= 0) return;
            type.cooldowns.put(key, ticks);
            ApoliNetwork.sendActivated(player, new PowerActivatedS2C(powerId, ticks));
        });
        if (close[0]) player.connection.send(new ClientboundContainerClosePacket(player.containerMenu.containerId));
    }

    private static ItemStack photograph(ServerPlayer player, String id) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            for (ItemStack photograph : PictureItems.photographs(inventory.getItem(slot))) {
                if (photograph.getItem() instanceof PhotographItem item
                    && item.getFrame(photograph).identifier().getId().filter(id::equals).isPresent()) return photograph;
            }
        }
        return ItemStack.EMPTY;
    }

    private static boolean use(Config cfg, Click click) {
        Clicked clicked = cfg.clicked();
        ServerPlayer player = click.player();
        if (clicked.itemCondition().isPresent()
            && !clicked.itemCondition().get().test(new ItemCtx(click.photograph(), player.level(), player))) return false;
        double range = Math.min(cfg.range().eval(player), MAX_RANGE);
        if (cfg.forEntities()) {
            Entity subject = subject(cfg, click, range);
            if (subject != null) {
                BiEntityCtx ctx = new BiEntityCtx(player, subject, player.level());
                run(cfg, click, subject.position(), 1, () -> clicked.bientityAction().ifPresent(action -> action.run(ctx)));
                return true;
            }
        }
        if (cfg.forBlocks()) {
            if (cfg.sameDimension() && click.level() != player.level()) return false;
            BlockHitResult hit = clip(click, range, false);
            if (hit == null) return false;
            BlockPos pos = hit.getBlockPos();
            BlockCtx ctx = new BlockCtx(pos, click.level().getBlockState(pos), click.level(), player);
            if (clicked.blockCondition().isPresent() && !clicked.blockCondition().get().test(ctx)) return false;
            run(cfg, click, Vec3.atCenterOf(pos), 0, () -> clicked.blockAction().ifPresent(action -> action.run(ctx)));
            return true;
        }
        if (cfg.forEntities()) return false;
        run(cfg, click, Vec3.ZERO, 0, () -> {});
        return true;
    }

    private static void run(Config cfg, Click click, Vec3 pos, int subjects, Runnable action) {
        PictureAction.withVariables(click.frame(), pos, subjects, () -> {
            action.run();
            cfg.clicked().entityAction().ifPresent(self -> self.run(new EntityCtx(click.player(), click.player().level())));
        });
    }

    private static @Nullable Entity subject(Config cfg, Click click, double range) {
        BlockHitResult wall = clip(click, range, true);
        double covered = wall == null ? Double.MAX_VALUE : click.lens().depth(wall.getLocation()) + BEHIND;
        for (PictureLens.Subject subject : PictureLens.subjects(click.frame())) {
            if (!subject.contains(click.x(), click.y()) || subject.distance() > range || subject.distance() > covered) continue;
            Entity entity = Pictures.find(click.player().server, subject.id());
            if (entity == null || entity.isRemoved()) continue;
            if (cfg.sameDimension() && entity.level() != click.player().level()) continue;
            BiEntityCtx ctx = new BiEntityCtx(click.player(), entity, click.player().level());
            if (cfg.clicked().bientityCondition().isEmpty() || cfg.clicked().bientityCondition().get().test(ctx)) return entity;
        }
        return null;
    }

    private static @Nullable BlockHitResult clip(Click click, double range, boolean solid) {
        Vec3 from = click.lens().eye();
        Vec3 direction = click.lens().direction(click.x(), click.y());
        double loaded = 0.0;
        while (loaded < range && click.level().hasChunkAt(BlockPos.containing(from.add(direction.scale(Math.min(loaded + 1.0, range)))))) {
            loaded = Math.min(loaded + 1.0, range);
        }
        if (loaded <= 0.0) return null;
        Vec3 to = from.add(direction.scale(loaded));
        BlockHitResult hit = click.level().clip(solid ? new SolidClip(from, to, click.player())
            : new ClipContext(from, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, click.player()));
        return hit.getType() == HitResult.Type.BLOCK ? hit : null;
    }

    private static final class SolidClip extends ClipContext {
        private SolidClip(Vec3 from, Vec3 to, Entity entity) {
            super(from, to, Block.COLLIDER, Fluid.NONE, entity);
        }

        @Override
        public VoxelShape getBlockShape(BlockState state, BlockGetter level, BlockPos pos) {
            return state.canOcclude() ? state.getShape(level, pos) : Shapes.empty();
        }
    }

    // What the holder could click on in this picture, for the outline.
    public static List<PictureLens.Subject> outlined(@Nullable Entity holder, Frame frame) {
        List<PictureLens.Subject> subjects = new ArrayList<>();
        if (!PowerLookup.holdsType(holder, CANONICAL)) return subjects;
        double[] range = {0.0};
        PowerLookup.forEach(holder, CANONICAL, Config.class, cfg -> {
            if (cfg.outline() && cfg.forEntities()) range[0] = Math.max(range[0], cfg.range().eval(holder));
        });
        for (PictureLens.Subject subject : PictureLens.subjects(frame)) {
            if (subject.distance() <= range[0]) subjects.add(subject);
        }
        return subjects;
    }

    @Override
    public void tick(ResourceLocation powerId, Config cfg, PowerContainer holder) {
        StateKey key = new StateKey(holder.rawOwner().getUUID(), powerId);
        Integer left = cooldowns.get(key);
        if (left == null) return;
        if (left <= 1) cooldowns.remove(key);
        else cooldowns.put(key, left - 1);
    }

    @Override
    public void onRemoved(ResourceLocation powerId, Config cfg, PowerContainer holder, ResourceLocation source) {
        if (!holder.hasPower(powerId)) cooldowns.remove(new StateKey(holder.rawOwner().getUUID(), powerId));
    }

    @Override
    public boolean isCooldown() {
        return true;
    }

    @Override
    public OptionalDouble readResource(ResourceLocation powerId, Config cfg, PowerContainer holder) {
        Entity owner = holder.rawOwner();
        if (owner.level().isClientSide()) return OptionalDouble.of(PowerResources.clientCooldown(holder, powerId));
        return OptionalDouble.of(cooldowns.getOrDefault(new StateKey(owner.getUUID(), powerId), 0));
    }

    @Override
    public OptionalDouble writeResource(ResourceLocation powerId, Config cfg, PowerContainer holder, double value) {
        Entity owner = holder.rawOwner();
        if (owner.level().isClientSide()) return OptionalDouble.empty();
        int clamped = Math.max(0, Math.min(PowerResources.whole(value), Math.max(PowerResources.cooldownTicks(cfg.cooldown(), holder), 0)));
        StateKey key = new StateKey(owner.getUUID(), powerId);
        if (clamped == 0) cooldowns.remove(key);
        else cooldowns.put(key, clamped);
        if (owner instanceof ServerPlayer player) ApoliNetwork.sendActivated(player, new PowerActivatedS2C(powerId, clamped));
        return OptionalDouble.of(clamped);
    }

    @Override
    public OptionalDouble resourceBound(ResourceLocation powerId, Config cfg, PowerContainer holder, boolean max) {
        return OptionalDouble.of(max ? Math.max(PowerResources.cooldownTicks(cfg.cooldown(), holder), 0) : 0);
    }
}
