package dev.overgrown.apoli.client.disguise;

import com.mojang.authlib.GameProfile;
import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.entity.disguise.DisguiseData;
import dev.overgrown.apoli.entity.disguise.DisguiseManager;
import dev.overgrown.apoli.mixin.disguise.WalkAnimationStateAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.WalkAnimationState;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public final class ClientDisguiseManager {
    private ClientDisguiseManager() {}

    private static final byte ATTACK_EVENT = 4;
    private static final String FALLBACK_NAME = "Player";
    private static final EquipmentSlot[] MIRRORED_SLOTS = {
        EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND,
        EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    private static final Map<Integer, DisguiseData> DISGUISES = new ConcurrentHashMap<>();
    private static final Map<Integer, Entity> DUMMIES = new ConcurrentHashMap<>();
    private static final Set<Integer> UNTICKABLE = ConcurrentHashMap.newKeySet();

    @Nullable
    private static Entity renderActor;
    private static final java.util.Set<Object> LAYERED =
        java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    public static void install() {
        DisguiseManager.setClientView(new DisguiseManager.ClientView() {
            @Override
            public boolean isDisguised(int netId) {
                return DISGUISES.containsKey(netId);
            }

            @Override
            public boolean isDisguisedAs(int actorNetId, Entity target) {
                return DisguiseManager.matches(DISGUISES.get(actorNetId), target);
            }

            @Override
            public DisguiseData data(int netId) {
                return DISGUISES.get(netId);
            }

            @Override
            public String profileName(java.util.UUID uuid) {
                ClientPacketListener connection = Minecraft.getInstance().getConnection();
                if (connection == null) return null;
                PlayerInfo info = connection.getPlayerInfo(uuid);
                return info == null ? null : info.getProfile().getName();
            }
        });
    }

    public static void apply(int netId, DisguiseData data) {
        DISGUISES.put(netId, data);
        DUMMIES.remove(netId);
        UNTICKABLE.remove(netId);
        if (!data.isPlayerDisguise()) {
            createDummy(netId, data);
        }
    }

    public static void remove(int netId) {
        DISGUISES.remove(netId);
        DUMMIES.remove(netId);
        UNTICKABLE.remove(netId);
    }

    public static void clear() {
        ClientPerceptions.clear();
        DISGUISES.clear();
        DUMMIES.clear();
        UNTICKABLE.clear();
        renderActor = null;
    }

    public static boolean hasAny() {
        return !DISGUISES.isEmpty();
    }

    @Nullable
    public static DisguiseData get(int netId) {
        return DISGUISES.isEmpty() ? null : DISGUISES.get(netId);
    }

    @Nullable
    public static PlayerSkin playerSkin(int netId) {
        DisguiseData data = get(netId);
        if (data == null || !data.isPlayerDisguise() || data.playerUuid().isEmpty()) return null;
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        if (connection == null) return null;
        PlayerInfo info = connection.getPlayerInfo(data.playerUuid().get());
        return info == null ? null : info.getSkin();
    }

    public static void tick(Minecraft mc) {
        ClientPerceptions.tick(mc);
        if (DUMMIES.isEmpty()) return;
        Level level = mc.level;
        if (level == null) {
            DUMMIES.clear();
            UNTICKABLE.clear();
            return;
        }
        if (mc.isPaused()) return;

        for (Iterator<Map.Entry<Integer, Entity>> it = DUMMIES.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, Entity> entry = it.next();
            Integer netId = entry.getKey();
            DisguiseData data = DISGUISES.get(netId);
            if (data == null) {
                it.remove();
                UNTICKABLE.remove(netId);
                continue;
            }
            Entity dummy = entry.getValue();
            if (dummy.level() != level) {
                it.remove();
                UNTICKABLE.remove(netId);
                continue;
            }
            Entity actor = level.getEntity(netId);
            if (actor == null) continue;

            boolean tickable = !UNTICKABLE.contains(netId);
            if (!advance(actor, dummy, tickable, data.entityTypeId()) && tickable) UNTICKABLE.add(netId);
        }
    }

    static boolean advance(Entity actor, Entity dummy, boolean tickable, Object label) {
        mirrorPose(actor, dummy);
        mirrorState(actor, dummy);
        if (!(dummy instanceof LivingEntity)) return tickable;
        if (tickable) {
            try {
                dummy.tick();
            } catch (Throwable t) {
                tickable = false;
                Apoli.LOGGER.warn("[Apoli] Disguise dummy {} threw while ticking; its animations are disabled", label, t);
            }
            if (dummy.isRemoved()) tickable = false;
        }
        mirrorAnimation(actor, dummy);
        return tickable;
    }

    public static void onSwing(Entity actor, InteractionHand hand) {
        swingDummy(actor, dummyFor(actor), hand);
        swingDummy(actor, ClientPerceptions.activeDummy(actor), hand);
    }

    public static void onEntityEvent(Entity actor, byte eventId) {
        eventDummy(actor, dummyFor(actor), eventId);
        eventDummy(actor, ClientPerceptions.activeDummy(actor), eventId);
    }

    public static void forEachBody(Entity actor, Consumer<Entity> run) {
        run.accept(actor);
        Entity dummy = dummyFor(actor);
        if (dummy != null) run.accept(dummy);
        Entity perceived = ClientPerceptions.activeDummy(actor);
        if (perceived != null) run.accept(perceived);
    }

    private static void swingDummy(Entity actor, @Nullable Entity dummy, InteractionHand hand) {
        if (dummy == null) return;
        dummy.tickCount = actor.tickCount;
        if (dummy instanceof LivingEntity living) living.swing(hand);
        fireEvent(dummy, ATTACK_EVENT);
    }

    private static void eventDummy(Entity actor, @Nullable Entity dummy, byte eventId) {
        if (dummy == null) return;
        dummy.tickCount = actor.tickCount;
        fireEvent(dummy, eventId);
    }

    @Nullable
    private static Entity dummyFor(Entity actor) {
        if (DUMMIES.isEmpty()) return null;
        Entity dummy = DUMMIES.get(actor.getId());
        if (dummy == null) return null;
        return dummy.level() == actor.level() ? dummy : null;
    }

    private static void fireEvent(Entity dummy, byte eventId) {
        try {
            dummy.handleEntityEvent(eventId);
        } catch (Throwable ignored) {
        }
    }

    @Nullable
    public static Entity syncedDummy(int netId, Entity actor) {
        Entity dummy = DUMMIES.get(netId);
        boolean created = false;
        if (dummy == null || dummy.level() != actor.level()) {
            DisguiseData data = DISGUISES.get(netId);
            if (data == null || (data.isPlayerDisguise() && actor instanceof Player)) return null;
            dummy = createDummy(netId, data);
            if (dummy == null) return null;
            mirrorState(actor, dummy);
            created = true;
        }
        mirrorPose(actor, dummy);
        if (created) {
            mirrorAnimation(actor, dummy);
            if (dummy instanceof DisguisePlayerDummy playerDummy) playerDummy.snapCloak();
        }
        return dummy;
    }

    @Nullable
    public static Entity renderActor() {
        return renderActor;
    }

    public static void ensureCustomModelLayer(net.minecraft.client.renderer.entity.EntityRenderDispatcher dispatcher,
                                              Entity dummy) {
        net.minecraft.client.renderer.entity.EntityRenderer<?> renderer = dispatcher.getRenderer(dummy);
        if (!(renderer instanceof net.minecraft.client.renderer.entity.LivingEntityRenderer<?, ?> living)) return;
        if (!(living.getModel() instanceof net.minecraft.client.model.HumanoidModel<?>)) return;
        if (!LAYERED.add(renderer)) return;
        ((dev.overgrown.apoli.mixin.disguise.LivingEntityRendererAddLayerAccessor) renderer).apoli$addLayer(
            new dev.overgrown.apoli.client.render.DisguiseCustomModelLayer<>(living));
    }

    @Nullable
    public static Entity beginDisguiseRender(Entity actor) {
        Entity previous = renderActor;
        renderActor = actor;
        return previous;
    }

    public static void endDisguiseRender(@Nullable Entity previous) {
        renderActor = previous;
    }

    public static boolean hidesName(Entity rendered) {
        Entity actor = renderActor;
        if (actor == null || rendered.getId() != dummyId(actor.getId())) return false;
        DisguiseData data = DISGUISES.get(actor.getId());
        return data != null && data.name().isPresent() && data.name().get().isEmpty();
    }

    public static Entity powerSource(Entity rendered) {
        Entity actor = renderActor;
        return actor != null && rendered.getId() == dummyId(actor.getId()) ? actor : rendered;
    }

    static int dummyId(int netId) {
        return -netId - 1;
    }

    static void mirrorPose(Entity actor, Entity dummy) {
        dummy.setPos(actor.getX(), actor.getY(), actor.getZ());
        dummy.xo = actor.xo;
        dummy.yo = actor.yo;
        dummy.zo = actor.zo;
        dummy.xOld = actor.xOld;
        dummy.yOld = actor.yOld;
        dummy.zOld = actor.zOld;
        dummy.setYRot(actor.getYRot());
        dummy.setXRot(actor.getXRot());
        dummy.yRotO = actor.yRotO;
        dummy.xRotO = actor.xRotO;
        dummy.tickCount = actor.tickCount;
        dummy.setRemainingFireTicks(actor.isOnFire() ? 1 : 0);

        if (dummy instanceof LivingEntity dummyLiving && actor instanceof LivingEntity actorLiving) {
            dummyLiving.yBodyRot = actorLiving.yBodyRot;
            dummyLiving.yBodyRotO = actorLiving.yBodyRotO;
            dummyLiving.yHeadRot = actorLiving.yHeadRot;
            dummyLiving.yHeadRotO = actorLiving.yHeadRotO;
            dummyLiving.hurtTime = actorLiving.hurtTime;
            dummyLiving.deathTime = actorLiving.deathTime;
        }
    }

    static void mirrorAnimation(Entity actor, Entity dummy) {
        if (!(dummy instanceof Player dummyPlayer) || !(actor instanceof LivingEntity actorLiving)) return;
        WalkAnimationState source = actorLiving.walkAnimation;
        WalkAnimationState target = dummyPlayer.walkAnimation;
        ((WalkAnimationStateAccessor) target).apoli$setSpeedOld(((WalkAnimationStateAccessor) source).apoli$getSpeedOld());
        target.setSpeed(source.speed());
        ((WalkAnimationStateAccessor) target).apoli$setPosition(source.position());
        dummyPlayer.oAttackAnim = actorLiving.oAttackAnim;
        dummyPlayer.attackAnim = actorLiving.attackAnim;
    }

    static void mirrorState(Entity actor, Entity dummy) {
        dummy.setDeltaMovement(Vec3.ZERO);
        dummy.setOnGround(actor.onGround());
        dummy.setPose(actor.getPose());
        dummy.setSprinting(actor.isSprinting());
        dummy.setShiftKeyDown(actor.isShiftKeyDown());
        if (dummy instanceof Player dummyPlayer && actor instanceof LivingEntity actorLiving) {
            for (int i = 0; i < MIRRORED_SLOTS.length; i++) {
                EquipmentSlot slot = MIRRORED_SLOTS[i];
                dummyPlayer.setItemSlot(slot, actorLiving.getItemBySlot(slot));
            }
        }
    }

    @Nullable
    private static Entity createDummy(int netId, DisguiseData data) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return null;
        try {
            Entity dummy = data.isPlayerDisguise() ? createPlayerDummy(mc, data) : createEntityDummy(mc, data);
            if (dummy == null) return null;
            prepareDummy(dummy, netId);
            DUMMIES.put(netId, dummy);
            UNTICKABLE.remove(netId);
            return dummy;
        } catch (Exception ignored) {
            return null;
        }
    }

    static void prepareDummy(Entity dummy, int netId) {
        dummy.setId(dummyId(netId));
        dummy.setSilent(true);
        dummy.setNoGravity(true);
        dummy.noPhysics = true;
    }

    @Nullable
    private static Entity createEntityDummy(Minecraft mc, DisguiseData data) {
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(data.entityTypeId());
        if (type == null) return null;
        Entity dummy = type.create(mc.level);
        if (dummy == null) return null;
        data.nbt().ifPresent(nbt -> {
            CompoundTag merged = dummy.saveWithoutId(new CompoundTag());
            merged.merge(nbt);
            dummy.load(merged);
        });
        return dummy;
    }

    @Nullable
    private static Entity createPlayerDummy(Minecraft mc, DisguiseData data) {
        UUID uuid = data.playerUuid().orElse(null);
        if (uuid == null) return null;
        ClientPacketListener connection = mc.getConnection();
        PlayerInfo info = connection == null ? null : connection.getPlayerInfo(uuid);
        GameProfile profile = info != null
            ? info.getProfile()
            : new GameProfile(uuid, data.name().filter(name -> !name.isEmpty()).orElse(FALLBACK_NAME));
        return new DisguisePlayerDummy(mc.level, profile);
    }
}
