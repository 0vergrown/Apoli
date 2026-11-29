package dev.overgrown.apoli.action.builtin.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.codec.IdCodecs;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.codec.SingleOrList;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.gui.GuiLayout;
import dev.overgrown.apoli.gui.GuiMenu;
import dev.overgrown.apoli.power.builtin.GuiPower;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class GuiCraftAction implements ActionType<EntityCtx, GuiCraftAction.Cfg> {

    public enum Kind implements StringRepresentable {
        CRAFTING("crafting", RecipeType.CRAFTING),
        SMELTING("smelting", RecipeType.SMELTING),
        BLASTING("blasting", RecipeType.BLASTING),
        SMOKING("smoking", RecipeType.SMOKING),
        CAMPFIRE_COOKING("campfire_cooking", RecipeType.CAMPFIRE_COOKING),
        STONECUTTING("stonecutting", RecipeType.STONECUTTING),
        SMITHING("smithing", RecipeType.SMITHING);

        public static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);

        private final String name;
        private final RecipeType<?> type;

        Kind(String name, RecipeType<?> type) {
            this.name = name;
            this.type = type;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public record Cfg(List<String> input, String output, Kind kind, Optional<ResourceLocation> recipe) {}

    private record Input(RecipeInput items, List<GuiMenu.GuiSlot> sources) {}

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            SingleOrList.of(Codec.STRING).fieldOf("input").forGetter(Cfg::input),
            Codec.STRING.fieldOf("output").forGetter(Cfg::output),
            LoggedOptionalField.strict("recipe_type", Kind.CODEC)
                .xmap(kind -> kind.orElse(Kind.CRAFTING), Optional::of).forGetter(Cfg::kind),
            IdCodecs.ID.optionalFieldOf("recipe").forGetter(Cfg::recipe)
        ).apply(i, Cfg::new));
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void run(Cfg cfg, EntityCtx ctx) {
        if (!(ctx.entity() instanceof ServerPlayer player)) return;
        GuiMenu menu = GuiPower.openMenu(player);
        if (menu == null) return;
        List<GuiMenu.GuiSlot> outputs = menu.slotsNamed(cfg.output());
        if (outputs.isEmpty()) return;
        GuiMenu.GuiSlot output = outputs.get(0);
        Input input = input(menu, cfg);
        if (input == null) return;
        Level level = player.level();
        Recipe recipe = find(level, cfg, input.items());
        if (recipe == null) return;
        ItemStack result = recipe.assemble(input.items(), level.registryAccess()).copy();
        if (result.isEmpty() || ModifyGuiSlotAction.room(output, result) < result.getCount()) return;
        List<ItemStack> left = recipe.getRemainingItems(input.items());
        for (int k = 0; k < input.sources().size(); k++) {
            GuiMenu.GuiSlot source = input.sources().get(k);
            if (source == null || !source.hasItem()) continue;
            source.remove(1);
            ItemStack remainder = k < left.size() ? left.get(k).copy() : ItemStack.EMPTY;
            if (remainder.isEmpty()) continue;
            if (ModifyGuiSlotAction.room(source, remainder) >= remainder.getCount()) {
                source.set(remainder.copyWithCount(source.getItem().getCount() + remainder.getCount()));
            } else {
                player.getInventory().placeItemBackInInventory(remainder);
            }
        }
        result.onCraftedBy(level, player, result.getCount());
        output.set(result.copyWithCount(output.getItem().getCount() + result.getCount()));
    }

    @Nullable
    private static Input input(GuiMenu menu, Cfg cfg) {
        if (cfg.kind() == Kind.CRAFTING) {
            GuiLayout.Grid grid = cfg.input().size() == 1 ? menu.layout().grid(cfg.input().get(0)) : null;
            return grid != null ? fromGrid(menu, grid) : fromSlots(slots(menu, cfg));
        }
        List<GuiMenu.GuiSlot> slots = slots(menu, cfg);
        if (cfg.kind() == Kind.SMITHING) {
            if (slots.size() < 3) return null;
            List<GuiMenu.GuiSlot> sources = List.copyOf(slots.subList(0, 3));
            List<ItemStack> items = items(sources);
            return new Input(new SmithingRecipeInput(items.get(0), items.get(1), items.get(2)), sources);
        }
        for (GuiMenu.GuiSlot slot : slots) {
            if (slot.hasItem()) return new Input(new SingleRecipeInput(slot.getItem().copy()), List.of(slot));
        }
        return null;
    }

    @Nullable
    private static Input fromGrid(GuiMenu menu, GuiLayout.Grid grid) {
        int top = grid.rows();
        int bottom = -1;
        int left = grid.columns();
        int right = -1;
        for (int row = 0; row < grid.rows(); row++) {
            for (int column = 0; column < grid.columns(); column++) {
                GuiMenu.GuiSlot slot = cell(menu, grid, row, column);
                if (slot == null || !slot.hasItem()) continue;
                top = Math.min(top, row);
                bottom = Math.max(bottom, row);
                left = Math.min(left, column);
                right = Math.max(right, column);
            }
        }
        int height = bottom - top + 1;
        int width = right - left + 1;
        if (bottom < 0 || width > 3 || height > 3) return null;
        List<GuiMenu.GuiSlot> sources = new ArrayList<>(width * height);
        for (int row = top; row <= bottom; row++) {
            for (int column = left; column <= right; column++) sources.add(cell(menu, grid, row, column));
        }
        return crafting(width, height, sources);
    }

    @Nullable
    private static GuiMenu.GuiSlot cell(GuiMenu menu, GuiLayout.Grid grid, int row, int column) {
        int index = grid.slots()[row][column];
        return index < 0 ? null : menu.guiSlot(index);
    }

    @Nullable
    private static Input fromSlots(List<GuiMenu.GuiSlot> slots) {
        int side = (int) Math.ceil(Math.sqrt(slots.size()));
        if (side < 1 || side > 3) return null;
        List<GuiMenu.GuiSlot> sources = new ArrayList<>(slots);
        while (sources.size() < side * side) sources.add(null);
        return crafting(side, side, sources);
    }

    private static Input crafting(int width, int height, List<GuiMenu.GuiSlot> sources) {
        CraftingInput.Positioned positioned = CraftingInput.ofPositioned(width, height, items(sources));
        CraftingInput items = positioned.input();
        List<GuiMenu.GuiSlot> trimmed = new ArrayList<>(items.size());
        for (int row = 0; row < items.height(); row++) {
            for (int column = 0; column < items.width(); column++) {
                trimmed.add(sources.get((row + positioned.top()) * width + column + positioned.left()));
            }
        }
        return new Input(items, trimmed);
    }

    private static List<GuiMenu.GuiSlot> slots(GuiMenu menu, Cfg cfg) {
        List<GuiMenu.GuiSlot> slots = new ArrayList<>();
        for (String id : cfg.input()) slots.addAll(menu.slotsNamed(id));
        return slots;
    }

    private static List<ItemStack> items(List<GuiMenu.GuiSlot> sources) {
        List<ItemStack> items = new ArrayList<>(sources.size());
        for (GuiMenu.GuiSlot slot : sources) items.add(slot == null ? ItemStack.EMPTY : slot.getItem().copy());
        return items;
    }

    @Nullable
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Recipe find(Level level, Cfg cfg, RecipeInput items) {
        Optional<RecipeHolder> found = cfg.recipe().isPresent()
            ? (Optional) level.getRecipeManager().byKey(cfg.recipe().get())
            : (Optional) level.getRecipeManager().getRecipeFor((RecipeType) cfg.kind().type, items, level);
        Recipe recipe = found.map(RecipeHolder::value).orElse(null);
        return recipe != null && recipe.getType() == cfg.kind().type && recipe.matches(items, level) ? recipe : null;
    }
}
