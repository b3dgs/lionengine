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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;

/**
 * Reading of the items of a saved inventory or equipment, their definitions found in a catalog, every mistake located
 * (REQ-DEF-002, REQ-EDIT-002, ADR-0477). Each value is read through its parameter of {@link InventorySchema}.
 */
final class SavedItemReader
{
    /** Error start: an item the catalog does not declare. */
    static final String ERROR_ITEM = "Item not declared by the catalog: ";
    /** Error start: a count above the maximum stack. */
    static final String ERROR_COUNT = "Count above the maximum stack of ";
    /** Error start: an attribute the definition does not have. */
    static final String ERROR_ATTRIBUTE = "Attribute not declared by the item: ";
    /** Error start: attributes of a stackable item. */
    static final String ERROR_STACKABLE = "A stackable item overrides no attribute: ";
    /** Error start: a content of an item that is no container. */
    static final String ERROR_CONTENT = "Item is not a container: ";

    /** The catalog of the definitions. */
    private final ItemCatalog catalog;

    /**
     * Creates a reader over a catalog.
     *
     * @param catalog The catalog.
     */
    SavedItemReader(ItemCatalog catalog)
    {
        super();

        this.catalog = catalog;
    }

    /**
     * Sets the attributes an item overrides.
     *
     * @param entry The configuration of the item.
     * @param item The item.
     * @throws DefinitionException If the item is stackable, or its definition does not have an attribute.
     */
    private static void readAttributes(Configuration entry, Item item)
    {
        final Map<String, Object> values = InventorySchema.ATTRIBUTES.read(entry);
        if (values != null && !values.isEmpty())
        {
            final ItemDefinition definition = item.getDefinition();
            final String member = InventorySchema.ATTRIBUTES.getName();
            if (definition.isStackable())
            {
                throw entry.createError(member, ERROR_STACKABLE + definition.getId());
            }
            final Configuration attributes = entry.getObject(member);
            for (final Map.Entry<String, Object> value : values.entrySet())
            {
                final String name = value.getKey();
                if (!definition.hasAttribute(name))
                {
                    throw attributes.createError(name, ERROR_ATTRIBUTE + name);
                }
                if (value.getValue() instanceof final String text)
                {
                    item.setAttribute(name, text);
                }
                else
                {
                    item.setAttribute(name, ((Double) value.getValue()).doubleValue());
                }
            }
        }
    }

    /**
     * Reads the items of a document.
     *
     * @param file The configuration of the document.
     * @return The items, in the order of the document, each to put at its place.
     * @throws DefinitionException If the header or an item is not valid.
     */
    List<SavedItem> read(Configuration file)
    {
        InventorySchema.HEADER.read(file);
        return readItems(InventorySchema.ITEMS.read(file));
    }

    /**
     * Reads the items of a list.
     *
     * @param entries The configurations of the items.
     * @return The items, in their order.
     * @throws DefinitionException If an item is not valid.
     */
    private List<SavedItem> readItems(List<Configuration> entries)
    {
        final int count = entries.size();
        final List<SavedItem> saved = new ArrayList<>(count);
        for (int i = 0; i < count; i++)
        {
            final Configuration entry = entries.get(i);
            saved.add(new SavedItem(entry, readItem(entry)));
        }
        return saved;
    }

    /**
     * Reads an item, without its place.
     *
     * @param entry The configuration of the item.
     * @return The item, nowhere.
     * @throws DefinitionException If the item is not valid.
     */
    private Item readItem(Configuration entry)
    {
        final String id = InventorySchema.ITEM_ID.read(entry);
        if (!catalog.hasDefinition(id))
        {
            throw entry.createError(InventorySchema.ITEM_ID.getName(), ERROR_ITEM + id);
        }
        final ItemDefinition definition = catalog.getDefinition(id);
        final int count = InventorySchema.COUNT.readInt(entry);
        if (count > definition.getMaxStack())
        {
            throw entry.createError(InventorySchema.COUNT.getName(), ERROR_COUNT + id + ": " + count);
        }
        final Item item = new Item(definition, count);
        readAttributes(entry, item);
        readContent(entry, item);
        return item;
    }

    /**
     * Fills the content of a container.
     *
     * @param entry The configuration of the item.
     * @param item The item.
     * @throws DefinitionException If the item is not a container, or an item of its content is not valid or refused.
     */
    private void readContent(Configuration entry, Item item)
    {
        final List<Configuration> entries = InventorySchema.CONTENT.read(entry);
        if (entries != null)
        {
            final Inventory content = item.getContent();
            if (content == null)
            {
                throw entry.createError(InventorySchema.CONTENT.getName(),
                                        ERROR_CONTENT + item.getDefinition().getId());
            }
            final List<SavedItem> saved = readItems(entries);
            final int count = saved.size();
            for (int i = 0; i < count; i++)
            {
                saved.get(i).place(content);
            }
        }
    }
}
