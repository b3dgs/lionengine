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
package com.b3dgs.lionengine.tilemap;

/**
 * Which rows or columns of a {@link HexagonalLayout} are shifted by half a cell (REQ-MAP-026, ADR-0610).
 *
 * <p>
 * Rows and columns are counted from the bottom-left cell of the map, from {@code 0}, Y up. A shifted row goes half a
 * cell to the right, a shifted column half a cell up. Shifted rows give hexagons with a corner at the top, shifted
 * columns hexagons with a side at the top.
 * </p>
 *
 * @since 11.0.0
 */
public enum TileStagger
{
    /** The rows {@code 1}, {@code 3}, {@code 5} and so on go half a cell to the right. */
    ODD_ROWS(true, 1),
    /** The rows {@code 0}, {@code 2}, {@code 4} and so on go half a cell to the right. */
    EVEN_ROWS(true, 0),
    /** The columns {@code 1}, {@code 3}, {@code 5} and so on go half a cell up. */
    ODD_COLUMNS(false, 1),
    /** The columns {@code 0}, {@code 2}, {@code 4} and so on go half a cell up. */
    EVEN_COLUMNS(false, 0);

    /**
     * Returns the stagger of an axis and a parity.
     *
     * @param rows {@code true} for shifted rows, {@code false} for shifted columns.
     * @param odd {@code true} if the odd ones are shifted, {@code false} for the even ones.
     * @return The stagger.
     */
    static TileStagger of(boolean rows, boolean odd)
    {
        final TileStagger stagger;
        if (rows)
        {
            stagger = odd ? ODD_ROWS : EVEN_ROWS;
        }
        else
        {
            stagger = odd ? ODD_COLUMNS : EVEN_COLUMNS;
        }
        return stagger;
    }

    /**
     * Returns the stagger of a layout.
     *
     * @param layout The layout, {@code null} for square cells.
     * @return The stagger of a {@link HexagonalLayout}, {@code null} for another layout.
     */
    public static TileStagger of(TileLayout layout)
    {
        return layout instanceof final HexagonalLayout hexagons ? hexagons.getStagger() : null;
    }

    /** {@code true} if rows are shifted, {@code false} for columns. */
    private final boolean rows;
    /** The parity of the shifted ones, {@code 0} or {@code 1}. */
    private final int parity;

    /**
     * Creates a stagger.
     *
     * @param rows {@code true} if rows are shifted, {@code false} for columns.
     * @param parity The parity of the shifted ones, {@code 0} or {@code 1}.
     */
    TileStagger(boolean rows, int parity)
    {
        this.rows = rows;
        this.parity = parity;
    }

    /**
     * Tells whether rows are shifted.
     *
     * @return {@code true} if rows are shifted to the right, {@code false} if columns are shifted up.
     */
    public boolean isRows()
    {
        return rows;
    }

    /**
     * Tells whether a row, or a column, is shifted.
     *
     * @param index The row when rows are shifted ({@link #isRows()}), else the column (any value).
     * @return {@code true} if it is shifted by half a cell.
     */
    public boolean isShifted(int index)
    {
        return (index & 1) == parity;
    }
}
