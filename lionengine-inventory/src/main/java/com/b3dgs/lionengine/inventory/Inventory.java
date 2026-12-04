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
 * A grid of cells holding items: placement, automatic add and stacks (REQ-INV-002, REQ-INV-003, REQ-INV-004,
 * REQ-INV-010, ADR-0170).
 *
 * <p>
 * The grid has {@link #getColumns()} by {@link #getRows()} cells, each at least {@code 1} and at most
 * {@value #MAX_CELLS} cells in all, fixed for its life. The cell {@code (0, 0)} is the top-left one, columns grow to
 * the right and rows downward, like the pixels of the screen. An item at {@code (column, row)} covers the width by
 * the height of its definition in cells from that cell; two items never share a cell, no item crosses an edge, and
 * items are not rotated.
 * </p>
 *
 * <p>
 * {@link #canPlace(Item, int, int)} answers without changing anything; {@link #place(Item, int, int)} puts an item
 * that is nowhere at a cell, {@link #move(Item, int, int)} changes the cell of an item of this inventory (its own cells
 * count as free), {@link #remove(Item)} takes it out. A refused placement or move (occupied cells, cells outside the
 * grid, an item placed elsewhere or spent, a definition the filter refuses) returns {@code false} and changes nothing.
 * {@link #add(Item)} pours a stackable count into the stacks of its definition that are not full, then places the
 * rest at the first free rectangle. {@link #merge(Item, Item)}, {@link #split(Item, int)},
 * {@link #count(ItemDefinition)} and {@link #take(ItemDefinition, int)} handle the stacks. Two items stack when they
 * share the same definition object and it is stackable. "Row-major order" is the order of the top-left cells, rows
 * from the top, then columns from the left; the result of every call depends only on the content.
 * </p>
 *
 * <p>
 * An inventory may carry an {@link ItemFilter}, checked by {@link #canPlace(Item, int, int)},
 * {@link #place(Item, int, int)} and {@link #add(Item)}. A {@code null} argument, a cell out of the grid given to
 * {@link #getItemAt(int, int)}, or an item that is not in this inventory given to {@link #move(Item, int, int)},
 * {@link #remove(Item)} or {@link #split(Item, int)} is an {@link IllegalArgumentException}, and nothing is changed.
 * </p>
 *
 * <p>
 * Plain data owned by the game, used on one thread at a time (the runtime thread in a game). The queries
 * ({@link #canPlace(Item, int, int)}, {@link #getItemAt(int, int)}, {@link #count(ItemDefinition)}, walking
 * {@link #getItems()}) allocate nothing; the changes may allocate.
 * </p>
 *
 * @since 11.0.0
 */
public final class Inventory
{
    /** Largest number of cells of a grid. */
    public static final int MAX_CELLS = 4096;

    /** Value of a coordinate with no cell. */
    private static final int NONE = -1;
    /** Message of an item that is not in this inventory. */
    private static final String NOT_HERE = "Item is not in this inventory";
    /** Separator of the two values of a message. */
    private static final String BY = " by ";

    /**
     * Checks the size of a grid.
     *
     * @param columns The number of columns.
     * @param rows The number of rows.
     * @throws IllegalArgumentException If a size is below {@code 1} or the grid has more than {@link #MAX_CELLS}
     *             cells.
     */
    static void checkSize(int columns, int rows)
    {
        if (columns < 1 || rows < 1 || (long) columns * rows > MAX_CELLS)
        {
            throw new IllegalArgumentException("Grid size not valid: " + columns + BY + rows);
        }
    }

    /**
     * Checks that an item is given.
     *
     * @param item The item.
     * @throws IllegalArgumentException If the item is {@code null}.
     */
    private static void checkItem(Item item)
    {
        if (item == null)
        {
            throw new IllegalArgumentException("Item must not be null");
        }
    }

    /**
     * Checks that a definition is given.
     *
     * @param definition The definition.
     * @throws IllegalArgumentException If the definition is {@code null}.
     */
    private static void checkDefinition(ItemDefinition definition)
    {
        if (definition == null)
        {
            throw new IllegalArgumentException("Definition must not be null");
        }
    }

    /** Number of columns. */
    private final int columns;
    /** Number of rows. */
    private final int rows;
    /** Filter of the definitions, {@code null} to accept every definition. */
    private final ItemFilter filter;
    /** Item covering each cell, {@code null} if free, in {@code row * columns + column} order. */
    private final Item[] cells;
    /** Items, in row-major order of their top-left cells. */
    private final List<Item> sorted = new ArrayList<>();
    /** Unmodifiable view of the items. */
    private final List<Item> items = Collections.unmodifiableList(sorted);

    /**
     * Creates an empty inventory that accepts every definition.
     *
     * @param columns The number of columns, at least {@code 1}.
     * @param rows The number of rows, at least {@code 1}.
     * @throws IllegalArgumentException If a size is below {@code 1} or the grid has more than {@value #MAX_CELLS}
     *             cells.
     */
    public Inventory(int columns, int rows)
    {
        super();

        checkSize(columns, rows);
        this.columns = columns;
        this.rows = rows;
        filter = null;
        cells = new Item[columns * rows];
    }

    /**
     * Creates an empty inventory that accepts the definitions of a filter.
     *
     * @param columns The number of columns, at least {@code 1}.
     * @param rows The number of rows, at least {@code 1}.
     * @param filter The filter of the definitions, checked by every placement (never {@code null}).
     * @throws IllegalArgumentException If a size is below {@code 1}, the grid has more than {@value #MAX_CELLS} cells,
     *             or the filter is {@code null}.
     */
    public Inventory(int columns, int rows, ItemFilter filter)
    {
        super();

        checkSize(columns, rows);
        if (filter == null)
        {
            throw new IllegalArgumentException("Filter must not be null");
        }
        this.columns = columns;
        this.rows = rows;
        this.filter = filter;
        cells = new Item[columns * rows];
    }

    /**
     * Returns the number of columns.
     *
     * @return The columns, at least {@code 1}.
     */
    public int getColumns()
    {
        return columns;
    }

    /**
     * Returns the number of rows.
     *
     * @return The rows, at least {@code 1}.
     */
    public int getRows()
    {
        return rows;
    }

    /**
     * Returns the items of the inventory.
     *
     * @return A live unmodifiable view of the items, in row-major order of their top-left cells (never {@code null}).
     *         Walk it with an index to allocate nothing; it must not be walked while the inventory changes.
     */
    public List<Item> getItems()
    {
        return items;
    }

    /**
     * Returns the item covering a cell.
     *
     * @param column The column, from {@code 0} on the left.
     * @param row The row, from {@code 0} at the top.
     * @return The item covering the cell, {@code null} if the cell is free.
     * @throws IllegalArgumentException If the cell is out of the grid.
     */
    public Item getItemAt(int column, int row)
    {
        if (column < 0 || column >= columns || row < 0 || row >= rows)
        {
            throw new IllegalArgumentException("Cell out of the grid: " + column + ", " + row);
        }
        return cells[row * columns + column];
    }

    /**
     * Tells whether an item could be placed at a cell, without changing anything.
     *
     * <p>
     * For an item that is nowhere, the answer of {@link #place(Item, int, int)}; for an item of this inventory, the
     * answer of {@link #move(Item, int, int)}, its own cells counting as free; for an item of another inventory or a
     * spent item, {@code false}. Allocates nothing.
     * </p>
     *
     * @param item The item (never {@code null}).
     * @param column The column of the top-left cell the item would cover.
     * @param row The row of the top-left cell the item would cover.
     * @return {@code true} if its cells are in the grid and free, and the filter accepts its definition.
     * @throws IllegalArgumentException If the item is {@code null}.
     */
    public boolean canPlace(Item item, int column, int row)
    {
        checkItem(item);
        final Inventory owner = item.getInventory();
        return (owner == null || owner == this) && isAccepted(item) && fits(item, column, row);
    }

    /**
     * Places an item that is nowhere at a cell.
     *
     * @param item The item (never {@code null}).
     * @param column The column of the top-left cell the item covers.
     * @param row The row of the top-left cell the item covers.
     * @return {@code true} if the item is placed, {@code false} if it is refused (an item already in an inventory, this
     *         one included, a spent item, cells outside the grid or occupied, a definition the filter refuses) and
     *         nothing changed.
     * @throws IllegalArgumentException If the item is {@code null}.
     */
    public boolean place(Item item, int column, int row)
    {
        checkItem(item);
        final boolean placed = item.getInventory() == null && isAccepted(item) && fits(item, column, row);
        if (placed)
        {
            put(item, column, row);
        }
        return placed;
    }

    /**
     * Moves an item of this inventory to another cell; its own cells count as free.
     *
     * @param item The item, in this inventory (never {@code null}).
     * @param column The column of the top-left cell the item covers.
     * @param row The row of the top-left cell the item covers.
     * @return {@code true} if the item is moved (or already there), {@code false} if the cells are outside the grid or
     *         taken by another item and nothing changed.
     * @throws IllegalArgumentException If the item is {@code null} or not in this inventory.
     */
    public boolean move(Item item, int column, int row)
    {
        checkHere(item);
        final boolean moved = fits(item, column, row);
        if (moved)
        {
            detach(item);
            put(item, column, row);
        }
        return moved;
    }

    /**
     * Removes an item of this inventory: it is nowhere afterwards.
     *
     * @param item The item, in this inventory (never {@code null}).
     * @throws IllegalArgumentException If the item is {@code null} or not in this inventory; nothing is changed.
     */
    public void remove(Item item)
    {
        checkHere(item);
        detach(item);
    }

    /**
     * Adds an item that is nowhere, without a cell (REQ-INV-003).
     *
     * <p>
     * The count of the item is first poured into the stacks of its definition that are not full, in row-major order;
     * what is left stays with the item, which is then placed at the first free rectangle in row-major order. An item
     * whose whole count was poured is spent (count {@code 0}). The container items of the inventory are never looked
     * into.
     * </p>
     *
     * @param item The item (never {@code null}).
     * @return The count that found no room: {@code 0} when everything is stored, else the count the item keeps, the
     *         item staying nowhere. An item already in an inventory (this one included) or refused by the filter keeps
     *         its whole count, which is returned, and nothing changes; a spent item returns {@code 0}.
     * @throws IllegalArgumentException If the item is {@code null}.
     */
    public int add(Item item)
    {
        checkItem(item);
        int left = item.getCount();
        if (item.getInventory() == null && isAccepted(item))
        {
            left = pour(item.getDefinition(), left);
            item.setCount(left);
            if (left > 0 && placeFirstFree(item))
            {
                left = 0;
            }
        }
        return left;
    }

    /**
     * Pours as much of a stack as fits into another stack of the same definition (REQ-INV-004).
     *
     * @param source The stack poured, in this inventory or nowhere (never {@code null}); removed and spent when
     *            emptied.
     * @param target The stack filled, in this inventory (never {@code null}).
     * @return The count moved, from {@code 0} to the count of the source: {@code 0} when the two items are the same,
     *         have different definitions, or the target is full.
     * @throws IllegalArgumentException If an item is {@code null}, the target is not in this inventory, or the source
     *             is in another inventory; nothing is changed.
     */
    public int merge(Item source, Item target)
    {
        checkItem(source);
        checkHere(target);
        final Inventory owner = source.getInventory();
        if (owner != null && owner != this)
        {
            throw new IllegalArgumentException("Source is in another inventory");
        }
        int moved = 0;
        if (source != target && source.getDefinition() == target.getDefinition())
        {
            moved = Math.min(source.getCount(), target.getDefinition().getMaxStack() - target.getCount());
            target.setCount(target.getCount() + moved);
            source.setCount(source.getCount() - moved);
            if (source.getCount() == 0 && owner == this)
            {
                detach(source);
            }
        }
        return moved;
    }

    /**
     * Takes a part of a stack of this inventory out as a new item (REQ-INV-004).
     *
     * @param item The stack, in this inventory (never {@code null}); it keeps its cells and the rest of its count.
     * @param count The count taken, from {@code 1} to the count of the stack minus {@code 1}.
     * @return The new item of that count and of the same definition, nowhere.
     * @throws IllegalArgumentException If the item is {@code null} or not in this inventory, or the count is out of
     *             its range; nothing is changed.
     */
    public Item split(Item item, int count)
    {
        checkHere(item);
        if (count < 1 || count >= item.getCount())
        {
            throw new IllegalArgumentException("Split count outside [1, " + (item.getCount() - 1) + "]: " + count);
        }
        item.setCount(item.getCount() - count);
        return new Item(item.getDefinition(), count);
    }

    /**
     * Returns the total count of a definition in the inventory, the content of its container items excepted.
     * Allocates nothing.
     *
     * @param definition The definition (never {@code null}).
     * @return The sum of the counts of its items, {@code 0} if none; {@link Integer#MAX_VALUE} if the sum is larger.
     * @throws IllegalArgumentException If the definition is {@code null}.
     */
    public int count(ItemDefinition definition)
    {
        checkDefinition(definition);
        long total = 0L;
        final int size = sorted.size();
        for (int i = 0; i < size; i++)
        {
            final Item item = sorted.get(i);
            if (item.getDefinition() == definition)
            {
                total += item.getCount();
            }
        }
        return (int) Math.min(total, Integer.MAX_VALUE);
    }

    /**
     * Takes a count of a definition out of the inventory, from its stacks in row-major order, all or nothing
     * (REQ-INV-004): for ammunition and consumables. An emptied stack is removed and spent.
     *
     * @param definition The definition (never {@code null}).
     * @param count The count taken, at least {@code 1}.
     * @return {@code true} if the count was taken, {@code false} if the inventory holds less and nothing changed.
     * @throws IllegalArgumentException If the definition is {@code null} or the count is below {@code 1}.
     */
    public boolean take(ItemDefinition definition, int count)
    {
        checkDefinition(definition);
        if (count < 1)
        {
            throw new IllegalArgumentException("Count taken below 1: " + count);
        }
        final boolean taken = count(definition) >= count;
        if (taken)
        {
            takeFromStacks(definition, count);
        }
        return taken;
    }

    /**
     * Checks that an item is in this inventory.
     *
     * @param item The item.
     * @throws IllegalArgumentException If the item is {@code null} or not in this inventory.
     */
    private void checkHere(Item item)
    {
        checkItem(item);
        if (item.getInventory() != this)
        {
            throw new IllegalArgumentException(NOT_HERE);
        }
    }

    /**
     * Tells whether an item may be placed: not spent, and its definition accepted by the filter.
     *
     * @param item The item.
     * @return {@code true} if the item may be placed.
     */
    private boolean isAccepted(Item item)
    {
        return item.getCount() > 0 && (filter == null || filter.accepts(item.getDefinition()));
    }

    /**
     * Tells whether the cells an item would cover are in the grid and free, or covered by the item itself.
     *
     * @param item The item.
     * @param column The column of the top-left cell.
     * @param row The row of the top-left cell.
     * @return {@code true} if the item fits there.
     */
    private boolean fits(Item item, int column, int row)
    {
        final ItemDefinition definition = item.getDefinition();
        final int width = definition.getWidth();
        final int height = definition.getHeight();
        boolean free = column >= 0 && row >= 0 && column <= columns - width && row <= rows - height;
        for (int y = 0; free && y < height; y++)
        {
            final int start = (row + y) * columns + column;
            for (int x = 0; free && x < width; x++)
            {
                final Item occupant = cells[start + x];
                free = occupant == null || occupant == item;
            }
        }
        return free;
    }

    /**
     * Puts an item on its cells and in the list of items, in row-major order.
     *
     * @param item The item, nowhere, fitting at the cell.
     * @param column The column of the top-left cell.
     * @param row The row of the top-left cell.
     */
    private void put(Item item, int column, int row)
    {
        fill(item.getDefinition(), column, row, item);
        item.setPlace(this, column, row);
        final int key = row * columns + column;
        int index = sorted.size();
        while (index > 0 && keyOf(sorted.get(index - 1)) > key)
        {
            index--;
        }
        sorted.add(index, item);
    }

    /**
     * Takes an item of this inventory off its cells and out of the list of items: it is nowhere afterwards.
     *
     * @param item The item, in this inventory.
     */
    private void detach(Item item)
    {
        fill(item.getDefinition(), item.getColumn(), item.getRow(), null);
        int index = sorted.size() - 1;
        while (sorted.get(index) != item)
        {
            index--;
        }
        sorted.remove(index);
        item.setPlace(null, NONE, NONE);
    }

    /**
     * Sets the item of the cells of a rectangle.
     *
     * @param definition The definition giving the size of the rectangle.
     * @param column The column of the top-left cell.
     * @param row The row of the top-left cell.
     * @param item The item covering the cells, {@code null} to free them.
     */
    private void fill(ItemDefinition definition, int column, int row, Item item)
    {
        final int width = definition.getWidth();
        final int height = definition.getHeight();
        for (int y = 0; y < height; y++)
        {
            final int start = (row + y) * columns + column;
            for (int x = 0; x < width; x++)
            {
                cells[start + x] = item;
            }
        }
    }

    /**
     * Returns the row-major key of the top-left cell of an item of this inventory.
     *
     * @param item The item.
     * @return The key, {@code row * columns + column}.
     */
    private int keyOf(Item item)
    {
        return item.getRow() * columns + item.getColumn();
    }

    /**
     * Pours a count into the stacks of a definition that are not full, in row-major order.
     *
     * @param definition The definition.
     * @param count The count poured.
     * @return The count left.
     */
    private int pour(ItemDefinition definition, int count)
    {
        final int max = definition.getMaxStack();
        int left = count;
        final int size = sorted.size();
        for (int i = 0; i < size && left > 0; i++)
        {
            final Item stack = sorted.get(i);
            if (stack.getDefinition() == definition)
            {
                final int moved = Math.min(left, max - stack.getCount());
                stack.setCount(stack.getCount() + moved);
                left -= moved;
            }
        }
        return left;
    }

    /**
     * Places an item that is nowhere at the first free rectangle, in row-major order.
     *
     * @param item The item.
     * @return {@code true} if it was placed, {@code false} if no rectangle is free.
     */
    private boolean placeFirstFree(Item item)
    {
        final ItemDefinition definition = item.getDefinition();
        final int lastColumn = columns - definition.getWidth();
        final int lastRow = rows - definition.getHeight();
        boolean placed = false;
        for (int row = 0; !placed && row <= lastRow; row++)
        {
            for (int column = 0; !placed && column <= lastColumn; column++)
            {
                placed = fits(item, column, row);
                if (placed)
                {
                    put(item, column, row);
                }
            }
        }
        return placed;
    }

    /**
     * Takes a count of a definition from its stacks in row-major order.
     *
     * @param definition The definition.
     * @param count The count taken, at most the count of the definition in the inventory.
     */
    private void takeFromStacks(ItemDefinition definition, int count)
    {
        int left = count;
        int index = 0;
        while (left > 0)
        {
            final Item item = sorted.get(index);
            if (item.getDefinition() == definition)
            {
                final int part = Math.min(left, item.getCount());
                left -= part;
                index = takeFrom(index, item, part);
            }
            else
            {
                index++;
            }
        }
    }

    /**
     * Takes a part of the count of a stack, removing the stack when it is emptied.
     *
     * @param index The index of the stack in the list of items.
     * @param stack The stack.
     * @param part The count taken, at most the count of the stack.
     * @return The index of the next item to look at.
     */
    private int takeFrom(int index, Item stack, int part)
    {
        final int rest = stack.getCount() - part;
        stack.setCount(rest);
        final int next;
        if (rest == 0)
        {
            detach(stack);
            next = index;
        }
        else
        {
            next = index + 1;
        }
        return next;
    }
}
