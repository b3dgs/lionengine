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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;

/**
 * Runs {@link InventorySortExample}: the cells of the reference backpack before and after the sort, and what the sort
 * reported (REQ-DOC-001, REQ-INV-005, REQ-INV-007).
 */
final class InventorySortExampleTest
{
    /**
     * Creates the test.
     */
    InventorySortExampleTest()
    {
        super();
    }

    /**
     * The sort merges the arrows and the scrolls, then places the armor, the sword, the shields, the scrolls, the
     * arrows and the potions from the top-left; it reports two stacks changed, two removed and seven items moved.
     */
    @Test
    void testLog()
    {
        final List<String> lines = new ArrayList<>();
        final Log log = new Log((level, message, error) -> lines.add(message.toString()));
        log.setLevel(LogLevel.INFO);

        InventorySortExample.log(log);

        assertEquals(List.of("Before the sort:",
                             ".AASSPRRLP",
                             "WAASSL..L.",
                             "WAA..L..SS",
                             "W.......SS",
                             "Sorted: true",
                             "AAWSSSSLRP",
                             "AAWSSSSLP.",
                             "AAW.......",
                             "..........",
                             "Items: 8",
                             "Stacks changed: 2",
                             "Stacks removed: 2",
                             "Items moved: 7"),
                     lines);
    }
}
