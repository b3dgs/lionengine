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
import com.b3dgs.lionengine.physics.SidedBox;
import com.b3dgs.lionengine.physics.Slope;
import com.b3dgs.lionengine.physics.TileSides;

/**
 * The world placement of a {@link TileMap} and its shape queries: the solid, the platform, the slope and the sided
 * cells and the cells of given marks overlapping an area (REQ-MAP-008, REQ-MAP-009, REQ-MAP-014, REQ-MAP-021, ADR-0028,
 * ADR-0090, ADR-0132, ADR-0240, ADR-0424).
 *
 * <p>
 * Package-private, owned by its map: it shares the cells of the map (not copied) and its tileset, and the map checks
 * that it is open before each call. The cell {@code (tx, ty)} is the box centered on
 * {@code (originX + (tx + 0.5) * tileSize, originY + (ty + 0.5) * tileSize)} of side {@code tileSize}, found when it
 * overlaps the area by the strict test of {@link Box#overlaps(Box)}, rows from the bottom up and each row from the
 * left, the area clipped to the map; nothing is allocated, and neither the area nor the results are kept. A slope cell
 * is written as a {@link Slope} of that box with the heights of its tile, swapped when the cell has the horizontal
 * flip ({@link TileOrientation#FLIP_HORIZONTAL}); its vertical and diagonal bits do not change it (ADR-0229,
 * ADR-0240). A sided cell, whose tile has sides ({@link Tileset#setSides(int, int)}), is written as a {@link SidedBox}
 * of that box with the sides of its tile, the left and the right swapped by the horizontal flip (ADR-0424).
 * </p>
 */
final class TileQueries
{
    /** Half of a cell. */
    private static final double HALF = 0.5;
    /** Separator of two values in a message. */
    private static final String SEPARATOR = ", ";
    /** The kind of the sided cells, beside the collision properties. */
    private static final int SIDED = -1;

    /** The cells of the map, shared: row by row from the bottom row. */
    private final int[] cells;
    /** The width of the map in tiles. */
    private final int width;
    /** The height of the map in tiles. */
    private final int height;
    /** The tileset of the map, giving the collision and the slope heights of each tile. */
    private final Tileset tileset;
    /** The horizontal world coordinate of the left edge of the map, in meters. */
    private double originX;
    /** The vertical world coordinate of the bottom edge of the map, in meters. */
    private double originY;
    /** The side of a cell in the world, in meters. */
    private double tileSize = TileMap.DEFAULT_TILE_SIZE;

    /**
     * Creates the queries of a map, at the default placement: origin {@code (0, 0)}, {@link TileMap#DEFAULT_TILE_SIZE}.
     *
     * @param cells The cells of the map, shared.
     * @param width The width of the map in tiles.
     * @param height The height of the map in tiles.
     * @param tileset The tileset of the map.
     */
    TileQueries(int[] cells, int width, int height, Tileset tileset)
    {
        super();

        this.cells = cells;
        this.width = width;
        this.height = height;
        this.tileset = tileset;
    }

    /**
     * Checks the arguments of a query.
     *
     * @param area The queried area.
     * @param results The results.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    private static void checkArguments(Box area, Object[] results)
    {
        if (area == null || results == null)
        {
            throw new IllegalArgumentException("Area or results are null");
        }
    }

    /**
     * Sets the world placement of the map, for {@link TileMap#setPlacement(double, double, double)}.
     *
     * @param originX The horizontal world coordinate of the left edge of the map, in meters (finite).
     * @param originY The vertical world coordinate of the bottom edge of the map, in meters (finite).
     * @param tileSize The side of a cell in the world, in meters (positive and finite).
     * @throws IllegalArgumentException If a value is not finite, the tile size is not positive, or the right or top
     *             edge of the map is not finite; nothing is changed.
     */
    void setPlacement(double originX, double originY, double tileSize)
    {
        if (!Double.isFinite(originX) || !Double.isFinite(originY))
        {
            throw new IllegalArgumentException("Origin is not finite: " + originX + SEPARATOR + originY);
        }
        if (!Double.isFinite(tileSize) || tileSize <= 0.0)
        {
            throw new IllegalArgumentException("Tile size is not positive and finite: " + tileSize);
        }
        if (!Double.isFinite(originX + width * tileSize) || !Double.isFinite(originY + height * tileSize))
        {
            throw new IllegalArgumentException("Map edge is not finite: origin "
                                               + originX
                                               + SEPARATOR
                                               + originY
                                               + ", tile size "
                                               + tileSize);
        }
        this.originX = originX;
        this.originY = originY;
        this.tileSize = tileSize;
    }

    /**
     * Returns the horizontal world coordinate of the left edge of the map.
     *
     * @return The coordinate, in meters.
     */
    double getOriginX()
    {
        return originX;
    }

    /**
     * Returns the vertical world coordinate of the bottom edge of the map.
     *
     * @return The coordinate, in meters.
     */
    double getOriginY()
    {
        return originY;
    }

    /**
     * Returns the side of a cell in the world.
     *
     * @return The tile size, in meters.
     */
    double getTileSize()
    {
        return tileSize;
    }

    /**
     * Finds the cells of a collision property overlapping an area, each as its full box.
     *
     * @param area The queried area, in world meters.
     * @param results The boxes receiving the found cells.
     * @param collision The collision property of the found cells, {@link TileCollision#SOLID} or
     *            {@link TileCollision#ONE_WAY}.
     * @return The number of cells found.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    int query(Box area, Box[] results, TileCollision collision)
    {
        checkArguments(area, results);
        return find(area, results, collision.ordinal(), null);
    }

    /**
     * Finds the slope cells overlapping an area, each as a slope.
     *
     * @param area The queried area, in world meters.
     * @param results The slopes receiving the found cells.
     * @return The number of cells found.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    int querySlopes(Box area, Slope[] results)
    {
        checkArguments(area, results);
        return find(area, results, TileCollision.SLOPE.ordinal(), null);
    }

    /**
     * Finds the sided cells overlapping an area, each as a sided box.
     *
     * @param area The queried area, in world meters.
     * @param results The sided boxes receiving the found cells.
     * @return The number of cells found.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    int querySides(Box area, SidedBox[] results)
    {
        checkArguments(area, results);
        return find(area, results, SIDED, null);
    }

    /**
     * Finds the cells whose marks meet a mask overlapping an area, each as its full box, for the {@link TileMarks} of
     * the map.
     *
     * @param area The queried area, in world meters.
     * @param results The boxes receiving the found cells.
     * @param mask The marks looked for.
     * @param own The own marks of each cell of the map.
     * @return The number of cells found.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    int queryMarks(Box area, Box[] results, int mask, int[] own)
    {
        checkArguments(area, results);
        return find(area, results, mask, own);
    }

    /**
     * Returns the marks of a cell, own and of its tile.
     *
     * @param index The index of the cell.
     * @param own The own marks of each cell of the map.
     * @return The mask of the marks.
     */
    int marksOf(int index, int[] own)
    {
        final int cell = cells[index];
        int found = own[index];
        if (cell != TileMap.EMPTY)
        {
            found |= tileset.getMarksUnchecked(cell & TileCells.TILE_MASK);
        }
        return found;
    }

    /**
     * Finds the cells of a kind, or of marks, overlapping an area, row by row from the bottom, each row from the left.
     *
     * @param area The queried area.
     * @param results The boxes, slopes or sided boxes receiving the found cells.
     * @param kind The ordinal of the collision property of the found cells, {@link #SIDED}, or the mask of the marks
     *            looked for when {@code own} is given.
     * @param own The own marks of each cell to find cells by their marks, {@code null} to find them by their kind.
     * @return The number of cells found.
     */
    private int find(Box area, Object[] results, int kind, int[] own)
    {
        final int firstRow = firstCell(area.getMinY(), originY, height);
        final int lastRow = lastCell(area.getMaxY(), originY, height);
        final int firstColumn = firstCell(area.getMinX(), originX, width);
        final int lastColumn = lastCell(area.getMaxX(), originX, width);
        final double half = tileSize * HALF;
        int count = 0;
        for (int ty = firstRow; ty <= lastRow; ty++)
        {
            final double y = originY + (ty + HALF) * tileSize;
            final boolean row = Box.overlaps(y - half, y + half, area.getMinY(), area.getMaxY());
            for (int tx = firstColumn; row && tx <= lastColumn; tx++)
            {
                final int index = ty * width + tx;
                final double x = originX + (tx + HALF) * tileSize;
                final boolean found = own == null ? has(cells[index], kind) : (marksOf(index, own) & kind) != 0;
                if (found && Box.overlaps(x - half, x + half, area.getMinX(), area.getMaxX()))
                {
                    count = add(results, count, cells[index], x, y);
                }
            }
        }
        return count;
    }

    /**
     * Counts a found cell, and writes it when the results have room for it.
     *
     * @param results The boxes, slopes or sided boxes receiving the found cells.
     * @param count The number of cells found before this one.
     * @param cell The value of the cell.
     * @param x The center horizontal coordinate of the cell, in meters.
     * @param y The center vertical coordinate of the cell, in meters.
     * @return The number of cells found, this one included.
     */
    private int add(Object[] results, int count, int cell, double x, double y)
    {
        if (count < results.length)
        {
            if (cell == TileMap.EMPTY)
            {
                // Found by its own marks: an empty cell has no tile, so no slope and no sides.
                ((Box) results[count]).set(x, y, tileSize, tileSize);
            }
            else
            {
                write(results[count], cell, x, y);
            }
        }
        return count + 1;
    }

    /**
     * Writes a found cell: its box, its slope with the heights of its tile, swapped by the horizontal flip, or its
     * sided box with the sides of its tile, the left and the right swapped by the horizontal flip.
     *
     * @param result The box, slope or sided box receiving the cell.
     * @param cell The value of the cell, not {@link TileMap#EMPTY}.
     * @param x The center horizontal coordinate of the cell, in meters.
     * @param y The center vertical coordinate of the cell, in meters.
     */
    private void write(Object result, int cell, double x, double y)
    {
        final int tile = cell & TileCells.TILE_MASK;
        final boolean flipped = (TileCells.orientationOf(cell) & TileOrientation.FLIP_HORIZONTAL) != 0;
        switch (result)
        {
            case final Slope slope ->
            {
                final double left = tileset.getSlopeLeftUnchecked(tile);
                final double right = tileset.getSlopeRightUnchecked(tile);
                slope.set(x, y, tileSize, tileSize, flipped ? right : left, flipped ? left : right);
            }
            case final SidedBox sided ->
            {
                final int sides = tileset.getSidesUnchecked(tile);
                sided.set(x, y, tileSize, tileSize, flipped ? TileSides.flipHorizontal(sides) : sides);
            }
            default -> ((Box) result).set(x, y, tileSize, tileSize);
        }
    }

    /**
     * Returns the first cell to visit on an axis for the lower bound of an area: one cell before the cell holding the
     * bound, against the rounding of the division, clipped to the map.
     *
     * @param min The lower bound of the area on the axis, in meters (may be infinite).
     * @param origin The origin of the map on the axis, in meters.
     * @param count The number of cells on the axis.
     * @return The first cell, in {@code [0, count]}; {@code count} when the area is beyond the map.
     */
    private int firstCell(double min, double origin, int count)
    {
        final double cell = Math.floor((min - origin) / tileSize) - 1.0;
        if (cell <= 0.0)
        {
            return 0;
        }
        return (int) Math.min(cell, count);
    }

    /**
     * Returns the last cell to visit on an axis for the upper bound of an area: one cell after the cell holding the
     * bound, against the rounding of the division, clipped to the map.
     *
     * @param max The upper bound of the area on the axis, in meters (may be infinite).
     * @param origin The origin of the map on the axis, in meters.
     * @param count The number of cells on the axis.
     * @return The last cell, in {@code [-1, count - 1]}; {@code -1} when the area is before the map.
     */
    private int lastCell(double max, double origin, int count)
    {
        final double cell = Math.floor((max - origin) / tileSize) + 1.0;
        if (cell >= count - 1.0)
        {
            return count - 1;
        }
        return (int) Math.max(cell, -1.0);
    }

    /**
     * Tells whether the tile of a cell is of a kind, whatever its orientation.
     *
     * @param cell The value of the cell.
     * @param kind The ordinal of a collision property, or {@link #SIDED} for a tile with sides.
     * @return {@code true} if the cell is not empty and its tile is of the kind.
     */
    private boolean has(int cell, int kind)
    {
        final boolean found;
        if (cell == TileMap.EMPTY)
        {
            found = false;
        }
        else if (kind == SIDED)
        {
            found = tileset.getSidesUnchecked(cell & TileCells.TILE_MASK) != TileSides.NONE;
        }
        else
        {
            found = tileset.getCollisionUnchecked(cell & TileCells.TILE_MASK).ordinal() == kind;
        }
        return found;
    }
}
