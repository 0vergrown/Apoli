package dev.overgrown.apoli.mobai.client;

import dev.overgrown.apoli.mobai.PilotNetwork;
import dev.overgrown.apoli.mobai.route.Steer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;

/** The player's input while apoli:mob_ai drives them: the keys come from the route or the server, not the keyboard. */
final class PilotInput extends Input {
    @Override
    public void tick(boolean isSneaking, float sneakingSpeedMultiplier) {
        LocalPlayer player = Minecraft.getInstance().player;
        up = down = left = right = jumping = shiftKeyDown = false;
        if (player != null && PilotClient.steering()) {
            Steer.Out o = PilotClient.steer(player);
            up = o.forward > 0;
            down = o.forward < 0;
            left = o.left > 0;
            right = o.left < 0;
            jumping = o.jump;
            shiftKeyDown = o.sneak;
        } else if (player != null) {
            int keys = PilotClient.keys(player);
            up = (keys & PilotNetwork.KEY_FORWARD) != 0;
            down = (keys & PilotNetwork.KEY_BACK) != 0;
            left = (keys & PilotNetwork.KEY_LEFT) != 0;
            right = (keys & PilotNetwork.KEY_RIGHT) != 0;
            jumping = (keys & PilotNetwork.KEY_JUMP) != 0;
            shiftKeyDown = (keys & PilotNetwork.KEY_SNEAK) != 0;
        }
        forwardImpulse = up == down ? 0.0F : up ? 1.0F : -1.0F;
        leftImpulse = left == right ? 0.0F : left ? 1.0F : -1.0F;
        if (isSneaking) {
            forwardImpulse *= sneakingSpeedMultiplier;
            leftImpulse *= sneakingSpeedMultiplier;
        }
    }
}
