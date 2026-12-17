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

import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.MarkQuery;

/**
 * The marks of the cells of a {@link TileMap}: a grid of the size of the map, the own marks of each cell, a mask of 32
 * marks, beside the marks of the tile each cell holds ({@link Tileset#setMarks(int, int)}) (REQ-MAP-023, ADR-0424).
 *
 * <p>
 * The engine gives marks no meaning: a game names them (hurts, kills, breaks, a rope, a climbing edge) and reads them,
 * the mark {@code n} being the bit {@code 1 << n}. A game creates the marks of the map that needs them, a map without
 * marks paying nothing. <b>The marks of a cell are its own marks and the marks of the tile it holds</b> ({@link
 * #get(int, int)}), none for an empty cell: setting a tile or destroying it does not change the own marks of its cell,
 * which the game clears when it wants ({@link #set(int, int, int)} with {@code 0}, one call). The cells are those of
 * the map, by column {@code tx} from {@code 0} on the left and row {@code ty} from {@code 0} at the bottom, placed in
 * the world by the placement of the map at each query ({@link TileMap#setPlacement(double, double, double)}).
 * </p>
 *
 * <p>
 * As a {@link MarkQuery}, given to the collision system of the standard traits for its ground probe, the marks give the
 * marks of the cell holding a point, the cells being half-open ({@code [min, max)}), and the cells overlapping an area
 * whose marks meet a mask, as boxes, rows from the bottom up, each from the left. Nothing is allocated after the
 * creation.
 * </p>
 *
 * <p>
 * Lives as long as its map and holds no native resource: nothing to close. Once the map is closed, every call throws an
 * {@link IllegalStateException}. Runtime thread only, like its map; a mark set during a step is read by the next query.
 * </p>
 *
 * @since 11.0.0
 */
public final class TileMarks implements MarkQuery
{
    /** Half of a cell. */
    private static final double HALF = 0.5;

    /** The map. */
    private final TileMap map;
    /** The cells of the map, shared. */
    private final int[] cells;
    /** The width of the map in tiles. */
    private final int width;
    /** The height of the map in tiles. */
    private final int height;
    /** The own marks of each cell, row by row from the bottom. */
    private final int[] marks;

    /**
     * Creates the marks of a map, no cell having an own mark.
     *
     * @param map The map, open (never {@code null}); read, never changed.
     * @throws IllegalArgumentException If the map is {@code null}.
     * @throws IllegalStateException If the map is closed.
     * @since 11.0.0
     */
    public TileMarks(TileMap map)
    {
        super();

        if (map == null)
        {
            throw new IllegalArgumentException("Map is null");
        }
        this.map = map;
        width = map.getWidth();
        height = map.getHeight();
        cells = map.getCells();
        marks = new int[width * height];
    }

    /**
     * Returns the map of the marks.
     *
     * @return The map.
     * @since 11.0.0
     */
    public TileMap getMap()
    {
        return map;
    }

    /**
     * Returns the own marks of a cell, without those of its tile.
     *
     * @param tx The column, from {@code 0} on the left.
     * @param ty The row, from {@code 0} at the bottom.
     * @return The mask of the own marks of the cell, {@code 0} for none.
     * @throws IndexOutOfBoundsException If the cell is outside the map.
     * @throws IllegalStateException If the map is closed.
     * @since 11.0.0
     */
    public int getOwn(int tx, int ty)
    {
        return marks[index(tx, ty)];
    }

    /**
     * Returns the marks of a cell: its own marks and the marks of the tile it holds.
     *
     * @param tx The column, from {@code 0} on the left.
     * @param ty The row, from {@code 0} at the bottom.
     * @return The mask of the marks of the cell, its own only for an empty cell.
     * @throws IndexOutOfBoundsException If the cell is outside the map.
     * @throws IllegalStateException If the map is closed.
     * @since 11.0.0
     */
    public int get(int tx, int ty)
    {
        return marksOf(index(tx, ty));
    }

    /**
     * Sets the own marks of a cell, in the update phase.
     *
     * @param tx The column, from {@code 0} on the left.
     * @param ty The row, from {@code 0} at the bottom.
     * @param marks The mask of the own marks, {@code 0} to clear them.
     * @throws IndexOutOfBoundsException If the cell is outside the map; nothing is changed.
     * @throws IllegalStateException If the map is closed.
     * @since 11.0.0
     */
    public void set(int tx, int ty, int marks)
    {
        this.marks[index(tx, ty)] = marks;
    }

    /**
     * Adds marks to the own marks of a cell, in the update phase.
     *
     * @param tx The column, from {@code 0} on the left.
     * @param ty The row, from {@code 0} at the bottom.
     * @param marks The mask of the marks added.
     * @throws IndexOutOfBoundsException If the cell is outside the map; nothing is changed.
     * @throws IllegalStateException If the map is closed.
     * @since 11.0.0
     */
    public void add(int tx, int ty, int marks)
    {
        this.marks[index(tx, ty)] |= marks;
    }

    /**
     * Removes marks from the own marks of a cell, in the update phase; the marks of its tile stay.
     *
     * @param tx The column, from {@code 0} on the left.
     * @param ty The row, from {@code 0} at the bottom.
     * @param marks The mask of the marks removed.
     * @throws IndexOutOfBoundsException If the cell is outside the map; nothing is changed.
     * @throws IllegalStateException If the map is closed.
     * @since 11.0.0
     */
    public void remove(int tx, int ty, int marks)
    {
        this.marks[index(tx, ty)] &= ~marks;
    }

    /**
     * Returns the marks of the cell holding a point, in the placement of the map: its own marks and the marks of its
     * tile. Allocates nothing.
     *
     * @param x The horizontal coordinate of the point, in world meters.
     * @param y The vertical coordinate of the point, in world meters.
     * @return The mask of the marks of the cell, {@code 0} for a point outside the map or not a number.
     * @throws IllegalStateException If the map is closed.
     */
    @Override
    public int getMarks(double x, double y)
    {
        checkOpen();
        final double tileSize = map.getTileSize();
        final int tx = cellOf(x, map.getOriginX(), tileSize, width);
        final int ty = cellOf(y, map.getOriginY(), tileSize, height);
        int found = 0;
        if (tx >= 0 && ty >= 0)
        {
            found = marksOf(ty * width + tx);
        }
        return found;
    }

    /**
     * Finds the cells overlapping an area, in the placement of the map, whose marks (own and of their tile) meet a
     * mask, each as its box, by the strict test of {@link Box#overlaps(Box)}: rows from the bottom up, each from the
     * left, the area clipped to the map. Allocates nothing.
     *
     * @param area The queried area, in world meters, read only and not kept.
     * @param mask The marks looked for, {@code 0} finding nothing.
     * @param results The boxes receiving the found cells, none {@code null} up to the written count, not kept.
     * @return The number of cells found, possibly greater than {@code results.length}.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If the map is closed (checked first).
     */
    @Override
    public int query(Box area, int mask, Box[] results)
    {
        checkOpen();
        if (area == null || results == null)
        {
            throw new IllegalArgumentException("Area or results are null");
        }
        final double tileSize = map.getTileSize();
        final double originX = map.getOriginX();
        final double originY = map.getOriginY();
        final int firstRow = first(area.getMinY(), originY, tileSize, height);
        final int lastRow = last(area.getMaxY(), originY, tileSize, height);
        final int firstColumn = first(area.getMinX(), originX, tileSize, width);
        final int lastColumn = last(area.getMaxX(), originX, tileSize, width);
        final double half = tileSize * HALF;
        int count = 0;
        for (int ty = firstRow; ty <= lastRow; ty++)
        {
            final double y = originY + (ty + HALF) * tileSize;
            final boolean row = Box.overlaps(y - half, y + half, area.getMinY(), area.getMaxY());
            for (int tx = firstColumn; row && tx <= lastColumn; tx++)
            {
                final double x = originX + (tx + HALF) * tileSize;
                final boolean overlaps = Box.overlaps(x - half, x + half, area.getMinX(), area.getMaxX());
                if (overlaps && (marksOf(ty * width + tx) & mask) != 0)
                {
                    count = found(results, count, x, y, tileSize);
                }
            }
        }
        return count;
    }

    /**
     * Writes a found cell when the buffer has room.
     *
     * @param results The boxes receiving the found cells.
     * @param count The cells found before this one.
     * @param x The horizontal center of the cell, in meters.
     * @param y The vertical center of the cell, in meters.
     * @param size The side of the cell, in meters.
     * @return The cells found with this one.
     */
    private static int found(Box[] results, int count, double x, double y, double size)
    {
        if (count < results.length)
        {
            results[count].set(x, y, size, size);
        }
        return count + 1;
    }

    /**
     * Returns the marks of a cell, own and of its tile.
     *
     * @param index The index of the cell.
     * @return The mask of the marks.
     */
    private int marksOf(int index)
    {
        final int cell = cells[index];
        int found = marks[index];
        if (cell != TileMap.EMPTY)
        {
            found |= map.getTileset().getMarksUnchecked(cell & TileCells.TILE_MASK);
        }
        return found;
    }

    /**
     * Checks that the map is open.
     *
     * @throws IllegalStateException If the map is closed.
     */
    private void checkOpen()
    {
        if (map.isClosed())
        {
            throw new IllegalStateException(TileMap.ERROR_CLOSED);
        }
    }

    /**
     * Returns the index of a cell.
     *
     * @param tx The column.
     * @param ty The row.
     * @return The index in the cells.
     * @throws IndexOutOfBoundsException If the cell is outside the map.
     * @throws IllegalStateException If the map is closed.
     */
    private int index(int tx, int ty)
    {
        checkOpen();
        if (tx < 0 || tx >= width || ty < 0 || ty >= height)
        {
            throw new IndexOutOfBoundsException("Cell outside the map: " + tx + ", " + ty);
        }
        return ty * width + tx;
    }

    /**
     * Returns the cell holding a coordinate on an axis, the cells being half-open.
     *
     * @param value The coordinate, in meters.
     * @param origin The origin of the map on the axis, in meters.
     * @param tileSize The side of a cell, in meters.
     * @param count The number of cells on the axis.
     * @return The cell, {@code -1} outside the map or for a coordinate that is not a number.
     */
    private static int cellOf(double value, double origin, double tileSize, int count)
    {
        final double cell = Math.floor((value - origin) / tileSize);
        int found = -1;
        if (cell >= 0.0 && cell < count)
        {
            found = (int) cell;
        }
        return found;
    }

    /**
     * Returns the first cell to visit on an axis for the lower bound of an area, one before the cell holding it.
     *
     * @param min The lower bound, in meters (may be infinite).
     * @param origin The origin of the map on the axis, in meters.
     * @param tileSize The side of a cell, in meters.
     * @param count The number of cells on the axis.
     * @return The first cell, in {@code [0, count]}.
     */
    private static int first(double min, double origin, double tileSize, int count)
    {
        final double cell = Math.floor((min - origin) / tileSize) - 1.0;
        return (int) Math.clamp(cell, 0.0, count);
    }

    /**
     * Returns the last cell to visit on an axis for the upper bound of an area, one after the cell holding it.
     *
     * @param max The upper bound, in meters (may be infinite).
     * @param origin The origin of the map on the axis, in meters.
     * @param tileSize The side of a cell, in meters.
     * @param count The number of cells on the axis.
     * @return The last cell, in {@code [-1, count - 1]}.
     */
    private static int last(double max, double origin, double tileSize, int count)
    {
        final double cell = Math.floor((max - origin) / tileSize) + 1.0;
        return (int) Math.clamp(cell, -1.0, count - 1.0);
    }
}
