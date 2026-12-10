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
import java.util.Set;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;

/**
 * Reading of one item of a catalog definition file into an {@link ItemDefinition}, its quality and attributes checked
 * against the declarations of the catalog, every mistake located (REQ-INV-001, REQ-DEF-002, REQ-EDIT-002, ADR-0170
 * decisions 2 and 3, ADR-0174, ADR-0331). Each value is read through its parameter of {@link CatalogSchema}.
 */
final class DefinitionReader
{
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
     * Reads the optional description lines.
     *
     * @param item The configuration of the item.
     * @param builder The builder receiving the lines.
     * @throws DefinitionException If the member is not an array of strings.
     */
    private static void readDescription(Configuration item, ItemDefinitionBuilder builder)
    {
        final List<String> lines = CatalogSchema.DESCRIPTION.read(item);
        if (lines != null)
        {
            final int count = lines.size();
            for (int i = 0; i < count; i++)
            {
                builder.description(lines.get(i));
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
        final JsonValue value = object.get(CatalogSchema.ICON.getName());
        if (value != null && value.getKind() == JsonValue.Kind.OBJECT)
        {
            final Configuration icon = item.getObject(CatalogSchema.ICON.getName());
            builder.icon(CatalogReader.readText(icon, CatalogSchema.ICON_IMAGE),
                         CatalogSchema.ICON_X.readInt(icon),
                         CatalogSchema.ICON_Y.readInt(icon),
                         CatalogSchema.ICON_WIDTH.readInt(icon),
                         CatalogSchema.ICON_HEIGHT.readInt(icon));
        }
        else
        {
            builder.icon(CatalogReader.readText(item, CatalogSchema.ICON));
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
        final Configuration container = CatalogSchema.ITEM_CONTAINER.read(item);
        if (container != null)
        {
            final int columns = CatalogSchema.COLUMNS.readInt(container);
            final int rows = CatalogSchema.ROWS.readInt(container);
            final String name = CatalogSchema.ITEM_CONTAINER.getName();
            if ((long) columns * rows > Inventory.MAX_CELLS)
            {
                throw item.createError(name, ERROR_CELLS + columns + BY + rows);
            }
            if (stackable)
            {
                throw item.createError(name, ERROR_STACKABLE);
            }
            final List<String> accepts = CatalogSchema.ACCEPTS.read(container);
            if (accepts == null)
            {
                builder.container(columns, rows);
            }
            else
            {
                builder.container(columns, rows, checkAccepts(container, accepts));
            }
        }
    }

    /**
     * Checks the categories a container accepts.
     *
     * @param container The configuration of the container.
     * @param accepts The categories, read as texts.
     * @return The categories.
     * @throws DefinitionException If a category is empty, located at its element.
     */
    private static List<String> checkAccepts(Configuration container, List<String> accepts)
    {
        final int count = accepts.size();
        for (int i = 0; i < count; i++)
        {
            if (accepts.get(i).isEmpty())
            {
                final String name = CatalogSchema.ACCEPTS.getName();
                throw new DefinitionException(CatalogReader.ERROR_EMPTY + name,
                                              container.getArray(name).get(i),
                                              null,
                                              name);
            }
        }
        return accepts;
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
        final ItemDefinitionBuilder builder = new ItemDefinitionBuilder(CatalogSchema.ITEM_ID.read(item));
        builder.name(CatalogReader.readText(item, CatalogSchema.ITEM_NAME))
               .category(CatalogReader.readText(item, CatalogSchema.CATEGORY))
               .quality(readQuality(item))
               .size(CatalogSchema.WIDTH.readInt(item), CatalogSchema.HEIGHT.readInt(item));
        final int maxStack = CatalogSchema.MAX_STACK.readInt(item);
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
        final String quality = CatalogReader.readText(item, CatalogSchema.QUALITY_REF);
        if (!qualities.contains(quality))
        {
            throw item.createError(CatalogSchema.QUALITY_REF.getName(), ERROR_QUALITY + quality);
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
        final Configuration values = CatalogSchema.ITEM_ATTRIBUTES.read(item);
        if (values != null)
        {
            final JsonObject names = object.get(CatalogSchema.ITEM_ATTRIBUTES.getName()).asObject();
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
