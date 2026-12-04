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
package com.b3dgs.lionengine.examples.inventory;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.inventory.Inventory;
import com.b3dgs.lionengine.inventory.InventoryListener;
import com.b3dgs.lionengine.inventory.Item;

/**
 * Sorts the reference backpack filled by {@link InventoryExample} and prints its cells before and after the sort
 * (REQ-INV-005, REQ-INV-007, ADR-0170).
 *
 * <p>
 * {@link Inventory#sort()} merges the stacks of each definition (the two stacks of arrows and the two stacks of
 * scrolls become one each), then places the items, the tallest first, at the first free rectangle, rows from the top
 * then columns from the left: the leather armor and the sword, the two shields, the scrolls, then the arrows and the
 * potions. An {@link InventoryListener} counts what the sort reports once the layout is applied: the stacks merged or
 * emptied, then the items moved. Cell {@code (0, 0)} is the top-left one, rows downward. Headless.
 * </p>
 *
 * <p>
 * The cells print as {@link InventoryExample#cells(Inventory)} prints them: one line per row, one letter per cell,
 * {@code W} short sword, {@code A} leather armor, {@code S} round shield, {@code P} health potion, {@code R} arrow,
 * {@code L} scroll, and {@code .} for a free cell.
 * </p>
 *
 * @since 11.0.0
 */
public final class InventorySortExample
{
    /**
     * Private constructor.
     */
    private InventorySortExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Fills and sorts the backpack, and logs, at the level {@link LogLevel#INFO}, its cells before the sort (one line
     * per row), the result of the sort, its cells after, then the number of items, of stacks changed, of items removed
     * and of items moved that the sort reported.
     *
     * @param log The log (never {@code null}); its level decides what is written.
     */
    public static void log(Log log)
    {
        final Inventory backpack = InventoryExample.fill();
        log.log(LogLevel.INFO, "Before the sort:");
        logCells(log, backpack);

        final Counter counter = new Counter();
        backpack.addListener(counter);
        final boolean sorted = backpack.sort();
        backpack.removeListener(counter);

        log.log(LogLevel.INFO, "Sorted: " + sorted);
        logCells(log, backpack);
        log.log(LogLevel.INFO, "Items:", backpack.getItems().size());
        log.log(LogLevel.INFO, "Stacks changed:", counter.changed);
        log.log(LogLevel.INFO, "Stacks removed:", counter.removed);
        log.log(LogLevel.INFO, "Items moved:", counter.moved);
    }

    /**
     * Logs the cells of an inventory, one line per row.
     *
     * @param log The log.
     * @param inventory The inventory.
     */
    private static void logCells(Log log, Inventory inventory)
    {
        for (final String row : InventoryExample.cells(inventory))
        {
            log.log(LogLevel.INFO, row);
        }
    }

    /**
     * Counts the events of an inventory.
     */
    private static final class Counter implements InventoryListener
    {
        /** Stacks whose count changed. */
        private int changed;
        /** Items removed. */
        private int removed;
        /** Items moved. */
        private int moved;

        /**
         * Creates the counter.
         */
        Counter()
        {
            super();
        }

        @Override
        public void onItemRemoved(Inventory inventory, Item item, int column, int row)
        {
            removed++;
        }

        @Override
        public void onItemMoved(Inventory inventory, Item item, int previousColumn, int previousRow)
        {
            moved++;
        }

        @Override
        public void onCountChanged(Inventory inventory, Item item, int previousCount)
        {
            changed++;
        }
    }
}
