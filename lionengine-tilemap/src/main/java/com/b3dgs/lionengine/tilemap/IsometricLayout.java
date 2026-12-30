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
 * The cells of a square grid drawn as diamonds, seen from a corner (REQ-MAP-026, ADR-0610): the usual isometric map,
 * the orientation {@code isometric} of Tiled.
 *
 * <p>
 * On screen the columns of the grid go down to the right and its rows up to the right: the cell {@code (0, 0)} is the
 * leftmost one, {@code (width - 1, 0)} the nearest, {@code (0, height - 1)} the farthest. The box of the cell
 * {@code (tx, ty)} has its left edge at {@code (tx + ty) * cellWidth / 2} and its bottom edge at
 * {@code (width - 1 - tx + ty) * cellHeight / 2}.
 * </p>
 *
 * <p>
 * Grid plane: the ground seen from above, in cells, where the cell {@code (tx, ty)} is the unit square from
 * {@code (tx, ty)}. A world simulated there keeps everything a square map has, collision, path finding, marks and
 * auto-tiling, and is projected only to be drawn: {@link #toPixelX(double, double)} and
 * {@link #toPixelY(double, double)} give the place of a point of the ground on the drawn map,
 * {@link #toGridX(double, double)} and {@link #toGridY(double, double)} the point of the ground under a place.
 * </p>
 *
 * @since 11.0.0
 */
public final class IsometricLayout extends TileLayout
{
    /** The neighbors by side: the next column, the next row, the previous column, the previous row. */
    private static final int[] SIDES =
    {
        2, 0, 6, 4
    };

    /** Half of the width of a cell, in pixels. */
    private final int halfWidth;
    /** Half of the height of a cell, in pixels. */
    private final int halfHeight;
    /** Width of the drawn map, in pixels. */
    private final int pixelWidth;
    /** Height of the drawn map, in pixels. */
    private final int pixelHeight;

    /**
     * Creates a layout.
     *
     * @param width The width in cells (positive).
     * @param height The height in cells (positive).
     * @param cellWidth The width of the diamond of a cell, in pixels (positive and even), twice its height for the
     *            usual view.
     * @param cellHeight The height of the diamond of a cell, in pixels (positive and even).
     * @throws IllegalArgumentException If a size is not positive, a size of a cell is odd, there are more than
     *             {@link TileMap#MAX_CELLS} cells, or the drawn map is too large for an {@code int}.
     */
    public IsometricLayout(int width, int height, int cellWidth, int cellHeight)
    {
        super(width, height, cellWidth, cellHeight);

        halfWidth = cellWidth / 2;
        halfHeight = cellHeight / 2;
        pixelWidth = checkPixels((long) (width + height) * halfWidth);
        pixelHeight = checkPixels((long) (width + height) * halfHeight);
    }

    /**
     * Returns the horizontal place of a point of the ground on the drawn map.
     *
     * @param gx The horizontal coordinate in the grid plane, in cells.
     * @param gy The vertical coordinate in the grid plane, in cells.
     * @return The place, in map pixels.
     */
    public double toPixelX(double gx, double gy)
    {
        return (gx + gy) * halfWidth;
    }

    /**
     * Returns the vertical place of a point of the ground on the drawn map.
     *
     * @param gx The horizontal coordinate in the grid plane, in cells.
     * @param gy The vertical coordinate in the grid plane, in cells.
     * @return The place, in map pixels, Y up.
     */
    public double toPixelY(double gx, double gy)
    {
        return (getWidth() - gx + gy) * halfHeight;
    }

    /**
     * Returns the horizontal coordinate of the point of the ground under a place of the drawn map.
     *
     * @param px The horizontal place, in map pixels.
     * @param py The vertical place, in map pixels, Y up.
     * @return The coordinate in the grid plane, in cells.
     */
    public double toGridX(double px, double py)
    {
        return (px / halfWidth - py / halfHeight + getWidth()) * HALF;
    }

    /**
     * Returns the vertical coordinate of the point of the ground under a place of the drawn map.
     *
     * @param px The horizontal place, in map pixels.
     * @param py The vertical place, in map pixels, Y up.
     * @return The coordinate in the grid plane, in cells.
     */
    public double toGridY(double px, double py)
    {
        return (px / halfWidth + py / halfHeight - getWidth()) * HALF;
    }

    @Override
    public int getPixelWidth()
    {
        return pixelWidth;
    }

    @Override
    public int getPixelHeight()
    {
        return pixelHeight;
    }

    @Override
    public int getCellLeft(int tx, int ty)
    {
        checkCell(tx, ty);
        return (tx + ty) * halfWidth;
    }

    @Override
    public int getCellBottom(int tx, int ty)
    {
        checkCell(tx, ty);
        return (getWidth() - 1 - tx + ty) * halfHeight;
    }

    @Override
    public int getCellAt(double px, double py)
    {
        final double gx = toGridX(px, py);
        final double gy = toGridY(px, py);
        final boolean inside = gx >= 0.0 && gy >= 0.0;
        return inside ? toCell((int) gx, (int) gy) : NONE;
    }

    @Override
    public int getOutline(int tx, int ty, int[] xs, int[] ys)
    {
        checkOutline(tx, ty, xs, ys);
        return setDiamond(getCellLeft(tx, ty), getCellBottom(tx, ty), xs, ys);
    }

    @Override
    int getLineCount()
    {
        return getWidth() + getHeight() - 1;
    }

    @Override
    int getLineSpacing()
    {
        return halfHeight;
    }

    @Override
    int getLineStart(int line)
    {
        final int tx = getFirstColumn(line);
        return (tx + getOffset(line)) * getWidth() + tx;
    }

    @Override
    int getLineLength(int line)
    {
        final int last = Math.min(getWidth() - 1, getHeight() - 1 - getOffset(line));
        return last - getFirstColumn(line) + 1;
    }

    @Override
    int getLineLeft(int line)
    {
        return (2 * getFirstColumn(line) + getOffset(line)) * halfWidth;
    }

    @Override
    int getLineAdvance()
    {
        return getCellWidth();
    }

    @Override
    int getLineStep()
    {
        return getWidth() + 1;
    }

    @Override
    int[] getSides()
    {
        return SIDES;
    }

    /**
     * Returns the row minus the column of the cells of a line.
     *
     * @param line The line.
     * @return The difference, the same for each cell of the line.
     */
    private int getOffset(int line)
    {
        return line - getWidth() + 1;
    }

    /**
     * Returns the first column of a line.
     *
     * @param line The line.
     * @return The column of its leftmost cell.
     */
    private int getFirstColumn(int line)
    {
        return Math.max(0, -getOffset(line));
    }
}
