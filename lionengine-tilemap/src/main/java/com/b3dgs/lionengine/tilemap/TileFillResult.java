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

import com.b3dgs.lionengine.physics.TileSides;

/**
 * The result of a {@link TileFill}: the cells changed and the cells reported, each with its unseen pairs (REQ-MAP-024,
 * owner decision 1 A, ADR-0434).
 *
 * <p>
 * The cells are listed in the order of the visit, rows from the bottom, each from the left. A cell is reported when one
 * of its pairs with its four neighbors inside the map was never seen in the learning, once filled
 * ({@link #getUnseenSides(int)}, the sides of the cell across which the pair lies), or when its class has no value seen
 * in the learning, the cell then left unchanged ({@link #isUnfilled(int)}). Immutable once returned.
 * </p>
 *
 * @since 11.0.0
 */
public final class TileFillResult
{
    /** The column of each cell changed. */
    private final int[] changedX;
    /** The row of each cell changed. */
    private final int[] changedY;
    /** The column of each cell reported. */
    private final int[] reportedX;
    /** The row of each cell reported. */
    private final int[] reportedY;
    /** The unseen sides of each cell reported. */
    private final int[] unseen;
    /** Whether each cell reported was left unchanged. */
    private final boolean[] unfilled;
    /** The number of cells to fill. */
    private final int cells;
    /** The number of cells changed. */
    private int changed;
    /** The number of cells reported. */
    private int reported;
    /** The number of choices undone by the search. */
    private int undone;
    /** Whether the search failed and every cell was decided once. */
    private boolean relaxed;

    /**
     * Creates an empty result.
     *
     * @param cells The number of cells to fill.
     */
    TileFillResult(int cells)
    {
        super();

        this.cells = cells;
        changedX = new int[cells];
        changedY = new int[cells];
        reportedX = new int[cells];
        reportedY = new int[cells];
        unseen = new int[cells];
        unfilled = new boolean[cells];
    }

    /**
     * Returns the number of cells to fill: the cells of the rectangle not kept.
     *
     * @return The number of cells to fill.
     * @since 11.0.0
     */
    public int getCells()
    {
        return cells;
    }

    /**
     * Returns the number of cells whose tile or orientation changed.
     *
     * @return The number of cells changed.
     * @since 11.0.0
     */
    public int getChanged()
    {
        return changed;
    }

    /**
     * Returns the column of a cell changed.
     *
     * @param index The index of the cell, in {@code [0, getChanged())}.
     * @return The column, from {@code 0} on the left of the map.
     * @throws IndexOutOfBoundsException If the index is outside the cells changed.
     * @since 11.0.0
     */
    public int getChangedX(int index)
    {
        return changedX[check(index, changed)];
    }

    /**
     * Returns the row of a cell changed.
     *
     * @param index The index of the cell, in {@code [0, getChanged())}.
     * @return The row, from {@code 0} at the bottom of the map.
     * @throws IndexOutOfBoundsException If the index is outside the cells changed.
     * @since 11.0.0
     */
    public int getChangedY(int index)
    {
        return changedY[check(index, changed)];
    }

    /**
     * Returns the number of cells reported.
     *
     * @return The number of cells reported, {@code 0} when every pair of the cells filled was seen.
     * @since 11.0.0
     */
    public int getReported()
    {
        return reported;
    }

    /**
     * Returns the column of a cell reported.
     *
     * @param index The index of the cell, in {@code [0, getReported())}.
     * @return The column, from {@code 0} on the left of the map.
     * @throws IndexOutOfBoundsException If the index is outside the cells reported.
     * @since 11.0.0
     */
    public int getReportedX(int index)
    {
        return reportedX[check(index, reported)];
    }

    /**
     * Returns the row of a cell reported.
     *
     * @param index The index of the cell, in {@code [0, getReported())}.
     * @return The row, from {@code 0} at the bottom of the map.
     * @throws IndexOutOfBoundsException If the index is outside the cells reported.
     * @since 11.0.0
     */
    public int getReportedY(int index)
    {
        return reportedY[check(index, reported)];
    }

    /**
     * Returns the unseen pairs of a cell reported: the sides of the cell across which its pair with its neighbor was
     * never seen in the learning.
     *
     * @param index The index of the cell, in {@code [0, getReported())}.
     * @return The mask of {@link TileSides}, {@link TileSides#NONE} for a cell left unchanged whose pairs were seen.
     * @throws IndexOutOfBoundsException If the index is outside the cells reported.
     * @since 11.0.0
     */
    public int getUnseenSides(int index)
    {
        return unseen[check(index, reported)];
    }

    /**
     * Tells whether a cell reported was left unchanged, its class having no value seen in the learning.
     *
     * @param index The index of the cell, in {@code [0, getReported())}.
     * @return {@code true} if the cell was left unchanged.
     * @throws IndexOutOfBoundsException If the index is outside the cells reported.
     * @since 11.0.0
     */
    public boolean isUnfilled(int index)
    {
        return unfilled[check(index, reported)];
    }

    /**
     * Returns the number of choices the search undid.
     *
     * @return The number of choices undone, at most the bound of {@link TileFill}.
     * @since 11.0.0
     */
    public int getUndone()
    {
        return undone;
    }

    /**
     * Tells whether the search failed, so that every cell was decided once, the cells where nothing fits taking the
     * value of their class with the fewest unseen pairs.
     *
     * @return {@code true} if the search failed.
     * @since 11.0.0
     */
    public boolean isRelaxed()
    {
        return relaxed;
    }

    /**
     * Adds a cell changed.
     *
     * @param tx The column.
     * @param ty The row.
     */
    void addChanged(int tx, int ty)
    {
        changedX[changed] = tx;
        changedY[changed] = ty;
        changed++;
    }

    /**
     * Adds a cell reported.
     *
     * @param tx The column.
     * @param ty The row.
     * @param sides The unseen sides.
     * @param left {@code true} if the cell was left unchanged.
     */
    void addReported(int tx, int ty, int sides, boolean left)
    {
        reportedX[reported] = tx;
        reportedY[reported] = ty;
        unseen[reported] = sides;
        unfilled[reported] = left;
        reported++;
    }

    /**
     * Sets the outcome of the search.
     *
     * @param undone The number of choices undone.
     * @param relaxed {@code true} if the search failed.
     */
    void setSearch(int undone, boolean relaxed)
    {
        this.undone = undone;
        this.relaxed = relaxed;
    }

    /**
     * Checks an index.
     *
     * @param index The index.
     * @param size The number of cells.
     * @return The index.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, size)}.
     */
    private static int check(int index, int size)
    {
        if (index < 0 || index >= size)
        {
            throw new IndexOutOfBoundsException("Cell outside the cells: " + index + " (cells: " + size + ")");
        }
        return index;
    }
}
