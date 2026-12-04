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
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;

/**
 * Reading of an item catalog definition file into an {@link ItemCatalog}: the header, the qualities, the attribute
 * declarations, the description color and the items, every mistake located (REQ-INV-001, REQ-DEF-001, REQ-DEF-002,
 * ADR-0170 decision 3, ADR-0174).
 */
final class CatalogReader
{
    /** Member of the qualities. */
    static final String QUALITIES = "qualities";
    /** Member of the attribute declarations, and of the attribute values of an item. */
    static final String ATTRIBUTES = "attributes";
    /** Member of the description color. */
    static final String DESCRIPTION_COLOR = "descriptionColor";
    /** Member of the items. */
    static final String ITEMS = "items";
    /** Member of an id. */
    static final String ID = "id";
    /** Member of the name of a quality or an item. */
    static final String NAME = "name";
    /** Member of the label of an attribute. */
    static final String LABEL = "label";
    /** Member of a color. */
    static final String COLOR = "color";

    /** Error start: a text is empty. */
    static final String ERROR_EMPTY = "Empty text: ";
    /** Error start: a malformed color. */
    static final String ERROR_COLOR = "Invalid color, expected #RRGGBB or #AARRGGBB: ";
    /** Error middle: an id given twice. */
    static final String ERROR_DUPLICATE = " id given twice: ";

    /** Length of a color without alpha, {@code #RRGGBB}. */
    private static final int RGB_LENGTH = 7;
    /** Length of a color with alpha, {@code #AARRGGBB}. */
    private static final int ARGB_LENGTH = 9;
    /** Radix of the color digits. */
    private static final int HEXADECIMAL = 16;
    /** Alpha of a color written without alpha: opaque. */
    private static final int OPAQUE = 0xFF000000;
    /** First character of a color. */
    private static final char HASH = '#';
    /** Kind of a quality, for the messages. */
    private static final String QUALITY = "Quality";
    /** Kind of an attribute, for the messages. */
    private static final String ATTRIBUTE = "Attribute";
    /** Kind of an item, for the messages. */
    private static final String ITEM = "Item";

    /**
     * Reads a catalog definition file.
     *
     * @param root The parsed file (never {@code null}).
     * @return The catalog.
     * @throws IllegalArgumentException If the root is {@code null}.
     * @throws DefinitionException If the file is not a valid item catalog.
     */
    static ItemCatalog read(JsonValue root)
    {
        if (root == null)
        {
            throw new IllegalArgumentException("Root must not be null");
        }
        final Configuration file = new Configuration(root.asObject());
        file.checkFormat(ItemCatalog.FORMAT, ItemCatalog.VERSION);
        final Set<String> qualityIds = new HashSet<>();
        final List<ItemQuality> qualities = readQualities(file, qualityIds);
        final Set<String> attributeIds = new HashSet<>();
        final List<ItemAttribute> attributes = readAttributes(file, attributeIds);
        final int descriptionColor = readColor(file, DESCRIPTION_COLOR);
        final List<ItemDefinition> definitions = readItems(file, qualityIds, attributeIds);
        file.checkAllRead();
        return new ItemCatalog(qualities, attributes, descriptionColor, definitions);
    }

    /**
     * Reads a required text that is not empty.
     *
     * @param configuration The configuration of the object.
     * @param name The member.
     * @return The text, not empty.
     * @throws DefinitionException If the member is missing, not a string or empty.
     */
    static String readText(Configuration configuration, String name)
    {
        final String text = configuration.getString(name);
        if (text.isEmpty())
        {
            throw configuration.createError(name, ERROR_EMPTY + name);
        }
        return text;
    }

    /**
     * Reads a required color, {@code #RRGGBB} (opaque) or {@code #AARRGGBB}.
     *
     * @param configuration The configuration of the object.
     * @param name The member.
     * @return The color, packed {@code 0xAARRGGBB}.
     * @throws DefinitionException If the member is missing, not a string or not a color.
     */
    static int readColor(Configuration configuration, String name)
    {
        final String text = configuration.getString(name);
        if (!isColor(text))
        {
            throw configuration.createError(name, ERROR_COLOR + text);
        }
        final int value = (int) Long.parseLong(text.substring(1), HEXADECIMAL);
        final int color;
        if (text.length() == RGB_LENGTH)
        {
            color = OPAQUE | value;
        }
        else
        {
            color = value;
        }
        return color;
    }

    /**
     * Tells whether a text is a color, {@code #RRGGBB} or {@code #AARRGGBB}.
     *
     * @param text The text.
     * @return {@code true} if it is a color.
     */
    private static boolean isColor(String text)
    {
        final int length = text.length();
        boolean color = (length == RGB_LENGTH || length == ARGB_LENGTH) && text.charAt(0) == HASH;
        for (int i = 1; color && i < length; i++)
        {
            color = Character.digit(text.charAt(i), HEXADECIMAL) >= 0;
        }
        return color;
    }

    /**
     * Reads the objects of an array member, each with an id not given before.
     *
     * @param file The configuration of the file.
     * @param member The array member.
     * @param kind The kind of the objects, for the messages.
     * @param ids The ids read, receiving those of the array.
     * @return The configurations of the objects, their id read, in the order of the file.
     * @throws DefinitionException If the member is missing or not an array, an element is not an object, or an id is
     *             missing, empty or given twice.
     */
    private static List<Configuration> readEntries(Configuration file, String member, String kind, Set<String> ids)
    {
        final JsonArray array = file.getArray(member);
        final int count = array.size();
        final List<Configuration> entries = new ArrayList<>(count);
        for (int i = 0; i < count; i++)
        {
            final Configuration entry = new Configuration(array.get(i).asObject());
            final String id = readText(entry, ID);
            if (!ids.add(id))
            {
                throw entry.createError(ID, kind + ERROR_DUPLICATE + id);
            }
            entries.add(entry);
        }
        return entries;
    }

    /**
     * Reads the qualities.
     *
     * @param file The configuration of the file.
     * @param ids The ids read, receiving those of the qualities.
     * @return The qualities, in the order of the file.
     * @throws DefinitionException If a quality is not valid.
     */
    private static List<ItemQuality> readQualities(Configuration file, Set<String> ids)
    {
        final List<Configuration> entries = readEntries(file, QUALITIES, QUALITY, ids);
        final int count = entries.size();
        final List<ItemQuality> qualities = new ArrayList<>(count);
        for (int i = 0; i < count; i++)
        {
            final Configuration entry = entries.get(i);
            qualities.add(new ItemQuality(entry.getString(ID), readText(entry, NAME), readColor(entry, COLOR)));
            entry.checkAllRead();
        }
        return qualities;
    }

    /**
     * Reads the attribute declarations.
     *
     * @param file The configuration of the file.
     * @param ids The ids read, receiving those of the attributes.
     * @return The attribute declarations, in the order of the file.
     * @throws DefinitionException If a declaration is not valid.
     */
    private static List<ItemAttribute> readAttributes(Configuration file, Set<String> ids)
    {
        final List<Configuration> entries = readEntries(file, ATTRIBUTES, ATTRIBUTE, ids);
        final int count = entries.size();
        final List<ItemAttribute> attributes = new ArrayList<>(count);
        for (int i = 0; i < count; i++)
        {
            final Configuration entry = entries.get(i);
            attributes.add(new ItemAttribute(entry.getString(ID), readText(entry, LABEL), readColor(entry, COLOR)));
            entry.checkAllRead();
        }
        return attributes;
    }

    /**
     * Reads the items.
     *
     * @param file The configuration of the file.
     * @param qualities The ids of the declared qualities.
     * @param attributes The ids of the declared attributes.
     * @return The definitions, in the order of the file.
     * @throws DefinitionException If an item is not valid.
     */
    private static List<ItemDefinition> readItems(Configuration file, Set<String> qualities, Set<String> attributes)
    {
        final List<Configuration> entries = readEntries(file, ITEMS, ITEM, new HashSet<>());
        final JsonArray array = file.getArray(ITEMS);
        final int count = entries.size();
        final List<ItemDefinition> definitions = new ArrayList<>(count);
        final DefinitionReader reader = new DefinitionReader(qualities, attributes);
        for (int i = 0; i < count; i++)
        {
            final JsonObject object = array.get(i).asObject();
            definitions.add(reader.read(entries.get(i), object));
        }
        return definitions;
    }

    /**
     * Private constructor.
     */
    private CatalogReader()
    {
        throw new UnsupportedOperationException();
    }
}
