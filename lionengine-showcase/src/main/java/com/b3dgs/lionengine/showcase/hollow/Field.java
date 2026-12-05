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
package com.b3dgs.lionengine.showcase.hollow;

import java.util.Arrays;
import java.util.List;

import com.b3dgs.lionengine.pathfinding.PathGrid;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.ShapeQuery;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The ground of one hunt: the cells of the level and its props, whose state the hunt changes (a barrel breaks).
 *
 * <p>
 * It is the grid of the paths of the monsters, where the cell of a tree or of a standing barrel is closed, and the
 * shape query of the collision, where the solid tiles are whole cells and a prop is a small box at its foot: the
 * soldier walks behind the top of a tree and is stopped by its trunk only. The props keep the order of the level,
 * from the farthest to the nearest, which is the order they are drawn in.
 * </p>
 */
final class Field implements PathGrid, ShapeQuery
{
    /** Distance of the foot of a prop under the middle of its cell, in meters: where it is drawn from and sorted by. */
    static final double FOOT = 0.2;
    /** Width of the box of a trunk, in meters. */
    private static final double TRUNK_WIDTH = 0.36;
    /** Height of the box of a trunk, in meters. */
    private static final double TRUNK_HEIGHT = 0.3;
    /** Width of the box of a barrel, in meters. */
    private static final double BARREL_WIDTH = 0.52;
    /** Height of the box of a barrel, in meters. */
    private static final double BARREL_HEIGHT = 0.44;
    /** Distance of the middle of a box under the middle of its cell, in meters. */
    private static final double DROP = 0.1;
    /** Half of a size. */
    private static final double HALF = 0.5;
    /** No prop in a cell. */
    private static final int NONE = -1;

    /** What stands on the ground: the solid tiles. */
    private final TileMap things;
    /** Width, in tiles. */
    private final int width;
    /** Height, in tiles. */
    private final int height;
    /** The cells a walker can enter, row by row from the bottom. */
    private final boolean[] passable;
    /** The prop standing in each cell, row by row from the bottom; {@link #NONE} where there is none. */
    private final int[] cells;
    /** Kind of each prop. */
    private final PropKind[] kinds;
    /** Horizontal position of each prop, in meters. */
    private final double[] xs;
    /** Vertical position of each prop, in meters. */
    private final double[] ys;
    /** Health left of each prop; only a barrel loses it. */
    private final int[] healths;
    /** The fires, as indices of props. */
    private final int[] fires;

    /**
     * Creates the ground of a hunt: every barrel stands.
     *
     * @param level The level.
     */
    Field(Level level)
    {
        things = level.getThings();
        width = level.getWidth();
        height = level.getHeight();
        passable = new boolean[width * height];
        cells = new int[width * height];
        Arrays.fill(cells, NONE);
        for (int y = 0; y < height; y++)
        {
            for (int x = 0; x < width; x++)
            {
                passable[y * width + x] = level.isPassable(x, y);
            }
        }
        final List<Level.Prop> props = level.getProps();
        final int count = props.size();
        kinds = new PropKind[count];
        xs = new double[count];
        ys = new double[count];
        healths = new int[count];
        for (int i = 0; i < count; i++)
        {
            final Level.Prop prop = props.get(i);
            kinds[i] = prop.kind();
            xs[i] = prop.x();
            ys[i] = prop.y();
            healths[i] = Tuning.BARREL_HEALTH;
            if (prop.kind().isStanding())
            {
                final int cell = (int) Math.floor(prop.y()) * width + (int) Math.floor(prop.x());
                cells[cell] = i;
                passable[cell] = false;
            }
        }
        fires = fires(kinds);
    }

    /**
     * Lists the fires.
     *
     * @param kinds The kind of each prop.
     * @return The fires, as indices of props.
     */
    private static int[] fires(PropKind[] kinds)
    {
        int count = 0;
        for (final PropKind kind : kinds)
        {
            if (kind == PropKind.FIRE)
            {
                count++;
            }
        }
        final int[] fires = new int[count];
        int next = 0;
        for (int i = 0; i < kinds.length; i++)
        {
            if (kinds[i] == PropKind.FIRE)
            {
                fires[next] = i;
                next++;
            }
        }
        return fires;
    }

    @Override
    public int getWidth()
    {
        return width;
    }

    @Override
    public int getHeight()
    {
        return height;
    }

    @Override
    public boolean isPassable(int x, int y)
    {
        return passable[y * width + x];
    }

    /**
     * Tells whether a walker can stand in a cell.
     *
     * @param x The column, any value.
     * @param y The row, any value.
     * @return {@code true} if the cell is in the map and open.
     */
    boolean isFree(int x, int y)
    {
        final boolean inside = x >= 0 && x < width && y >= 0 && y < height;
        return inside && passable[y * width + x];
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * The solid tiles first, as the map finds them, then the box of each standing prop that overlaps the area.
     * </p>
     */
    @Override
    public int query(Box area, Box[] results)
    {
        int found = things.query(area, results);
        final int firstX = Math.max(0, (int) Math.floor(area.getMinX()));
        final int lastX = Math.min(width - 1, (int) Math.floor(area.getMaxX()));
        final int firstY = Math.max(0, (int) Math.floor(area.getMinY()));
        final int lastY = Math.min(height - 1, (int) Math.floor(area.getMaxY()));
        for (int y = firstY; y <= lastY; y++)
        {
            for (int x = firstX; x <= lastX; x++)
            {
                final int index = cells[y * width + x];
                if (index != NONE && overlaps(index, area))
                {
                    write(index, results, found);
                    found++;
                }
            }
        }
        return found;
    }

    /**
     * Writes the box of a prop in the results, if there is room for it.
     *
     * @param index The prop.
     * @param results The boxes.
     * @param at The place of the box in the results.
     */
    private void write(int index, Box[] results, int at)
    {
        if (at < results.length)
        {
            results[at].set(xs[index], ys[index] - DROP, getBoxWidth(index), getBoxHeight(index));
        }
    }

    /**
     * Tells whether the box of a prop overlaps an area.
     *
     * @param index The prop.
     * @param area The area.
     * @return {@code true} if they overlap.
     */
    private boolean overlaps(int index, Box area)
    {
        final double halfWidth = getBoxWidth(index) * HALF;
        final double halfHeight = getBoxHeight(index) * HALF;
        final double y = ys[index] - DROP;
        return Box.overlaps(xs[index] - halfWidth, xs[index] + halfWidth, area.getMinX(), area.getMaxX())
               && Box.overlaps(y - halfHeight, y + halfHeight, area.getMinY(), area.getMaxY());
    }

    /**
     * Returns the width of the box of a prop.
     *
     * @param index The prop.
     * @return The width, in meters.
     */
    private double getBoxWidth(int index)
    {
        return kinds[index] == PropKind.BARREL ? BARREL_WIDTH : TRUNK_WIDTH;
    }

    /**
     * Returns the height of the box of a prop.
     *
     * @param index The prop.
     * @return The height, in meters.
     */
    private double getBoxHeight(int index)
    {
        return kinds[index] == PropKind.BARREL ? BARREL_HEIGHT : TRUNK_HEIGHT;
    }

    /**
     * Tells whether an arrow stops at a place: outside the map, in a tall tile, or in a trunk. It flies over the
     * water and the low things.
     *
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @return {@code true} if the arrow stops there.
     */
    boolean stops(double x, double y)
    {
        final int column = (int) Math.floor(x);
        final int row = (int) Math.floor(y);
        final boolean inside = column >= 0 && column < width && row >= 0 && row < height;
        boolean stopped = !inside;
        if (inside)
        {
            final int index = cells[row * width + column];
            final boolean trunk = index != NONE && kinds[index] != PropKind.BARREL
                                  && Math.abs(x - xs[index]) < TRUNK_WIDTH
                                  && Math.abs(y - ys[index] + DROP) < TRUNK_HEIGHT;
            stopped = trunk || !things.isEmpty(column, row) && Tiles.isTall(things.get(column, row));
        }
        return stopped;
    }

    /**
     * Finds the standing barrel nearest to a place.
     *
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @param reach The farthest a barrel may be, in meters.
     * @return The barrel, as a prop; a negative value if none is that near.
     */
    int getBarrel(double x, double y, double reach)
    {
        final int span = (int) Math.ceil(reach);
        final int column = (int) Math.floor(x);
        final int row = (int) Math.floor(y);
        int nearest = NONE;
        double least = reach;
        for (int cy = Math.max(0, row - span); cy <= Math.min(height - 1, row + span); cy++)
        {
            for (int cx = Math.max(0, column - span); cx <= Math.min(width - 1, column + span); cx++)
            {
                final int index = cells[cy * width + cx];
                final boolean barrel = index != NONE && kinds[index] == PropKind.BARREL;
                if (barrel && Math.hypot(xs[index] - x, ys[index] - y) <= least)
                {
                    least = Math.hypot(xs[index] - x, ys[index] - y);
                    nearest = index;
                }
            }
        }
        return nearest;
    }

    /**
     * Strikes a barrel.
     *
     * @param index The barrel, as a prop.
     * @param damage The damage of the blow.
     * @return {@code true} if the barrel breaks: its cell opens, and nothing stops there anymore.
     */
    boolean strike(int index, int damage)
    {
        final boolean standing = kinds[index] == PropKind.BARREL && healths[index] > 0;
        boolean broken = false;
        if (standing)
        {
            healths[index] -= damage;
            broken = healths[index] <= 0;
            if (broken)
            {
                final int cell = (int) Math.floor(ys[index]) * width + (int) Math.floor(xs[index]);
                cells[cell] = NONE;
                passable[cell] = true;
            }
        }
        return broken;
    }

    /**
     * Tells whether a place is in a fire.
     *
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @return {@code true} if who stands there burns.
     */
    boolean burns(double x, double y)
    {
        return isFireNear(x, y, Tuning.FIRE_RADIUS);
    }

    /**
     * Tells whether a fire burns near a place.
     *
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @param distance The farthest the fire may be, in meters.
     * @return {@code true} if a fire is that near.
     */
    boolean isFireNear(double x, double y, double distance)
    {
        boolean near = false;
        for (int i = 0; i < fires.length && !near; i++)
        {
            final int index = fires[i];
            near = Math.hypot(xs[index] - x, ys[index] - y) <= distance;
        }
        return near;
    }

    /**
     * Returns the count of props.
     *
     * @return The count, the broken barrels included.
     */
    int getCount()
    {
        return kinds.length;
    }

    /**
     * Returns the kind of a prop.
     *
     * @param index The prop.
     * @return The kind.
     */
    PropKind getKind(int index)
    {
        return kinds[index];
    }

    /**
     * Returns the horizontal position of a prop.
     *
     * @param index The prop.
     * @return The middle of its cell, in meters.
     */
    double getX(int index)
    {
        return xs[index];
    }

    /**
     * Returns the vertical position of a prop.
     *
     * @param index The prop.
     * @return The middle of its cell, in meters.
     */
    double getY(int index)
    {
        return ys[index];
    }

    /**
     * Tells whether a prop is broken.
     *
     * @param index The prop.
     * @return {@code true} for a barrel once broken.
     */
    boolean isBroken(int index)
    {
        return healths[index] <= 0;
    }
}
