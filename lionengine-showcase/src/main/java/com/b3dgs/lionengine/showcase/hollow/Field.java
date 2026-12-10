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
import com.b3dgs.lionengine.physics.Circle;
import com.b3dgs.lionengine.physics.Ray;
import com.b3dgs.lionengine.physics.RayHit;
import com.b3dgs.lionengine.physics.ShapeQuery;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The ground of one hunt: the cells of the level and its props, whose state the hunt changes (a barrel breaks).
 *
 * <p>
 * It is the grid of the paths of the monsters, where the cell of a tree or of a standing barrel is closed, and the
 * shape query of the collision, where the solid tiles are whole cells and a prop is a small box at its foot: the
 * soldier walks behind the top of a tree and is stopped by its trunk only. It also gives what stops an arrow, to the
 * ray casts of {@link ShotPath}: the walls of {@link #queryWalls(Box, Box[])} and the barrels of
 * {@link #castBarrel(double, double, double, double, double, RayHit)}. The props keep the order of the level, from the
 * farthest to the nearest, which is the order they are drawn in.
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
    /** The circle of the barrel a ray is tested against, reused. */
    private final Circle barrelShape = new Circle();
    /** The contact of a ray with a barrel, reused. */
    private final RayHit barrelHit = new RayHit();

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
        int found = shrink(things.query(area, results), results, area);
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
     * Shrinks the whole cells of the simple props (a rock, a bush, a stump) found by the map to their visible base,
     * and drops those whose base no longer overlaps the area.
     *
     * @param count The count the map found, possibly greater than the boxes written.
     * @param results The boxes written by the map.
     * @param area The area.
     * @return The count of shapes left.
     */
    private int shrink(int count, Box[] results, Box area)
    {
        final int written = Math.min(count, results.length);
        int kept = 0;
        for (int i = 0; i < written; i++)
        {
            final Box box = results[i];
            final int column = (int) Math.floor(box.getX());
            final int row = (int) Math.floor(box.getY());
            final int tile = things.get(column, row);
            final double boxWidth = Tiles.getFootprintWidth(tile);
            final double boxHeight = Tiles.getFootprintHeight(tile);
            if (boxWidth < 1.0 || boxHeight < 1.0)
            {
                box.set(column + HALF, row + boxHeight * HALF, boxWidth, boxHeight);
            }
            if (box.overlaps(area))
            {
                results[kept].set(box);
                kept++;
            }
        }
        return count - written + kept;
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
     * Finds the shapes that stop an arrow overlapping an area, a {@link ShapeQuery} for a
     * {@link com.b3dgs.lionengine.physics.RayCaster}: the cells
     * outside the map and the tall tiles, whole, and the trunk of each tree (a box {@code 2 x}
     * {@value #TRUNK_WIDTH} m wide and {@code 2 x} {@value #TRUNK_HEIGHT} m high around the middle of its box, inside
     * its cell). An arrow flies over the water, the low things and the barrels, which it strikes as circles
     * ({@link #castBarrel(double, double, double, double, double, RayHit)}).
     *
     * @param area The area, in meters.
     * @param results The boxes receiving the shapes, row by row from the bottom.
     * @return The number of shapes overlapping the area, possibly greater than {@code results.length}.
     */
    int queryWalls(Box area, Box[] results)
    {
        final int firstX = (int) Math.floor(area.getMinX());
        final int lastX = (int) Math.floor(area.getMaxX());
        final int firstY = (int) Math.floor(area.getMinY());
        final int lastY = (int) Math.floor(area.getMaxY());
        int found = 0;
        for (int row = firstY; row <= lastY; row++)
        {
            for (int column = firstX; column <= lastX; column++)
            {
                if (isWall(column, row) && overlaps(column, column + 1.0, row, row + 1.0, area))
                {
                    writeBox(results, found, column, column + 1.0, row, row + 1.0);
                    found++;
                }
                found = writeTrunk(column, row, area, results, found);
            }
        }
        return found;
    }

    /**
     * Writes the box of the trunk standing in a cell in the results, if it overlaps an area.
     *
     * @param column The column, any value.
     * @param row The row, any value.
     * @param area The area.
     * @param results The boxes.
     * @param found The shapes found so far.
     * @return The shapes found, the trunk included.
     */
    private int writeTrunk(int column, int row, Box area, Box[] results, int found)
    {
        final int index = isInside(column, row) ? cells[row * width + column] : NONE;
        int count = found;
        if (index != NONE && kinds[index] != PropKind.BARREL)
        {
            final double middle = ys[index] - DROP;
            final double bottom = Math.max(row, middle - TRUNK_HEIGHT);
            final double top = Math.min(row + 1.0, middle + TRUNK_HEIGHT);
            final double left = xs[index] - TRUNK_WIDTH;
            final double right = xs[index] + TRUNK_WIDTH;
            if (overlaps(left, right, bottom, top, area))
            {
                writeBox(results, count, left, right, bottom, top);
                count++;
            }
        }
        return count;
    }

    /**
     * Tells whether a cell stops an arrow whole: outside the map, or a tall tile.
     *
     * @param column The column, any value.
     * @param row The row, any value.
     * @return {@code true} if the cell stops an arrow.
     */
    private boolean isWall(int column, int row)
    {
        return !isInside(column, row) || !things.isEmpty(column, row) && Tiles.isTall(things.get(column, row));
    }

    /**
     * Tells whether a cell is in the map.
     *
     * @param column The column, any value.
     * @param row The row, any value.
     * @return {@code true} if the cell is in the map.
     */
    private boolean isInside(int column, int row)
    {
        return column >= 0 && column < width && row >= 0 && row < height;
    }

    /**
     * Tells whether a box overlaps an area, by the strict test of {@link Box#overlaps(Box)}.
     *
     * @param minX The left side of the box, in meters.
     * @param maxX The right side of the box, in meters.
     * @param minY The bottom of the box, in meters.
     * @param maxY The top of the box, in meters.
     * @param area The area.
     * @return {@code true} if they overlap.
     */
    private static boolean overlaps(double minX, double maxX, double minY, double maxY, Box area)
    {
        return Box.overlaps(minX, maxX, area.getMinX(), area.getMaxX())
               && Box.overlaps(minY, maxY, area.getMinY(), area.getMaxY());
    }

    /**
     * Writes a box given by its sides in the results, if there is room for it.
     *
     * @param results The boxes.
     * @param at The place of the box in the results.
     * @param minX The left side, in meters.
     * @param maxX The right side, in meters.
     * @param minY The bottom, in meters.
     * @param maxY The top, in meters.
     */
    private static void writeBox(Box[] results, int at, double minX, double maxX, double minY, double maxY)
    {
        if (at < results.length)
        {
            results[at].set((minX + maxX) * HALF, (minY + maxY) * HALF, maxX - minX, maxY - minY);
        }
    }

    /**
     * Finds the first standing barrel a ray meets, each barrel being a circle around its foot.
     *
     * @param x The horizontal coordinate of the origin, in meters.
     * @param y The vertical coordinate of the origin, in meters.
     * @param dx The horizontal part of the displacement, in meters.
     * @param dy The vertical part of the displacement, in meters.
     * @param reach The radius of the circle of a barrel, in meters.
     * @param hit The hit receiving the first contact, unchanged if none.
     * @return The barrel, as a prop, the first one met (on a tie, the first one row by row from the bottom); a negative
     *         value if the ray meets none.
     */
    int castBarrel(double x, double y, double dx, double dy, double reach, RayHit hit)
    {
        final int firstX = Math.max(0, (int) Math.floor(Math.min(x, x + dx) - reach));
        final int lastX = Math.min(width - 1, (int) Math.floor(Math.max(x, x + dx) + reach));
        final int firstY = Math.max(0, (int) Math.floor(Math.min(y, y + dy) - reach));
        final int lastY = Math.min(height - 1, (int) Math.floor(Math.max(y, y + dy) + reach));
        int nearest = NONE;
        for (int row = firstY; row <= lastY; row++)
        {
            for (int column = firstX; column <= lastX; column++)
            {
                final int index = cells[row * width + column];
                final boolean met = meetsBarrel(index, x, y, dx, dy, reach);
                if (met && (nearest == NONE || barrelHit.getFraction() < hit.getFraction()))
                {
                    hit.set(barrelHit);
                    nearest = index;
                }
            }
        }
        return nearest;
    }

    /**
     * Tells whether a ray meets a standing barrel, its contact being written into the barrel hit.
     *
     * @param index The prop standing in the cell tested, {@link #NONE} if none.
     * @param x The horizontal coordinate of the origin, in meters.
     * @param y The vertical coordinate of the origin, in meters.
     * @param dx The horizontal part of the displacement, in meters.
     * @param dy The vertical part of the displacement, in meters.
     * @param reach The radius of the circle of a barrel, in meters.
     * @return {@code true} if the prop is a barrel and the ray meets it.
     */
    private boolean meetsBarrel(int index, double x, double y, double dx, double dy, double reach)
    {
        if (index == NONE || kinds[index] != PropKind.BARREL)
        {
            return false;
        }
        barrelShape.set(xs[index], ys[index], reach);
        return Ray.circle(x, y, dx, dy, barrelShape, barrelHit);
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
