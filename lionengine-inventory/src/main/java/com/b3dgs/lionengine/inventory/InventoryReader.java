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

import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Schema;

/**
 * Reads what an {@link InventoryWriter} wrote back into an empty {@link Inventory} or {@link Equipment}, the
 * definitions found in the catalog of the game (REQ-INV-001, REQ-INV-004, REQ-INV-006, REQ-INV-008, REQ-SAVE-001,
 * ADR-0477).
 *
 * <p>
 * A saved inventory has the {@link Configuration#FORMAT} {@value #FORMAT} and the {@link Configuration#VERSION}
 * {@value #VERSION}:
 * </p>
 *
 * <pre>
 * {
 *   "format": "lionengine.inventory",
 *   "version": 1,
 *   "items": [
 *     {"item": "short_sword", "column": 0, "row": 0, "attributes": {"level": 9}},
 *     {"item": "health_potion", "column": 1, "row": 0, "count": 12},
 *     {"item": "belt_pouch", "column": 2, "row": 0, "content": [{"item": "scroll", "column": 0, "row": 0}]}
 *   ]
 * }
 * </pre>
 *
 * <p>
 * {@code items} is required and may be empty. An item has the id of its definition ({@code item}, required) and its
 * place: a {@code column} and a {@code row} in an inventory, or a {@code slot} in an equipment. Its {@code count} is
 * {@code 1} by default; {@code attributes} holds the values it overrides, each a number or a text, and {@code content}
 * the items of a pocket, each in a cell; both are optional. {@code comment} is allowed at every level of an object.
 * </p>
 *
 * <p>
 * The game creates the inventory or the equipment, with its size, its filter or its slots, and its listeners, then
 * reads the save into it. A read is all or nothing: the whole document is checked first, then the items are placed as
 * one change, of which the listeners are told once it is complete. An item, an attribute or a slot the game no longer
 * declares, a count above the stack of the item, a content of an item that is no container, two items on one cell or in
 * one slot, a cell outside the grid, a category refused, and any other member are a {@link DefinitionException} naming
 * it, with the document, the line, the column and the JSON path; nothing is changed then.
 * </p>
 *
 * <p>
 * A reader keeps no state between two calls; it is used on the thread of the inventory.
 * </p>
 *
 * @since 11.0.0
 */
public final class InventoryReader
{
    /** Kind of a saved inventory or equipment. */
    public static final String FORMAT = "lionengine.inventory";
    /** Newest version of a saved inventory or equipment. */
    public static final int VERSION = 1;

    /** Name of the root, for the messages. */
    private static final String ROOT = "Root";

    /**
     * Returns the schema of the root of a saved inventory or equipment, the one its reader reads through.
     *
     * <p>
     * The schema is shared with the reader: no parameter may be declared on it. Used by tools that describe the format,
     * never by the game.
     * </p>
     *
     * @return The schema, the same instance at every call.
     * @since 11.0.0
     */
    public static Schema getSchema()
    {
        return InventorySchema.SCHEMA;
    }

    /**
     * Checks that an argument is not {@code null}.
     *
     * @param value The argument.
     * @param name The name of the argument, for the message.
     * @throws IllegalArgumentException If the argument is {@code null}.
     */
    static void checkNotNull(Object value, String name)
    {
        if (value == null)
        {
            throw new IllegalArgumentException(name + " must not be null");
        }
    }

    /** The reader of the items. */
    private final SavedItemReader items;

    /**
     * Creates a reader over the catalog of the game.
     *
     * @param catalog The catalog giving the definitions of the items (never {@code null}).
     * @throws IllegalArgumentException If the catalog is {@code null}.
     */
    public InventoryReader(ItemCatalog catalog)
    {
        super();

        checkNotNull(catalog, "Catalog");
        items = new SavedItemReader(catalog);
    }

    /**
     * Reads the content of an inventory, each item placed at its saved cell.
     *
     * @param root The saved inventory: a whole document, from {@link com.b3dgs.lionengine.JsonReader}, or the value of
     *            a member of the save of the game (never {@code null}).
     * @param inventory The inventory filled, empty (never {@code null}); its grid may differ from the one saved as long
     *            as each item fits at its cell.
     * @throws IllegalArgumentException If an argument is {@code null}, or the inventory is not empty.
     * @throws DefinitionException If the document is not a valid saved inventory of version {@value #VERSION}, names
     *             what the catalog does not declare, or the inventory refuses an item; nothing is changed then.
     */
    public void read(JsonValue root, Inventory inventory)
    {
        checkNotNull(root, ROOT);
        checkNotNull(inventory, "Inventory");
        if (!inventory.getItems().isEmpty())
        {
            throw new IllegalArgumentException("Inventory is not empty");
        }
        final Configuration file = new Configuration(root.asObject());
        final Inventory loaded = new Inventory(inventory.getColumns(), inventory.getRows(), inventory::accepts);
        final List<SavedItem> saved = items.read(file);
        final int count = saved.size();
        for (int i = 0; i < count; i++)
        {
            saved.get(i).place(loaded);
        }
        file.checkAllRead();
        inventory.adopt(loaded);
    }

    /**
     * Reads the items of an equipment, each equipped in its saved slot.
     *
     * @param root The saved equipment: a whole document, from {@link com.b3dgs.lionengine.JsonReader}, or the value of
     *            a member of the save of the game (never {@code null}).
     * @param equipment The equipment filled, its slots declared and all empty (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}, or a slot of the equipment is not empty.
     * @throws DefinitionException If the document is not a valid saved equipment of version {@value #VERSION}, names
     *             what the catalog or the equipment does not declare, or a slot refuses an item; nothing is changed
     *             then.
     */
    public void read(JsonValue root, Equipment equipment)
    {
        checkNotNull(root, ROOT);
        checkNotNull(equipment, "Equipment");
        final Equipment loaded = equipment.createEmpty();
        final Configuration file = new Configuration(root.asObject());
        final List<SavedItem> saved = items.read(file);
        final int count = saved.size();
        for (int i = 0; i < count; i++)
        {
            saved.get(i).equip(loaded);
        }
        file.checkAllRead();
        equipment.adopt(loaded);
    }
}
