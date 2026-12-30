package org.sophia.slate_work.blocks.entities;

import at.petrak.hexcasting.api.block.HexBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.sophia.slate_work.SlateWork;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CraftingLociEntity extends HexBlockEntity {
    public static final int GRID_SIZE = 9;
    // Preserve the original tenth stored slot when loading assembler data.
    private final NonNullList<ItemStack> grid = NonNullList.withSize(10, ItemStack.EMPTY);
    private int craftCount = 1;

    public CraftingLociEntity(BlockPos pos, BlockState state) {
        super(SlateWork.CRAFTING_ENTITY.get(), pos, state);
    }

    public int getCraftCount() {
        return craftCount;
    }

    public void setCraftCount(int count) {
        if (count < 1) throw new IllegalArgumentException("Craft count must be positive");
        craftCount = count;
        setChanged();
    }

    public void selectGrid(List<ItemStack> selected) {
        if (selected.size() > GRID_SIZE) throw new IllegalArgumentException("Too many crafting slots");
        for (int slot = 0; slot < GRID_SIZE; slot++) {
            grid.set(slot, slot < selected.size() ? selected.get(slot).copyWithCount(1) : ItemStack.EMPTY);
        }
        setChanged();
    }

    public ItemStack getSelectedStack(int slot) {
        return grid.get(slot).copyWithCount(1);
    }

    public void setSelectedStack(int slot, ItemStack stack) {
        if (slot < 0 || slot >= GRID_SIZE) throw new IndexOutOfBoundsException(slot);
        grid.set(slot, stack.copyWithCount(1));
        setChanged();
    }

    private CraftingInput craftingInput() {
        var selected = grid.subList(0, GRID_SIZE).stream().map(stack -> stack.copyWithCount(1)).toList();
        return CraftingInput.of(3, 3, selected);
    }

    public ItemStack preview(ServerLevel world) {
        var input = craftingInput();
        if (input.isEmpty()) return ItemStack.EMPTY;
        return world.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, world)
            .map(match -> match.value().assemble(input)).orElse(ItemStack.EMPTY);
    }

    @Override
    protected void loadModData(ValueInput input) {
        grid.clear();
        ContainerHelper.loadAllItems(input, grid);
        craftCount = Math.max(input.getIntOr("craft_count", 1), 1);
    }

    @Override
    protected void saveModData(ValueOutput output) {
        ContainerHelper.saveAllItems(output, grid);
        output.putInt("craft_count", craftCount);
    }

    public boolean craft(ServerLevel world, List<ResourceHandler<ItemResource>> vessels) {
        var input = craftingInput();
        if (input.isEmpty()) return false;
        var match = world.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, world);
        if (match.isEmpty()) return false;
        var recipe = match.get().value();
        var output = recipe.assemble(input);
        if (output.isEmpty()) return false;

        var inputs = new LinkedHashMap<ItemResource, Long>();
        for (var stack : input.items()) add(inputs, stack, craftCount);
        var outputs = new LinkedHashMap<ItemResource, Long>();
        add(outputs, output, craftCount);
        for (var remainder : recipe.getRemainingItems(input)) add(outputs, remainder, craftCount);

        try (var transaction = Transaction.openRoot()) {
            for (var entry : inputs.entrySet()) {
                if (VesselTransfers.extract(vessels, entry.getKey()::equals, entry.getValue(), transaction) != 0) return false;
            }
            for (var entry : outputs.entrySet()) {
                if (!VesselTransfers.insert(vessels, entry.getKey(), entry.getValue(), transaction)) return false;
            }
            transaction.commit();
            return true;
        }
    }

    private static void add(Map<ItemResource, Long> counts, ItemStack stack, int copies) {
        if (!stack.isEmpty()) counts.merge(ItemResource.of(stack), (long) stack.getCount() * copies, Long::sum);
    }
}
