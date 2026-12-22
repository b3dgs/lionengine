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
import com.b3dgs.lionengine.JsonWriter;

/**
 * Writes what an {@link Inventory} or an {@link Equipment} holds, for the save of a game, which an
 * {@link InventoryReader} over the same catalog reads back (REQ-INV-001, REQ-INV-004, REQ-INV-006, REQ-INV-008,
 * REQ-SAVE-001, ADR-0477).
 *
 * <p>
 * Each call writes one object of the format {@value InventoryReader#FORMAT}, described by {@link InventoryReader},
 * where the {@link JsonWriter} expects a value: a whole document, or the value of a member of the save of the game, one
 * member for each inventory. The items are in the order of {@link Inventory#getItems()} or {@link
 * Equipment#getSlots()}, each with the id of its definition, its place, its count unless it is {@code 1}, the
 * attributes it overrides, and, for a pocket that is not empty, its content. The same content always gives the same
 * text.
 * </p>
 *
 * <p>
 * Not written, because they belong to the code of the game: the size of the grid, its filter, the slots an equipment
 * declares, and the listeners. An item the player holds under the pointer is in no inventory: put it back before the
 * save.
 * </p>
 *
 * <p>
 * An item whose definition is not the one of the catalog, which no reader could find again, is refused before anything
 * is written. A writer keeps no state between two calls; it is used on the thread of the inventory.
 * </p>
 *
 * @since 11.0.0
 */
public final class InventoryWriter
{
    /** Name of the writer, for the messages. */
    private static final String WRITER = "Writer";

    /** The catalog of the definitions. */
    private final ItemCatalog catalog;

    /**
     * Creates a writer over the catalog of the game.
     *
     * @param catalog The catalog whose definitions the items share (never {@code null}).
     * @throws IllegalArgumentException If the catalog is {@code null}.
     */
    public InventoryWriter(ItemCatalog catalog)
    {
        super();

        InventoryReader.checkNotNull(catalog, "Catalog");
        this.catalog = catalog;
    }

    /**
     * Writes the content of an inventory: each item with its cell.
     *
     * @param writer The writer (never {@code null}), at a place that takes a value.
     * @param inventory The inventory (never {@code null}), left as it is.
     * @throws IllegalArgumentException If an argument is {@code null}, or an item is not of the catalog or overrides an
     *             attribute with a number that is not finite (the message names the item); nothing is written then.
     * @throws IllegalStateException If the writer does not take a value there, or the document would exceed one of its
     *             limits.
     */
    public void write(JsonWriter writer, Inventory inventory)
    {
        InventoryReader.checkNotNull(writer, WRITER);
        InventoryReader.checkNotNull(inventory, "Inventory");
        checkItems(inventory);
        begin(writer);
        writeCells(writer, inventory);
        writer.endObject();
    }

    /**
     * Writes the items of an equipment: each with its slot; an empty slot is left out.
     *
     * @param writer The writer (never {@code null}), at a place that takes a value.
     * @param equipment The equipment (never {@code null}), left as it is.
     * @throws IllegalArgumentException If an argument is {@code null}, or an item is not of the catalog or overrides an
     *             attribute with a number that is not finite (the message names the item); nothing is written then.
     * @throws IllegalStateException If the writer does not take a value there, or the document would exceed one of its
     *             limits.
     */
    public void write(JsonWriter writer, Equipment equipment)
    {
        InventoryReader.checkNotNull(writer, WRITER);
        InventoryReader.checkNotNull(equipment, "Equipment");
        final List<String> slots = equipment.getSlots();
        final int count = slots.size();
        for (int i = 0; i < count; i++)
        {
            final Item item = equipment.getItem(slots.get(i));
            if (item != null)
            {
                checkItem(item);
            }
        }
        begin(writer);
        writer.beginArray();
        for (int i = 0; i < count; i++)
        {
            final Item item = equipment.getItem(slots.get(i));
            if (item != null)
            {
                writer.beginObject().name(InventorySchema.ITEM_ID.getName()).value(item.getDefinition().getId());
                writer.name(InventorySchema.SLOT.getName()).value(slots.get(i));
                writeState(writer, item);
                writer.endObject();
            }
        }
        writer.endArray().endObject();
    }

    /**
     * Writes the start of a document, up to the name of its items.
     *
     * @param writer The writer.
     */
    private static void begin(JsonWriter writer)
    {
        writer.beginObject();
        writer.name(Configuration.FORMAT).value(InventoryReader.FORMAT);
        writer.name(Configuration.VERSION).value(InventoryReader.VERSION);
        writer.name(InventorySchema.ITEMS.getName());
    }

    /**
     * Writes the items of an inventory as an array.
     *
     * @param writer The writer.
     * @param inventory The inventory.
     */
    private static void writeCells(JsonWriter writer, Inventory inventory)
    {
        final List<Item> items = inventory.getItems();
        final int count = items.size();
        writer.beginArray();
        for (int i = 0; i < count; i++)
        {
            final Item item = items.get(i);
            writer.beginObject().name(InventorySchema.ITEM_ID.getName()).value(item.getDefinition().getId());
            writer.name(InventorySchema.COLUMN.getName()).value(item.getColumn());
            writer.name(InventorySchema.ROW.getName()).value(item.getRow());
            writeState(writer, item);
            writer.endObject();
        }
        writer.endArray();
    }

    /**
     * Writes what an item holds, wherever it is: its count, the attributes it overrides and its content, each only when
     * it differs from a new item.
     *
     * @param writer The writer.
     * @param item The item.
     */
    private static void writeState(JsonWriter writer, Item item)
    {
        if (item.getCount() != 1)
        {
            writer.name(InventorySchema.COUNT.getName()).value(item.getCount());
        }
        writeAttributes(writer, item);
        final Inventory content = item.getContent();
        if (content != null && !content.getItems().isEmpty())
        {
            writer.name(InventorySchema.CONTENT.getName());
            writeCells(writer, content);
        }
    }

    /**
     * Writes the attributes an item overrides, in the order of its definition, if any.
     *
     * @param writer The writer.
     * @param item The item.
     */
    private static void writeAttributes(JsonWriter writer, Item item)
    {
        final List<String> ids = item.getDefinition().getAttributeIds();
        final int count = ids.size();
        boolean opened = false;
        for (int i = 0; i < count; i++)
        {
            final String id = ids.get(i);
            if (item.isOverridden(id))
            {
                if (!opened)
                {
                    writer.name(InventorySchema.ATTRIBUTES.getName()).beginObject();
                    opened = true;
                }
                writeAttribute(writer, item, id);
            }
        }
        if (opened)
        {
            writer.endObject();
        }
    }

    /**
     * Writes an attribute an item overrides.
     *
     * @param writer The writer.
     * @param item The item.
     * @param id The id of the attribute.
     */
    private static void writeAttribute(JsonWriter writer, Item item, String id)
    {
        writer.name(id);
        if (item.isNumber(id))
        {
            writer.value(item.getNumber(id));
        }
        else
        {
            writer.value(item.getText(id));
        }
    }

    /**
     * Checks that every item of an inventory can be written.
     *
     * @param inventory The inventory.
     * @throws IllegalArgumentException If an item cannot be written.
     */
    private void checkItems(Inventory inventory)
    {
        final List<Item> items = inventory.getItems();
        final int count = items.size();
        for (int i = 0; i < count; i++)
        {
            checkItem(items.get(i));
        }
    }

    /**
     * Checks that an item and its content can be written.
     *
     * @param item The item.
     * @throws IllegalArgumentException If its definition is not of the catalog, or a number it overrides is not finite.
     */
    private void checkItem(Item item)
    {
        final ItemDefinition definition = item.getDefinition();
        final String id = definition.getId();
        if (!catalog.hasDefinition(id) || catalog.getDefinition(id) != definition)
        {
            throw new IllegalArgumentException(SavedItemReader.ERROR_ITEM + id);
        }
        final List<String> attributes = definition.getAttributeIds();
        final int count = attributes.size();
        for (int i = 0; i < count; i++)
        {
            final String attribute = attributes.get(i);
            if (item.isNumber(attribute) && !Double.isFinite(item.getNumber(attribute)))
            {
                throw new IllegalArgumentException("Attribute " + attribute + " of item " + id + " is not finite: "
                                                   + item.getNumber(attribute));
            }
        }
        final Inventory content = item.getContent();
        if (content != null)
        {
            checkItems(content);
        }
    }
}
