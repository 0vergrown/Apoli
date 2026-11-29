package dev.overgrown.apoli.compat.exposure;

import io.github.mortuusars.exposure.Exposure;
import io.github.mortuusars.exposure.world.camera.frame.Frame;
import io.github.mortuusars.exposure.world.item.DevelopedFilmItem;
import io.github.mortuusars.exposure.world.item.FilmRollItem;
import io.github.mortuusars.exposure.world.item.PhotographItem;
import io.github.mortuusars.exposure.world.item.StackedPhotographsItem;
import io.github.mortuusars.exposure.world.item.camera.Attachment;
import io.github.mortuusars.exposure.world.item.camera.CameraItem;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class PictureItems {
    private PictureItems() {}

    public static @Nullable Frame frame(ItemStack stack) {
        if (stack.getItem() instanceof PhotographItem photograph) return photograph.getFrame(stack);
        if (stack.getItem() instanceof StackedPhotographsItem stacked) {
            List<ItemStack> photographs = stacked.getPhotographs(stack).photographs();
            return photographs.isEmpty() ? null : frame(photographs.get(0));
        }
        if (stack.getItem() instanceof DevelopedFilmItem film) {
            List<Frame> frames = film.getStoredFrames(stack);
            return frames.isEmpty() ? null : frames.get(frames.size() - 1);
        }
        return null;
    }

    public static ItemStack photograph(Frame frame) {
        ItemStack stack = new ItemStack(Exposure.Items.PHOTOGRAPH.get());
        stack.set(Exposure.DataComponents.PHOTOGRAPH_FRAME, frame);
        return stack;
    }

    public static ItemStack camera(Inventory inventory, boolean withFilm) {
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!(stack.getItem() instanceof CameraItem)) continue;
            if (!withFilm) return stack;
            ItemStack film = Attachment.FILM.get(stack).getForReading();
            if (film.getItem() instanceof FilmRollItem roll && roll.canAddFrame(film)) return stack;
        }
        return ItemStack.EMPTY;
    }
}
