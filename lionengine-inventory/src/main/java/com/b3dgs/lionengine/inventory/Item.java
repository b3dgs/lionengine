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

/**
 * One entry of an inventory: a definition, a count, the attribute values this entry overrides, and the content of a
 * container (REQ-INV-001, REQ-INV-004, REQ-INV-006, ADR-0170).
 *
 * <p>
 * The count is from {@code 1} to the maximum stack of the definition; only an {@link Inventory} changes it (add,
 * merge, split, take). An item is in at most one place: the cells of one inventory ({@link #getInventory()},
 * {@link #getColumn()}, {@link #getRow()}), one slot of an equipment ({@link #getEquipment()}, {@link #getSlot()}), or
 * nowhere (just created, picked up, unequipped or removed). An item whose whole
 * count went into other stacks ({@link Inventory#add(Item)}, {@link Inventory#merge(Item, Item)}) or was taken
 * ({@link Inventory#take(ItemDefinition, int)}) is spent: its count is {@code 0}, it is nowhere and every placement
 * refuses it.
 * </p>
 *
 * <p>
 * An item reads the attributes of its definition, and may override the value of one of them, a number or a text
 * (an item level, a durability). A stackable item overrides none, so that two stacks of one definition are always
 * interchangeable. Runtime thread only, or one thread at a time; the reads allocate nothing.
 * </p>
 *
 * <p>
 * An item of a container definition ({@link ItemDefinition#isContainer()}), a pocket, owns an inventory of its own,
 * created with it and reached with {@link #getContent()}: the container grid of the definition, whose filter refuses
 * every container definition (nesting stops at one level, which rules out a cycle) and, when the definition lists the
 * categories it accepts, every other category. The content belongs to the item: it moves with the item from cell to
 * cell, from inventory to inventory and into a slot, and a sort of the inventory holding the item leaves it as it is.
 * </p>
 *
 * @since 11.0.0
 */
public final class Item
{
    /**
     * Tells whether a definition may enter the content of a container: it is not a container, and its category is one
     * the container accepts when the container lists them.
     *
     * @param accepts The categories the container accepts, {@code null} for every category.
     * @param definition The definition of the item to place.
     * @return {@code true} if the content accepts the definition.
     */
    private static boolean isContentAccepted(List<String> accepts, ItemDefinition definition)
    {
        return !definition.isContainer() && (accepts == null || accepts.contains(definition.getCategory()));
    }

    /** Message of a place asked of an item in no inventory. */
    private static final String NO_INVENTORY = "Item is in no inventory";
    /** Start of a message about an attribute. */
    private static final String ATTRIBUTE = "Attribute ";

    /** Definition. */
    private final ItemDefinition definition;
    /** Content of a container, {@code null} if the definition is not a container. */
    private final Inventory content;
    /** Count, {@code 0} once spent. */
    private int count;
    /** Inventory holding the item, {@code null} if none. */
    private Inventory inventory;
    /** Column of the top-left cell in its inventory. */
    private int column;
    /** Row of the top-left cell in its inventory. */
    private int row;
    /** Equipment holding the item, {@code null} if none. */
    private Equipment equipment;
    /** Name of the slot holding the item, {@code null} if none. */
    private String slot;
    /** Attributes the item overrides, by index of the definition; {@code null} until the first override. */
    private boolean[] overridden;
    /** Number of each overridden attribute; unused for a text. */
    private double[] numbers;
    /** Text of each overridden attribute, {@code null} for a number. */
    private String[] texts;

    /**
     * Creates an item of count {@code 1}, nowhere, with an empty content if the definition is a container.
     *
     * @param definition The definition (never {@code null}).
     * @throws IllegalArgumentException If the definition is {@code null}.
     */
    public Item(ItemDefinition definition)
    {
        this(definition, 1);
    }

    /**
     * Creates an item, nowhere, with an empty content if the definition is a container.
     *
     * @param definition The definition (never {@code null}).
     * @param count The count, from {@code 1} to the maximum stack of the definition.
     * @throws IllegalArgumentException If the definition is {@code null} or the count is out of its range.
     */
    public Item(ItemDefinition definition, int count)
    {
        super();

        if (definition == null)
        {
            throw new IllegalArgumentException("Definition must not be null");
        }
        if (count < 1 || count > definition.getMaxStack())
        {
            throw new IllegalArgumentException("Count of item " + definition.getId() + " outside [1, "
                                               + definition.getMaxStack() + "]: " + count);
        }
        this.definition = definition;
        this.count = count;
        if (definition.isContainer())
        {
            final List<String> accepts = definition.getContainerAccepts();
            content = new Inventory(definition.getContainerColumns(),
                                    definition.getContainerRows(),
                                    candidate -> isContentAccepted(accepts, candidate));
        }
        else
        {
            content = null;
        }
    }

    /**
     * Returns the definition.
     *
     * @return The definition (never {@code null}).
     */
    public ItemDefinition getDefinition()
    {
        return definition;
    }

    /**
     * Returns the count.
     *
     * @return The count, from {@code 1} to the maximum stack of the definition; {@code 0} once the item is spent.
     */
    public int getCount()
    {
        return count;
    }

    /**
     * Tells whether the item is on the cells of an inventory.
     *
     * @return {@code true} if it is in an inventory.
     */
    public boolean hasInventory()
    {
        return inventory != null;
    }

    /**
     * Returns the inventory holding the item.
     *
     * @return The inventory, {@code null} if the item is in none ({@link #hasInventory()}).
     */
    public Inventory getInventory()
    {
        return inventory;
    }

    /**
     * Returns the column of the top-left cell of the item in its inventory.
     *
     * @return The column, from {@code 0} on the left.
     * @throws IllegalStateException If the item is in no inventory ({@link #hasInventory()}).
     */
    public int getColumn()
    {
        if (inventory == null)
        {
            throw new IllegalStateException(NO_INVENTORY);
        }
        return column;
    }

    /**
     * Returns the row of the top-left cell of the item in its inventory.
     *
     * @return The row, from {@code 0} at the top, rows downward.
     * @throws IllegalStateException If the item is in no inventory ({@link #hasInventory()}).
     */
    public int getRow()
    {
        if (inventory == null)
        {
            throw new IllegalStateException(NO_INVENTORY);
        }
        return row;
    }

    /**
     * Returns the content of a container item: the inventory it owns, created with it.
     *
     * <p>
     * Its grid is the container grid of the definition; it refuses every container item, and every category the
     * definition does not accept when it lists them ({@link ItemDefinition#getContainerAccepts()}). It is the same
     * inventory for the whole life of the item, wherever the item is.
     * </p>
     *
     * @return The content, {@code null} if the definition is not a container ({@link ItemDefinition#isContainer()}).
     */
    public Inventory getContent()
    {
        return content;
    }

    /**
     * Tells whether the item is in a slot of an equipment.
     *
     * @return {@code true} if it is in a slot.
     */
    public boolean hasEquipment()
    {
        return equipment != null;
    }

    /**
     * Returns the equipment holding the item in one of its slots.
     *
     * @return The equipment, {@code null} if the item is in no slot ({@link #hasEquipment()}).
     */
    public Equipment getEquipment()
    {
        return equipment;
    }

    /**
     * Returns the name of the slot holding the item.
     *
     * @return The name of the slot, {@code null} if the item is in no slot ({@link #hasEquipment()}).
     */
    public String getSlot()
    {
        return slot;
    }

    /**
     * Overrides an attribute of the definition with a number.
     *
     * @param attribute The id of an attribute of the definition (never {@code null}).
     * @param value The number, read in place of the definition's value.
     * @throws IllegalArgumentException If the id is {@code null} or the definition has no such attribute.
     * @throws IllegalStateException If the item is stackable; nothing is changed.
     */
    public void setAttribute(String attribute, double value)
    {
        final int index = overridable(attribute);
        overridden[index] = true;
        numbers[index] = value;
        texts[index] = null;
    }

    /**
     * Overrides an attribute of the definition with a text.
     *
     * @param attribute The id of an attribute of the definition (never {@code null}).
     * @param text The text, read in place of the definition's value (never {@code null}, may be empty).
     * @throws IllegalArgumentException If the id or the text is {@code null}, or the definition has no such
     *             attribute.
     * @throws IllegalStateException If the item is stackable; nothing is changed.
     */
    public void setAttribute(String attribute, String text)
    {
        if (text == null)
        {
            throw new IllegalArgumentException("Text of attribute " + attribute + " is null");
        }
        final int index = overridable(attribute);
        overridden[index] = true;
        texts[index] = text;
    }

    /**
     * Tells whether the item overrides an attribute of its definition.
     *
     * @param attribute The attribute id (never {@code null}).
     * @return {@code true} if the item gives its own value to the attribute.
     * @throws IllegalArgumentException If the id is {@code null} or the definition has no such attribute.
     */
    public boolean isOverridden(String attribute)
    {
        final int index = definition.existing(attribute);
        return overridden != null && overridden[index];
    }

    /**
     * Tells whether the item has an attribute: whether its definition has it.
     *
     * @param attribute The attribute id (never {@code null}).
     * @return {@code true} if the attribute has a value.
     * @throws IllegalArgumentException If the id is {@code null}.
     */
    public boolean hasAttribute(String attribute)
    {
        return definition.hasAttribute(attribute);
    }

    /**
     * Tells whether the value of an attribute is a number: the item's value if it overrides it, else the
     * definition's.
     *
     * @param attribute The attribute id (never {@code null}).
     * @return {@code true} if the value is a number, {@code false} if it is a text.
     * @throws IllegalArgumentException If the id is {@code null} or the definition has no such attribute.
     */
    public boolean isNumber(String attribute)
    {
        final int index = definition.existing(attribute);
        final boolean number;
        if (overridden != null && overridden[index])
        {
            number = texts[index] == null;
        }
        else
        {
            number = definition.isNumber(attribute);
        }
        return number;
    }

    /**
     * Returns the number of an attribute: the item's value if it overrides it, else the definition's.
     *
     * @param attribute The attribute id (never {@code null}).
     * @return The number.
     * @throws IllegalArgumentException If the id is {@code null}, the definition has no such attribute, or the value
     *             is a text.
     */
    public double getNumber(String attribute)
    {
        final int index = definition.existing(attribute);
        final double number;
        if (overridden != null && overridden[index])
        {
            if (texts[index] != null)
            {
                throw new IllegalArgumentException(ATTRIBUTE + attribute + " of the item is a text");
            }
            number = numbers[index];
        }
        else
        {
            number = definition.getNumber(attribute);
        }
        return number;
    }

    /**
     * Returns the text of an attribute: the item's value if it overrides it, else the definition's.
     *
     * @param attribute The attribute id (never {@code null}).
     * @return The text (never {@code null}, may be empty).
     * @throws IllegalArgumentException If the id is {@code null}, the definition has no such attribute, or the value
     *             is a number.
     */
    public String getText(String attribute)
    {
        final int index = definition.existing(attribute);
        final String text;
        if (overridden != null && overridden[index])
        {
            text = texts[index];
            if (text == null)
            {
                throw new IllegalArgumentException(ATTRIBUTE + attribute + " of the item is a number");
            }
        }
        else
        {
            text = definition.getText(attribute);
        }
        return text;
    }

    /**
     * Sets the count.
     *
     * @param count The count, from {@code 0} (spent) to the maximum stack.
     */
    void setCount(int count)
    {
        this.count = count;
    }

    /**
     * Puts the item on the cells of an inventory, or nowhere.
     *
     * @param inventory The inventory, {@code null} for nowhere.
     * @param column The column of the top-left cell.
     * @param row The row of the top-left cell.
     */
    void setPlace(Inventory inventory, int column, int row)
    {
        this.inventory = inventory;
        this.column = column;
        this.row = row;
    }

    /**
     * Tells whether the item is nowhere: in no inventory and no slot.
     *
     * @return {@code true} if the item is nowhere.
     */
    boolean isNowhere()
    {
        return inventory == null && equipment == null;
    }

    /**
     * Puts the item in a slot of an equipment, or nowhere.
     *
     * @param equipment The equipment, {@code null} for nowhere.
     * @param slot The name of the slot, {@code null} for nowhere.
     */
    void setSlot(Equipment equipment, String slot)
    {
        this.equipment = equipment;
        this.slot = slot;
    }

    /**
     * Returns the index of an attribute the item may override, and allocates the overrides.
     *
     * @param attribute The attribute id.
     * @return The index of the attribute in its definition.
     * @throws IllegalArgumentException If the id is {@code null} or the definition has no such attribute.
     * @throws IllegalStateException If the item is stackable.
     */
    private int overridable(String attribute)
    {
        return prepareOverride(definition.existing(attribute));
    }

    /**
     * Checks that the item may override an attribute, and allocates the overrides.
     *
     * @param index The index of an attribute of the definition.
     * @return The index given.
     * @throws IllegalStateException If the item is stackable.
     */
    private int prepareOverride(int index)
    {
        if (definition.isStackable())
        {
            throw new IllegalStateException("Stackable item " + definition.getId() + " overrides no attribute");
        }
        if (overridden == null)
        {
            final int size = definition.getAttributeIds().size();
            overridden = new boolean[size];
            numbers = new double[size];
            texts = new String[size];
        }
        return index;
    }
}
