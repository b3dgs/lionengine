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

/**
 * Builds an {@link ItemDefinition} in code (ADR-0170, ADR-0172).
 *
 * <p>
 * The id is given at creation; the name, the category, the quality and the icon must be set before
 * {@link #build()}. The size, the maximum stack, the container, the attributes and the description are optional,
 * with the defaults of {@link ItemDefinition}. Each setter checks its own values and replaces the value of an
 * earlier call, an attribute keeping the place of its first call; {@link #description(String)} appends a line.
 * {@link #build()} checks the values that depend on each other and returns an immutable definition; the builder
 * can go on for another definition. One thread at a time; not meant for a per-frame path.
 * </p>
 *
 * @since 11.0.0
 */
public final class ItemDefinitionBuilder
{
    /** Value of an index with no attribute. */
    private static final int NONE = -1;
    /** Words between a field and the id of its item, for the messages. */
    private static final String OF_ITEM = " of item ";
    /** Name of the icon, for the messages. */
    private static final String ICON_NAME = "Icon";
    /** End of a message about a value that is {@code null}. */
    private static final String IS_NULL = " is null";
    /** Middle of a message about a value below 1. */
    private static final String BELOW_ONE = " below 1: ";
    /** Separator of the values of a message. */
    private static final String SEPARATOR = ", ";

    /** Id; the fields are read by {@link ItemDefinition}. */
    final String id;
    /** Attribute ids, in the order of their first call. */
    final List<String> attributeIds = new ArrayList<>();
    /** Number of each attribute; unused for a text. */
    final List<Double> numbers = new ArrayList<>();
    /** Text of each attribute, {@code null} for a number. */
    final List<String> texts = new ArrayList<>();
    /** Description lines. */
    final List<String> description = new ArrayList<>();
    /** Display name, {@code null} until set. */
    String name;
    /** Category, {@code null} until set. */
    String category;
    /** Quality id, {@code null} until set. */
    String quality;
    /** Icon resource key, {@code null} until set. */
    String icon;
    /** Width in cells. */
    int width = ItemDefinition.DEFAULT_WIDTH;
    /** Height in cells. */
    int height = ItemDefinition.DEFAULT_HEIGHT;
    /** Maximum stack. */
    int maxStack = ItemDefinition.DEFAULT_MAX_STACK;
    /** Columns of the container grid, {@code 0} for no container. */
    int containerColumns;
    /** Rows of the container grid, {@code 0} for no container. */
    int containerRows;
    /** Categories the container accepts, {@code null} for every category. */
    List<String> containerAccepts;
    /** Left of the icon source rectangle. */
    int iconX;
    /** Top of the icon source rectangle. */
    int iconY;
    /** Width of the icon source rectangle, {@code 0} for the whole image. */
    int iconWidth;
    /** Height of the icon source rectangle, {@code 0} for the whole image. */
    int iconHeight;

    /**
     * Creates a builder for a definition.
     *
     * @param id The id of the definition, unique in its catalog (never {@code null}, never empty).
     * @throws IllegalArgumentException If the id is {@code null} or empty.
     */
    public ItemDefinitionBuilder(String id)
    {
        super();

        this.id = ItemDefinition.checkText(id, "Item id");
    }

    /**
     * Sets the display name (required).
     *
     * @param name The name (never {@code null}, never empty).
     * @return This builder.
     * @throws IllegalArgumentException If the name is {@code null} or empty.
     */
    public ItemDefinitionBuilder name(String name)
    {
        this.name = ItemDefinition.checkText(name, "Name" + OF_ITEM + id);
        return this;
    }

    /**
     * Sets the category (required).
     *
     * @param category The category, a free text read by filters (never {@code null}, never empty).
     * @return This builder.
     * @throws IllegalArgumentException If the category is {@code null} or empty.
     */
    public ItemDefinitionBuilder category(String category)
    {
        this.category = ItemDefinition.checkText(category, "Category" + OF_ITEM + id);
        return this;
    }

    /**
     * Sets the size of an item, {@value ItemDefinition#DEFAULT_WIDTH} by
     * {@value ItemDefinition#DEFAULT_HEIGHT} cells by default.
     *
     * @param width The number of columns an item covers, at least {@code 1}.
     * @param height The number of rows an item covers, at least {@code 1}.
     * @return This builder.
     * @throws IllegalArgumentException If a size is below {@code 1}; nothing is changed.
     */
    public ItemDefinitionBuilder size(int width, int height)
    {
        if (width < 1 || height < 1)
        {
            throw new IllegalArgumentException("Size" + OF_ITEM + id + BELOW_ONE + width + " by " + height);
        }
        this.width = width;
        this.height = height;
        return this;
    }

    /**
     * Sets the maximum stack, {@value ItemDefinition#DEFAULT_MAX_STACK} (not stackable) by default.
     *
     * @param maxStack The largest count of an item, at least {@code 1}.
     * @return This builder.
     * @throws IllegalArgumentException If the maximum is below {@code 1}.
     */
    public ItemDefinitionBuilder maxStack(int maxStack)
    {
        if (maxStack < 1)
        {
            throw new IllegalArgumentException("Maximum stack" + OF_ITEM + id + BELOW_ONE + maxStack);
        }
        this.maxStack = maxStack;
        return this;
    }

    /**
     * Makes the definition a container whose grid accepts every category.
     *
     * @param columns The columns of the container grid, at least {@code 1}.
     * @param rows The rows of the container grid, at least {@code 1}.
     * @return This builder.
     * @throws IllegalArgumentException If a size is below {@code 1} or the grid has more than
     *             {@value Inventory#MAX_CELLS} cells; nothing is changed.
     */
    public ItemDefinitionBuilder container(int columns, int rows)
    {
        Inventory.checkSize(columns, rows);
        containerColumns = columns;
        containerRows = rows;
        containerAccepts = null;
        return this;
    }

    /**
     * Makes the definition a container whose grid accepts only some categories.
     *
     * @param columns The columns of the container grid, at least {@code 1}.
     * @param rows The rows of the container grid, at least {@code 1}.
     * @param accepts The accepted categories (never {@code null}, no element {@code null} or empty); an empty list
     *            accepts none. The list is copied.
     * @return This builder.
     * @throws IllegalArgumentException If a size is below {@code 1}, the grid has more than
     *             {@value Inventory#MAX_CELLS} cells, or the list or one of its categories is not valid; nothing is
     *             changed.
     */
    public ItemDefinitionBuilder container(int columns, int rows, List<String> accepts)
    {
        Inventory.checkSize(columns, rows);
        if (accepts == null)
        {
            throw new IllegalArgumentException("Accepted categories" + OF_ITEM + id + " must not be null");
        }
        final int count = accepts.size();
        for (int i = 0; i < count; i++)
        {
            ItemDefinition.checkText(accepts.get(i), "Accepted category" + OF_ITEM + id);
        }
        containerColumns = columns;
        containerRows = rows;
        containerAccepts = List.copyOf(accepts);
        return this;
    }

    /**
     * Sets the quality (required).
     *
     * @param quality The id of a quality of the catalog (never {@code null}, never empty).
     * @return This builder.
     * @throws IllegalArgumentException If the id is {@code null} or empty.
     */
    public ItemDefinitionBuilder quality(String quality)
    {
        this.quality = ItemDefinition.checkText(quality, "Quality" + OF_ITEM + id);
        return this;
    }

    /**
     * Gives a number to an attribute, replacing an earlier value of that attribute.
     *
     * @param attribute The attribute id (never {@code null}, never empty).
     * @param value The number.
     * @return This builder.
     * @throws IllegalArgumentException If the id is {@code null} or empty.
     */
    public ItemDefinitionBuilder attribute(String attribute, double value)
    {
        set(attribute, value, null);
        return this;
    }

    /**
     * Gives a text to an attribute, replacing an earlier value of that attribute.
     *
     * @param attribute The attribute id (never {@code null}, never empty).
     * @param text The text (never {@code null}, may be empty).
     * @return This builder.
     * @throws IllegalArgumentException If the id is {@code null} or empty, or the text is {@code null}.
     */
    public ItemDefinitionBuilder attribute(String attribute, String text)
    {
        if (text == null)
        {
            throw new IllegalArgumentException("Text of attribute " + attribute + OF_ITEM + id + IS_NULL);
        }
        set(attribute, 0.0, text);
        return this;
    }

    /**
     * Appends a description line.
     *
     * @param line The line (never {@code null}, may be empty).
     * @return This builder.
     * @throws IllegalArgumentException If the line is {@code null}.
     */
    public ItemDefinitionBuilder description(String line)
    {
        if (line == null)
        {
            throw new IllegalArgumentException("Description line" + OF_ITEM + id + IS_NULL);
        }
        description.add(line);
        return this;
    }

    /**
     * Sets the icon (required): the whole image of a resource.
     *
     * @param key The resource key of the image (never {@code null}, never empty).
     * @return This builder.
     * @throws IllegalArgumentException If the key is {@code null} or empty.
     */
    public ItemDefinitionBuilder icon(String key)
    {
        icon = ItemDefinition.checkText(key, ICON_NAME + OF_ITEM + id);
        iconX = 0;
        iconY = 0;
        iconWidth = 0;
        iconHeight = 0;
        return this;
    }

    /**
     * Sets the icon (required): a source rectangle of the image of a resource.
     *
     * @param key The resource key of the image (never {@code null}, never empty).
     * @param x The left of the rectangle, in pixels of the image, at least {@code 0}.
     * @param y The top of the rectangle, in pixels of the image (rows downward), at least {@code 0}.
     * @param width The width of the rectangle, in pixels, at least {@code 1}.
     * @param height The height of the rectangle, in pixels, at least {@code 1}.
     * @return This builder.
     * @throws IllegalArgumentException If the key is {@code null} or empty, or the rectangle is not valid; nothing
     *             is changed.
     */
    public ItemDefinitionBuilder icon(String key, int x, int y, int width, int height)
    {
        ItemDefinition.checkText(key, ICON_NAME + OF_ITEM + id);
        if (x < 0 || y < 0 || width < 1 || height < 1)
        {
            throw new IllegalArgumentException(ICON_NAME + " area" + OF_ITEM + id + " not valid: " + x + SEPARATOR + y
                                               + SEPARATOR + width + SEPARATOR + height);
        }
        icon = key;
        iconX = x;
        iconY = y;
        iconWidth = width;
        iconHeight = height;
        return this;
    }

    /**
     * Returns a definition of the values set so far.
     *
     * @return The immutable definition.
     * @throws IllegalStateException If the name, the category, the quality or the icon is not set, or the
     *             definition is both stackable and a container.
     */
    public ItemDefinition build()
    {
        checkSet(name, "name");
        checkSet(category, "category");
        checkSet(quality, "quality");
        checkSet(icon, "icon");
        if (maxStack > 1 && containerColumns > 0)
        {
            throw new IllegalStateException("Item " + id + " is both stackable and a container");
        }
        return new ItemDefinition(this);
    }

    /**
     * Gives a value to an attribute.
     *
     * @param attribute The attribute id.
     * @param number The number, unused for a text.
     * @param text The text, {@code null} for a number.
     * @throws IllegalArgumentException If the id is {@code null} or empty.
     */
    private void set(String attribute, double number, String text)
    {
        ItemDefinition.checkText(attribute, "Attribute id" + OF_ITEM + id);
        final int index = attributeIds.indexOf(attribute);
        final Double boxed = Double.valueOf(number);
        if (index == NONE)
        {
            attributeIds.add(attribute);
            numbers.add(boxed);
            texts.add(text);
        }
        else
        {
            numbers.set(index, boxed);
            texts.set(index, text);
        }
    }

    /**
     * Checks that a required value is set.
     *
     * @param value The value.
     * @param field The name of the value, for the message.
     * @throws IllegalStateException If the value is not set.
     */
    private void checkSet(String value, String field)
    {
        if (value == null)
        {
            throw new IllegalStateException("Missing " + field + OF_ITEM + id);
        }
    }
}
