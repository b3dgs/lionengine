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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.inventory.Equipment;
import com.b3dgs.lionengine.inventory.Inventory;
import com.b3dgs.lionengine.inventory.Item;
import com.b3dgs.lionengine.inventory.ItemCatalog;

/**
 * Runs {@link InventorySaveExample}: the backpack, the content of its pouch and the equipment written in one save and
 * read back, and an item the catalog does not declare refused by name (REQ-DOC-001, REQ-INV-001, REQ-INV-006,
 * REQ-INV-008, ADR-0477).
 */
final class InventorySaveExampleTest
{
    /** The reference catalog. */
    private final ItemCatalog catalog = ItemCatalogExample.load(ItemCatalogExample.createResources());

    /**
     * Creates the test.
     */
    InventorySaveExampleTest()
    {
        super();
    }

    /**
     * The backpack, its pouch and the sword equipped are the same after a save and a load.
     */
    @Test
    void testSaveAndLoad()
    {
        final Inventory backpack = InventoryContent.fill(catalog);
        final Equipment equipment = PocketExample.createEquipment();
        final Item sword = new Item(catalog.getDefinition("short_sword"));
        sword.setAttribute("level", 9.0);
        equipment.equip(PocketExample.WEAPON, sword);

        final byte[] data = InventorySaveExample.save(catalog, backpack, equipment);
        final Inventory loaded = new Inventory(backpack.getColumns(), backpack.getRows());
        final Equipment worn = PocketExample.createEquipment();
        InventorySaveExample.load(catalog, data, loaded, worn);

        assertEquals(backpack.getItems().size(), loaded.getItems().size());
        assertEquals(2, loaded.getItemAt(6, 2).getContent().getItems().size());
        assertEquals(9.0, worn.getItem(PocketExample.WEAPON).getNumber("level"), 0.0);
        assertArrayEquals(data, InventorySaveExample.save(catalog, loaded, worn));
    }

    /**
     * An item the catalog does not declare is refused by its name, and the backpack stays empty.
     */
    @Test
    void testUnknownItem()
    {
        final Inventory backpack = InventoryContent.fill(catalog);
        final Equipment equipment = PocketExample.createEquipment();
        final String text = new String(InventorySaveExample.save(catalog, backpack, equipment), StandardCharsets.UTF_8);
        final byte[] data = text.replace("leather_armor", "dragon_armor").getBytes(StandardCharsets.UTF_8);
        final Inventory loaded = new Inventory(backpack.getColumns(), backpack.getRows());

        final DefinitionException exception = assertThrows(DefinitionException.class,
                                                           () -> InventorySaveExample.load(catalog,
                                                                                           data,
                                                                                           loaded,
                                                                                           equipment));

        assertTrue(exception.getMessage().contains("dragon_armor"), exception.getMessage());
        assertTrue(loaded.getItems().isEmpty());
    }
}
