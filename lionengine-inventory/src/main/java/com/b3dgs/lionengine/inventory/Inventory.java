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
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * A grid of cells holding items: placement, automatic add, stacks, sort and listeners (REQ-INV-002, REQ-INV-003,
 * REQ-INV-004, REQ-INV-005, REQ-INV-007, REQ-INV-010, ADR-0170).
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
 * count as free), {@link #remove(Item)} takes it out, and {@link #exchange(Item, int, int)} puts an item that is
 * nowhere in the place of the one that covers its cells, in one change. A refused placement or move (occupied cells,
 * cells outside the grid, an item placed elsewhere, in a slot of an {@link Equipment} or spent, a definition the filter
 * refuses) returns {@code false} and changes nothing.
 * {@link #add(Item)} pours a stackable count into the stacks of its definition that are not full, then places the
 * rest at the first free rectangle. {@link #merge(Item, Item)}, {@link #split(Item, int)},
 * {@link #count(ItemDefinition)} and {@link #take(ItemDefinition, int)} handle the stacks. Two items stack when they
 * share the same definition object and it is stackable. {@link #sort()} merges the stacks and repacks the items.
 * "Row-major order" is the order of the top-left cells, rows from the top, then columns from the left; the result of
 * every call depends only on the content.
 * </p>
 *
 * <p>
 * {@link InventoryListener}s added with {@link #addListener(InventoryListener)} are told of every item added, removed
 * or moved and of every count changed, synchronously, once the change call is complete.
 * </p>
 *
 * <p>
 * An inventory may carry an {@link ItemFilter}, checked by {@link #canPlace(Item, int, int)},
 * {@link #place(Item, int, int)}, {@link #exchange(Item, int, int)} and {@link #add(Item)}. The content of a container
 * item ({@link Item#getContent()})
 * is an inventory whose filter refuses every container item and the categories the container does not accept. A
 * {@code null} argument, a cell out of the grid given to {@link #getItemAt(int, int)}, or an item that is not in this
 * inventory given to {@link #move(Item, int, int)}, {@link #remove(Item)} or {@link #split(Item, int)} is an
 * {@link IllegalArgumentException}, and nothing is changed.
 * </p>
 *
 * <p>
 * Its content is saved with an {@link InventoryWriter} and restored with an {@link InventoryReader} (ADR-0477).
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
    /** Default order of the sort. */
    private static final Comparator<Item> DEFAULT_ORDER = Inventory::compareDefault;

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
     * Compares two items in the default order of the sort: height descending, then width descending, then category,
     * then definition id (both in the order of {@link String#compareTo(String)}), then count descending.
     *
     * @param first The first item.
     * @param second The second item.
     * @return A negative number if the first item comes first, {@code 0} if they tie, a positive number else.
     */
    private static int compareDefault(Item first, Item second)
    {
        final ItemDefinition a = first.getDefinition();
        final ItemDefinition b = second.getDefinition();
        int result = Integer.compare(b.getHeight(), a.getHeight());
        if (result == 0)
        {
            result = Integer.compare(b.getWidth(), a.getWidth());
        }
        if (result == 0)
        {
            result = a.getCategory().compareTo(b.getCategory());
        }
        if (result == 0)
        {
            result = a.getId().compareTo(b.getId());
        }
        if (result == 0)
        {
            result = Integer.compare(second.getCount(), first.getCount());
        }
        return result;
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
    /** Listeners and the events of the current change call. */
    private final InventoryEvents events = new InventoryEvents();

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
     * Tells whether the filter of the inventory accepts the items of a definition.
     *
     * <p>
     * The answer of the {@link ItemFilter} given at the creation, {@code true} for an inventory without a filter.
     * Only the filter is asked: the cells, the count and the origin of an item are not looked at, so a {@code true}
     * does not mean that a placement succeeds (see {@link #canPlace(Item, int, int)}). Changes nothing and allocates
     * nothing, so a screen may ask it to tell beforehand whether an item could be placed here (ADR-0180).
     * </p>
     *
     * @param definition The definition (never {@code null}).
     * @return {@code true} if the items of the definition are not refused by the filter.
     * @throws IllegalArgumentException If the definition is {@code null}.
     * @since 11.0.0
     */
    public boolean accepts(ItemDefinition definition)
    {
        checkDefinition(definition);
        return filter == null || filter.accepts(definition);
    }

    /**
     * Tells whether an item could be placed at a cell, without changing anything.
     *
     * <p>
     * For an item that is nowhere, the answer of {@link #place(Item, int, int)}; for an item of this inventory, the
     * answer of {@link #move(Item, int, int)}, its own cells counting as free; for an item of another inventory, an
     * item in a slot of an equipment or a spent item, {@code false}. Allocates nothing.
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
        return (item.getInventory() == this || item.isNowhere()) && isAccepted(item) && fits(item, column, row);
    }

    /**
     * Places an item that is nowhere at a cell.
     *
     * @param item The item (never {@code null}).
     * @param column The column of the top-left cell the item covers.
     * @param row The row of the top-left cell the item covers.
     * @return {@code true} if the item is placed, {@code false} if it is refused (an item already in an inventory, this
     *         one included, or in a slot, a spent item, cells outside the grid or occupied, a definition the filter
     *         refuses) and nothing changed.
     * @throws IllegalArgumentException If the item is {@code null}.
     */
    public boolean place(Item item, int column, int row)
    {
        checkItem(item);
        final boolean placed = item.isNowhere() && isAccepted(item) && fits(item, column, row);
        if (placed)
        {
            put(item, column, row);
            events.added(item);
            events.flush(this);
        }
        return placed;
    }

    /**
     * Moves an item of this inventory to another cell; its own cells count as free.
     *
     * @param item The item, in this inventory (never {@code null}).
     * @param column The column of the top-left cell the item covers.
     * @param row The row of the top-left cell the item covers.
     * @return {@code true} if the item is moved (or already there, which reports nothing to the listeners),
     *         {@code false} if the cells are outside the grid or taken by another item and nothing changed.
     * @throws IllegalArgumentException If the item is {@code null} or not in this inventory.
     */
    public boolean move(Item item, int column, int row)
    {
        checkHere(item);
        final boolean moved = fits(item, column, row);
        final int previousColumn = item.getColumn();
        final int previousRow = item.getRow();
        if (moved && (column != previousColumn || row != previousRow))
        {
            detach(item);
            put(item, column, row);
            events.moved(item, previousColumn, previousRow);
            events.flush(this);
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
        final int column = item.getColumn();
        final int row = item.getRow();
        detach(item);
        events.removed(item, column, row);
        events.flush(this);
    }

    /**
     * Places an item that is nowhere at a cell, taking out the one item its cells hold (REQ-INV-013, ADR-0467).
     *
     * <p>
     * One change: the listeners are told, once it is complete, of the item removed, then of the item added, so that a
     * listener that fills free cells finds the cells of the item placed taken. Stacks are not merged: use
     * {@link #merge(Item, Item)} for two stacks of the same definition.
     * </p>
     *
     * @param held The item (never {@code null}).
     * @param column The column of the top-left cell the item covers.
     * @param row The row of the top-left cell the item covers.
     * @return What the caller holds afterwards, as {@link Equipment#equip(String, Item)}: the item taken out, now
     *         nowhere, or {@code null} if the cells were free; the item given if it is refused (an item already in an
     *         inventory, this one included, or in a slot, a spent item, cells outside the grid or covered by two items
     *         or more, a definition the filter refuses) and nothing changed.
     * @throws IllegalArgumentException If the item is {@code null}.
     */
    public Item exchange(Item held, int column, int row)
    {
        checkItem(held);
        final Item kept;
        if (held.isNowhere() && isAccepted(held) && isExchangeable(held.getDefinition(), column, row))
        {
            kept = findOccupant(held.getDefinition(), column, row);
            replace(kept, held, column, row);
        }
        else
        {
            kept = held;
        }
        return kept;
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
     *         item staying nowhere. An item already in an inventory (this one included) or in a slot, or refused by the
     *         filter, keeps its whole count, which is returned, and nothing changes; a spent item returns {@code 0}.
     * @throws IllegalArgumentException If the item is {@code null}.
     */
    public int add(Item item)
    {
        checkItem(item);
        int left = item.getCount();
        if (item.isNowhere() && isAccepted(item))
        {
            left = pour(item.getDefinition(), left);
            item.setCount(left);
            if (left > 0 && placeFirstFree(item))
            {
                left = 0;
                events.added(item);
            }
            events.flush(this);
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
     *             is in another inventory or in a slot; nothing is changed.
     */
    public int merge(Item source, Item target)
    {
        checkItem(source);
        checkHere(target);
        final Inventory owner = source.getInventory();
        if (owner != this && !source.isNowhere())
        {
            throw new IllegalArgumentException("Source is in another inventory or in a slot");
        }
        int moved = 0;
        if (source != target && source.getDefinition() == target.getDefinition())
        {
            moved = pourInto(source, target);
            if (moved > 0 && owner == this)
            {
                reportPoured(source, source.getCount() + moved);
            }
            events.flush(this);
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
        final int previous = item.getCount();
        item.setCount(previous - count);
        events.countChanged(item, previous);
        events.flush(this);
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
            events.flush(this);
        }
        return taken;
    }

    /**
     * Sorts the inventory in the default order (REQ-INV-005, ADR-0170 decision 10).
     *
     * <p>
     * The same as {@link #sort(Comparator)} with the default order: height descending, then width descending, then
     * category, then definition id (both in the order of {@link String#compareTo(String)}), then count descending, a
     * tie keeping the previous row-major order.
     * </p>
     *
     * @return {@code true} if every item is placed in the new layout, {@code false} if one found no room and every
     *         item is back at its cell.
     */
    public boolean sort()
    {
        return sort(DEFAULT_ORDER);
    }

    /**
     * Sorts the inventory in a given order, all or nothing (REQ-INV-005, ADR-0170 decision 10).
     *
     * <p>
     * First the stacks of one definition are merged: walking the items in row-major order, each stack that is not
     * full is filled from the later stacks of its definition, and an emptied stack is removed and spent. Then the
     * items are ordered by the comparator, a tie keeping the previous row-major order, and each is placed in that
     * order at the first free rectangle, in row-major order, of the emptied grid. If one item finds no room, every
     * item goes back to the cell it had before the sort and the call returns {@code false}; the merge stays. The
     * filter is not checked again: every item was accepted when placed. The same content always gives the same
     * layout. Once it is complete, the sort tells its listeners of the stacks the merge changed or emptied, in the
     * row-major order before the sort, then of the items whose cell changed, in the order it placed them.
     * </p>
     *
     * @param comparator The order of the items (never {@code null}); it must not change the inventory. An exception
     *            it throws propagates once the merge is applied and reported, every item at its cell.
     * @return {@code true} if every item is placed in the new layout, {@code false} if one found no room and every
     *         item is back at its cell.
     * @throws IllegalArgumentException If the comparator is {@code null}, or does not respect the contract of
     *             {@link Comparator} (raised by the sort of the list, every item at its cell).
     */
    public boolean sort(Comparator<Item> comparator)
    {
        if (comparator == null)
        {
            throw new IllegalArgumentException("Comparator must not be null");
        }
        mergeStacks();
        final List<Item> order = new ArrayList<>(sorted);
        final boolean arranged;
        try
        {
            order.sort(comparator);
            arranged = arrange(order);
        }
        finally
        {
            events.flush(this);
        }
        return arranged;
    }

    /**
     * Registers a listener, called after the listeners registered before it (ADR-0155: several observers, a game and
     * an interface, may listen to one inventory).
     *
     * <p>
     * Allowed at any time, also from a listener during a dispatch: it then receives the events from the next one.
     * </p>
     *
     * @param listener The listener, not registered in this inventory yet.
     * @throws IllegalArgumentException If the listener is {@code null} or already registered in this inventory.
     */
    public void addListener(InventoryListener listener)
    {
        events.addListener(listener);
    }

    /**
     * Unregisters a listener.
     *
     * <p>
     * Allowed at any time, also from a listener during a dispatch: it then receives the rest of the current one, and
     * no event after it.
     * </p>
     *
     * @param listener A listener registered in this inventory.
     * @throws IllegalArgumentException If the listener is not registered in this inventory, {@code null} included.
     */
    public void removeListener(InventoryListener listener)
    {
        events.removeListener(listener);
    }

    /**
     * Takes every item of another inventory, each at its cell, as one change told to the listeners once it is complete
     * (ADR-0477).
     *
     * @param source The other inventory, of the same grid and without listener, emptied; this one is empty.
     */
    void adopt(Inventory source)
    {
        while (!source.sorted.isEmpty())
        {
            final Item item = source.sorted.get(0);
            final int column = item.getColumn();
            final int row = item.getRow();
            source.detach(item);
            put(item, column, row);
            events.added(item);
        }
        events.flush(this);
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
        return isInGrid(definition, column, row) && isOnlyOccupant(definition, column, row, item);
    }

    /**
     * Tells whether the cells of a definition are in the grid.
     *
     * @param definition The definition.
     * @param column The column of the top-left cell.
     * @param row The row of the top-left cell.
     * @return {@code true} if no cell is outside the grid.
     */
    private boolean isInGrid(ItemDefinition definition, int column, int row)
    {
        final boolean inside = column >= 0 && row >= 0;
        return inside && column <= columns - definition.getWidth() && row <= rows - definition.getHeight();
    }

    /**
     * Tells whether the cells of a definition are free or covered by one item only.
     *
     * @param definition The definition.
     * @param column The column of the top-left cell, the cells being in the grid.
     * @param row The row of the top-left cell.
     * @param item The only item that may cover them.
     * @return {@code true} if no other item covers one of them.
     */
    private boolean isOnlyOccupant(ItemDefinition definition, int column, int row, Item item)
    {
        final int width = definition.getWidth();
        final int height = definition.getHeight();
        boolean free = true;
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
     * Tells whether the cells of a definition are in the grid and covered by one item at most.
     *
     * @param definition The definition.
     * @param column The column of the top-left cell.
     * @param row The row of the top-left cell.
     * @return {@code true} if an item of the definition can take their place.
     */
    private boolean isExchangeable(ItemDefinition definition, int column, int row)
    {
        return isInGrid(definition, column, row)
               && isOnlyOccupant(definition, column, row, findOccupant(definition, column, row));
    }

    /**
     * Takes an item out, if any, and places another one, told to the listeners as one change.
     *
     * @param other The item taken out, {@code null} for none.
     * @param item The item placed, its cells free once the other one is out.
     * @param column The column of the top-left cell.
     * @param row The row of the top-left cell.
     */
    private void replace(Item other, Item item, int column, int row)
    {
        if (other != null)
        {
            final int otherColumn = other.getColumn();
            final int otherRow = other.getRow();
            detach(other);
            events.removed(other, otherColumn, otherRow);
        }
        put(item, column, row);
        events.added(item);
        events.flush(this);
    }

    /**
     * Finds an item covering the cells of a definition.
     *
     * @param definition The definition.
     * @param column The column of the top-left cell, the cells being in the grid.
     * @param row The row of the top-left cell.
     * @return The first item in row-major order of the cells, {@code null} if they are free.
     */
    private Item findOccupant(ItemDefinition definition, int column, int row)
    {
        final int size = definition.getWidth() * definition.getHeight();
        Item found = null;
        for (int i = 0; i < size && found == null; i++)
        {
            final int x = i % definition.getWidth();
            final int y = i / definition.getWidth();
            found = cells[(row + y) * columns + column + x];
        }
        return found;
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
                final int previous = stack.getCount();
                final int moved = Math.min(left, max - previous);
                if (moved > 0)
                {
                    stack.setCount(previous + moved);
                    events.countChanged(stack, previous);
                }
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
        final int previous = stack.getCount();
        final int rest = previous - part;
        stack.setCount(rest);
        final int next;
        if (rest == 0)
        {
            final int column = stack.getColumn();
            final int row = stack.getRow();
            detach(stack);
            events.removed(stack, column, row);
            next = index;
        }
        else
        {
            events.countChanged(stack, previous);
            next = index + 1;
        }
        return next;
    }

    /**
     * Pours as much of a stack as fits into another stack of the same definition, the target being in this inventory.
     * The target change is reported; the source is only changed.
     *
     * @param source The stack poured.
     * @param target The stack filled.
     * @return The count moved.
     */
    private int pourInto(Item source, Item target)
    {
        final int previous = target.getCount();
        final int moved = Math.min(source.getCount(), target.getDefinition().getMaxStack() - previous);
        if (moved > 0)
        {
            target.setCount(previous + moved);
            source.setCount(source.getCount() - moved);
            events.countChanged(target, previous);
        }
        return moved;
    }

    /**
     * Reports a stack of this inventory poured into another one: removed and spent when emptied, else its count
     * changed.
     *
     * @param source The stack poured, in this inventory.
     * @param previous Its count before.
     */
    private void reportPoured(Item source, int previous)
    {
        if (source.getCount() == 0)
        {
            final int column = source.getColumn();
            final int row = source.getRow();
            detach(source);
            events.removed(source, column, row);
        }
        else
        {
            events.countChanged(source, previous);
        }
    }

    /**
     * Merges the stacks of each definition: walking the items in row-major order, each stack that is not full is
     * filled from the later stacks of its definition; an emptied stack is removed. The changes are queued once the
     * merge is done, in the row-major order before it: a stack emptied as removed, another changed stack with its
     * count before the merge.
     */
    private void mergeStacks()
    {
        final int size = sorted.size();
        final Item[] before = sorted.toArray(new Item[size]);
        final int[] counts = new int[size];
        final int[] keys = new int[size];
        for (int i = 0; i < size; i++)
        {
            counts[i] = before[i].getCount();
            keys[i] = keyOf(before[i]);
        }
        for (int i = 0; i < sorted.size(); i++)
        {
            fillFromLater(i);
        }
        for (int i = 0; i < size; i++)
        {
            reportMerged(before[i], counts[i], keys[i]);
        }
    }

    /**
     * Fills a stack from the later stacks of its definition, in row-major order, removing the emptied ones without
     * reporting anything.
     *
     * @param index The index of the stack in the list of items.
     */
    private void fillFromLater(int index)
    {
        final Item target = sorted.get(index);
        final ItemDefinition definition = target.getDefinition();
        final int max = definition.getMaxStack();
        int later = index + 1;
        while (later < sorted.size() && target.getCount() < max)
        {
            final Item source = sorted.get(later);
            if (source.getDefinition() == definition)
            {
                final int moved = Math.min(source.getCount(), max - target.getCount());
                target.setCount(target.getCount() + moved);
                source.setCount(source.getCount() - moved);
            }
            if (source.getCount() == 0)
            {
                detach(source);
            }
            else
            {
                later++;
            }
        }
    }

    /**
     * Reports what the merge of a sort did to an item: removed when emptied, its count changed when it differs.
     *
     * @param item The item, as it was before the merge.
     * @param count Its count before the merge.
     * @param key Its row-major key before the merge.
     */
    private void reportMerged(Item item, int count, int key)
    {
        if (item.getCount() == 0)
        {
            events.removed(item, key % columns, key / columns);
        }
        else if (item.getCount() != count)
        {
            events.countChanged(item, count);
        }
    }

    /**
     * Places the items in an order at the first free rectangle of the emptied grid, or puts every item back at its cell
     * when one finds no room. The moves are queued, in the order of the placement.
     *
     * @param order The items of this inventory, in the order of the placement.
     * @return {@code true} if every item was placed, {@code false} if every item is back at its cell.
     */
    private boolean arrange(List<Item> order)
    {
        final int size = order.size();
        final int[] keys = new int[size];
        for (int i = 0; i < size; i++)
        {
            keys[i] = keyOf(order.get(i));
        }
        clear();
        int placed = 0;
        while (placed < size && placeFirstFree(order.get(placed)))
        {
            placed++;
        }
        final boolean arranged = placed == size;
        if (arranged)
        {
            reportMoves(order, keys);
        }
        else
        {
            restore(order, keys);
        }
        return arranged;
    }

    /**
     * Queues the moves of the items placed by a sort, in the order of the placement.
     *
     * @param order The items, in the order of the placement.
     * @param keys The row-major key of each item before the sort.
     */
    private void reportMoves(List<Item> order, int[] keys)
    {
        final int size = order.size();
        for (int i = 0; i < size; i++)
        {
            final Item item = order.get(i);
            final int key = keys[i];
            if (keyOf(item) != key)
            {
                events.moved(item, key % columns, key / columns);
            }
        }
    }

    /**
     * Puts every item back at the cell it had before a sort, on the emptied grid.
     *
     * @param order The items.
     * @param keys The row-major key of each item before the sort.
     */
    private void restore(List<Item> order, int[] keys)
    {
        clear();
        final int size = order.size();
        for (int i = 0; i < size; i++)
        {
            put(order.get(i), keys[i] % columns, keys[i] / columns);
        }
    }

    /**
     * Frees every cell and empties the list of items, leaving the place of each item as it was.
     */
    private void clear()
    {
        Arrays.fill(cells, null);
        sorted.clear();
    }
}
