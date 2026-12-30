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

import com.b3dgs.lionengine.Checks;

/**
 * Where the cells of a {@link TileMap} are drawn when they are not squares side by side: diamonds for an
 * {@link IsometricLayout}, hexagons or staggered diamonds for a {@link HexagonalLayout} (REQ-MAP-026, ADR-0610).
 *
 * <p>
 * The layout is the geometry only: the cells stay those of the map, {@code (0, 0)} the first one of the grid, and the
 * drawing is done by a {@link TileLayoutView}. A map without a layout is drawn as squares by {@link TileMap#render}.
 * </p>
 *
 * <p>
 * Pixels: a layout places each cell in a box of {@link #getCellWidth()} by {@link #getCellHeight()} pixels, in map
 * pixels, pixels of the logical frame from the bottom-left corner of the drawn map, Y up. The boxes overlap, the shapes
 * inside them ({@link #getOutline(int, int, int[], int[])}) never do: {@link #getCellAt(double, double)} gives each
 * point to one cell at most, which is how a game finds the cell under the pointer.
 * </p>
 *
 * <p>
 * Immutable: any thread may read it. No method allocates.
 * </p>
 *
 * @since 11.0.0
 */
public abstract class TileLayout
{
    /** No cell: a point outside the shapes of the map. */
    public static final int NONE = -1;
    /** Largest number of points of the outline of a cell. */
    public static final int MAX_OUTLINE = 6;

    /** Number of points of a diamond. */
    static final int DIAMOND = 4;
    /** Half. */
    static final double HALF = 0.5;
    /** Name of the size of a cell, in a message. */
    private static final String CELL_SIZE = "Cell size";
    /** Separator of a width and a height in a message. */
    private static final String TIMES = "x";

    /** Width in cells. */
    private final int width;
    /** Height in cells. */
    private final int height;
    /** Width of the box of a cell, in pixels. */
    private final int cellWidth;
    /** Height of the box of a cell, in pixels. */
    private final int cellHeight;

    /**
     * Creates a layout.
     *
     * @param width The width in cells (positive).
     * @param height The height in cells (positive).
     * @param cellWidth The width of the box of a cell, in pixels (positive and even).
     * @param cellHeight The height of the box of a cell, in pixels (positive and even).
     * @throws IllegalArgumentException If a size is not positive, a size of a cell is odd, or there are more than
     *             {@link TileMap#MAX_CELLS} cells.
     */
    TileLayout(int width, int height, int cellWidth, int cellHeight)
    {
        super();

        TileCells.checkMapSize(width, height);
        Checks.positive(cellWidth, cellHeight, CELL_SIZE);
        if (((cellWidth | cellHeight) & 1) != 0)
        {
            throw new IllegalArgumentException(CELL_SIZE + " not even: " + cellWidth + TIMES + cellHeight);
        }
        this.width = width;
        this.height = height;
        this.cellWidth = cellWidth;
        this.cellHeight = cellHeight;
    }

    /**
     * Returns the width.
     *
     * @return The width in cells, at least {@code 1}.
     */
    public final int getWidth()
    {
        return width;
    }

    /**
     * Returns the height.
     *
     * @return The height in cells, at least {@code 1}.
     */
    public final int getHeight()
    {
        return height;
    }

    /**
     * Returns the width of the box of a cell.
     *
     * @return The width in pixels, positive and even.
     */
    public final int getCellWidth()
    {
        return cellWidth;
    }

    /**
     * Returns the height of the box of a cell.
     *
     * @return The height in pixels, positive and even.
     */
    public final int getCellHeight()
    {
        return cellHeight;
    }

    /**
     * Returns the width of the drawn map.
     *
     * @return The width of the rectangle around the boxes of its cells, in pixels.
     */
    public abstract int getPixelWidth();

    /**
     * Returns the height of the drawn map.
     *
     * @return The height of the rectangle around the boxes of its cells, in pixels.
     */
    public abstract int getPixelHeight();

    /**
     * Returns the left edge of the box of a cell.
     *
     * @param tx The column.
     * @param ty The row.
     * @return The left edge, in map pixels.
     * @throws IndexOutOfBoundsException If the cell is outside the map.
     */
    public abstract int getCellLeft(int tx, int ty);

    /**
     * Returns the bottom edge of the box of a cell.
     *
     * @param tx The column.
     * @param ty The row.
     * @return The bottom edge, in map pixels, Y up.
     * @throws IndexOutOfBoundsException If the cell is outside the map.
     */
    public abstract int getCellBottom(int tx, int ty);

    /**
     * Returns the cell under a point, by the shape of the cells.
     *
     * @param px The horizontal position, in map pixels (any value).
     * @param py The vertical position, in map pixels, Y up (any value).
     * @return The cell, read by {@link #getColumn(int)} and {@link #getRow(int)}, {@link #NONE} outside the shapes of
     *         the map or for a value that is not a number.
     */
    public abstract int getCellAt(double px, double py);

    /**
     * Returns the cell under a point of a ground of several heights: the nearest one whose shape, raised by its height,
     * holds the point, as {@link TileLayoutView#getCellAt(double, double)} does for its own heights.
     *
     * @param px The horizontal position, in map pixels (any value).
     * @param py The vertical position, in map pixels, Y up (any value).
     * @param ground The heights, {@code null} for a flat ground.
     * @return The cell, {@link #NONE} outside the raised shapes of the map or for a value that is not a number.
     * @throws IllegalArgumentException If the heights are not of the size of the map.
     */
    public final int getCellAt(double px, double py, TileHeights ground)
    {
        final int cell;
        if (ground == null)
        {
            cell = getCellAt(px, py);
        }
        else
        {
            checkHeights(ground);
            cell = getRaisedCellAt(px, py, ground.getPixels(), ground.getMaxPixels());
        }
        return cell;
    }

    /**
     * Gives the corners of the shape of a cell, counter-clockwise from the bottom, for example to draw the cell under
     * the pointer.
     *
     * @param tx The column.
     * @param ty The row.
     * @param xs The horizontal positions of the corners, in map pixels, of {@link #MAX_OUTLINE} values or more
     *            (never {@code null}); filled.
     * @param ys The vertical positions of the corners, in map pixels, Y up, of {@link #MAX_OUTLINE} values or more
     *            (never {@code null}); filled.
     * @return The number of corners: {@code 4} for a diamond, {@code 6} for a hexagon.
     * @throws IllegalArgumentException If an array is {@code null} or too short.
     * @throws IndexOutOfBoundsException If the cell is outside the map.
     */
    public abstract int getOutline(int tx, int ty, int[] xs, int[] ys);

    /**
     * Returns the column of a cell.
     *
     * @param cell The cell, given by {@link #getCellAt(double, double)}, not {@link #NONE}.
     * @return The column, from {@code 0} on the left of the grid.
     * @throws IndexOutOfBoundsException If the cell is outside the map.
     */
    public final int getColumn(int cell)
    {
        return checkCell(cell) % width;
    }

    /**
     * Returns the row of a cell.
     *
     * @param cell The cell, given by {@link #getCellAt(double, double)}, not {@link #NONE}.
     * @return The row, from {@code 0} at the bottom of the grid.
     * @throws IndexOutOfBoundsException If the cell is outside the map.
     */
    public final int getRow(int cell)
    {
        return checkCell(cell) / width;
    }

    /**
     * Checks that heights are of the size of the map.
     *
     * @param ground The heights.
     * @throws IllegalArgumentException If they are of another size.
     */
    final void checkHeights(TileHeights ground)
    {
        if (ground.getWidth() != width || ground.getHeight() != height)
        {
            throw new IllegalArgumentException("Heights not of the size of the map: "
                                               + ground.getWidth()
                                               + TIMES
                                               + ground.getHeight()
                                               + ", map "
                                               + width
                                               + TIMES
                                               + height);
        }
    }

    /**
     * Returns the cell under a point of a raised ground.
     *
     * @param px The horizontal position, in map pixels (any value).
     * @param py The vertical position, in map pixels, Y up (any value).
     * @param pixels The pixels each cell is raised by; not read when none is.
     * @param max A bound of these pixels, {@code 0} when no cell is raised.
     * @return The nearest cell whose raised shape holds the point, {@link #NONE} if none.
     */
    final int getRaisedCellAt(double px, double py, int[] pixels, int max)
    {
        int cell = NONE;
        if (max == 0)
        {
            cell = getCellAt(px, py);
        }
        else
        {
            final int spacing = getLineSpacing();
            final int last = clampLine(Math.floor(py / spacing));
            int line = clampLine(Math.floor((py - max - cellHeight) / spacing));
            while (cell == NONE && line <= last)
            {
                cell = getRaisedCell(line, px, py, pixels);
                line++;
            }
        }
        return cell;
    }

    /**
     * Returns the cell of a depth line whose raised shape holds a point.
     *
     * @param line The line.
     * @param px The horizontal position, in map pixels.
     * @param py The vertical position, in map pixels.
     * @param pixels The pixels each cell is raised by.
     * @return The cell, {@link #NONE} if none.
     */
    private int getRaisedCell(int line, double px, double py, int[] pixels)
    {
        final double place = Math.floor((px - getLineLeft(line)) / getLineAdvance());
        int found = NONE;
        if (place >= 0.0 && place < getLineLength(line))
        {
            final int cell = getLineStart(line) + (int) place * getLineStep();
            if (getCellAt(px, py - pixels[cell]) == cell)
            {
                found = cell;
            }
        }
        return found;
    }

    /**
     * Returns the nearest depth line.
     *
     * @param line The line, any value.
     * @return The line, inside the layout.
     */
    private int clampLine(double line)
    {
        return (int) Math.clamp(line, 0.0, getLineCount() - 1.0);
    }

    /**
     * Returns the number of depth lines: the cells whose boxes have the same bottom edge, from the front one, the
     * lowest.
     *
     * @return The number of lines, some possibly without a cell.
     */
    abstract int getLineCount();

    /**
     * Returns the height between two depth lines.
     *
     * @return The pixels between the bottom edges of two consecutive lines, the line {@code 0} at {@code 0}.
     */
    abstract int getLineSpacing();

    /**
     * Returns the leftmost cell of a depth line.
     *
     * @param line The line.
     * @return The index of the cell in the map.
     */
    abstract int getLineStart(int line);

    /**
     * Returns the number of cells of a depth line.
     *
     * @param line The line.
     * @return The number of cells.
     */
    abstract int getLineLength(int line);

    /**
     * Returns the left edge of the leftmost cell of a depth line.
     *
     * @param line The line.
     * @return The left edge of its box, in map pixels.
     */
    abstract int getLineLeft(int line);

    /**
     * Returns the distance between two cells of a depth line.
     *
     * @return The pixels between the left edges of two consecutive cells, at least the width of a cell for the shapes
     *         not to touch.
     */
    abstract int getLineAdvance();

    /**
     * Returns the distance in the map between two cells of a depth line.
     *
     * @return What to add to the index of a cell for the next one on its right.
     */
    abstract int getLineStep();

    /**
     * Returns the neighbor behind each side of a cell.
     *
     * @return The bit of the neighbor ({@link TileNeighbors}) by side, the side {@code i} going from the corner
     *         {@code i} of the outline to the next one: {@code 4} or {@code 6} values, shared.
     */
    abstract int[] getSides();

    /**
     * Returns the cell behind a side of a cell.
     *
     * @param cell The index of the cell, inside the map.
     * @param side The side, from the corner of the outline of the same index to the next one.
     * @return The index of the neighbor, {@link #NONE} outside the map.
     */
    final int getNeighbor(int cell, int side)
    {
        final int tx = cell % width;
        final int ty = cell / width;
        final int[] offsets = TileNeighbors.of(TileStagger.of(this), tx, ty);
        final int bit = getSides()[side];
        return toCell(tx + TileNeighbors.getX(offsets, bit), ty + TileNeighbors.getY(offsets, bit));
    }

    /**
     * Checks that a size of the drawn map fits.
     *
     * @param pixels The size, in pixels.
     * @return The size.
     * @throws IllegalArgumentException If it does not fit in an {@code int}.
     */
    static int checkPixels(long pixels)
    {
        if (pixels > Integer.MAX_VALUE)
        {
            throw new IllegalArgumentException("Map too large in pixels: " + pixels);
        }
        return (int) pixels;
    }

    /**
     * Checks the coordinates of a cell.
     *
     * @param tx The column.
     * @param ty The row.
     * @throws IndexOutOfBoundsException If the cell is outside the map.
     */
    final void checkCell(int tx, int ty)
    {
        if (!isInside(tx, ty))
        {
            throw new IndexOutOfBoundsException("Cell outside the layout: "
                                                + tx
                                                + ", "
                                                + ty
                                                + " (size "
                                                + width
                                                + TIMES
                                                + height
                                                + ")");
        }
    }

    /**
     * Checks a cell and the arrays of its outline.
     *
     * @param tx The column.
     * @param ty The row.
     * @param xs The horizontal positions.
     * @param ys The vertical positions.
     * @throws IllegalArgumentException If an array is {@code null} or too short.
     * @throws IndexOutOfBoundsException If the cell is outside the map.
     */
    final void checkOutline(int tx, int ty, int[] xs, int[] ys)
    {
        Checks.notNull(xs, "Horizontal positions");
        Checks.notNull(ys, "Vertical positions");
        if (Math.min(xs.length, ys.length) < MAX_OUTLINE)
        {
            throw new IllegalArgumentException("Outline too short: " + Math.min(xs.length, ys.length));
        }
        checkCell(tx, ty);
    }

    /**
     * Returns the index of a cell.
     *
     * @param tx The column (any value).
     * @param ty The row (any value).
     * @return The index of the cell, {@link #NONE} outside the map.
     */
    final int toCell(int tx, int ty)
    {
        return isInside(tx, ty) ? ty * width + tx : NONE;
    }

    /**
     * Gives the corners of a diamond filling the box of a cell.
     *
     * @param left The left edge of the box.
     * @param bottom The bottom edge of the box.
     * @param xs The horizontal positions, filled.
     * @param ys The vertical positions, filled.
     * @return The number of corners.
     */
    final int setDiamond(int left, int bottom, int[] xs, int[] ys)
    {
        final int centerX = left + cellWidth / 2;
        final int centerY = bottom + cellHeight / 2;
        set(xs, ys, 0, centerX, bottom);
        set(xs, ys, 1, left + cellWidth, centerY);
        set(xs, ys, 2, centerX, bottom + cellHeight);
        set(xs, ys, DIAMOND - 1, left, centerY);
        return DIAMOND;
    }

    /**
     * Sets a corner.
     *
     * @param xs The horizontal positions.
     * @param ys The vertical positions.
     * @param index The index of the corner.
     * @param x The horizontal position.
     * @param y The vertical position.
     */
    static void set(int[] xs, int[] ys, int index, int x, int y)
    {
        xs[index] = x;
        ys[index] = y;
    }

    /**
     * Tells whether a cell is inside the map.
     *
     * @param tx The column.
     * @param ty The row.
     * @return {@code true} if it is.
     */
    private boolean isInside(int tx, int ty)
    {
        return tx >= 0 && tx < width && ty >= 0 && ty < height;
    }

    /**
     * Checks the index of a cell.
     *
     * @param cell The index.
     * @return The index.
     * @throws IndexOutOfBoundsException If the cell is outside the map.
     */
    private int checkCell(int cell)
    {
        if (cell < 0 || cell >= width * height)
        {
            throw new IndexOutOfBoundsException("Not a cell of the layout: " + cell);
        }
        return cell;
    }
}
