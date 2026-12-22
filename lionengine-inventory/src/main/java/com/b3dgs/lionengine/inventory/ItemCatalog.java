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

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Schema;

/**
 * The item definitions of a game with the qualities and the attribute declarations they name, and the color of the
 * description lines (REQ-INV-001, REQ-INV-009, ADR-0170 decision 3, ADR-0174).
 *
 * <p>
 * Built in code with {@link #ItemCatalog(List, List, int, List)}, or read from a definition file with
 * {@link #read(JsonValue)} (an {@link ItemCatalogLoader} opens it by key). A definition file has the
 * {@link com.b3dgs.lionengine.Configuration#FORMAT} {@value #FORMAT} and the
 * {@link com.b3dgs.lionengine.Configuration#VERSION} {@value #VERSION}:
 * </p>
 *
 * <pre>
 * {
 *   "format": "lionengine.items",
 *   "version": 1,
 *   "qualities": [{"id": "magic", "name": "Magic", "color": "#6969FF"}],
 *   "attributes": [{"id": "level", "label": "Level", "color": "#FFFFFF"}],
 *   "descriptionColor": "#A0A0A0",
 *   "items": [
 *     {
 *       "id": "short_sword",
 *       "name": "Short sword",
 *       "category": "weapon",
 *       "width": 1,
 *       "height": 3,
 *       "quality": "magic",
 *       "attributes": {"level": 4},
 *       "description": ["A light blade, quick in the hand."],
 *       "icon": "inventory/short_sword.png"
 *     },
 *     {
 *       "id": "belt_pouch",
 *       "name": "Belt pouch",
 *       "category": "pocket",
 *       "width": 2,
 *       "height": 2,
 *       "quality": "magic",
 *       "container": {"columns": 4, "rows": 2, "accepts": ["potion", "paper"]},
 *       "icon": {"image": "inventory/items.png", "x": 0, "y": 32, "width": 64, "height": 64}
 *     }
 *   ]
 * }
 * </pre>
 *
 * <p>
 * The four members {@code qualities}, {@code attributes}, {@code descriptionColor} and {@code items} are required;
 * the arrays may be empty. A quality has an {@code id}, a {@code name} and a {@code color}; an attribute an {@code id},
 * a {@code label} and a {@code color}; a color is written {@code #RRGGBB} (opaque) or {@code #AARRGGBB}. An item has
 * an {@code id}, a {@code name}, a {@code category}, a {@code quality} and an {@code icon}, all required; a
 * {@code width} and a {@code height} in cells and a {@code maxStack} (each at least 1, {@code 1} by default), a
 * {@code container} ({@code columns} and {@code rows} required, {@code accepts} optional), {@code attributes} (an
 * object of attribute ids to a number or a text) and {@code description} (an array of lines) are optional. An icon is
 * the key of a whole image, or an object with the {@code image} key and its source rectangle {@code x}, {@code y},
 * {@code width}, {@code height} in pixels, all required. {@code comment} is allowed at every level of an object, so no
 * attribute id can be {@code comment}. Every text but a description line and a text value is not empty.
 * </p>
 *
 * <p>
 * Any other member is an error, as are a duplicate id, a quality or an attribute an item names without the catalog
 * declaring it, a size, a stack or a container side below 1, a container of more than {@value Inventory#MAX_CELLS}
 * cells or stackable, a malformed color, an icon key that is not a valid resource key, an icon rectangle with a
 * negative corner or a side below 1, and a version above {@value #VERSION}: each is a {@link DefinitionException}
 * giving the file, the line, the column, the JSON path and the field.
 * </p>
 *
 * <p>
 * Each list keeps the order of the file, or of the lists given in code. A catalog is immutable once built and may be
 * shared between threads; its reads allocate nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class ItemCatalog
{
    /** Kind of an item catalog definition file. */
    public static final String FORMAT = "lionengine.items";
    /** Newest version of the item catalog definition file. */
    public static final int VERSION = 1;

    /** Value of an index with no entry. */
    private static final int NONE = -1;
    /** End of the message of a list that is {@code null}. */
    private static final String NULL_LIST = " must not be null";
    /** End of the message of a list holding {@code null}. */
    private static final String NULL_ELEMENT = " must not hold null";
    /** Middle of the message of an id given twice. */
    private static final String TWICE = " id given twice: ";
    /** Start of the message of an item naming what the catalog does not declare. */
    private static final String ITEM = "Item ";
    /** End of the message of an item naming what the catalog does not declare. */
    private static final String UNDECLARED = " not declared by the catalog";

    /**
     * Returns the schema of the root of an item catalog definition file, the one its reader reads through.
     *
     * <p>
     * The schema is shared with the reader: no parameter may be declared on it. Used by tools that describe the format
     * (the editor), never by the game.
     * </p>
     *
     * @return The schema, the same instance at every call.
     * @since 11.0.0
     */
    public static Schema getSchema()
    {
        return CatalogSchema.SCHEMA;
    }

    /**
     * Reads a catalog definition file.
     *
     * @param root The parsed file, from {@link com.b3dgs.lionengine.JsonReader} (never {@code null}).
     * @return The catalog.
     * @throws IllegalArgumentException If the root is {@code null}.
     * @throws DefinitionException If the file is not a valid item catalog of version {@value #VERSION}.
     */
    public static ItemCatalog read(JsonValue root)
    {
        return CatalogReader.read(root);
    }

    /**
     * Checks that a list and its elements are not {@code null}.
     *
     * @param list The list.
     * @param name The name of the list, for the message.
     * @throws IllegalArgumentException If the list or one of its elements is {@code null}.
     */
    private static void checkList(List<?> list, String name)
    {
        if (list == null)
        {
            throw new IllegalArgumentException(name + NULL_LIST);
        }
        final int count = list.size();
        for (int i = 0; i < count; i++)
        {
            if (list.get(i) == null)
            {
                throw new IllegalArgumentException(name + NULL_ELEMENT);
            }
        }
    }

    /** The qualities, in their order. */
    private final List<ItemQuality> qualities;
    /** The attribute declarations, in their order. */
    private final List<ItemAttribute> attributes;
    /** The color of the description lines. */
    private final int descriptionColor;
    /** The definitions, in their order. */
    private final List<ItemDefinition> definitions;
    /** The definitions by id. */
    private final Map<String, ItemDefinition> byId = new HashMap<>();

    /**
     * Creates a catalog in code.
     *
     * @param qualities The qualities, in their order (never {@code null}, no element {@code null}); copied.
     * @param attributes The attribute declarations, in their order (never {@code null}, no element {@code null});
     *            copied.
     * @param descriptionColor The color of the description lines, packed {@code 0xAARRGGBB}.
     * @param definitions The definitions, in their order (never {@code null}, no element {@code null}); copied.
     * @throws IllegalArgumentException If a list or one of its elements is {@code null}, an id is given twice in one
     *             list, or a definition names a quality or an attribute the catalog does not declare.
     */
    public ItemCatalog(List<ItemQuality> qualities,
                       List<ItemAttribute> attributes,
                       int descriptionColor,
                       List<ItemDefinition> definitions)
    {
        super();

        checkList(qualities, "Qualities");
        checkList(attributes, "Attributes");
        checkList(definitions, "Definitions");
        this.qualities = List.copyOf(qualities);
        this.attributes = List.copyOf(attributes);
        this.descriptionColor = descriptionColor;
        this.definitions = List.copyOf(definitions);
        checkIds();
        final int count = this.definitions.size();
        for (int i = 0; i < count; i++)
        {
            final ItemDefinition definition = this.definitions.get(i);
            checkDeclared(definition);
            if (byId.put(definition.getId(), definition) != null)
            {
                throw new IllegalArgumentException("Item" + TWICE + definition.getId());
            }
        }
    }

    /**
     * Returns the definitions.
     *
     * @return The unmodifiable list of the definitions, in their order (empty if none).
     */
    public List<ItemDefinition> getDefinitions()
    {
        return definitions;
    }

    /**
     * Tells whether the catalog has a definition.
     *
     * @param id The id of the definition (never {@code null}).
     * @return {@code true} if a definition has this id.
     * @throws IllegalArgumentException If the id is {@code null}.
     */
    public boolean hasDefinition(String id)
    {
        checkId(id);
        return byId.containsKey(id);
    }

    /**
     * Returns a definition.
     *
     * @param id The id of the definition (never {@code null}).
     * @return The definition.
     * @throws IllegalArgumentException If the id is {@code null} or no definition has it.
     */
    public ItemDefinition getDefinition(String id)
    {
        checkId(id);
        final ItemDefinition definition = byId.get(id);
        if (definition == null)
        {
            throw new IllegalArgumentException("Unknown item: " + id);
        }
        return definition;
    }

    /**
     * Returns the qualities.
     *
     * @return The unmodifiable list of the qualities, in their order (empty if none).
     */
    public List<ItemQuality> getQualities()
    {
        return qualities;
    }

    /**
     * Tells whether the catalog declares a quality.
     *
     * @param id The id of the quality (never {@code null}).
     * @return {@code true} if a quality has this id.
     * @throws IllegalArgumentException If the id is {@code null}.
     */
    public boolean hasQuality(String id)
    {
        return indexOfQuality(id) != NONE;
    }

    /**
     * Returns a quality.
     *
     * @param id The id of the quality (never {@code null}).
     * @return The quality.
     * @throws IllegalArgumentException If the id is {@code null} or no quality has it.
     */
    public ItemQuality getQuality(String id)
    {
        final int index = indexOfQuality(id);
        if (index == NONE)
        {
            throw new IllegalArgumentException("Unknown quality: " + id);
        }
        return qualities.get(index);
    }

    /**
     * Returns the attribute declarations.
     *
     * @return The unmodifiable list of the attribute declarations, in their order (empty if none).
     */
    public List<ItemAttribute> getAttributes()
    {
        return attributes;
    }

    /**
     * Tells whether the catalog declares an attribute.
     *
     * @param id The id of the attribute (never {@code null}).
     * @return {@code true} if an attribute declaration has this id.
     * @throws IllegalArgumentException If the id is {@code null}.
     */
    public boolean hasAttribute(String id)
    {
        return indexOfAttribute(id) != NONE;
    }

    /**
     * Returns an attribute declaration.
     *
     * @param id The id of the attribute (never {@code null}).
     * @return The attribute declaration.
     * @throws IllegalArgumentException If the id is {@code null} or no attribute declaration has it.
     */
    public ItemAttribute getAttribute(String id)
    {
        final int index = indexOfAttribute(id);
        if (index == NONE)
        {
            throw new IllegalArgumentException("Unknown attribute: " + id);
        }
        return attributes.get(index);
    }

    /**
     * Returns the color of the description lines.
     *
     * @return The color, packed {@code 0xAARRGGBB}.
     */
    public int getDescriptionColor()
    {
        return descriptionColor;
    }

    /**
     * Checks that an id is given.
     *
     * @param id The id.
     * @throws IllegalArgumentException If the id is {@code null}.
     */
    private static void checkId(String id)
    {
        if (id == null)
        {
            throw new IllegalArgumentException("Id must not be null");
        }
    }

    /**
     * Returns the index of a quality.
     *
     * @param id The id of the quality.
     * @return The index, {@link #NONE} if no quality has it.
     * @throws IllegalArgumentException If the id is {@code null}.
     */
    private int indexOfQuality(String id)
    {
        checkId(id);
        final int count = qualities.size();
        int found = NONE;
        for (int i = 0; i < count && found == NONE; i++)
        {
            if (qualities.get(i).id().equals(id))
            {
                found = i;
            }
        }
        return found;
    }

    /**
     * Returns the index of an attribute declaration.
     *
     * @param id The id of the attribute.
     * @return The index, {@link #NONE} if no declaration has it.
     * @throws IllegalArgumentException If the id is {@code null}.
     */
    private int indexOfAttribute(String id)
    {
        checkId(id);
        final int count = attributes.size();
        int found = NONE;
        for (int i = 0; i < count && found == NONE; i++)
        {
            if (attributes.get(i).id().equals(id))
            {
                found = i;
            }
        }
        return found;
    }

    /**
     * Checks that no quality and no attribute is declared twice.
     *
     * @throws IllegalArgumentException If an id is given twice.
     */
    private void checkIds()
    {
        final int qualityCount = qualities.size();
        for (int i = 0; i < qualityCount; i++)
        {
            final String id = qualities.get(i).id();
            if (indexOfQuality(id) != i)
            {
                throw new IllegalArgumentException("Quality" + TWICE + id);
            }
        }
        final int attributeCount = attributes.size();
        for (int i = 0; i < attributeCount; i++)
        {
            final String id = attributes.get(i).id();
            if (indexOfAttribute(id) != i)
            {
                throw new IllegalArgumentException("Attribute" + TWICE + id);
            }
        }
    }

    /**
     * Checks that the catalog declares the quality and the attributes of a definition.
     *
     * @param definition The definition.
     * @throws IllegalArgumentException If the quality or an attribute is not declared.
     */
    private void checkDeclared(ItemDefinition definition)
    {
        if (!hasQuality(definition.getQuality()))
        {
            throw new IllegalArgumentException(ITEM + definition.getId() + ": quality " + definition.getQuality()
                                               + UNDECLARED);
        }
        final List<String> ids = definition.getAttributeIds();
        final int count = ids.size();
        for (int i = 0; i < count; i++)
        {
            if (!hasAttribute(ids.get(i)))
            {
                throw new IllegalArgumentException(ITEM + definition.getId() + ": attribute " + ids.get(i)
                                                   + UNDECLARED);
            }
        }
    }
}
