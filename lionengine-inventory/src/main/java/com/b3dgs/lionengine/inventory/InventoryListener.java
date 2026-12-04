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

/**
 * Receives the changes of an {@link Inventory}: an item added, removed or moved, and the count of a stack changed
 * (REQ-INV-007, ADR-0170 decision 12, ADR-0175).
 *
 * <p>
 * Registered with {@link Inventory#addListener(InventoryListener)}, which several observers may call (the game logic
 * and an interface); called synchronously on the thread of the change, in the order of registration. A change call
 * reports its events once it is complete, so that the inventory read in a method holds the result of the whole call:
 * {@link Inventory#add(Item)} reports the stacks it filled, in row-major order, then the item it placed;
 * {@link Inventory#sort()} reports, once the whole layout is applied, the stacks its merge changed or emptied, in the
 * row-major order before the sort, then the items whose cell changed, in the order it placed them. A call that changes
 * nothing reports nothing. The events of one call are one dispatch: a listener added during a dispatch is first called
 * at the next one, and a listener removed during a dispatch still receives the rest of it. A change made by a listener
 * is applied at once and reported after the current dispatch reached every listener; the inventory read in the
 * remaining methods of the current dispatch then already holds it. An exception thrown by a listener propagates out of
 * the change call, the change staying applied and the events not yet delivered being dropped. Each method does nothing
 * by default, so that a game overrides only those it needs.
 * </p>
 *
 * @since 11.0.0
 */
public interface InventoryListener
{
    /**
     * An item was placed in the inventory, by {@link Inventory#place(Item, int, int)} or {@link Inventory#add(Item)}.
     *
     * @param inventory The inventory.
     * @param item The item, at its cell.
     */
    default void onItemAdded(Inventory inventory, Item item)
    {
        // Nothing by default
    }

    /**
     * An item left the inventory: removed by {@link Inventory#remove(Item)}, or emptied by
     * {@link Inventory#merge(Item, Item)}, {@link Inventory#take(ItemDefinition, int)} or {@link Inventory#sort()}
     * (then spent, its count {@code 0}).
     *
     * @param inventory The inventory.
     * @param item The item, nowhere.
     * @param column The column of the top-left cell it covered.
     * @param row The row of the top-left cell it covered.
     */
    default void onItemRemoved(Inventory inventory, Item item, int column, int row)
    {
        // Nothing by default
    }

    /**
     * An item of the inventory changed cell, by {@link Inventory#move(Item, int, int)} or {@link Inventory#sort()}.
     *
     * @param inventory The inventory.
     * @param item The item, at its new cell.
     * @param previousColumn The column of the top-left cell it covered before.
     * @param previousRow The row of the top-left cell it covered before.
     */
    default void onItemMoved(Inventory inventory, Item item, int previousColumn, int previousRow)
    {
        // Nothing by default
    }

    /**
     * The count of a stack that stays in the inventory changed, by {@link Inventory#add(Item)},
     * {@link Inventory#merge(Item, Item)}, {@link Inventory#split(Item, int)},
     * {@link Inventory#take(ItemDefinition, int)} or {@link Inventory#sort()}.
     *
     * @param inventory The inventory.
     * @param item The stack, with its new count.
     * @param previousCount The count before the change.
     */
    default void onCountChanged(Inventory inventory, Item item, int previousCount)
    {
        // Nothing by default
    }
}
