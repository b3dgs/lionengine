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
 * Runs {@link PocketExample}: potions and scrolls stored in the belt pouch, arrows and a second pouch left out, the
 * sword equipped, and the content moving with the pouch (REQ-DOC-001, REQ-INV-006, REQ-INV-007, REQ-INV-008).
 */
final class PocketExampleTest
{
    /**
     * Creates the test.
     */
    PocketExampleTest()
    {
        super();
    }

    /**
     * The pouch takes the full stack of potions and the scrolls and refuses the arrows and the second pouch; the
     * sword is refused while in the backpack, then equipped; the pouch moves with its content.
     */
    @Test
    void testLog()
    {
        final List<String> lines = new ArrayList<>();
        final Log log = new Log((level, message, error) -> lines.add(message.toString()));
        log.setLevel(LogLevel.INFO);

        PocketExample.log(log);

        assertEquals(List.of("Pouch added at 6, 1",
                             "Arrows left out of the pouch: 10",
                             "Pouches left out of the pouch: 1",
                             "Sword refused while in the backpack: true",
                             "Equipped weapon: Short sword",
                             "Pouch moved to 3, 2: true",
                             ".AASS.RR.P",
                             ".AASSL....",
                             ".AABBL..SS",
                             "...BB...SS",
                             "Pouch:",
                             "PL..",
                             ".L..",
                             "Potions in the pouch: 20",
                             "weapon: Short sword",
                             "shield: empty",
                             "armor: empty"),
                     lines);
    }
}
