package dev.overgrown.apoli.action.builtin;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.builtin.bientity.PunchBiEntityAction;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.compat.FakePlayers;
import dev.overgrown.apoli.data.Hand;
import dev.overgrown.apoli.data.ItemStackData;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public final class UseSimulation {
    public record Cfg(Optional<ItemStackData> stack, Optional<Hand> hand, boolean swingHand) {
        @Nullable
        public ItemStack item() {
            return stack.map(ItemStackData::stack).orElse(null);
        }

        @Nullable
        public InteractionHand vanillaHand() {
            return hand.map(Hand::vanilla).orElse(null);
        }
    }

    public static final MapCodec<Cfg> CFG_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        LoggedOptionalField.strict("stack", ItemStackData.CODEC).forGetter(Cfg::stack),
        LoggedOptionalField.strict("hand", Hand.CODEC).forGetter(Cfg::hand),
        Codec.BOOL.optionalFieldOf("swing_hand", true).forGetter(Cfg::swingHand)
    ).apply(i, Cfg::new));

    private static final InteractionHand[] BOTH = {InteractionHand.MAIN_HAND, InteractionHand.OFF_HAND};
    private static final InteractionHand[] MAIN = {InteractionHand.MAIN_HAND};
    private static final InteractionHand[] OFF = {InteractionHand.OFF_HAND};

    private static int running;

    private UseSimulation() {}

    public static boolean running() {
        return running > 0;
    }

    public static InteractionResult onEntity(Entity actor, Entity target, Cfg cfg) {
        if (running > 0 || !(actor.level() instanceof ServerLevel level) || target.isRemoved()
            || !level.getWorldBorder().isWithinBounds(target.blockPosition())) return InteractionResult.PASS;
        running++;
        try {
            User user = User.begin(actor, level, cfg.item());
            try {
                for (InteractionHand hand : hands(cfg.vanillaHand(), user.substitute)) {
                    InteractionResult result = interact(user, target, hand);
                    if (result.consumesAction()) {
                        if (cfg.swingHand() && result.shouldSwing()) user.swing(hand);
                        return result;
                    }
                }
                return InteractionResult.PASS;
            } finally {
                user.end(target);
            }
        } finally {
            running--;
        }
    }

    public static InteractionResult onBlock(@Nullable Entity actor, ServerLevel level, BlockHitResult hit, Cfg cfg) {
        return onBlock(actor, level, hit, cfg.item(), cfg.vanillaHand(), cfg.swingHand(), null);
    }

    public static InteractionResult onBlock(ServerPlayer player, BlockHitResult hit, boolean sneak) {
        return onBlock(player, player.serverLevel(), hit, null, InteractionHand.MAIN_HAND, true, sneak);
    }

    private static InteractionResult onBlock(@Nullable Entity actor, ServerLevel level, BlockHitResult hit, @Nullable ItemStack stack,
                                             @Nullable InteractionHand only, boolean swing, @Nullable Boolean sneak) {
        if (running > 0) return InteractionResult.PASS;
        running++;
        try {
            User user = User.begin(actor, level, stack);
            ServerPlayer player = user.player;
            if (actor == null) user.face(hit);
            if (!level.mayInteract(player, hit.getBlockPos())) {
                user.end(null);
                return InteractionResult.PASS;
            }
            boolean wasSneaking = player.isShiftKeyDown();
            if (sneak != null && sneak != wasSneaking) player.setShiftKeyDown(sneak);
            try {
                for (InteractionHand hand : hands(only, user.substitute)) {
                    InteractionResult result = player.gameMode.useItemOn(player, level, player.getItemInHand(hand), hand, hit);
                    if (result.consumesAction()) {
                        if (swing && result.shouldSwing()) user.swing(hand);
                        return result;
                    }
                    if (result == InteractionResult.FAIL) return result;
                }
                return InteractionResult.PASS;
            } finally {
                if (player.isShiftKeyDown() != wasSneaking) player.setShiftKeyDown(wasSneaking);
                user.end(null);
            }
        } finally {
            running--;
        }
    }

    public static InteractionResult inAir(Entity actor, Cfg cfg) {
        if (running > 0 || !(actor.level() instanceof ServerLevel level)) return InteractionResult.PASS;
        running++;
        try {
            User user = User.begin(actor, level, cfg.item());
            ServerPlayer player = user.player;
            try {
                for (InteractionHand hand : hands(cfg.vanillaHand(), user.substitute)) {
                    ItemStack held = player.getItemInHand(hand);
                    if (held.isEmpty() || !held.isItemEnabled(level.enabledFeatures())) continue;
                    if (user.standIn && user.substitute == null && actor instanceof LivingEntity living && consumed(held)) {
                        living.startUsingItem(hand);
                        return InteractionResult.CONSUME;
                    }
                    InteractionResult result = player.gameMode.useItem(player, level, held, hand);
                    if (result.consumesAction()) {
                        if (cfg.swingHand() && result.shouldSwing()) user.swing(hand);
                        return result;
                    }
                }
                return InteractionResult.PASS;
            } finally {
                user.end(null);
            }
        } finally {
            running--;
        }
    }

    private static InteractionHand[] hands(@Nullable InteractionHand only, @Nullable ItemStack substitute) {
        if (substitute != null || only == InteractionHand.MAIN_HAND) return MAIN;
        return only == InteractionHand.OFF_HAND ? OFF : BOTH;
    }

    private static boolean consumed(ItemStack stack) {
        UseAnim animation = stack.getUseAnimation();
        return animation == UseAnim.EAT || animation == UseAnim.DRINK;
    }

    private static InteractionResult interact(User user, Entity target, InteractionHand hand) {
        ServerPlayer player = user.player;
        ItemStack held = player.getItemInHand(hand);
        if (!held.isItemEnabled(player.level().enabledFeatures())) return InteractionResult.PASS;
        ItemStack before = user.standIn ? ItemStack.EMPTY : held.copy();
        AABB box = target.getBoundingBox();
        Vec3 center = box.getCenter();
        Vec3 at = box.clip(player.getEyePosition(), center).orElse(center);
        InteractionResult result = UseEntityCallback.EVENT.invoker().interact(player, player.level(), hand, target, new EntityHitResult(target, at));
        if (result == InteractionResult.PASS) result = target.interactAt(player, at.subtract(target.position()), hand);
        if (!result.consumesAction()) {
            result = UseEntityCallback.EVENT.invoker().interact(player, player.level(), hand, target, null);
            if (result == InteractionResult.PASS) result = player.interactOn(target, hand);
        }
        if (result.consumesAction() && !user.standIn) {
            CriteriaTriggers.PLAYER_INTERACTED_WITH_ENTITY.trigger(player, result.indicateItemUse() ? before : ItemStack.EMPTY, target);
        }
        return result;
    }

    private static final class User {
        final ServerPlayer player;
        @Nullable final Entity actor;
        final boolean standIn;
        @Nullable final ItemStack substitute;
        ItemStack original = ItemStack.EMPTY;
        ItemStack main = ItemStack.EMPTY;
        ItemStack off = ItemStack.EMPTY;

        private User(ServerPlayer player, @Nullable Entity actor, boolean standIn, @Nullable ItemStack substitute) {
            this.player = player;
            this.actor = actor;
            this.standIn = standIn;
            this.substitute = substitute;
        }

        static User begin(@Nullable Entity actor, ServerLevel level, @Nullable ItemStack stack) {
            ItemStack substitute = stack == null ? null : stack.copy();
            if (actor instanceof ServerPlayer self) {
                User user = new User(self, actor, false, substitute);
                if (substitute != null) {
                    user.original = self.getMainHandItem();
                    PunchBiEntityAction.hold(self, user.original, substitute);
                }
                return user;
            }
            ServerPlayer standIn = FakePlayers.standIn(level);
            User user = new User(standIn, actor, true, substitute);
            standIn.getInventory().clearContent();
            if (actor != null) {
                standIn.moveTo(actor.getX(), actor.getEyeY() - standIn.getEyeHeight(), actor.getZ(), actor.getYRot(), actor.getXRot());
                standIn.setYHeadRot(actor.getYHeadRot());
                standIn.setShiftKeyDown(actor.isShiftKeyDown());
            }
            if (substitute != null) {
                standIn.setItemInHand(InteractionHand.MAIN_HAND, substitute);
            } else if (actor instanceof LivingEntity living) {
                user.main = living.getMainHandItem();
                user.off = living.getOffhandItem();
                standIn.setItemInHand(InteractionHand.MAIN_HAND, user.main);
                standIn.setItemInHand(InteractionHand.OFF_HAND, user.off);
            }
            return user;
        }

        void face(BlockHitResult hit) {
            Vec3 at = hit.getLocation();
            Direction face = hit.getDirection();
            double dx = -face.getStepX(), dy = -face.getStepY(), dz = -face.getStepZ();
            float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
            float pitch = (float) -(Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * Mth.RAD_TO_DEG);
            player.moveTo(at.x - dx, at.y - dy - player.getEyeHeight(), at.z - dz, yaw, pitch);
            player.setYHeadRot(yaw);
        }

        void swing(InteractionHand hand) {
            if (!standIn) player.swing(hand, true);
            else if (actor instanceof LivingEntity living) living.swing(hand, true);
        }

        void end(@Nullable Entity target) {
            if (!standIn) {
                if (substitute == null) return;
                ItemStack result = player.getMainHandItem();
                PunchBiEntityAction.hold(player, result, original);
                if (changed(result)) player.getInventory().placeItemBackInInventory(result);
                return;
            }
            if (player.containerMenu != player.inventoryMenu) player.closeContainer();
            ItemStack heldMain = player.getMainHandItem();
            ItemStack heldOff = player.getOffhandItem();
            if (substitute != null) {
                if (changed(heldMain)) give(heldMain);
                give(heldOff);
            } else if (actor instanceof LivingEntity living) {
                if (heldMain != main) living.setItemInHand(InteractionHand.MAIN_HAND, heldMain);
                if (heldOff != off) living.setItemInHand(InteractionHand.OFF_HAND, heldOff);
            } else {
                give(heldMain);
                give(heldOff);
            }
            Inventory inventory = player.getInventory();
            inventory.setItem(inventory.selected, ItemStack.EMPTY);
            inventory.offhand.set(0, ItemStack.EMPTY);
            for (int i = 0; i < inventory.getContainerSize(); i++) give(inventory.getItem(i));
            inventory.clearContent();
            player.stopUsingItem();
            player.setShiftKeyDown(false);
            if (target != null) handOver(target);
        }

        private void handOver(Entity target) {
            if (target instanceof AbstractVillager merchant && merchant.getTradingPlayer() == player) merchant.setTradingPlayer(null);
            if (actor == null) return;
            if (target instanceof Leashable leashable && leashable.getLeashHolder() == player) leashable.setLeashedTo(actor, true);
            if (target instanceof TamableAnimal tamable && player.getUUID().equals(tamable.getOwnerUUID())) tamable.setOwnerUUID(actor.getUUID());
        }

        private boolean changed(ItemStack result) {
            return !result.isEmpty() && substitute != null && !result.is(substitute.getItem());
        }

        private void give(ItemStack stack) {
            if (stack.isEmpty()) return;
            if (actor != null) {
                actor.spawnAtLocation(stack);
                return;
            }
            player.level().addFreshEntity(new ItemEntity(player.level(), player.getX(), player.getEyeY(), player.getZ(), stack));
        }
    }
}
