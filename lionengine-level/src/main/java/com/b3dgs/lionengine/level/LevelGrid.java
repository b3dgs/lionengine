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
import com.b3dgs.lionengine.tilemap.HexagonalLayout;
import com.b3dgs.lionengine.tilemap.IsometricLayout;
import com.b3dgs.lionengine.tilemap.TileLayout;
import com.b3dgs.lionengine.tilemap.TileStagger;

/**
 * The grid of a level (level-format.md, "Shape of the grid", REQ-MAP-028, ADR-0612): the shape of its cells and, when
 * they are not square, the size of a cell on the image.
 *
 * <p>
 * A square grid gives no size: its cells are those of its tilesets. The cell of another shape is counted in pixels, as
 * {@link TileLayout} places it, and the tilesets of the level may hold larger or smaller images. The width of such a
 * cell is {@link Level#tileSize()} meters, which gives the scale of the level.
 * </p>
 *
 * <p>
 * Immutable: any thread may read it.
 * </p>
 *
 * @param shape The shape of the cells.
 * @param cellWidth The width of the box of a cell, in pixels, even; {@code 0} for square cells.
 * @param cellHeight The height of the box of a cell, in pixels, even; {@code 0} for square cells.
 * @param sideLength The length of the sides of a hexagon along the axis of the stagger, in pixels, even; {@code 0} for
 *            another shape and for staggered diamonds.
 * @param stagger The shifted rows or columns, {@code null} for a shape without.
 * @since 11.0.0
 */
public record LevelGrid(GridShape shape, int cellWidth, int cellHeight, int sideLength, TileStagger stagger)
{
    /** Square cells: the grid of a level that gives none. */
    public static final LevelGrid SQUARE = new LevelGrid(GridShape.SQUARE, 0, 0, 0, null);
    /** Error start: a member of a hexagonal grid given to another shape. */
    static final String ERROR_HEXAGONAL = "Side length or stagger of a grid that is not hexagonal: ";

    /**
     * Creates the grid of isometric cells.
     *
     * @param cellWidth The width of the box of a cell, in pixels, even, from {@code 2}.
     * @param cellHeight The height of the box of a cell, in pixels, even, from {@code 2}.
     * @return The grid.
     * @throws IllegalArgumentException If a size is refused by {@link IsometricLayout}.
     * @since 11.0.0
     */
    public static LevelGrid isometric(int cellWidth, int cellHeight)
    {
        return new LevelGrid(GridShape.ISOMETRIC, cellWidth, cellHeight, 0, null);
    }

    /**
     * Creates the grid of hexagonal cells, or of staggered diamonds.
     *
     * @param cellWidth The width of the box of a cell, in pixels, even, from {@code 2}.
     * @param cellHeight The height of the box of a cell, in pixels, even, from {@code 2}.
     * @param sideLength The length of the sides along the axis of the stagger, in pixels, even; {@code 0} for staggered
     *            diamonds.
     * @param stagger The shifted rows or columns (never {@code null}).
     * @return The grid.
     * @throws IllegalArgumentException If a value is refused by {@link HexagonalLayout}.
     * @since 11.0.0
     */
    public static LevelGrid hexagonal(int cellWidth, int cellHeight, int sideLength, TileStagger stagger)
    {
        return new LevelGrid(GridShape.HEXAGONAL, cellWidth, cellHeight, sideLength, stagger);
    }

    /**
     * Returns the grid of a layout, such as that of a map read by {@code TiledMapLoader}.
     *
     * @param layout The layout, {@code null} for square cells.
     * @return The grid that creates such a layout.
     * @since 11.0.0
     */
    public static LevelGrid of(TileLayout layout)
    {
        final LevelGrid grid;
        if (layout == null)
        {
            grid = SQUARE;
        }
        else if (layout instanceof final HexagonalLayout hexagons)
        {
            grid = hexagonal(layout.getCellWidth(),
                             layout.getCellHeight(),
                             hexagons.getSideLength(),
                             hexagons.getStagger());
        }
        else
        {
            grid = isometric(layout.getCellWidth(), layout.getCellHeight());
        }
        return grid;
    }

    /**
     * Creates a grid.
     *
     * @param shape The shape of the cells (never {@code null}).
     * @param cellWidth The width of the box of a cell, in pixels.
     * @param cellHeight The height of the box of a cell, in pixels.
     * @param sideLength The length of the sides of a hexagon along the axis of the stagger, in pixels.
     * @param stagger The shifted rows or columns, {@code null} for none.
     * @throws IllegalArgumentException If the shape is {@code null}, or a value is refused by the layout of the shape
     *             or has no meaning for it.
     */
    public LevelGrid
    {
        Checks.notNull(shape, "Shape");
        if (shape != GridShape.HEXAGONAL && (sideLength != 0 || stagger != null))
        {
            throw new IllegalArgumentException(ERROR_HEXAGONAL + shape);
        }
        if (shape != GridShape.SQUARE)
        {
            create(shape, 1, 1, cellWidth, cellHeight, sideLength, stagger);
        }
        else if (cellWidth != 0 || cellHeight != 0)
        {
            throw new IllegalArgumentException("Cell size of a square grid: " + cellWidth + " x " + cellHeight);
        }
    }

    /**
     * Tells whether the cells are square.
     *
     * @return {@code true} for square cells, which have no layout.
     * @since 11.0.0
     */
    public boolean isSquare()
    {
        return shape == GridShape.SQUARE;
    }

    /**
     * Creates the layout of a map of this grid.
     *
     * @param width The width of the map, in cells, from {@code 1}.
     * @param height The height of the map, in cells, from {@code 1}.
     * @return The layout, {@code null} for square cells.
     * @throws IllegalArgumentException If the size is refused by the layout.
     * @since 11.0.0
     */
    public TileLayout createLayout(int width, int height)
    {
        return create(shape, width, height, cellWidth, cellHeight, sideLength, stagger);
    }

    /**
     * Creates a layout.
     *
     * @param shape The shape of the cells.
     * @param width The width of the map, in cells.
     * @param height The height of the map, in cells.
     * @param cellWidth The width of the box of a cell, in pixels.
     * @param cellHeight The height of the box of a cell, in pixels.
     * @param sideLength The length of the sides of a hexagon along the axis of the stagger, in pixels.
     * @param stagger The shifted rows or columns, {@code null} for none.
     * @return The layout, {@code null} for square cells.
     * @throws IllegalArgumentException If a value is refused by the layout.
     */
    private static TileLayout create(GridShape shape,
                                     int width,
                                     int height,
                                     int cellWidth,
                                     int cellHeight,
                                     int sideLength,
                                     TileStagger stagger)
    {
        return switch (shape)
        {
            case SQUARE -> null;
            case ISOMETRIC -> new IsometricLayout(width, height, cellWidth, cellHeight);
            case HEXAGONAL -> new HexagonalLayout(width, height, cellWidth, cellHeight, sideLength, stagger);
        };
    }
}
