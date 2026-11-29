package dev.overgrown.apoli.compat.exposure;

import io.github.mortuusars.exposure.Exposure;
import io.github.mortuusars.exposure.world.camera.frame.Frame;
import io.github.mortuusars.exposure.world.item.util.ItemAndStack;
import io.github.mortuusars.exposure.world.item.DevelopedFilmItem;
import io.github.mortuusars.exposure.world.item.FilmRollItem;
import io.github.mortuusars.exposure.world.item.PhotographItem;
import io.github.mortuusars.exposure.world.item.StackedPhotographsItem;
import io.github.mortuusars.exposure.world.item.camera.Attachment;
import io.github.mortuusars.exposure.world.item.camera.CameraItem;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class PictureItems {
    private PictureItems() {}

    public static List<ItemStack> photographs(ItemStack stack) {
        if (stack.getItem() instanceof PhotographItem) return List.of(stack);
        if (stack.getItem() instanceof StackedPhotographsItem stacked) return stacked.getPhotographs(stack).stream().map(ItemAndStack::getItemStack).toList();
        return List.of();
    }

    public static List<Frame> frames(ItemStack stack) {
        if (stack.getItem() instanceof DevelopedFilmItem film) {
            List<Frame> frames = new ArrayList<>(film.getStoredFrames(stack));
            Collections.reverse(frames);
            return frames;
        }
        List<Frame> frames = new ArrayList<>();
        for (ItemStack photograph : photographs(stack)) {
            if (photograph.getItem() instanceof PhotographItem item) frames.add(item.getFrame(photograph));
        }
        return frames;
    }

    public static ItemStack photograph(Frame frame) {
        ItemStack stack = new ItemStack(Exposure.Items.PHOTOGRAPH.get());
        Exposure.DataComponents.setPhotographFrame(stack, frame);
        return stack;
    }

    public static List<ItemStack> stacked(List<Frame> frames) {
        StackedPhotographsItem item = Exposure.Items.STACKED_PHOTOGRAPHS.get();
        int limit = Math.max(1, item.getStackLimit());
        List<ItemStack> stacks = new ArrayList<>();
        for (int from = 0; from < frames.size(); from += limit) {
            List<Frame> part = frames.subList(from, Math.min(frames.size(), from + limit));
            stacks.add(stack(part.stream().map(PictureItems::photograph).toList()));
        }
        return stacks;
    }

    private static ItemStack stack(List<ItemStack> photographs) {
        if (photographs.isEmpty()) return ItemStack.EMPTY;
        if (photographs.size() == 1) return photographs.get(0).copy();
        StackedPhotographsItem item = Exposure.Items.STACKED_PHOTOGRAPHS.get();
        ItemStack stack = new ItemStack(item);
        item.setPhotographs(stack, photographs.stream().map(photograph -> new ItemAndStack<PhotographItem>(photograph)).toList());
        return stack;
    }

    public static @Nullable ItemStack without(ItemStack stack, Frame frame) {
        List<ItemStack> photographs = photographs(stack);
        List<ItemStack> left = photographs.stream().filter(photograph -> !(photograph.getItem() instanceof PhotographItem item
            && item.getFrame(photograph).identifier().equals(frame.identifier()))).toList();
        return left.size() == photographs.size() ? null : stack(left);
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
