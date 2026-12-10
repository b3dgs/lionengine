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
import com.b3dgs.lionengine.Parameter;

/**
 * Reading of an item catalog definition file into an {@link ItemCatalog}: the header, the qualities, the attribute
 * declarations, the description color and the items, every mistake located (REQ-INV-001, REQ-DEF-001, REQ-DEF-002,
 * REQ-EDIT-002, ADR-0170 decision 3, ADR-0174, ADR-0331). Each value is read through its parameter of
 * {@link CatalogSchema}; what stays in code is listed there.
 */
final class CatalogReader
{
    /** Error start: a text is empty. */
    static final String ERROR_EMPTY = "Empty text: ";
    /** Error middle: an id given twice. */
    static final String ERROR_DUPLICATE = " id given twice: ";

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
        return read(new Configuration(root.asObject()));
    }

    /**
     * Reads a catalog definition file.
     *
     * @param file The configuration of the file.
     * @return The catalog.
     * @throws DefinitionException If the file is not a valid item catalog.
     */
    static ItemCatalog read(Configuration file)
    {
        CatalogSchema.KIND.read(file);
        CatalogSchema.FILE_VERSION.readInt(file);
        final Set<String> qualityIds = new HashSet<>();
        final List<ItemQuality> qualities = readQualities(file, qualityIds);
        final Set<String> attributeIds = new HashSet<>();
        final List<ItemAttribute> attributes = readAttributes(file, attributeIds);
        final int descriptionColor = CatalogSchema.DESCRIPTION_COLOR.readInt(file);
        final List<ItemDefinition> definitions = readItems(file, qualityIds, attributeIds);
        file.checkAllRead();
        return new ItemCatalog(qualities, attributes, descriptionColor, definitions);
    }

    /**
     * Reads a required text that is not empty.
     *
     * @param configuration The configuration of the object.
     * @param parameter The parameter of the text.
     * @return The text, not empty.
     * @throws DefinitionException If the member is missing, not a string or empty.
     */
    static String readText(Configuration configuration, Parameter<String> parameter)
    {
        final String text = parameter.read(configuration);
        if (text.isEmpty())
        {
            throw configuration.createError(parameter.getName(), ERROR_EMPTY + parameter.getName());
        }
        return text;
    }

    /**
     * Reads the objects of an array member, each with an id not given before.
     *
     * @param entries The configurations of the objects, as read by their list parameter.
     * @param id The parameter of the id.
     * @param kind The kind of the objects, for the messages.
     * @param ids The ids read, receiving those of the array.
     * @throws DefinitionException If an id is empty or given twice.
     */
    private static void readIds(List<Configuration> entries, Parameter<String> id, String kind, Set<String> ids)
    {
        final int count = entries.size();
        for (int i = 0; i < count; i++)
        {
            final Configuration entry = entries.get(i);
            final String value = readText(entry, id);
            if (!ids.add(value))
            {
                throw entry.createError(id.getName(), kind + ERROR_DUPLICATE + value);
            }
        }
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
        final List<Configuration> entries = CatalogSchema.QUALITIES.read(file);
        readIds(entries, CatalogSchema.QUALITY_ID, QUALITY, ids);
        final int count = entries.size();
        final List<ItemQuality> qualities = new ArrayList<>(count);
        for (int i = 0; i < count; i++)
        {
            final Configuration entry = entries.get(i);
            qualities.add(new ItemQuality(CatalogSchema.QUALITY_ID.read(entry),
                                          readText(entry, CatalogSchema.QUALITY_NAME),
                                          CatalogSchema.QUALITY_COLOR.readInt(entry)));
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
        final List<Configuration> entries = CatalogSchema.ATTRIBUTES.read(file);
        readIds(entries, CatalogSchema.ATTRIBUTE_ID, ATTRIBUTE, ids);
        final int count = entries.size();
        final List<ItemAttribute> attributes = new ArrayList<>(count);
        for (int i = 0; i < count; i++)
        {
            final Configuration entry = entries.get(i);
            attributes.add(new ItemAttribute(CatalogSchema.ATTRIBUTE_ID.read(entry),
                                             readText(entry, CatalogSchema.ATTRIBUTE_LABEL),
                                             CatalogSchema.ATTRIBUTE_COLOR.readInt(entry)));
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
        final List<Configuration> entries = CatalogSchema.ITEMS.read(file);
        readIds(entries, CatalogSchema.ITEM_ID, ITEM, new HashSet<>());
        final JsonArray array = file.getArray(CatalogSchema.ITEMS.getName());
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
