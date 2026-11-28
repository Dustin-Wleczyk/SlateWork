package org.sophia.slate_work.GUI;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.sophia.slate_work.SlateWork;
import org.sophia.slate_work.blocks.entities.HotbarLociEntity;

public final class HotbarLociMenu extends AbstractContainerMenu {
    public static final int[] SLOT_X = {64, 96, 104, 96, 64, 56};
    public static final int[] SLOT_Y = {12, 12, 32, 52, 52, 32};
    private final Container items;
    private final DataSlot selected;

    public HotbarLociMenu(int id, Inventory player) {
        this(id, player, new SimpleContainer(HotbarLociEntity.SLOT_COUNT), DataSlot.standalone());
    }

    public HotbarLociMenu(int id, Inventory player, HotbarLociEntity hotbar) {
        this(id, player, hotbar.items(), new DataSlot() {
            @Override public int get() { return hotbar.selected(); }
            @Override public void set(int value) { hotbar.select(value); }
        });
    }

    private HotbarLociMenu(int id, Inventory player, Container items, DataSlot selected) {
        super(SlateWork.HOTBAR_SCREEN.get(), id);
        this.items = items;
        this.selected = addDataSlot(selected);
        for (int slot = 0; slot < HotbarLociEntity.SLOT_COUNT; slot++) {
            addSlot(new Slot(items, slot, SLOT_X[slot], SLOT_Y[slot]));
        }
        addStandardInventorySlots(player, 8, 84);
    }

    public int selected() { return selected.get(); }

    @Override public boolean stillValid(Player player) { return items.stillValid(player); }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        var slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        var stack = slot.getItem();
        var original = stack.copy();
        int end = HotbarLociEntity.SLOT_COUNT;
        boolean moved = index < end ? moveItemStackTo(stack, end, slots.size(), true) : moveItemStackTo(stack, 0, end, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }
}
