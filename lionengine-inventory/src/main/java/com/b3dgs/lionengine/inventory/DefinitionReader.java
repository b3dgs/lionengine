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
import java.util.Set;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;

/**
 * Reading of one item of a catalog definition file into an {@link ItemDefinition}, its quality and attributes checked
 * against the declarations of the catalog, every mistake located (REQ-INV-001, REQ-DEF-002, ADR-0170 decisions 2 and
 * 3, ADR-0174).
 */
final class DefinitionReader
{
    /** Member of the category. */
    static final String CATEGORY = "category";
    /** Member of the quality. */
    static final String QUALITY = "quality";
    /** Member of the width, of an item in cells or of an icon rectangle in pixels. */
    static final String WIDTH = "width";
    /** Member of the height, of an item in cells or of an icon rectangle in pixels. */
    static final String HEIGHT = "height";
    /** Member of the maximum stack. */
    static final String MAX_STACK = "maxStack";
    /** Member of the container. */
    static final String CONTAINER = "container";
    /** Member of the container columns. */
    static final String COLUMNS = "columns";
    /** Member of the container rows. */
    static final String ROWS = "rows";
    /** Member of the categories a container accepts. */
    static final String ACCEPTS = "accepts";
    /** Member of the description lines. */
    static final String DESCRIPTION = "description";
    /** Member of the icon. */
    static final String ICON = "icon";
    /** Member of the image key of an icon object. */
    static final String IMAGE = "image";
    /** Member of the left of an icon rectangle. */
    static final String X = "x";
    /** Member of the top of an icon rectangle. */
    static final String Y = "y";

    /** Error start: a value below 1. */
    static final String ERROR_BELOW_ONE = "Below 1: ";
    /** Error start: a negative value. */
    static final String ERROR_NEGATIVE = "Negative: ";
    /** Error start: an undeclared quality. */
    static final String ERROR_QUALITY = "Quality not declared by the catalog: ";
    /** Error start: an undeclared attribute. */
    static final String ERROR_ATTRIBUTE = "Attribute not declared by the catalog: ";
    /** Error start: an attribute value of another kind. */
    static final String ERROR_VALUE = "Attribute value must be a number or a text: ";
    /** Error: a stackable container. */
    static final String ERROR_STACKABLE = "A container cannot be stackable";
    /** Error start: a container of too many cells. */
    static final String ERROR_CELLS = "Container grid above " + Inventory.MAX_CELLS + " cells: ";
    /** Separator of the sides of a grid, for the messages. */
    private static final String BY = " by ";

    /** The ids of the declared qualities. */
    private final Set<String> qualities;
    /** The ids of the declared attributes. */
    private final Set<String> attributes;

    /**
     * Creates a reader for the items of a catalog.
     *
     * @param qualities The ids of the declared qualities.
     * @param attributes The ids of the declared attributes.
     */
    DefinitionReader(Set<String> qualities, Set<String> attributes)
    {
        super();

        this.qualities = qualities;
        this.attributes = attributes;
    }

    /**
     * Reads an optional value of at least 1.
     *
     * @param configuration The configuration of the object.
     * @param name The member.
     * @param defaultValue The value of an absent member.
     * @return The value.
     * @throws DefinitionException If the member is not an {@code int} or is below 1.
     */
    private static int readAtLeastOne(Configuration configuration, String name, int defaultValue)
    {
        final int value = configuration.getInt(name, defaultValue);
        if (value < 1)
        {
            throw configuration.createError(name, ERROR_BELOW_ONE + value);
        }
        return value;
    }

    /**
     * Reads a required value of at least 1.
     *
     * @param configuration The configuration of the object.
     * @param name The member.
     * @return The value.
     * @throws DefinitionException If the member is missing, not an {@code int} or below 1.
     */
    private static int readAtLeastOne(Configuration configuration, String name)
    {
        final int value = configuration.getInt(name);
        if (value < 1)
        {
            throw configuration.createError(name, ERROR_BELOW_ONE + value);
        }
        return value;
    }

    /**
     * Reads a required value of at least 0.
     *
     * @param configuration The configuration of the object.
     * @param name The member.
     * @return The value.
     * @throws DefinitionException If the member is missing, not an {@code int} or negative.
     */
    private static int readNotNegative(Configuration configuration, String name)
    {
        final int value = configuration.getInt(name);
        if (value < 0)
        {
            throw configuration.createError(name, ERROR_NEGATIVE + value);
        }
        return value;
    }

    /**
     * Reads the optional description lines.
     *
     * @param item The configuration of the item.
     * @param builder The builder receiving the lines.
     * @throws DefinitionException If the member is not an array of strings.
     */
    private static void readDescription(Configuration item, ItemDefinitionBuilder builder)
    {
        final JsonArray lines = item.getArray(DESCRIPTION, null);
        if (lines != null)
        {
            final int count = lines.size();
            for (int i = 0; i < count; i++)
            {
                builder.description(lines.get(i).asString());
            }
        }
    }

    /**
     * Reads the required icon: a key, or an object with the key and the source rectangle.
     *
     * @param item The configuration of the item.
     * @param object The object of the item, for the kind of the icon.
     * @param builder The builder receiving the icon.
     * @throws DefinitionException If the icon is missing or not valid.
     */
    private static void readIcon(Configuration item, JsonObject object, ItemDefinitionBuilder builder)
    {
        final JsonValue value = object.get(ICON);
        if (value != null && value.getKind() == JsonValue.Kind.OBJECT)
        {
            final Configuration icon = item.getObject(ICON);
            builder.icon(CatalogReader.readText(icon, IMAGE),
                         readNotNegative(icon, X),
                         readNotNegative(icon, Y),
                         readAtLeastOne(icon, WIDTH),
                         readAtLeastOne(icon, HEIGHT));
        }
        else
        {
            builder.icon(CatalogReader.readText(item, ICON));
        }
    }

    /**
     * Reads the optional container.
     *
     * @param item The configuration of the item.
     * @param builder The builder receiving the container, its maximum stack set.
     * @param stackable {@code true} if the item is stackable.
     * @throws DefinitionException If the container is not valid, or the item is stackable.
     */
    private static void readContainer(Configuration item, ItemDefinitionBuilder builder, boolean stackable)
    {
        final Configuration container = item.getObject(CONTAINER, null);
        if (container != null)
        {
            final int columns = readAtLeastOne(container, COLUMNS);
            final int rows = readAtLeastOne(container, ROWS);
            if ((long) columns * rows > Inventory.MAX_CELLS)
            {
                throw item.createError(CONTAINER, ERROR_CELLS + columns + BY + rows);
            }
            if (stackable)
            {
                throw item.createError(CONTAINER, ERROR_STACKABLE);
            }
            final JsonArray accepts = container.getArray(ACCEPTS, null);
            if (accepts == null)
            {
                builder.container(columns, rows);
            }
            else
            {
                builder.container(columns, rows, readAccepts(accepts));
            }
        }
    }

    /**
     * Reads the categories a container accepts.
     *
     * @param accepts The array of the categories.
     * @return The categories, in their order.
     * @throws DefinitionException If a category is not a string or is empty.
     */
    private static List<String> readAccepts(JsonArray accepts)
    {
        final int count = accepts.size();
        final List<String> categories = new ArrayList<>(count);
        for (int i = 0; i < count; i++)
        {
            final JsonValue value = accepts.get(i);
            final String category = value.asString();
            if (category.isEmpty())
            {
                throw new DefinitionException(CatalogReader.ERROR_EMPTY + ACCEPTS, value, null, ACCEPTS);
            }
            categories.add(category);
        }
        return categories;
    }

    /**
     * Reads one item, then checks that it has no other member.
     *
     * @param item The configuration of the item, its id read.
     * @param object The object of the item.
     * @return The definition.
     * @throws DefinitionException If the item is not valid.
     */
    ItemDefinition read(Configuration item, JsonObject object)
    {
        final ItemDefinitionBuilder builder = new ItemDefinitionBuilder(item.getString(CatalogReader.ID));
        builder.name(CatalogReader.readText(item, CatalogReader.NAME))
               .category(CatalogReader.readText(item, CATEGORY))
               .quality(readQuality(item))
               .size(readAtLeastOne(item, WIDTH, ItemDefinition.DEFAULT_WIDTH),
                     readAtLeastOne(item, HEIGHT, ItemDefinition.DEFAULT_HEIGHT));
        final int maxStack = readAtLeastOne(item, MAX_STACK, ItemDefinition.DEFAULT_MAX_STACK);
        builder.maxStack(maxStack);
        readContainer(item, builder, maxStack > 1);
        readAttributes(item, object, builder);
        readDescription(item, builder);
        readIcon(item, object, builder);
        item.checkAllRead();
        return builder.build();
    }

    /**
     * Reads the quality, one the catalog declares.
     *
     * @param item The configuration of the item.
     * @return The quality id.
     * @throws DefinitionException If the quality is missing, empty or not declared.
     */
    private String readQuality(Configuration item)
    {
        final String quality = CatalogReader.readText(item, QUALITY);
        if (!qualities.contains(quality))
        {
            throw item.createError(QUALITY, ERROR_QUALITY + quality);
        }
        return quality;
    }

    /**
     * Reads the optional attribute values, each of an attribute the catalog declares.
     *
     * @param item The configuration of the item.
     * @param object The object of the item, for the names and kinds of the values.
     * @param builder The builder receiving the values.
     * @throws DefinitionException If the member is not an object, an attribute is not declared, or a value is neither
     *             a number nor a text.
     */
    private void readAttributes(Configuration item, JsonObject object, ItemDefinitionBuilder builder)
    {
        final JsonValue member = object.get(CatalogReader.ATTRIBUTES);
        if (member != null)
        {
            final Configuration values = item.getObject(CatalogReader.ATTRIBUTES);
            final JsonObject names = member.asObject();
            final int count = names.size();
            for (int i = 0; i < count; i++)
            {
                final String name = names.getKey(i);
                if (!Configuration.COMMENT.equals(name))
                {
                    readAttribute(values, name, names.getValue(i), builder);
                }
            }
        }
    }

    /**
     * Reads one attribute value.
     *
     * @param values The configuration of the attribute values.
     * @param name The attribute id.
     * @param value The value.
     * @param builder The builder receiving the value.
     * @throws DefinitionException If the attribute is not declared, or the value is neither a number nor a text.
     */
    private void readAttribute(Configuration values, String name, JsonValue value, ItemDefinitionBuilder builder)
    {
        if (!attributes.contains(name))
        {
            throw values.createError(name, ERROR_ATTRIBUTE + name);
        }
        switch (value.getKind())
        {
            case STRING -> builder.attribute(name, values.getString(name));
            case LONG, DOUBLE -> builder.attribute(name, values.getDouble(name));
            default -> throw values.createError(name, ERROR_VALUE + name);
        }
    }
}
