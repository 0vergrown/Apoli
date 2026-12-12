package dev.overgrown.apoli.gui;

import dev.overgrown.apoli.power.builtin.GuiPower;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public final class GuiStorage {
    private static final String SLIDERS = "sliders";
    private static final String TEXTS = "texts";
    private static final String ITEMS = "Items";
    private static final String SLOT = "Slot";
    private static final String SLOT_ID = "SlotId";

    private GuiStorage() {}

    public record State(SimpleContainer items, double[] sliders, String[] texts, List<ItemStack> homeless) {
        public List<ItemStack> takeAll(GuiLayout layout) {
            List<ItemStack> all = new ArrayList<>(homeless);
            for (int k = 0; k < layout.slotCount(); k++) {
                if (!layout.slot(k).display()) all.add(items.getItem(k));
            }
            return all;
        }
    }

    public static State load(@Nullable CompoundTag stored, GuiPower.Config cfg, GuiValues values,
                             HolderLookup.Provider registries, @Nullable Entity owner) {
        GuiLayout layout = cfg.layout();
        int slots = layout.slotCount();
        SimpleContainer items = new SimpleContainer(slots);
        double[] sliders = new double[layout.sliderCount()];
        for (int k = 0; k < sliders.length; k++) {
            sliders[k] = ((GuiElement.Slider) layout.element(layout.sliderElement(k))).start(values);
        }
        String[] texts = new String[layout.textBoxCount()];
        for (int k = 0; k < texts.length; k++) texts[k] = layout.textBox(k).start(owner);
        for (int k = 0; k < slots; k++) {
            if (layout.slot(k).display()) items.setItem(k, layout.slot(k).displayed());
        }
        List<ItemStack> homeless = new ArrayList<>();
        if (stored == null) return new State(items, sliders, texts, homeless);
        ListTag list = stored.getList(ITEMS, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            ItemStack stack = ItemStack.parseOptional(registries, entry);
            if (stack.isEmpty()) continue;
            int slot = slotFor(entry, layout);
            if (slot >= 0 && slot < slots && !layout.slot(slot).display() && items.getItem(slot).isEmpty()) {
                items.setItem(slot, stack);
            } else {
                homeless.add(stack);
            }
        }
        CompoundTag saved = stored.getCompound(SLIDERS);
        for (int k = 0; k < sliders.length; k++) {
            GuiElement.Slider slider = (GuiElement.Slider) layout.element(layout.sliderElement(k));
            String key = slider.storageKey(k);
            if (saved.contains(key, Tag.TAG_ANY_NUMERIC)) sliders[k] = slider.range(values).snap(saved.getDouble(key));
        }
        CompoundTag savedTexts = stored.getCompound(TEXTS);
        for (int k = 0; k < texts.length; k++) {
            GuiElement.TextBox box = layout.textBox(k);
            String key = box.storageKey(k);
            if (savedTexts.contains(key, Tag.TAG_STRING) && box.accepts(savedTexts.getString(key))) {
                texts[k] = savedTexts.getString(key);
            }
        }
        return new State(items, sliders, texts, homeless);
    }

    private static int slotFor(CompoundTag entry, GuiLayout layout) {
        if (entry.contains(SLOT_ID, Tag.TAG_STRING)) {
            int[] named = layout.slotsNamed(entry.getString(SLOT_ID));
            return named.length == 1 ? named[0] : -1;
        }
        return entry.contains(SLOT, Tag.TAG_BYTE) ? entry.getByte(SLOT) & 0xFF : entry.getInt(SLOT);
    }

    public static CompoundTag save(SimpleContainer items, double[] sliders, String[] texts, GuiPower.Config cfg,
                                   HolderLookup.Provider registries) {
        GuiLayout layout = cfg.layout();
        int slots = Math.min(items.getContainerSize(), layout.slotCount());
        ListTag list = new ListTag();
        for (int k = 0; k < slots; k++) {
            ItemStack stack = items.getItem(k);
            if (stack.isEmpty() || layout.slot(k).display()) continue;
            CompoundTag entry = (CompoundTag) stack.save(registries, new CompoundTag());
            if (k < 256) entry.putByte(SLOT, (byte) k);
            else entry.putInt(SLOT, k);
            if (!layout.slot(k).id().isEmpty()) entry.putString(SLOT_ID, layout.slot(k).id());
            list.add(entry);
        }
        CompoundTag tag = new CompoundTag();
        tag.put(ITEMS, list);
        CompoundTag saved = new CompoundTag();
        for (int k = 0; k < sliders.length && k < layout.sliderCount(); k++) {
            GuiElement.Slider slider = (GuiElement.Slider) layout.element(layout.sliderElement(k));
            saved.putDouble(slider.storageKey(k), sliders[k]);
        }
        tag.put(SLIDERS, saved);
        CompoundTag savedTexts = new CompoundTag();
        for (int k = 0; k < texts.length && k < layout.textBoxCount(); k++) {
            savedTexts.putString(layout.textBox(k).storageKey(k), texts[k]);
        }
        tag.put(TEXTS, savedTexts);
        return tag;
    }

    public static double slider(@Nullable CompoundTag stored, GuiElement.Slider slider, int ordinal, GuiValues values) {
        if (stored != null) {
            CompoundTag saved = stored.getCompound(SLIDERS);
            String key = slider.storageKey(ordinal);
            if (saved.contains(key, Tag.TAG_ANY_NUMERIC)) return slider.range(values).snap(saved.getDouble(key));
        }
        return slider.start(values);
    }

    public static String text(@Nullable CompoundTag stored, GuiElement.TextBox box, int ordinal, @Nullable Entity owner) {
        if (stored != null) {
            CompoundTag saved = stored.getCompound(TEXTS);
            String key = box.storageKey(ordinal);
            if (saved.contains(key, Tag.TAG_STRING)) return saved.getString(key);
        }
        return box.start(owner);
    }
}
