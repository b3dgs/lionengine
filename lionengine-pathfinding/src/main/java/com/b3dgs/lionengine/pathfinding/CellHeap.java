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
package com.b3dgs.lionengine.pathfinding;

/**
 * The open cells of a search over a grid, a binary heap of cell indices with the position of each cell in it, so that a
 * cell whose key decreased moves up in place (REQ-PATH-002, REQ-PATH-004, ADR-0278).
 *
 * <p>
 * Its owner gives the order of two cells and owns their keys; a cell taken out is marked closed. The slot of a cell is
 * meaningful only for a cell the owner reached in its current search. No allocation after construction.
 * </p>
 */
abstract class CellHeap
{
    /** The slot of a cell taken out of the heap. */
    static final int CLOSED = -1;

    /** The position of each open cell in the heap, {@link #CLOSED} once taken out. */
    private final int[] slots;
    /** The open cells. */
    private final int[] heap;
    /** The number of open cells. */
    private int count;

    /**
     * Creates the heap for a number of cells.
     *
     * @param size The number of cells, positive.
     */
    CellHeap(int size)
    {
        super();

        slots = new int[size];
        heap = new int[size];
    }

    /**
     * Tells whether a cell is taken out before another.
     *
     * @param a The first cell.
     * @param b The second cell.
     * @return {@code true} if the first cell comes first.
     */
    abstract boolean isBefore(int a, int b);

    /**
     * Removes every open cell.
     */
    final void clear()
    {
        count = 0;
    }

    /**
     * Returns the number of open cells.
     *
     * @return The number of open cells.
     */
    final int size()
    {
        return count;
    }

    /**
     * Tells whether a reached cell was taken out of the heap.
     *
     * @param cell The cell, reached in the current search.
     * @return {@code true} if the cell is closed.
     */
    final boolean isClosed(int cell)
    {
        return slots[cell] == CLOSED;
    }

    /**
     * Adds a cell.
     *
     * @param cell The cell, not in the heap.
     */
    final void push(int cell)
    {
        heap[count] = cell;
        slots[cell] = count;
        count++;
        up(count - 1);
    }

    /**
     * Removes the first cell and marks it closed.
     *
     * @return The first cell.
     */
    final int pop()
    {
        final int first = heap[0];
        count--;
        if (count > 0)
        {
            place(heap[count], 0);
            down(0);
        }
        slots[first] = CLOSED;
        return first;
    }

    /**
     * Moves a cell whose key decreased up the heap, or adds it again if it was closed.
     *
     * @param cell The cell.
     */
    final void improve(int cell)
    {
        if (slots[cell] == CLOSED)
        {
            push(cell);
        }
        else
        {
            up(slots[cell]);
        }
    }

    /**
     * Moves the cell of a slot up the heap until its parent comes before it.
     *
     * @param slot The slot.
     */
    private void up(int slot)
    {
        int child = slot;
        while (child > 0 && isBefore(heap[child], heap[(child - 1) / 2]))
        {
            final int parent = (child - 1) / 2;
            swap(child, parent);
            child = parent;
        }
    }

    /**
     * Moves the cell of a slot down the heap until it comes before its children.
     *
     * @param slot The slot.
     */
    private void down(int slot)
    {
        int parent = slot;
        int first = firstOf(parent);
        while (first != parent)
        {
            swap(parent, first);
            parent = first;
            first = firstOf(parent);
        }
    }

    /**
     * Returns the slot whose cell comes first among a slot and its children.
     *
     * @param slot The slot.
     * @return The slot coming first.
     */
    private int firstOf(int slot)
    {
        final int left = 2 * slot + 1;
        final int right = left + 1;
        int first = slot;
        if (left < count && isBefore(heap[left], heap[first]))
        {
            first = left;
        }
        if (right < count && isBefore(heap[right], heap[first]))
        {
            first = right;
        }
        return first;
    }

    /**
     * Swaps the cells of two slots.
     *
     * @param a The first slot.
     * @param b The second slot.
     */
    private void swap(int a, int b)
    {
        final int cell = heap[a];
        place(heap[b], a);
        place(cell, b);
    }

    /**
     * Puts a cell in a slot.
     *
     * @param cell The cell.
     * @param slot The slot.
     */
    private void place(int cell, int slot)
    {
        heap[slot] = cell;
        slots[cell] = slot;
    }
}
