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
import com.b3dgs.lionengine.StringTable;
import com.b3dgs.lionengine.StringTableBuilder;
import com.b3dgs.lionengine.inventory.ItemCatalog;

/**
 * Runs {@link ItemCatalogExample}: the reference catalog file of the examples and the description of each item
 * (REQ-DOC-001, REQ-INV-001, REQ-INV-009).
 */
final class ItemCatalogExampleTest
{
    /** The printed descriptions of the seven reference items. */
    private static final List<String> DESCRIPTIONS = List.of("#FF6969FF Short sword",
                                                             "#FFFFFFFF Level: 4",
                                                             "#FFFF8040 Damage: 7",
                                                             "#FFA0A0A0 A light blade, quick in the hand.",
                                                             "",
                                                             "#FFFFFFFF Round shield",
                                                             "#FF80C0FF Armor: 5",
                                                             "#FFA0A0A0 Wood bound with iron, it turns the blows "
                                                                                       + "aside.",
                                                             "",
                                                             "#FFFFFF64 Leather armor",
                                                             "#FFFFFFFF Level: 6",
                                                             "#FF80C0FF Armor: 12",
                                                             "#FFA0A0A0 Hardened leather that guards without "
                                                                                    + "slowing.",
                                                             "",
                                                             "#FFFFFFFF Health potion",
                                                             "#FFA0A0A0 Drink it to heal your wounds.",
                                                             "",
                                                             "#FFFFFFFF Arrow",
                                                             "#FFA0A0A0 Shot by a bow, picked up after the fight.",
                                                             "",
                                                             "#FFFFFFFF Scroll",
                                                             "#FFA0A0A0 Its words fade once read aloud.",
                                                             "",
                                                             "#FFFFFFFF Belt pouch",
                                                             "#FFA0A0A0 Keeps potions and scrolls at hand.");

    /**
     * Creates the test.
     */
    ItemCatalogExampleTest()
    {
        super();
    }

    /**
     * The packaged catalog holds the seven reference items, the belt pouch a container of 4 by 2 cells.
     */
    @Test
    void testLoad()
    {
        final ItemCatalog catalog = ItemCatalogExample.load(ItemCatalogExample.createResources());

        assertEquals(7, catalog.getDefinitions().size());
        assertEquals(3, catalog.getQualities().size());
        assertEquals(3, catalog.getAttributes().size());
        assertEquals(4, catalog.getDefinition("belt_pouch").getContainerColumns());
        assertEquals(2, catalog.getDefinition("belt_pouch").getContainerRows());
    }

    /**
     * The name of an item with a string is the one of the strings, any other text the one of the catalog.
     */
    @Test
    void testTexts()
    {
        final ItemCatalog catalog = ItemCatalogExample.load(ItemCatalogExample.createResources());
        final StringTable strings = new StringTableBuilder("en").put("item.arrow", "Bolt").build();

        final List<String> lines = ItemCatalogExample.describe(catalog, ItemCatalogExample.createTexts(strings));

        final List<String> expected = new ArrayList<>(DESCRIPTIONS);
        expected.set(expected.indexOf("#FFFFFFFF Arrow"), "#FFFFFFFF Bolt");
        assertEquals(expected, lines);
    }

    /**
     * The example logs the description of each item, in the order of the catalog, with the color of each line.
     */
    @Test
    void testLog()
    {
        final List<String> lines = new ArrayList<>();
        final Log log = new Log((level, message, error) -> lines.add(message.toString()));
        log.setLevel(LogLevel.INFO);

        ItemCatalogExample.log(log);

        assertEquals(DESCRIPTIONS, lines);
    }
}
