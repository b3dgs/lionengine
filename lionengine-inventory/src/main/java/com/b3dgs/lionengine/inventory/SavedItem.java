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
package com.b3dgs.lionengine.inventory;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;

/**
 * An item read from a saved inventory or equipment, nowhere yet, with the object it was read from, which gives its
 * place and locates the errors (ADR-0477).
 *
 * @param entry The configuration of the object of the item.
 * @param item The item, its count, attributes and content set.
 */
record SavedItem(Configuration entry, Item item)
{
    /** Error: an item of an inventory saved with a slot. */
    static final String ERROR_CELL = "An item of an inventory has a column and a row, no slot";
    /** Error: an item of an equipment saved with a cell. */
    static final String ERROR_SLOT = "An item of an equipment has a slot, no column nor row";
    /** Error start: an item the filter of the inventory refuses. */
    static final String ERROR_REFUSED = "Item refused by the filter of the inventory: ";
    /** Error start: an item that does not fit at its cell. */
    static final String ERROR_FIT = "Cells taken or outside the grid for the item: ";
    /** Error start: a slot the equipment does not declare. */
    static final String ERROR_UNKNOWN_SLOT = "Slot not declared by the equipment: ";
    /** Error start: a slot saved twice. */
    static final String ERROR_TAKEN_SLOT = "Slot given twice: ";
    /** Error start: a category the slot does not accept. */
    static final String ERROR_CATEGORY = "Category refused by the slot: ";

    /**
     * Places the item at its cell.
     *
     * @param inventory The inventory.
     * @throws DefinitionException If the item is saved with a slot, or the inventory refuses it.
     */
    void place(Inventory inventory)
    {
        if (InventorySchema.PLACE.read(entry) != InventorySchema.CELL)
        {
            throw entry.createError(InventorySchema.SLOT.getName(), ERROR_CELL);
        }
        placeAt(inventory, InventorySchema.COLUMN.readInt(entry), InventorySchema.ROW.readInt(entry));
    }

    /**
     * Places the item at a cell.
     *
     * @param inventory The inventory.
     * @param column The column of the cell.
     * @param row The row of the cell.
     * @throws DefinitionException If the inventory refuses the item.
     */
    private void placeAt(Inventory inventory, int column, int row)
    {
        final ItemDefinition definition = item.getDefinition();
        if (!inventory.accepts(definition))
        {
            throw entry.createError(InventorySchema.ITEM_ID.getName(), ERROR_REFUSED + definition.getId());
        }
        if (!inventory.place(item, column, row))
        {
            throw entry.createError(InventorySchema.COLUMN.getName(), ERROR_FIT + definition.getId());
        }
    }

    /**
     * Equips the item in its slot.
     *
     * @param equipment The equipment.
     * @throws DefinitionException If the item is saved with a cell, or the equipment refuses it.
     */
    void equip(Equipment equipment)
    {
        if (InventorySchema.PLACE.read(entry) == InventorySchema.CELL)
        {
            throw entry.createError(InventorySchema.COLUMN.getName(), ERROR_SLOT);
        }
        final String name = InventorySchema.SLOT.getName();
        final String slot = InventorySchema.SLOT.read(entry);
        if (!equipment.getSlots().contains(slot))
        {
            throw entry.createError(name, ERROR_UNKNOWN_SLOT + slot);
        }
        if (equipment.getItem(slot) != null)
        {
            throw entry.createError(name, ERROR_TAKEN_SLOT + slot);
        }
        if (!equipment.canEquip(slot, item))
        {
            throw entry.createError(name, ERROR_CATEGORY + item.getDefinition().getCategory());
        }
        equipment.equip(slot, item);
    }
}
