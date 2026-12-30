package org.sophia.slate_work.GUI;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import org.sophia.slate_work.SlateWork;
import org.sophia.slate_work.blocks.entities.CraftingLociEntity;

import java.util.List;

public final class Ghost3x3ScreenHandler extends AbstractContainerMenu {
    private static final int PREVIEW = 0;
    private static final int FIRST_GRID_SLOT = 1;
    private static final int FIRST_PLAYER_SLOT = FIRST_GRID_SLOT + CraftingLociEntity.GRID_SIZE;

    private final SimpleContainer display = new SimpleContainer(FIRST_PLAYER_SLOT);
    private final @Nullable CraftingLociEntity assembler;
    private @Nullable Object shownRecipes;

    public Ghost3x3ScreenHandler(int id, Inventory playerInventory) {
        this(id, playerInventory, null);
    }

    public Ghost3x3ScreenHandler(int id, Inventory playerInventory, @Nullable CraftingLociEntity assembler) {
        super(SlateWork.GHOST_3X3_SCREEN.get(), id);
        this.assembler = assembler;
        addSlot(new DisplaySlot(PREVIEW, 138, 32));
        for (int slot = 0; slot < CraftingLociEntity.GRID_SIZE; slot++) {
            addSlot(new DisplaySlot(FIRST_GRID_SLOT + slot, 62 + slot % 3 * 18, 14 + slot / 3 * 18));
        }
        addStandardInventorySlots(playerInventory, 8, 84);
        refreshDisplay();
    }

    @Override
    public boolean stillValid(Player player) {
        if (assembler == null) return player.level().isClientSide();
        var pos = assembler.getBlockPos();
        return player.level() == assembler.getLevel() && player.level().getBlockEntity(pos) == assembler
            && player.isWithinBlockInteractionRange(pos, 4.0);
    }

    @Override
    public void clicked(int slot, int button, ContainerInput input, Player player) {
        if (!stillValid(player)) return;
        if (slot < PREVIEW || slot >= FIRST_PLAYER_SLOT) {
            if (input == ContainerInput.PICKUP || input == ContainerInput.CLONE || input == ContainerInput.QUICK_MOVE) {
                super.clicked(slot, button, input, player);
            }
            return;
        }
        if (slot == PREVIEW) {
            if (assembler != null && input == ContainerInput.PICKUP && getCarried().isEmpty()
                && !display.getItem(PREVIEW).isEmpty()) {
                assembler.selectGrid(List.of());
            }
        } else if (input == ContainerInput.CLONE && player.hasInfiniteMaterials() && getCarried().isEmpty()) {
            var template = display.getItem(slot);
            setCarried(template.copyWithCount(template.getMaxStackSize()));
        } else if (assembler != null && (input == ContainerInput.PICKUP || input == ContainerInput.QUICK_MOVE)
            && (button == 0 || button == 1)) {
            assembler.setSelectedStack(slot - FIRST_GRID_SLOT, getCarried());
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public void broadcastChanges() {
        refreshDisplay();
        super.broadcastChanges();
    }

    private void refreshDisplay() {
        if (assembler == null || !(assembler.getLevel() instanceof ServerLevel world)) return;
        var recipes = world.recipeAccess().recipeMap();
        boolean changed = recipes != shownRecipes;
        for (int slot = FIRST_GRID_SLOT; slot < FIRST_PLAYER_SLOT; slot++) {
            var selected = assembler.getSelectedStack(slot - FIRST_GRID_SLOT);
            if (!ItemStack.matches(selected, display.getItem(slot))) {
                display.setItem(slot, selected.copy());
                changed = true;
            }
        }
        if (changed) {
            shownRecipes = recipes;
            display.setItem(PREVIEW, assembler.preview(world));
        }
    }

    private final class DisplaySlot extends Slot {
        DisplaySlot(int slot, int x, int y) {
            super(display, slot, x, y);
        }

        @Override public boolean mayPlace(ItemStack stack) { return false; }
        @Override public boolean mayPickup(Player player) { return false; }
    }
}
