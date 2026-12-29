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
package com.b3dgs.lionengine.level;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.tilemap.TileHeights;
import com.b3dgs.lionengine.tilemap.TileLayout;

/**
 * The cells of a level in meters, whatever the shape of its grid (level-format.md, "Shape of the grid", REQ-MAP-028,
 * ADR-0612): the cell at a position, the center and the outline of a cell, the size of the level.
 *
 * <p>
 * Positions are those of the objects of the level: meters from its bottom-left corner, Y up. A square cell is a square
 * of {@link Level#tileSize()} meters. On another grid the level is measured on its image: the box of a cell is
 * {@link Level#tileSize()} meters wide, and as high as its proportions make it. A cell of a raised ground ({@link
 * Level#heights()}, REQ-MAP-030, ADR-0617) is where it is drawn: its center, its outline and the positions it holds are
 * raised by its height; the size of the level is that of its flat ground.
 * </p>
 *
 * <p>
 * Immutable: any thread may read it.
 * </p>
 *
 * @since 11.0.0
 */
public final class LevelCells
{
    /** The cell of a position outside the level. */
    public static final int NONE = TileLayout.NONE;
    /** The corners of a cell at most: the length of the arrays of {@link #getOutline(int, int, double[], double[])}. */
    public static final int MAX_OUTLINE = TileLayout.MAX_OUTLINE;
    /** The corners of a square. */
    private static final int SQUARE_CORNERS = 4;
    /** Half. */
    private static final double HALF = 0.5;

    /** The width of the level, in cells. */
    private final int columns;
    /** The height of the level, in cells. */
    private final int rows;
    /** The layout, {@code null} for square cells. */
    private final TileLayout layout;
    /** The heights of the ground, {@code null} for none. */
    private final TileHeights heights;
    /** The meters of a pixel of the layout, or of a square cell. */
    private final double scale;

    /**
     * Creates the cells of a level.
     *
     * @param level The level (never {@code null}).
     * @throws IllegalArgumentException If the level is {@code null}.
     * @since 11.0.0
     */
    public LevelCells(Level level)
    {
        super();

        Checks.notNull(level, "Level");
        columns = level.width();
        rows = level.height();
        layout = level.grid().createLayout(columns, rows);
        heights = level.heights();
        scale = layout == null ? level.tileSize() : level.tileSize() / layout.getCellWidth();
    }

    /**
     * Returns the layout of the cells.
     *
     * @return The layout, {@code null} for square cells.
     * @since 11.0.0
     */
    public TileLayout getLayout()
    {
        return layout;
    }

    /**
     * Returns the width of the level.
     *
     * @return The width, in meters: that of the smallest box around its cells.
     * @since 11.0.0
     */
    public double getWidth()
    {
        return scale * (layout == null ? columns : layout.getPixelWidth());
    }

    /**
     * Returns the height of the level.
     *
     * @return The height, in meters: that of the smallest box around its cells.
     * @since 11.0.0
     */
    public double getHeight()
    {
        return scale * (layout == null ? rows : layout.getPixelHeight());
    }

    /**
     * Returns the cell at a position.
     *
     * @param x The horizontal position, in meters from the left of the level.
     * @param y The vertical position, in meters from the bottom of the level.
     * @return The cell, {@code ty * width + tx}, {@link #NONE} outside the cells.
     * @since 11.0.0
     */
    public int getCellAt(double x, double y)
    {
        final double px = x / scale;
        final double py = y / scale;
        final int cell;
        if (layout != null)
        {
            cell = layout.getCellAt(px, py, heights);
        }
        else if (px >= 0.0 && py >= 0.0 && px < columns && py < rows)
        {
            cell = (int) py * columns + (int) px;
        }
        else
        {
            cell = NONE;
        }
        return cell;
    }

    /**
     * Returns the column of a cell.
     *
     * @param cell The cell, from {@link #getCellAt(double, double)}.
     * @return The column.
     * @since 11.0.0
     */
    public int getColumn(int cell)
    {
        return cell % columns;
    }

    /**
     * Returns the row of a cell.
     *
     * @param cell The cell, from {@link #getCellAt(double, double)}.
     * @return The row.
     * @since 11.0.0
     */
    public int getRow(int cell)
    {
        return cell / columns;
    }

    /**
     * Returns the horizontal position of the center of a cell.
     *
     * @param tx The column, possibly outside a level of square cells.
     * @param ty The row, possibly outside a level of square cells.
     * @return The position, in meters from the left of the level.
     * @since 11.0.0
     */
    public double getCenterX(int tx, int ty)
    {
        return scale * (layout == null ? tx + HALF : layout.getCellLeft(tx, ty) + layout.getCellWidth() * HALF);
    }

    /**
     * Returns the vertical position of the center of a cell.
     *
     * @param tx The column, possibly outside a level of square cells.
     * @param ty The row, possibly outside a level of square cells.
     * @return The position, in meters from the bottom of the level.
     * @since 11.0.0
     */
    public double getCenterY(int tx, int ty)
    {
        return scale * (layout == null ? ty + HALF : getBottom(tx, ty) + layout.getCellHeight() * HALF);
    }

    /**
     * Returns the height of a cell.
     *
     * @param tx The column.
     * @param ty The row.
     * @return The pixels it is raised by.
     */
    private int getRaised(int tx, int ty)
    {
        return heights == null ? 0 : heights.getPixels(tx, ty);
    }

    /**
     * Returns the bottom of the drawn box of a cell.
     *
     * @param tx The column.
     * @param ty The row.
     * @return The bottom, in pixels of the layout.
     */
    private int getBottom(int tx, int ty)
    {
        return layout.getCellBottom(tx, ty) + getRaised(tx, ty);
    }

    /**
     * Gives the outline of a cell, counterclockwise from a lowest corner.
     *
     * @param tx The column, possibly outside a level of square cells.
     * @param ty The row, possibly outside a level of square cells.
     * @param xs The horizontal positions of the corners, in meters, changed; of {@link #MAX_OUTLINE} values.
     * @param ys The vertical positions of the corners, in meters, changed; of {@link #MAX_OUTLINE} values.
     * @return The number of corners: {@code 4} for a square or a diamond, {@code 6} for a hexagon.
     * @since 11.0.0
     */
    public int getOutline(int tx, int ty, double[] xs, double[] ys)
    {
        final int[] px = new int[MAX_OUTLINE];
        final int[] py = new int[MAX_OUTLINE];
        final int count;
        if (layout == null)
        {
            count = SQUARE_CORNERS;
            for (int i = 0; i < count; i++)
            {
                px[i] = tx + (i == 1 || i == 2 ? 1 : 0);
                py[i] = ty + (i >= 2 ? 1 : 0);
            }
        }
        else
        {
            count = layout.getOutline(tx, ty, px, py);
            final int raised = getRaised(tx, ty);
            for (int i = 0; i < count; i++)
            {
                py[i] += raised;
            }
        }
        for (int i = 0; i < count; i++)
        {
            xs[i] = px[i] * scale;
            ys[i] = py[i] * scale;
        }
        return count;
    }
}
