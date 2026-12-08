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
package com.b3dgs.lionengine.render;

import java.util.Arrays;

/**
 * Line tables of the entries of a {@link CommandBuffer}: for each entry drawn through a {@link LineTable}, its table,
 * the width it is drawn on and what it shows beyond its source rectangle (ADR-0256, REQ-FLOOR-002).
 *
 * <p>
 * Each entry holds only the number of its slot, {@code 0} for an entry drawn as a quad, in an array of {@code int}: a
 * new entry and the read of an entry drawn as a quad cost what the other fields of an entry cost. The tables, few in
 * a frame, are held by slot and let go at each clear.
 * </p>
 */
final class CommandLines
{
    /** Initial number of tables held. */
    private static final int INITIAL = 4;

    /** Slot of each entry plus one, {@code 0} for an entry drawn as a quad. */
    private int[] slots = new int[0];
    /** Line tables by slot. */
    private LineTable[] tables = new LineTable[INITIAL];
    /** Widths in pixels by slot. */
    private int[] widths = new int[INITIAL];
    /** Wrap modes by slot. */
    private WrapMode[] wraps = new WrapMode[INITIAL];
    /** Number of slots taken since the last clear. */
    private int count;

    /**
     * Creates the storage.
     */
    CommandLines()
    {
        super();
    }

    /**
     * Allocates the slots of the entries for a capacity, keeping the entries.
     *
     * @param capacity The new capacity.
     */
    void allocate(int capacity)
    {
        slots = Arrays.copyOf(slots, capacity);
    }

    /**
     * Lets go of every table.
     */
    void clear()
    {
        Arrays.fill(tables, 0, count, null);
        count = 0;
    }

    /**
     * Makes a new entry one drawn as a quad.
     *
     * @param entry The entry.
     */
    void reset(int entry)
    {
        slots[entry] = 0;
    }

    /**
     * Gives a line table to an entry.
     *
     * @param entry The entry.
     * @param table The table, checked by the buffer.
     * @param width The width in pixels, checked by the buffer.
     * @param wrap The wrap mode, checked by the buffer.
     */
    void set(int entry, LineTable table, int width, WrapMode wrap)
    {
        if (slots[entry] == 0)
        {
            if (count == tables.length)
            {
                tables = Arrays.copyOf(tables, count * 2);
                widths = Arrays.copyOf(widths, count * 2);
                wraps = Arrays.copyOf(wraps, count * 2);
            }
            count++;
            slots[entry] = count;
        }
        final int slot = slots[entry] - 1;
        tables[slot] = table;
        widths[slot] = width;
        wraps[slot] = wrap;
    }

    /**
     * Reads the line table of an entry into a holder: for an entry drawn as a quad, no table, and nothing else is
     * written.
     *
     * @param entry The entry.
     * @param target The holder.
     */
    void read(int entry, RenderCommand target)
    {
        final int slot = slots[entry] - 1;
        if (slot < 0)
        {
            target.lineTable = null;
        }
        else
        {
            target.lineTable = tables[slot];
            target.lineWidth = widths[slot];
            target.lineWrap = wraps[slot];
        }
    }
}
