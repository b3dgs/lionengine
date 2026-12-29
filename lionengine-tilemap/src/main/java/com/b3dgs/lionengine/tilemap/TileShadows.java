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
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Occluder;

/**
 * Shadows of the solid tiles of a {@link TileMap}: gives the last lighting stage of a buffer the border of the solid
 * cells around a view, so that the lights stop at the walls and at the ground of a level (ADR-0603, REQ-SPRITE-023).
 *
 * <p>
 * A cell is solid when its tile is {@link TileCollision#SOLID}; one-way platforms and slopes stop no light. A solid
 * cell is lit itself, and so are the solid cells behind it: the shadow starts where the light leaves the solid. Two
 * solid cells side by side have no border between them, and the borders in line are one edge. The outside of the map is
 * not solid. The cells are the rectangles {@link TileMap#render(CommandBuffer, int, int, int, int)} draws: a map drawn
 * by a {@link TileLayoutView} on isometric or hexagonal cells has other borders, which the game gives as faces of an
 * {@link Occluder}.
 * </p>
 *
 * <p>
 * The shape is read again from the cells at each {@link #render(CommandBuffer, int, int, int, int, int)}, so a tile
 * destroyed or placed changes the shadows of the next frame. The buffer refers to it until its next
 * {@link CommandBuffer#clear()}: two views of a frame, or two maps, are two instances. The instance keeps the map
 * without owning it. Nothing is allocated once the shape fits the view. Not thread-safe: runtime thread, with the map.
 * </p>
 *
 * @since 11.0.0
 */
public final class TileShadows
{
    /** Start of a run of borders when there is none. */
    private static final int NONE = -1;

    /** The map. */
    private final TileMap map;
    /** The borders of the solid cells of the last view, from the bottom-left corner of its first cell. */
    private final Occluder borders = new Occluder();

    /**
     * Creates the shadows of a map.
     *
     * @param map The map (never {@code null}).
     * @throws IllegalArgumentException If the map is {@code null}.
     */
    public TileShadows(TileMap map)
    {
        super();

        Checks.notNull(map, "Map");
        this.map = map;
    }

    /**
     * Gives the last lighting stage the borders of the solid cells of a visible rectangle of the map and of a margin
     * around it, at the place {@link TileMap#render(CommandBuffer, int, int, int, int)} draws these cells. A solid cell
     * outside the rectangle and its margin stops no light: the margin is the distance at which a wall out of view still
     * casts its shadow into the view, at most the largest radius of the lights.
     *
     * @param commands The command buffer of the frame, its last stage a lighting (never {@code null}).
     * @param x The left edge of the visible rectangle, in map pixels from the left edge of the map (any value).
     * @param y The bottom edge of the visible rectangle, in map pixels from the bottom edge of the map, Y up (any
     *            value).
     * @param width The width of the visible rectangle in pixels, usually the viewport width (positive).
     * @param height The height of the visible rectangle in pixels, usually the viewport height (positive).
     * @param margin The pixels also covered around the rectangle, zero or positive.
     * @throws IllegalArgumentException If {@code commands} is {@code null}, a size is not positive or the margin is
     *             negative; nothing is added.
     * @throws IllegalStateException If the map is closed, or the last stage of the buffer is not a lighting; nothing is
     *             added.
     */
    public void render(CommandBuffer commands, int x, int y, int width, int height, int margin)
    {
        Checks.notNull(commands, "Commands");
        Checks.positive(width, "Shadow width");
        Checks.positive(height, "Shadow height");
        Checks.notNegative(margin, "Shadow margin");

        final int tileWidth = map.getTileWidth();
        final int tileHeight = map.getTileHeight();
        final long left = (long) x - margin;
        final long bottom = (long) y - margin;
        final int firstColumn = (int) TileCells.firstTile(left, tileWidth, 0);
        final int columns = (int) TileCells.lastTile(left, width + 2L * margin, tileWidth, 0, map.getWidth())
                            - firstColumn
                            + 1;
        final int firstRow = (int) TileCells.firstTile(bottom, tileHeight, 0);
        final int rows = (int) TileCells.lastTile(bottom, height + 2L * margin, tileHeight, 0, map.getHeight())
                         - firstRow
                         + 1;
        borders.clear();
        for (int row = 0; row < rows; row++)
        {
            addRow(firstColumn, firstRow + row, columns, row, 1);
            addRow(firstColumn, firstRow + row, columns, row, -1);
        }
        for (int column = 0; column < columns; column++)
        {
            addColumn(firstColumn + column, firstRow, rows, column, 1);
            addColumn(firstColumn + column, firstRow, rows, column, -1);
        }
        commands.occluder(borders,
                          (float) ((long) firstColumn * tileWidth - x),
                          (float) ((long) y + height - (long) firstRow * tileHeight));
    }

    /**
     * Adds the borders of a row of cells on one of its sides.
     *
     * @param firstColumn The first cell of the row.
     * @param ty The row.
     * @param columns The number of cells.
     * @param row The place of the row in the shape.
     * @param side The side: {@code 1} for the top, {@code -1} for the bottom.
     */
    private void addRow(int firstColumn, int ty, int columns, int row, int side)
    {
        final int tileWidth = map.getTileWidth();
        final double place = (double) (-(long) (row + Math.max(0, side)) * map.getTileHeight());
        int start = NONE;
        for (int column = 0; column <= columns; column++)
        {
            final int tx = firstColumn + column;
            final boolean border = column < columns && isSolid(tx, ty) && !isSolid(tx, ty + side);
            if (border && start == NONE)
            {
                start = column;
            }
            else if (!border && start != NONE)
            {
                final double from = (double) start * tileWidth;
                final double to = (double) column * tileWidth;
                borders.addFace(side > 0 ? from : to, place, side > 0 ? to : from, place);
                start = NONE;
            }
        }
    }

    /**
     * Adds the borders of a column of cells on one of its sides.
     *
     * @param tx The column.
     * @param firstRow The first cell of the column.
     * @param rows The number of cells.
     * @param column The place of the column in the shape.
     * @param side The side: {@code 1} for the right, {@code -1} for the left.
     */
    private void addColumn(int tx, int firstRow, int rows, int column, int side)
    {
        final int tileHeight = map.getTileHeight();
        final double place = (double) (column + Math.max(0, side)) * map.getTileWidth();
        int start = NONE;
        for (int row = 0; row <= rows; row++)
        {
            final int ty = firstRow + row;
            final boolean border = row < rows && isSolid(tx, ty) && !isSolid(tx + side, ty);
            if (border && start == NONE)
            {
                start = row;
            }
            else if (!border && start != NONE)
            {
                final double from = (double) (-(long) start * tileHeight);
                final double to = (double) (-(long) row * tileHeight);
                borders.addFace(place, side > 0 ? to : from, place, side > 0 ? from : to);
                start = NONE;
            }
        }
    }

    /**
     * Tells whether a cell is solid.
     *
     * @param tx The column of the cell, in the map or not.
     * @param ty The row of the cell, in the map or not.
     * @return {@code true} if it is in the map and its tile is solid.
     */
    private boolean isSolid(int tx, int ty)
    {
        if (tx < 0 || ty < 0 || tx >= map.getWidth() || ty >= map.getHeight())
        {
            return false;
        }
        final int tile = map.get(tx, ty);
        return tile != TileMap.EMPTY && map.getTileset().getCollisionUnchecked(tile) == TileCollision.SOLID;
    }
}
