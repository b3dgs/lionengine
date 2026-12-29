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
package com.b3dgs.lionengine.showcase.ridge;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The ground of a landscape: a tile map of soil and rock, written from a seed, dug by the blasts and raised by the
 * clods, its tiles shaped by the rules of its tileset at each change.
 *
 * <p>
 * The tiles are {@code 0} to {@code 15} for the soil and {@code 16} to {@code 31} for the rock, by their neighbors. The
 * soil is dug, the rock never. Nothing is solid beyond the sides and the top of the map; everything is under its
 * bottom.
 * </p>
 */
final class Ground
{
    /** First tile of the soil, the shape of a cell without neighbor. */
    static final int SOIL = 0;
    /** First tile of the rock, the shape of a cell without neighbor. */
    static final int ROCK = 16;
    /** Bit of the shape of a tile set when the cell to its north is ground. */
    static final int NORTH = 1;
    /** Parts a path is checked in by {@link #march(double, double, double, double, double)}. */
    private static final int PATH_PARTS = 16;
    /** Half of the diagonal of a square of side {@code 1}, rounded up. */
    private static final double CRATE_CORNER = 0.71;

    /** The tile map. */
    private final TileMap map;
    /** The shape drawn from the seed. */
    private final Relief relief = new Relief();

    /**
     * Creates the ground over an empty map.
     *
     * @param map The map, placed at the origin with the tiles of the tuning.
     */
    Ground(TileMap map)
    {
        super();

        this.map = map;
    }

    /**
     * Returns the tile map.
     *
     * @return The map.
     */
    TileMap getMap()
    {
        return map;
    }

    /**
     * Writes a new ground.
     *
     * @param landscape The landscape.
     * @param random The random source.
     */
    void write(Landscape landscape, RandomSource random)
    {
        relief.draw(landscape, random);
        for (int column = 0; column < Tuning.COLUMNS; column++)
        {
            final int rows = relief.getRows(column);
            for (int row = 0; row < Tuning.ROWS; row++)
            {
                if (row >= rows)
                {
                    map.clear(column, row);
                }
                else
                {
                    map.set(column, row, relief.isRock(column, row) ? ROCK : SOIL);
                }
            }
        }
        map.autoTile();
    }

    /**
     * Tells whether a point is in the ground.
     *
     * @param x The horizontal place, in meters.
     * @param y The vertical place, in meters.
     * @return {@code true} in soil, in rock or under the map.
     */
    boolean isSolid(double x, double y)
    {
        return isSolidCell(cell(x), cell(y));
    }

    /**
     * Tells whether a point is in rock.
     *
     * @param x The horizontal place, in meters.
     * @param y The vertical place, in meters.
     * @return {@code true} in rock or under the map.
     */
    boolean isRock(double x, double y)
    {
        final int column = cell(x);
        final int row = cell(y);
        return row < 0 || isInside(column, row) && map.get(column, row) >= ROCK;
    }

    /**
     * Returns the height of the surface of a column.
     *
     * @param column The column, inside the map.
     * @return The top of its highest cell of ground, in meters, {@code 0} without any.
     */
    double getSurface(int column)
    {
        return getFloor(column, Tuning.ROWS - 1);
    }

    /**
     * Returns the height of the ground under a point.
     *
     * @param x The horizontal place, in meters, the nearest column being read beyond the sides.
     * @param y The vertical place, in meters.
     * @return The top of the first cell of ground at or under the point, in meters, {@code 0} without any.
     */
    double getFloor(double x, double y)
    {
        return getFloor(Math.clamp(cell(x), 0, Tuning.COLUMNS - 1), Math.min(cell(y), Tuning.ROWS - 1));
    }

    /**
     * Tells whether a box holds no ground; a box that only touches it is free.
     *
     * @param x The horizontal center, in meters.
     * @param bottom The bottom, in meters.
     * @param width The width, in meters.
     * @param height The height, in meters.
     * @return {@code true} without ground inside.
     */
    boolean isFree(double x, double bottom, double width, double height)
    {
        final int right = lastCell(x + width / 2.0);
        final int top = lastCell(bottom + height);
        boolean free = true;
        for (int row = cell(bottom); free && row <= top; row++)
        {
            for (int column = cell(x - width / 2.0); free && column <= right; column++)
            {
                free = !isSolidCell(column, row);
            }
        }
        return free;
    }

    /**
     * Follows a small square along a segment up to the ground.
     *
     * @param x The start, horizontal place, in meters.
     * @param y The start, vertical place, in meters.
     * @param dx The horizontal move, in meters.
     * @param dy The vertical move, in meters.
     * @param half Half of the side of the square, in meters.
     * @return The part of the move before the square meets the ground, {@code 1} if it does not.
     */
    double march(double x, double y, double dx, double dy, double half)
    {
        int parts = 0;
        while (parts < PATH_PARTS && isFreeAt(x, y, dx, dy, half, parts + 1))
        {
            parts++;
        }
        return (double) parts / PATH_PARTS;
    }

    /**
     * Digs a disc: its cells of soil are emptied, the tiles around it shaped again.
     *
     * @param x The horizontal center, in meters.
     * @param y The vertical center, in meters.
     * @param radius The radius, in meters: a cell is dug when its center is within it.
     * @return The number of cells dug.
     */
    int dig(double x, double y, double radius)
    {
        int count = 0;
        final int top = Math.min(cell(y + radius), Tuning.ROWS - 1);
        final int right = Math.min(cell(x + radius), Tuning.COLUMNS - 1);
        for (int row = Math.max(0, cell(y - radius)); row <= top; row++)
        {
            for (int column = Math.max(0, cell(x - radius)); column <= right; column++)
            {
                if (isWithin(column, row, x, y, radius) && isSoil(column, row))
                {
                    map.clear(column, row);
                    count++;
                }
            }
        }
        shape(count, x, y, radius);
        return count;
    }

    /**
     * Raises a disc of soil in the empty cells, never over a cart or a crate, and shapes the tiles around it again.
     *
     * @param x The horizontal center, in meters.
     * @param y The vertical center, in meters.
     * @param radius The radius, in meters: a cell is filled when its center is within it.
     * @param carts The carts, whose boxes stay free.
     * @param crates The supply crates, whose boxes stay free.
     * @return The number of cells filled.
     */
    int heap(double x, double y, double radius, Cart[] carts, Crates crates)
    {
        int count = 0;
        final int top = Math.min(cell(y + radius), Tuning.ROWS - 1);
        final int right = Math.min(cell(x + radius), Tuning.COLUMNS - 1);
        for (int row = Math.max(0, cell(y - radius)); row <= top; row++)
        {
            for (int column = Math.max(0, cell(x - radius)); column <= right; column++)
            {
                final boolean empty = map.isEmpty(column, row) && !isTaken(column, row, carts);
                if (empty && isWithin(column, row, x, y, radius) && !isTaken(column, row, crates))
                {
                    map.set(column, row, SOIL);
                    count++;
                }
            }
        }
        shape(count, x, y, radius);
        return count;
    }

    /**
     * Shapes the tiles in and around a disc that changed.
     *
     * @param count The number of cells changed, {@code 0} to do nothing.
     * @param x The horizontal center, in meters.
     * @param y The vertical center, in meters.
     * @param radius The radius, in meters.
     */
    private void shape(int count, double x, double y, double radius)
    {
        if (count > 0)
        {
            final int left = Math.max(0, cell(x - radius) - 1);
            final int bottom = Math.max(0, cell(y - radius) - 1);
            final int right = Math.min(cell(x + radius) + 1, Tuning.COLUMNS - 1);
            final int top = Math.min(cell(y + radius) + 1, Tuning.ROWS - 1);
            map.autoTile(left, bottom, right - left + 1, top - bottom + 1);
        }
    }

    /**
     * Tells whether the square of a path is free at one of its places.
     *
     * @param x The start of the path, horizontal place, in meters.
     * @param y The start of the path, vertical place, in meters.
     * @param dx The horizontal move of the path, in meters.
     * @param dy The vertical move of the path, in meters.
     * @param half Half of the side of the square, in meters.
     * @param part The place, from {@code 0} at the start to {@value #PATH_PARTS} at the end.
     * @return {@code true} without ground in the square.
     */
    private boolean isFreeAt(double x, double y, double dx, double dy, double half, int part)
    {
        final double done = (double) part / PATH_PARTS;
        final double side = half * 2.0;
        return isFree(x + dx * done, y + dy * done - half, side, side);
    }

    /**
     * Returns the height of the first ground of a column from a cell down.
     *
     * @param column The column, inside the map.
     * @param from The row of the highest cell read.
     * @return The top of the ground, in meters, {@code 0} without any.
     */
    private double getFloor(int column, int from)
    {
        int row = from;
        while (row >= 0 && map.isEmpty(column, row))
        {
            row--;
        }
        return (row + 1) * Tuning.TILE;
    }

    /**
     * Tells whether a cell is of soil.
     *
     * @param column The column, inside the map.
     * @param row The row, inside the map.
     * @return {@code true} for soil.
     */
    private boolean isSoil(int column, int row)
    {
        final int tile = map.get(column, row);
        return tile >= SOIL && tile < ROCK;
    }

    /**
     * Tells whether a cell is ground.
     *
     * @param column The column, any.
     * @param row The row, any.
     * @return {@code true} in soil, in rock or under the map.
     */
    private boolean isSolidCell(int column, int row)
    {
        return row < 0 || isInside(column, row) && !map.isEmpty(column, row);
    }

    /**
     * Tells whether a cell overlaps the box of a cart.
     *
     * @param column The column.
     * @param row The row.
     * @param carts The carts.
     * @return {@code true} over a cart on the field.
     */
    private static boolean isTaken(int column, int row, Cart[] carts)
    {
        final double x = column * Tuning.TILE + Tuning.TILE / 2.0;
        final double y = row * Tuning.TILE + Tuning.TILE / 2.0;
        boolean taken = false;
        for (int i = 0; i < carts.length && !taken; i++)
        {
            taken = carts[i].isAlive()
                    && Math.abs(carts[i].getX() - x) < (Tuning.CART_WIDTH + Tuning.TILE) / 2.0
                    && Math.abs(carts[i].getY() - y) < (Tuning.CART_HEIGHT + Tuning.TILE) / 2.0;
        }
        return taken;
    }

    /**
     * Tells whether a cell overlaps the box of a supply crate, whatever its angle.
     *
     * @param column The column.
     * @param row The row.
     * @param crates The crates.
     * @return {@code true} over a crate on the field.
     */
    private static boolean isTaken(int column, int row, Crates crates)
    {
        final double x = column * Tuning.TILE + Tuning.TILE / 2.0;
        final double y = row * Tuning.TILE + Tuning.TILE / 2.0;
        final double reach = Tuning.CRATE_SIDE * CRATE_CORNER + Tuning.TILE / 2.0;
        boolean taken = false;
        for (int i = 0; i < crates.getCount() && !taken; i++)
        {
            final Crate crate = crates.get(i);
            taken = crate.isActive()
                    && Math.abs(crate.getX() - x) < reach
                    && Math.abs(crate.getY() - y) < reach;
        }
        return taken;
    }

    /**
     * Tells whether the center of a cell is in a disc.
     *
     * @param column The column.
     * @param row The row.
     * @param x The horizontal center of the disc, in meters.
     * @param y The vertical center of the disc, in meters.
     * @param radius The radius of the disc, in meters.
     * @return {@code true} within the radius, edge included.
     */
    private static boolean isWithin(int column, int row, double x, double y, double radius)
    {
        final double dx = column * Tuning.TILE + Tuning.TILE / 2.0 - x;
        final double dy = row * Tuning.TILE + Tuning.TILE / 2.0 - y;
        return dx * dx + dy * dy <= radius * radius;
    }

    /**
     * Tells whether a cell is in the map.
     *
     * @param column The column.
     * @param row The row.
     * @return {@code true} in the map.
     */
    private static boolean isInside(int column, int row)
    {
        return column >= 0 && column < Tuning.COLUMNS && row >= 0 && row < Tuning.ROWS;
    }

    /**
     * Returns the column or the row of a place.
     *
     * @param place The place, in meters.
     * @return The cell.
     */
    private static int cell(double place)
    {
        return (int) Math.floor(place / Tuning.TILE);
    }

    /**
     * Returns the last column or row a box reaches without only touching it.
     *
     * @param bound The right or the top of the box, in meters.
     * @return The cell.
     */
    private static int lastCell(double bound)
    {
        return (int) Math.ceil(bound / Tuning.TILE) - 1;
    }
}
