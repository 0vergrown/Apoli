package dev.overgrown.apoli.client;

import dev.overgrown.apoli.client.rope.RopeClientManager;
import dev.overgrown.apoli.client.rope.VerletRopeState;
import dev.overgrown.apoli.network.payload.ApplyVelocityS2C;
import dev.overgrown.apoli.network.payload.PowerActivatedS2C;
import dev.overgrown.apoli.network.payload.RopeCreateS2C;
import dev.overgrown.apoli.network.payload.RopeDeleteS2C;
import dev.overgrown.apoli.network.payload.RopeVerletLengthS2C;
import dev.overgrown.apoli.network.payload.SyncEntityPowersS2C;
import dev.overgrown.apoli.network.payload.SyncKeybindsS2C;
import dev.overgrown.apoli.network.payload.SyncPowersS2C;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public final class ClientPayloadHandlers {
    private ClientPayloadHandlers() {}

    public static void onCarriedItem(dev.overgrown.apoli.network.payload.CarriedItemS2C msg) {
        net.minecraft.client.player.LocalPlayer player = net.minecraft.client.Minecraft.getInstance().player;
        if (player != null) player.containerMenu.setCarried(msg.stack());
    }

    public static void onSyncPowers(SyncPowersS2C msg) {
        ClientPowerState.applyPowersSync(msg);
    }

    public static void onSyncPowersChunk(dev.overgrown.apoli.network.payload.SyncPowersChunkS2C msg) {
        ClientPowerState.applyPowersChunk(msg);
    }

    public static void onSyncEntityPowers(SyncEntityPowersS2C msg) {
        ClientPowerState.applyEntityPowersSync(msg);
    }

    public static void onPowerActivated(PowerActivatedS2C msg) {
        ClientPowerState.setCooldown(msg.power(), msg.cooldown());
    }

    public static void onSyncKeybinds(SyncKeybindsS2C msg) {
        DynamicKeyMappingManager.applyKeybinds(msg.keybinds());
    }

    public static void onGunAmmo(dev.overgrown.apoli.network.payload.GunAmmoS2C msg) {
        if (dev.overgrown.apoli.compat.ModCompat.POINT_BLANK) dev.overgrown.apoli.compat.pointblank.PointBlankClient.onAmmo(msg);
    }

    public static void onGameRules(dev.overgrown.apoli.network.payload.GameRulesS2C msg) {
        dev.overgrown.apoli.gamerule.DataGameRules.applyClient(msg.values());
    }

    public static void onPowerInventory(dev.overgrown.apoli.network.payload.PowerInventoryS2C msg) {
        dev.overgrown.apoli.client.ClientPowerState.applyPowerInventory(msg);
    }

    public static void onMountOffset(dev.overgrown.apoli.network.payload.MountOffsetS2C msg) {
        dev.overgrown.apoli.mount.MountOffsets.putClient(msg.passengerId(),
            new dev.overgrown.apoli.mount.MountOffsets.Offset(msg.x(), msg.y(), msg.z(), msg.space(), msg.rotation()));
    }

    public static void onDamagePowers(dev.overgrown.apoli.network.payload.DamagePowersS2C msg) {
        DamageNumberPowers.receive(msg);
    }

    public static void onTriggerAnimation(dev.overgrown.apoli.network.payload.TriggerAnimationS2C msg) {
        dev.overgrown.apoli.client.render.AnimationTriggers.receive(msg);
    }

    public static void onBackpackState(dev.overgrown.apoli.network.payload.BackpackStateS2C msg) {
        dev.overgrown.apoli.compat.backpack.ClientBackpacks.receive(msg);
    }

    public static void onAnchoredParticles(dev.overgrown.apoli.network.payload.AnchoredParticlesS2C msg) {
        dev.overgrown.apoli.client.particle.AnchoredParticleClient.enqueue(msg);
    }

    public static void onRayParticles(dev.overgrown.apoli.network.payload.RayParticlesS2C msg) {
        dev.overgrown.apoli.client.particle.RayParticleClient.spawn(msg);
    }

    public static void onScaleSync(dev.overgrown.apoli.network.payload.ScaleSyncS2C payload) {
        net.minecraft.client.multiplayer.ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        net.minecraft.world.entity.Entity entity = level.getEntity(payload.entityId());
        if (entity == null) return;
        dev.overgrown.apoli.scale.ScaleSync.decode(entity, payload.data());
    }

    public static void onTickRate(dev.overgrown.apoli.network.payload.TickRateS2C payload) {
        ClientTickRates.set(payload.entityId(), payload.rate(), payload.baseRate());
    }

    public static void onApplyVelocity(ApplyVelocityS2C msg) {
        net.minecraft.client.multiplayer.ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        net.minecraft.world.entity.Entity e = level.getEntity(msg.entityId());
        if (e == null) return;
        net.minecraft.world.phys.Vec3 delta = new net.minecraft.world.phys.Vec3(msg.x(), msg.y(), msg.z());
        e.setDeltaMovement(msg.set() ? delta : e.getDeltaMovement().add(delta));
    }

    public static void onDisguiseUpdate(dev.overgrown.apoli.network.payload.DisguiseUpdateS2C msg) {
        msg.data().ifPresentOrElse(
            data -> dev.overgrown.apoli.client.disguise.ClientDisguiseManager.apply(msg.entityId(), data),
            () -> dev.overgrown.apoli.client.disguise.ClientDisguiseManager.remove(msg.entityId()));
    }

    public static void onTextDisplay(dev.overgrown.apoli.network.payload.TextDisplayS2C msg) {
        TextOverlayRenderer.apply(msg);
    }

    public static void onShowToast(dev.overgrown.apoli.network.payload.ShowToastS2C msg) {
        PowerToast.show(msg);
    }

    public static void onBedlessSleep(dev.overgrown.apoli.network.payload.BedlessSleepS2C msg) {
        dev.overgrown.apoli.entity.sleep.BedlessSleep.applyClient(msg.entityId(), msg.facing(), Minecraft.getInstance().level);
    }

    public static void onStopSound(dev.overgrown.apoli.network.payload.StopSoundS2C msg) {
        dev.overgrown.apoli.client.sound.SoundStopper.apply(msg);
    }

    public static void onRotation(dev.overgrown.apoli.network.payload.RotationS2C msg) {
        if (Minecraft.getInstance().player == null) return;
        dev.overgrown.apoli.entity.Rotations.apply(Minecraft.getInstance().player, msg.yaw(), msg.pitch(), msg.relative());
    }

    public static void onLabelUpdate(dev.overgrown.apoli.network.payload.LabelUpdateS2C msg) {
        ClientLabelState.apply(msg.entityId(), msg.texts());
    }

    public static void onPossessionSync(dev.overgrown.apoli.network.payload.PossessionSyncS2C msg) {
        dev.overgrown.apoli.client.possession.ClientPossession.apply(msg.possessorId(), msg.hostId());
    }

    public static void onGuiState(dev.overgrown.apoli.network.payload.GuiStateS2C msg) {
        dev.overgrown.apoli.client.gui.GuiNet.applyState(msg);
    }

    public static void onForceKey(dev.overgrown.apoli.network.payload.ForceKeyS2C msg) {
        ForcedKeys.force(msg.key(), msg.duration(), msg.release());
    }

    public static void onSyncShader(dev.overgrown.apoli.network.payload.SyncShaderS2C msg) {
        ShaderPowerState.accept(msg.shader(), msg.toggleable());
    }

    public static void onSyncResolvedPowers(dev.overgrown.apoli.network.payload.SyncResolvedPowersS2C msg) {
        ClientResolvedPowers.apply(msg);
    }

    public static void onSetPerspective(dev.overgrown.apoli.network.payload.SetPerspectiveS2C msg) {
        dev.overgrown.apoli.client.camera.CameraController.setPerspective(
            net.minecraft.client.Minecraft.getInstance(), msg.perspective());
    }

    public static void onSkillDefs(dev.overgrown.apoli.network.payload.SkillDefsSyncS2C msg) {
        dev.overgrown.apoli.client.skill.ClientSkillState.applyDefs(msg);
    }

    public static void onSkillState(dev.overgrown.apoli.network.payload.SkillStateSyncS2C msg) {
        dev.overgrown.apoli.client.skill.ClientSkillState.applyState(msg);
    }

    public static void onRadialMenuOpen(dev.overgrown.apoli.network.payload.RadialMenuOpenS2C msg) {
        Minecraft.getInstance().setScreen(new dev.overgrown.apoli.client.radial.RadialMenuScreen(msg));
    }

    public static void onRopeCreate(RopeCreateS2C msg) {
        net.minecraft.client.multiplayer.ClientLevel level = net.minecraft.client.Minecraft.getInstance().level;
        if (level != null) RopeClientManager.attach(msg, level);
    }

    public static void onRopeDelete(RopeDeleteS2C msg) {
        RopeClientManager.detach(msg.id());
    }

    public static void onRopeVerletLength(RopeVerletLengthS2C msg) {
        VerletRopeState rope = RopeClientManager.get(msg.id());
        if (rope != null) rope.targetLength = msg.length();
    }
}
