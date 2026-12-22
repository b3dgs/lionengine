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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.inventory.Inventory;
import com.b3dgs.lionengine.inventory.Item;

/**
 * Runs {@link InventoryExample}: the cells and the counts of the reference backpack (REQ-DOC-001, REQ-INV-002 to
 * REQ-INV-004).
 */
final class InventoryExampleTest
{
    /**
     * Creates the test.
     */
    InventoryExampleTest()
    {
        super();
    }

    /**
     * The loot fills the backpack in row-major order; the potions and arrows fill their stacks before starting new
     * ones; the shot arrows come from the first stack; the split scrolls stand at column 5 and the sword one row down.
     */
    @Test
    void testFill()
    {
        final Inventory backpack = InventoryExample.fill();

        assertArrayEquals(new String[]
        {
            ".AASSPRRLP", "WAASSL..L.", "WAA..L..SS", "W.......SS"
        }, InventoryExample.cells(backpack));
        assertEquals(10, backpack.getItems().size());
        assertEquals(90, backpack.count(InventoryExample.ARROW));
        assertEquals(39, backpack.getItemAt(6, 0).getCount());
        assertEquals(51, backpack.getItemAt(7, 0).getCount());
        assertEquals(23, backpack.count(InventoryExample.HEALTH_POTION));
        assertEquals(20, backpack.getItemAt(5, 0).getCount());
        assertEquals(4, backpack.count(InventoryExample.SCROLL));
        assertEquals(2, backpack.count(InventoryExample.ROUND_SHIELD));
        assertTrue(backpack.canPlace(new Item(InventoryExample.LEATHER_ARMOR), 6, 1));
    }

    /**
     * The pouch dropped on the second shield takes its place, and the shield is held.
     */
    @Test
    void testSwap()
    {
        final Inventory backpack = InventoryExample.fill();

        final Item held = InventoryExample.swap(backpack);

        assertSame(InventoryExample.ROUND_SHIELD, held.getDefinition());
        assertArrayEquals(new String[]
        {
            ".AASSPRRLP", "WAASSL..L.", "WAA..L..BB", "W.......BB"
        }, InventoryExample.cells(backpack));
        assertEquals(1, backpack.count(InventoryExample.ROUND_SHIELD));
    }

    /**
     * The example logs the four rows of cells, the number of items, the counts of arrows and potions and that the
     * leather armor fits, in that order.
     */
    @Test
    void testLog()
    {
        final List<String> lines = new ArrayList<>();
        final Log log = new Log((level, message, error) -> lines.add(message.toString()));
        log.setLevel(LogLevel.INFO);

        InventoryExample.log(log);

        assertEquals(List.of(".AASSPRRLP",
                             "WAASSL..L.",
                             "WAA..L..SS",
                             "W.......SS",
                             "Items: 10",
                             "Arrows: 90",
                             "Potions: 23",
                             "Leather armor fits at column 6, row 1: true"),
                     lines);
    }
}
