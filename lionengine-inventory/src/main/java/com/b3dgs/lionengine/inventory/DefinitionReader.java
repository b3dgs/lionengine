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
import java.util.Map;
import java.util.Set;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Reading of one item of a catalog definition file into an {@link ItemDefinition}, its quality and attributes checked
 * against the declarations of the catalog, every mistake located (REQ-INV-001, REQ-DEF-002, REQ-EDIT-002, ADR-0170
 * decisions 2 and 3, ADR-0174, ADR-0331, ADR-0340). Each value is read through its parameter of {@link CatalogSchema}.
 */
final class DefinitionReader
{
    /** Error start: an undeclared quality. */
    static final String ERROR_QUALITY = "Quality not declared by the catalog: ";
    /** Error start: an undeclared attribute. */
    static final String ERROR_ATTRIBUTE = "Attribute not declared by the catalog: ";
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
     * @param builder The builder receiving the icon.
     * @throws DefinitionException If the icon is missing or not valid, or its key is not a valid resource key.
     */
    private static void readIcon(Configuration item, ItemDefinitionBuilder builder)
    {
        final Object icon = CatalogSchema.ICON.read(item);
        if (icon instanceof final Configuration area)
        {
            builder.icon(new ItemIcon(ResourceKey.read(area, CatalogSchema.ICON_IMAGE),
                                      CatalogSchema.ICON_X.readInt(area),
                                      CatalogSchema.ICON_Y.readInt(area),
                                      CatalogSchema.ICON_WIDTH.readInt(area),
                                      CatalogSchema.ICON_HEIGHT.readInt(area)));
        }
        else
        {
            builder.icon(ResourceKey.read(item, CatalogSchema.ICON_KEY));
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
                builder.container(columns, rows, accepts);
            }
        }
    }

    /**
     * Reads one item, then checks that it has no other member.
     *
     * @param item The configuration of the item, its id read.
     * @return The definition.
     * @throws DefinitionException If the item is not valid.
     */
    ItemDefinition read(Configuration item)
    {
        final ItemDefinitionBuilder builder = new ItemDefinitionBuilder(CatalogSchema.ITEM_ID.read(item));
        builder.name(CatalogSchema.ITEM_NAME.read(item))
               .category(CatalogSchema.CATEGORY.read(item))
               .quality(readQuality(item))
               .size(CatalogSchema.WIDTH.readInt(item), CatalogSchema.HEIGHT.readInt(item));
        final int maxStack = CatalogSchema.MAX_STACK.readInt(item);
        builder.maxStack(maxStack);
        readContainer(item, builder, maxStack > 1);
        readAttributes(item, builder);
        readDescription(item, builder);
        readIcon(item, builder);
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
        final String quality = CatalogSchema.QUALITY_REF.read(item);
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
     * @param builder The builder receiving the values.
     * @throws DefinitionException If the member is not an object, an attribute is not declared, or a value is neither
     *             a number nor a text.
     */
    private void readAttributes(Configuration item, ItemDefinitionBuilder builder)
    {
        final Map<String, Object> values = CatalogSchema.ITEM_ATTRIBUTES.read(item);
        if (values != null)
        {
            final Configuration entries = item.getObject(CatalogSchema.ITEM_ATTRIBUTES.getName());
            for (final Map.Entry<String, Object> entry : values.entrySet())
            {
                final String name = entry.getKey();
                if (!attributes.contains(name))
                {
                    throw entries.createError(name, ERROR_ATTRIBUTE + name);
                }
                if (entry.getValue() instanceof final String text)
                {
                    builder.attribute(name, text);
                }
                else
                {
                    builder.attribute(name, ((Double) entry.getValue()).doubleValue());
                }
            }
        }
    }
}
