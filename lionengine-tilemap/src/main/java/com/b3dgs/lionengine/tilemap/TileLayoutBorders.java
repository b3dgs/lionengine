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

import java.util.Arrays;

import com.b3dgs.lionengine.render.Occluder;

/**
 * Borders of the solid cells of a {@link TileLayoutView}, diamonds or hexagons, as the faces of an {@link Occluder}
 * ({@link TileShadows}, ADR-0628).
 *
 * <p>
 * A border is a side of a solid cell without a solid cell behind it. It is drawn where its cell is, the ground raised
 * included; a side at the back of its cell is raised by the height of the wall too, so the borders go round the foot of
 * the walls and over their top. Where two borders that follow each other are not at the same height, a vertical face
 * joins them: the borders of a solid are always closed, and no light passes between two of them.
 * </p>
 *
 * <p>
 * The borders in line of cells side by side are one face, for diamonds only: the sides of hexagons are never in line.
 * </p>
 *
 * <p>
 * Nothing is allocated after the creation, but by the shape filled. Runtime thread, with the map.
 * </p>
 */
final class TileLayoutBorders
{
    /** The view. */
    private final TileLayoutView view;
    /** The map of the view. */
    private final TileMap map;
    /** The layout of the view. */
    private final TileLayout layout;
    /** The cells of the map, shared. */
    private final int[] cells;
    /** The number of sides of a cell. */
    private final int sides;
    /** The sides at the back of a cell, at its top on the image. */
    private final boolean[] backs;
    /** The pixels the walls of each tile rise over their cell. */
    private final int[] walls;
    /** Bound of the heights of the walls. */
    private int maxWall;
    /** The horizontal places of the corners of the last cell read. */
    private final int[] xs = new int[TileLayout.MAX_OUTLINE];
    /** The vertical places of the corners of the last cell read, Y up. */
    private final int[] ys = new int[TileLayout.MAX_OUTLINE];
    /** The left edge of the part covered, in map pixels. */
    private long left;
    /** The bottom edge of the part covered, in map pixels, Y up. */
    private long bottom;
    /** The right edge of the part covered, in map pixels. */
    private long right;
    /** The top edge of the part covered, in map pixels, Y up. */
    private long top;

    /**
     * Creates the borders of a view.
     *
     * @param view The view.
     * @param wallHeight The pixels the walls rise over their cell.
     * @throws IllegalStateException If the map of the view is closed.
     */
    TileLayoutBorders(TileLayoutView view, int wallHeight)
    {
        super();

        this.view = view;
        map = view.getMap();
        layout = view.getLayout();
        cells = map.getCells();
        sides = layout.getSides().length;
        walls = new int[map.getTileset().getTileCount()];
        Arrays.fill(walls, wallHeight);
        maxWall = wallHeight;
        backs = new boolean[sides];
        layout.getOutline(0, 0, xs, ys);
        for (int side = 0; side < sides; side++)
        {
            // Counter-clockwise, the top of a cell goes to the left.
            backs[side] = xs[(side + 1) % sides] < xs[side];
        }
    }

    /**
     * Sets the height of the walls of a tile.
     *
     * @param tile The tile.
     * @param pixels The pixels they rise over their cell.
     * @throws IndexOutOfBoundsException If the tile is not in the tileset.
     */
    void setWallHeight(int tile, int pixels)
    {
        if (tile < 0 || tile >= walls.length)
        {
            throw new IndexOutOfBoundsException("Tile " + tile + " outside [0, " + walls.length + ')');
        }
        walls[tile] = pixels;
        maxWall = Math.max(maxWall, pixels);
    }

    /**
     * Adds the borders of the cells of a visible rectangle and of a margin around it, from the top-left corner of the
     * rectangle, Y down.
     *
     * @param shape The shape that takes the borders.
     * @param x The left edge of the rectangle, in map pixels.
     * @param y The bottom edge of the rectangle, in map pixels, Y up.
     * @param width The width of the rectangle.
     * @param height The height of the rectangle.
     * @param margin The pixels around the rectangle.
     * @throws IllegalStateException If the map is closed.
     */
    void add(Occluder shape, int x, int y, int width, int height, int margin)
    {
        final Tileset tileset = map.getTileset();
        left = (long) x - margin;
        bottom = (long) y - margin;
        right = (long) x + width + margin;
        top = (long) y + height + margin;

        final long spacing = layout.getLineSpacing();
        final long lowest = bottom - view.getMaxHeight() - maxWall - layout.getCellHeight();
        final long first = Math.max(0L, Math.floorDiv(lowest, spacing) + 1L);
        final long last = Math.min(layout.getLineCount() - 1L, Math.floorDiv(top - 1L, spacing));
        for (long line = first; line <= last; line++)
        {
            addLine(shape, tileset, (int) line, x, (double) y + height);
        }
    }

    /**
     * Adds the borders of the cells covered of a depth line.
     *
     * @param shape The shape.
     * @param tileset The tileset of the map.
     * @param line The line.
     * @param originX The horizontal origin of the shape, in map pixels.
     * @param originY The vertical origin of the shape, in map pixels, Y up.
     */
    private void addLine(Occluder shape, Tileset tileset, int line, double originX, double originY)
    {
        final long start = layout.getLineLeft(line);
        final long advance = layout.getLineAdvance();
        final long first = Math.max(0L, Math.floorDiv(left - start - layout.getCellWidth(), advance) + 1L);
        final long last = Math.min(layout.getLineLength(line) - 1L, Math.floorDiv(right - start - 1L, advance));
        for (long i = first; i <= last; i++)
        {
            final int cell = layout.getLineStart(line) + (int) i * layout.getLineStep();
            if (isSolid(tileset, cell) && isCovered(cell))
            {
                addCell(shape, tileset, cell, originX, originY);
            }
        }
    }

    /**
     * Adds the borders that start at a cell.
     *
     * @param shape The shape.
     * @param tileset The tileset of the map.
     * @param cell The cell, solid and covered.
     * @param originX The horizontal origin of the shape, in map pixels.
     * @param originY The vertical origin of the shape, in map pixels, Y up.
     */
    private void addCell(Occluder shape, Tileset tileset, int cell, double originX, double originY)
    {
        for (int side = 0; side < sides; side++)
        {
            if (isBorder(tileset, cell, side) && follow(tileset, cell, side, -1) == TileLayout.NONE)
            {
                addFace(shape, tileset, cell, side, originX, originY);
            }
        }
    }

    /**
     * Adds a border, with those in line after it, and the vertical face that joins it to the next one.
     *
     * @param shape The shape.
     * @param tileset The tileset of the map.
     * @param cell The first cell of the border.
     * @param side The side.
     * @param originX The horizontal origin of the shape, in map pixels.
     * @param originY The vertical origin of the shape, in map pixels, Y up.
     */
    private void addFace(Occluder shape, Tileset tileset, int cell, int side, double originX, double originY)
    {
        int last = cell;
        int next = cell;
        while (next != TileLayout.NONE)
        {
            last = next;
            next = follow(tileset, last, side, 1);
        }
        final int raise = getRaise(cell, side);
        // The corners turn counter-clockwise: a face has its solid on the right, so it goes the other way.
        final int corner = (side + 1) % sides;
        layout.getOutline(layout.getColumn(last), layout.getRow(last), xs, ys);
        final double startX = xs[corner] - originX;
        final double startY = originY - ys[corner] - raise;
        layout.getOutline(layout.getColumn(cell), layout.getRow(cell), xs, ys);
        final double endX = xs[side] - originX;
        final double ground = originY - ys[side];
        shape.addFace(startX, startY, endX, ground - raise);

        final int joined = getNextRaise(tileset, cell, side);
        if (joined != raise)
        {
            shape.addFace(endX, ground - raise, endX, ground - joined);
        }
    }

    /**
     * Returns the height of the border that follows another one round the solid, from the first corner of its side.
     *
     * @param tileset The tileset of the map.
     * @param cell The cell of the border.
     * @param side The side of the border.
     * @return The pixels the next border is raised by.
     */
    private int getNextRaise(Tileset tileset, int cell, int side)
    {
        int current = cell;
        int next = (side + sides - 1) % sides;
        // Turns round the corner through the solid cells; it ends at the empty one behind the border at the latest.
        while (!isBorder(tileset, current, next))
        {
            current = layout.getNeighbor(current, next);
            next = (next + sides / 2 + sides - 1) % sides;
        }
        return getRaise(current, next);
    }

    /**
     * Returns the cell whose border goes on in line with the one of a cell.
     *
     * @param tileset The tileset of the map.
     * @param cell The cell, with a border on the side.
     * @param side The side.
     * @param way {@code 1} for the cell after its end, {@code -1} for the one before its start.
     * @return The cell, {@link TileLayout#NONE} if the border stops there.
     */
    private int follow(Tileset tileset, int cell, int side, int way)
    {
        int found = TileLayout.NONE;
        if (sides == TileLayout.DIAMOND)
        {
            final int next = layout.getNeighbor(cell, (side + sides + way) % sides);
            if (isSolid(tileset, next)
                && isCovered(next)
                && isBorder(tileset, next, side)
                && getRaise(next, side) == getRaise(cell, side))
            {
                found = next;
            }
        }
        return found;
    }

    /**
     * Tells whether a side of a solid cell is a border.
     *
     * @param tileset The tileset of the map.
     * @param cell The cell, solid.
     * @param side The side.
     * @return {@code true} if there is no solid cell behind the side.
     */
    private boolean isBorder(Tileset tileset, int cell, int side)
    {
        return !isSolid(tileset, layout.getNeighbor(cell, side));
    }

    /**
     * Tells whether a cell is solid.
     *
     * @param tileset The tileset of the map.
     * @param cell The cell, {@link TileLayout#NONE} outside the map.
     * @return {@code true} if it is in the map and its tile is solid.
     */
    private boolean isSolid(Tileset tileset, int cell)
    {
        final int tile = cell == TileLayout.NONE ? TileMap.EMPTY : TileCells.tileOf(cells[cell]);
        return tile != TileMap.EMPTY && tileset.getCollisionUnchecked(tile) == TileCollision.SOLID;
    }

    /**
     * Tells whether a solid cell, with its wall, is in the part covered.
     *
     * @param cell The cell, solid.
     * @return {@code true} if the box of its shape, raised and with its wall, touches this part.
     */
    private boolean isCovered(int cell)
    {
        final int tx = layout.getColumn(cell);
        final int ty = layout.getRow(cell);
        final long cellLeft = layout.getCellLeft(tx, ty);
        final long cellBottom = (long) layout.getCellBottom(tx, ty) + view.heightOf(cell);
        final boolean across = cellLeft < right && cellLeft + layout.getCellWidth() > left;
        return across && cellBottom < top && cellBottom + layout.getCellHeight() + getWall(cell) > bottom;
    }

    /**
     * Returns the pixels a side of a solid cell is drawn higher by.
     *
     * @param cell The cell, solid.
     * @param side The side.
     * @return The height of its ground, and the one of its wall for a side at the back.
     */
    private int getRaise(int cell, int side)
    {
        return view.heightOf(cell) + (backs[side] ? getWall(cell) : 0);
    }

    /**
     * Returns the height of the wall of a solid cell.
     *
     * @param cell The cell, solid.
     * @return The pixels it rises over the cell.
     */
    private int getWall(int cell)
    {
        return walls[cells[cell] & TileCells.TILE_MASK];
    }
}
