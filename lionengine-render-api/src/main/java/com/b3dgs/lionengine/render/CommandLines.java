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
 */
final class CommandLines
{
    /** Line tables by entry, {@code null} for an entry drawn as a quad. */
    private LineTable[] tables = new LineTable[0];
    /** Widths in pixels by entry. */
    private int[] widths = new int[0];
    /** Wrap modes by entry. */
    private WrapMode[] wraps = new WrapMode[0];

    /**
     * Creates the storage.
     */
    CommandLines()
    {
        super();
    }

    /**
     * Allocates the arrays for a capacity, keeping the entries.
     *
     * @param capacity The new capacity.
     */
    void allocate(int capacity)
    {
        tables = Arrays.copyOf(tables, capacity);
        widths = Arrays.copyOf(widths, capacity);
        wraps = Arrays.copyOf(wraps, capacity);
    }

    /**
     * Makes a new entry one drawn as a quad.
     *
     * @param entry The entry.
     */
    void reset(int entry)
    {
        tables[entry] = null;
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
        tables[entry] = table;
        widths[entry] = width;
        wraps[entry] = wrap;
    }

    /**
     * Reads the line table of an entry into a holder.
     *
     * @param entry The entry.
     * @param target The holder.
     */
    void read(int entry, RenderCommand target)
    {
        target.lineTable = tables[entry];
        target.lineWidth = tables[entry] == null ? 0 : widths[entry];
        target.lineWrap = tables[entry] == null ? WrapMode.REPEAT : wraps[entry];
    }
}
