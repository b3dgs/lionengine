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
import java.util.Collections;
import java.util.List;

/**
 * The immutable definition of a kind of item: what every item of that kind shares (REQ-INV-001, ADR-0170).
 *
 * <p>
 * A definition holds an id, a display name, a category (a free text such as {@code potion} or {@code weapon}, read by
 * filters), a size in cells ({@link #getWidth()} columns by {@link #getHeight()} rows, {@value #DEFAULT_WIDTH} by
 * {@value #DEFAULT_HEIGHT} by default), a maximum stack ({@value #DEFAULT_MAX_STACK} by default: not stackable), an
 * optional container grid with the categories it accepts, a quality id, attribute values (a number or a text per
 * attribute id), description lines and an icon (the resource key of an image, with an optional source rectangle in
 * pixels; the model holds the key and the four numbers and loads nothing). A definition that is both stackable and a
 * container does not exist: {@link ItemDefinitionBuilder#build()} refuses it.
 * </p>
 *
 * <p>
 * Built in code with an {@link ItemDefinitionBuilder}. Two items stack only when they share the same definition
 * object, so a game creates each definition once (a catalog does). A definition is immutable: any thread may read it
 * once published, and its reads allocate nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class ItemDefinition
{
    /** Default width of an item, in cells. */
    public static final int DEFAULT_WIDTH = 1;
    /** Default height of an item, in cells. */
    public static final int DEFAULT_HEIGHT = 1;
    /** Default maximum stack: {@code 1}, an item that does not stack. */
    public static final int DEFAULT_MAX_STACK = 1;

    /** Value of an index with no attribute. */
    private static final int NONE = -1;
    /** Words between a field and the id of its item, for the messages. */
    private static final String OF_ITEM = " of item ";
    /** Message of an attribute the definition does not have. */
    private static final String NO_ATTRIBUTE = "No attribute ";
    /** Start of a message about an attribute. */
    private static final String ATTRIBUTE = "Attribute ";
    /** Start of a message about an item. */
    private static final String ITEM = "Item ";

    /**
     * Checks a text that must be given and not empty.
     *
     * @param value The text.
     * @param name The name of the text, for the message.
     * @return The text.
     * @throws IllegalArgumentException If the text is {@code null} or empty.
     */
    static String checkText(String value, String name)
    {
        if (value == null || value.isEmpty())
        {
            throw new IllegalArgumentException(name + " must not be null or empty");
        }
        return value;
    }

    /** Id, unique in its catalog. */
    private final String id;
    /** Display name. */
    private final String name;
    /** Category. */
    private final String category;
    /** Width in cells. */
    private final int width;
    /** Height in cells. */
    private final int height;
    /** Maximum count of an item. */
    private final int maxStack;
    /** Columns of the container grid, {@code 0} if the definition is not a container. */
    private final int containerColumns;
    /** Rows of the container grid, {@code 0} if the definition is not a container. */
    private final int containerRows;
    /** Categories the container accepts, {@code null} for every category. */
    private final List<String> containerAccepts;
    /** Quality id. */
    private final String quality;
    /** Attribute ids, in the order they were first given. */
    private final List<String> attributeIds;
    /** Number of each attribute; unused for a text. */
    private final double[] numbers;
    /** Text of each attribute, {@code null} for a number. */
    private final String[] texts;
    /** Description lines. */
    private final List<String> description;
    /** Resource key of the icon image. */
    private final String icon;
    /** Left of the icon source rectangle, in pixels. */
    private final int iconX;
    /** Top of the icon source rectangle, in pixels. */
    private final int iconY;
    /** Width of the icon source rectangle in pixels, {@code 0} for the whole image. */
    private final int iconWidth;
    /** Height of the icon source rectangle in pixels, {@code 0} for the whole image. */
    private final int iconHeight;

    /**
     * Creates a definition from a checked builder.
     *
     * @param builder The builder, its values checked.
     */
    ItemDefinition(ItemDefinitionBuilder builder)
    {
        super();

        id = builder.id;
        name = builder.name;
        category = builder.category;
        width = builder.width;
        height = builder.height;
        maxStack = builder.maxStack;
        containerColumns = builder.containerColumns;
        containerRows = builder.containerRows;
        containerAccepts = builder.containerAccepts;
        quality = builder.quality;
        attributeIds = Collections.unmodifiableList(new ArrayList<>(builder.attributeIds));
        final int count = attributeIds.size();
        numbers = new double[count];
        texts = new String[count];
        for (int i = 0; i < count; i++)
        {
            texts[i] = builder.texts.get(i);
            numbers[i] = builder.numbers.get(i).doubleValue();
        }
        description = Collections.unmodifiableList(new ArrayList<>(builder.description));
        icon = builder.icon;
        iconX = builder.iconX;
        iconY = builder.iconY;
        iconWidth = builder.iconWidth;
        iconHeight = builder.iconHeight;
    }

    /**
     * Returns the id.
     *
     * @return The id, unique in its catalog (never {@code null}, never empty).
     */
    public String getId()
    {
        return id;
    }

    /**
     * Returns the display name.
     *
     * @return The name (never {@code null}, never empty).
     */
    public String getName()
    {
        return name;
    }

    /**
     * Returns the category, read by filters.
     *
     * @return The category (never {@code null}, never empty).
     */
    public String getCategory()
    {
        return category;
    }

    /**
     * Returns the width of an item.
     *
     * @return The number of columns an item covers, at least {@code 1}.
     */
    public int getWidth()
    {
        return width;
    }

    /**
     * Returns the height of an item.
     *
     * @return The number of rows an item covers, at least {@code 1}.
     */
    public int getHeight()
    {
        return height;
    }

    /**
     * Returns the maximum stack.
     *
     * @return The largest count of an item, at least {@code 1}; {@code 1} if the items do not stack.
     */
    public int getMaxStack()
    {
        return maxStack;
    }

    /**
     * Tells whether the items stack.
     *
     * @return {@code true} if the maximum stack is above {@code 1}.
     */
    public boolean isStackable()
    {
        return maxStack > 1;
    }

    /**
     * Tells whether an item of this definition is a container, holding a grid of its own.
     *
     * @return {@code true} if the definition has a container grid.
     */
    public boolean isContainer()
    {
        return containerColumns > 0;
    }

    /**
     * Returns the number of columns of the container grid.
     *
     * @return The columns, at least {@code 1}.
     * @throws IllegalStateException If the definition is not a container ({@link #isContainer()}).
     */
    public int getContainerColumns()
    {
        checkContainer();
        return containerColumns;
    }

    /**
     * Returns the number of rows of the container grid.
     *
     * @return The rows, at least {@code 1}.
     * @throws IllegalStateException If the definition is not a container ({@link #isContainer()}).
     */
    public int getContainerRows()
    {
        checkContainer();
        return containerRows;
    }

    /**
     * Tells whether the container lists the categories it accepts.
     *
     * @return {@code true} if the definition is a container that accepts only the categories of
     *         {@link #getContainerAccepts()}, {@code false} if it is not a container or accepts every category.
     */
    public boolean hasContainerAccepts()
    {
        return containerAccepts != null;
    }

    /**
     * Returns the categories the container accepts.
     *
     * @return The unmodifiable list of the accepted categories, in their given order (an empty list accepts none), or
     *         {@code null} if the definition is not a container or accepts every category
     *         ({@link #hasContainerAccepts()}).
     */
    public List<String> getContainerAccepts()
    {
        return containerAccepts;
    }

    /**
     * Returns the quality id.
     *
     * @return The id of a quality of the catalog (never {@code null}, never empty).
     */
    public String getQuality()
    {
        return quality;
    }

    /**
     * Returns the ids of the attributes of the definition.
     *
     * @return The unmodifiable list of the attribute ids, in the order they were first given (empty if none).
     */
    public List<String> getAttributeIds()
    {
        return attributeIds;
    }

    /**
     * Tells whether the definition has an attribute.
     *
     * @param attribute The attribute id (never {@code null}).
     * @return {@code true} if the definition gives a value to the attribute.
     * @throws IllegalArgumentException If the id is {@code null}.
     */
    public boolean hasAttribute(String attribute)
    {
        return indexOf(attribute) != NONE;
    }

    /**
     * Tells whether an attribute is a number.
     *
     * @param attribute The attribute id (never {@code null}).
     * @return {@code true} if its value is a number, {@code false} if it is a text.
     * @throws IllegalArgumentException If the id is {@code null} or the definition has no such attribute.
     */
    public boolean isNumber(String attribute)
    {
        return texts[existing(attribute)] == null;
    }

    /**
     * Returns the number of an attribute.
     *
     * @param attribute The attribute id (never {@code null}).
     * @return The number.
     * @throws IllegalArgumentException If the id is {@code null}, the definition has no such attribute, or its value
     *             is a text.
     */
    public double getNumber(String attribute)
    {
        final int index = existing(attribute);
        if (texts[index] != null)
        {
            throw new IllegalArgumentException(ATTRIBUTE + attribute + OF_ITEM + id + " is a text");
        }
        return numbers[index];
    }

    /**
     * Returns the text of an attribute.
     *
     * @param attribute The attribute id (never {@code null}).
     * @return The text (never {@code null}, may be empty).
     * @throws IllegalArgumentException If the id is {@code null}, the definition has no such attribute, or its value
     *             is a number.
     */
    public String getText(String attribute)
    {
        final String text = texts[existing(attribute)];
        if (text == null)
        {
            throw new IllegalArgumentException(ATTRIBUTE + attribute + OF_ITEM + id + " is a number");
        }
        return text;
    }

    /**
     * Returns the description lines.
     *
     * @return The unmodifiable list of the description lines, in their order (empty if none).
     */
    public List<String> getDescription()
    {
        return description;
    }

    /**
     * Returns the resource key of the icon image.
     *
     * @return The key (never {@code null}, never empty).
     */
    public String getIcon()
    {
        return icon;
    }

    /**
     * Tells whether the icon is a source rectangle of its image.
     *
     * @return {@code true} if the icon has a source rectangle, {@code false} if it is the whole image.
     */
    public boolean hasIconArea()
    {
        return iconWidth > 0;
    }

    /**
     * Returns the left of the icon source rectangle.
     *
     * @return The left, in pixels of the image, at least {@code 0}.
     * @throws IllegalStateException If the icon is the whole image ({@link #hasIconArea()}).
     */
    public int getIconX()
    {
        checkIconArea();
        return iconX;
    }

    /**
     * Returns the top of the icon source rectangle.
     *
     * @return The top, in pixels of the image (rows downward), at least {@code 0}.
     * @throws IllegalStateException If the icon is the whole image ({@link #hasIconArea()}).
     */
    public int getIconY()
    {
        checkIconArea();
        return iconY;
    }

    /**
     * Returns the width of the icon source rectangle.
     *
     * @return The width, in pixels, at least {@code 1}.
     * @throws IllegalStateException If the icon is the whole image ({@link #hasIconArea()}).
     */
    public int getIconWidth()
    {
        checkIconArea();
        return iconWidth;
    }

    /**
     * Returns the height of the icon source rectangle.
     *
     * @return The height, in pixels, at least {@code 1}.
     * @throws IllegalStateException If the icon is the whole image ({@link #hasIconArea()}).
     */
    public int getIconHeight()
    {
        checkIconArea();
        return iconHeight;
    }

    /**
     * Returns the index of an attribute.
     *
     * @param attribute The attribute id.
     * @return The index in {@link #getAttributeIds()}, {@link #NONE} if the definition does not have it.
     * @throws IllegalArgumentException If the id is {@code null}.
     */
    int indexOf(String attribute)
    {
        if (attribute == null)
        {
            throw new IllegalArgumentException("Attribute id must not be null");
        }
        final int count = attributeIds.size();
        int found = NONE;
        for (int i = 0; i < count && found == NONE; i++)
        {
            if (attributeIds.get(i).equals(attribute))
            {
                found = i;
            }
        }
        return found;
    }

    /**
     * Returns the index of an attribute the definition must have.
     *
     * @param attribute The attribute id.
     * @return The index in {@link #getAttributeIds()}.
     * @throws IllegalArgumentException If the id is {@code null} or the definition does not have it.
     */
    int existing(String attribute)
    {
        final int index = indexOf(attribute);
        if (index == NONE)
        {
            throw new IllegalArgumentException(NO_ATTRIBUTE + attribute + OF_ITEM + id);
        }
        return index;
    }

    /**
     * Checks that the definition is a container.
     *
     * @throws IllegalStateException If it is not.
     */
    private void checkContainer()
    {
        if (!isContainer())
        {
            throw new IllegalStateException(ITEM + id + " is not a container");
        }
    }

    /**
     * Checks that the icon has a source rectangle.
     *
     * @throws IllegalStateException If it is the whole image.
     */
    private void checkIconArea()
    {
        if (!hasIconArea())
        {
            throw new IllegalStateException("Icon" + OF_ITEM + id + " is the whole image");
        }
    }
}
