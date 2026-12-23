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

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.FormatHeader;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.inventory.Equipment;
import com.b3dgs.lionengine.inventory.Inventory;
import com.b3dgs.lionengine.inventory.InventoryReader;
import com.b3dgs.lionengine.inventory.InventoryWriter;
import com.b3dgs.lionengine.inventory.ItemCatalog;

/**
 * Saves the backpack and the equipment of a character in the save document of the game, and reads them back
 * (REQ-INV-001, REQ-INV-006, REQ-INV-008, REQ-DOC-001, ADR-0477).
 *
 * <p>
 * The save is a document of the game, with its own format and version; {@link InventoryWriter} writes one object as the
 * value of each member the game gives it, here {@value #BACKPACK} and {@value #EQUIPMENT}. To load, the game creates
 * the backpack with its size and the equipment with its slots, both empty, then an {@link InventoryReader} over the
 * same catalog fills them. An item the catalog no longer declares is a {@link DefinitionException} naming it, and the
 * inventory stays empty. The bytes go to the storage of the game through a
 * {@link com.b3dgs.lionengine.resources.SaveStore}, as in
 * {@link com.b3dgs.lionengine.examples.resources.SaveStoreExample}. Headless.
 * </p>
 *
 * @since 11.0.0
 */
public final class InventorySaveExample
{
    /** Kind of the save document of the game. */
    public static final String FORMAT = "example.character";
    /** Newest version of the save document. */
    public static final int VERSION = 1;
    /** Member holding the backpack. */
    public static final String BACKPACK = "backpack";
    /** Member holding the equipment. */
    public static final String EQUIPMENT = "equipment";

    /** The members of the save document. */
    private static final Schema SCHEMA = new Schema();
    /** The header of the save document. */
    private static final FormatHeader HEADER = SCHEMA.header(FORMAT, VERSION);
    /** The backpack, an object of the engine read by its own reader. */
    private static final Parameter<JsonValue> SAVED_BACKPACK = SCHEMA.value(BACKPACK)
                                                                     .description("Content of the backpack.")
                                                                     .required();
    /** The equipment, an object of the engine read by its own reader. */
    private static final Parameter<JsonValue> SAVED_EQUIPMENT = SCHEMA.value(EQUIPMENT)
                                                                      .description("Items of the equipment.")
                                                                      .required();

    /**
     * Private constructor.
     */
    private InventorySaveExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Saves a backpack and an equipment.
     *
     * @param catalog The catalog of their items.
     * @param backpack The backpack.
     * @param equipment The equipment.
     * @return The document, in UTF-8.
     */
    public static byte[] save(ItemCatalog catalog, Inventory backpack, Equipment equipment)
    {
        final InventoryWriter inventories = new InventoryWriter(catalog);
        final JsonWriter writer = new JsonWriter();
        writer.beginObject().name(Configuration.FORMAT).value(FORMAT).name(Configuration.VERSION).value(VERSION);
        writer.name(BACKPACK);
        inventories.write(writer, backpack);
        writer.name(EQUIPMENT);
        inventories.write(writer, equipment);
        return writer.endObject().toBytes();
    }

    /**
     * Loads a backpack and an equipment.
     *
     * @param catalog The catalog of their items.
     * @param data The document, in UTF-8.
     * @param backpack The backpack filled, empty.
     * @param equipment The equipment filled, its slots declared and empty.
     * @throws DefinitionException If the document is not a valid save, or names an item the catalog does not declare.
     */
    public static void load(ItemCatalog catalog, byte[] data, Inventory backpack, Equipment equipment)
    {
        final Configuration save = new Configuration(new JsonReader().read(data, "character.json").asObject());
        HEADER.read(save);
        final InventoryReader inventories = new InventoryReader(catalog);
        inventories.read(SAVED_BACKPACK.read(save), backpack);
        inventories.read(SAVED_EQUIPMENT.read(save), equipment);
        save.checkAllRead();
    }
}
