/*
 * Copyright (C) 2013-2026 Byron 3D Games Studio (www.b3dgs.com) Pierre-Alexandre (contact@b3dgs.com)
 * 
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 * 
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 * 
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package com.b3dgs.lionengine.inventory.ui;

import com.b3dgs.lionengine.inventory.Equipment;
import com.b3dgs.lionengine.inventory.Inventory;
import com.b3dgs.lionengine.inventory.Item;

/**
 * The item held by the pointer of an {@link InventoryUi} and where it came from, to put it back on a cancel
 * (REQ-INV-013, ADR-0171 decisions 5 and 6, ADR-0178).
 *
 * <p>
 * The item held is always nowhere: in no inventory and no slot. Its origin is the cell of an inventory (the cell it
 * was picked from, or the cell of the item it was exchanged with) or a slot of an equipment (the slot it was picked
 * from, or the slot it was replaced in).
 * </p>
 */
final class HeldItem
{
    /** The item held, {@code null} for none. */
    private Item item;
    /** The inventory of the origin, {@code null} if the origin is a slot. */
    private Inventory inventory;
    /** The column of the origin cell. */
    private int column;
    /** The row of the origin cell. */
    private int row;
    /** The equipment of the origin, {@code null} if the origin is a cell. */
    private Equipment equipment;
    /** The slot of the origin, {@code null} if the origin is a cell. */
    private String slot;

    /**
     * Creates the state with nothing held.
     */
    HeldItem()
    {
        super();
    }

    /**
     * Returns the item held.
     *
     * @return The item, {@code null} for none.
     */
    Item get()
    {
        return item;
    }

    /**
     * Holds an item that came from a cell of an inventory.
     *
     * @param item The item, nowhere.
     * @param inventory The inventory of the origin.
     * @param column The column of the origin cell.
     * @param row The row of the origin cell.
     */
    void hold(Item item, Inventory inventory, int column, int row)
    {
        this.item = item;
        this.inventory = inventory;
        this.column = column;
        this.row = row;
        equipment = null;
        slot = null;
    }

    /**
     * Holds an item that came from a slot of an equipment.
     *
     * @param item The item, nowhere.
     * @param equipment The equipment of the origin.
     * @param slot The slot of the origin.
     */
    void hold(Item item, Equipment equipment, String slot)
    {
        this.item = item;
        this.equipment = equipment;
        this.slot = slot;
        inventory = null;
    }

    /**
     * Holds nothing any more.
     */
    void clear()
    {
        item = null;
        inventory = null;
        equipment = null;
        slot = null;
    }

    /**
     * Puts the item held back: at its origin cell, else anywhere in its origin inventory ({@link Inventory#add(Item)},
     * which first pours a stack into the stacks of its definition), else in its origin slot if it is empty and accepts
     * it; otherwise it stays held.
     *
     * @return {@code true} if nothing is held afterwards, {@code false} if the item, or the part of its stack that
     *         found no room, stays held.
     */
    boolean cancel()
    {
        if (item != null && inventory != null)
        {
            if (inventory.place(item, column, row) || inventory.add(item) == 0)
            {
                clear();
            }
        }
        else if (item != null && isSlotFree())
        {
            equipment.equip(slot, item);
            clear();
        }
        return item == null;
    }

    /**
     * Tells whether the origin slot is empty and accepts the item held.
     *
     * @return {@code true} if the item can go back to its slot.
     */
    private boolean isSlotFree()
    {
        return equipment.getItem(slot) == null && equipment.canEquip(slot, item);
    }
}
