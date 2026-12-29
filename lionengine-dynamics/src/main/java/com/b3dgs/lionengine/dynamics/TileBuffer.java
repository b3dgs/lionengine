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
package com.b3dgs.lionengine.dynamics;

import java.util.Arrays;

import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.BoxBuffer;
import com.b3dgs.lionengine.physics.ConvexShape;
import com.b3dgs.lionengine.physics.OrientedBox;
import com.b3dgs.lionengine.physics.ShapeQuery;
import com.b3dgs.lionengine.physics.SidedBox;
import com.b3dgs.lionengine.physics.Slope;
import com.b3dgs.lionengine.physics.TileShapes;
import com.b3dgs.lionengine.physics.TileSides;

/**
 * The tiles found by a query, sorted by their center: ascending {@code y}, then {@code x}, then {@code kind}, the order
 * of the tile contacts (REQ-DYN-003, REQ-DYN-007, ADR-0227, ADR-0591). The query of a tile map does not promise a fixed
 * order, so the contacts would depend on it otherwise.
 *
 * <p>
 * A plain {@link ShapeQuery} gives solid boxes only; {@link TileShapes} gives also its platforms, its slopes and its
 * cells solid on some sides. The buffer grows to the largest query, then allocates nothing.
 * </p>
 */
final class TileBuffer
{
    /** A box solid on every side. */
    static final int SOLID = 0;
    /** A box solid from above only. */
    static final int PLATFORM = 1;
    /** A slope, solid under its surface. */
    static final int SLOPE = 2;
    /** A box solid on some of its sides. */
    static final int SIDED = 3;
    /** No tile. */
    static final int NONE = -1;

    /** The values of a tile: its center and its size. */
    private static final int STRIDE = 4;
    /** The place of the width in the values. */
    private static final int WIDTH = 2;
    /** The place of the height in the values. */
    private static final int HEIGHT = 3;
    /** No box to write in, to count the shapes. */
    private static final Slope[] NO_SLOPES = new Slope[0];

    /** The tiles last read whole, {@code null} before. */
    private TileShapes whole;
    /** The query of their platforms. */
    private ShapeQuery platforms;
    /** The boxes of the query under way. */
    private final BoxBuffer boxes = new BoxBuffer();
    /** The slopes of the query. */
    private Slope[] slopes = NO_SLOPES;
    /** The sided cells of the query. */
    private SidedBox[] cells = new SidedBox[0];
    /** The outline of a slope. */
    private final SlopeOutline outline = new SlopeOutline();
    /** The box of any other tile. */
    private final OrientedBox box = new OrientedBox(0.0, 0.0, 1.0, 1.0, 0.0);
    /** The centers and sizes, in the order found. */
    private double[] values = new double[0];
    /** The kinds, in the order found, ascending. */
    private int[] kinds = new int[0];
    /** The index of the slope or of the cell in its buffer. */
    private int[] sources = new int[0];
    /** The tiles in the sorted order. */
    private int[] order = new int[0];
    /** The number of tiles. */
    private int count;
    /** Whether a slope was found. */
    private boolean sloped;

    /**
     * Creates an empty buffer.
     */
    TileBuffer()
    {
        super();
    }

    /**
     * Finds and sorts the tiles overlapping an area.
     *
     * @param query The tiles, whole when they are {@link TileShapes}.
     * @param area The area, in meters.
     * @return The number of tiles found.
     */
    int query(ShapeQuery query, Box area)
    {
        count = 0;
        sloped = false;
        addBoxes(boxes.query(query, area), SOLID);
        if (query instanceof final TileShapes shapes)
        {
            if (shapes != whole)
            {
                whole = shapes;
                platforms = shapes::queryPlatforms;
            }
            addBoxes(boxes.query(platforms, area), PLATFORM);
            addSlopes(shapes, area);
            addCells(shapes, area);
        }
        for (int t = 0; t < count; t++)
        {
            int j = t;
            while (j > 0 && before(t, order[j - 1]))
            {
                order[j] = order[j - 1];
                j--;
            }
            order[j] = t;
        }
        return count;
    }

    /**
     * Returns the kind of a tile.
     *
     * @param rank The rank in the sorted order.
     * @return {@link #SOLID}, {@link #PLATFORM}, {@link #SLOPE} or {@link #SIDED}.
     */
    int getKind(int rank)
    {
        return kinds[order[rank]];
    }

    /**
     * Returns the horizontal coordinate of the center of a tile.
     *
     * @param rank The rank in the sorted order.
     * @return The coordinate, in meters.
     */
    double getX(int rank)
    {
        return values[order[rank] * STRIDE];
    }

    /**
     * Returns the vertical coordinate of the center of a tile.
     *
     * @param rank The rank in the sorted order.
     * @return The coordinate, in meters.
     */
    double getY(int rank)
    {
        return values[order[rank] * STRIDE + 1];
    }

    /**
     * Returns the width of a tile.
     *
     * @param rank The rank in the sorted order.
     * @return The width, in meters.
     */
    double getWidth(int rank)
    {
        return values[order[rank] * STRIDE + WIDTH];
    }

    /**
     * Returns the height of a tile.
     *
     * @param rank The rank in the sorted order.
     * @return The height, in meters.
     */
    double getHeight(int rank)
    {
        return values[order[rank] * STRIDE + HEIGHT];
    }

    /**
     * Returns the sides a tile stops a body at.
     *
     * @param rank The rank in the sorted order.
     * @return The mask of {@link TileSides}, every side for a solid tile and a slope.
     */
    int getSides(int rank)
    {
        return switch (getKind(rank))
        {
            case PLATFORM -> TileSides.TOP;
            case SIDED -> cells[sources[order[rank]]].getSides();
            default -> TileSides.ALL;
        };
    }

    /**
     * Tells whether a tile holds a body by some of its sides only, when it comes from them.
     *
     * @param rank The rank of the tile.
     * @return {@code true} for a platform and a sided cell.
     */
    boolean isOneWay(int rank)
    {
        return getKind(rank) == PLATFORM || getKind(rank) == SIDED;
    }

    /**
     * Tells whether a slope was found.
     *
     * @return {@code true} if there is at least one.
     */
    boolean hasSlopes()
    {
        return sloped;
    }

    /**
     * Returns the horizontal component of the normal of the surface of a tile, out of the tile.
     *
     * @param rank The rank of the tile.
     * @return The component, {@code 0} but for a slope.
     */
    double getSurfaceX(int rank)
    {
        double result = 0.0;
        if (getKind(rank) == SLOPE)
        {
            final Slope slope = slopes[sources[order[rank]]];
            final double rise = (slope.getRight() - slope.getLeft()) * slope.getHeight();
            result = -rise / Math.sqrt(rise * rise + slope.getWidth() * slope.getWidth());
        }
        return result;
    }

    /**
     * Finds another tile, solid or a slope, that fills a point.
     *
     * @param rank The rank of the tile left out.
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     * @return The rank of the first one, {@link #NONE} if none.
     */
    int findFilled(int rank, double x, double y)
    {
        int found = NONE;
        for (int other = 0; other < count && found == NONE; other++)
        {
            if (other != rank && !isOneWay(other) && isFilled(other, x, y))
            {
                found = other;
            }
        }
        return found;
    }

    /**
     * Tells whether a tile fills a point.
     *
     * @param rank The rank of the tile.
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     * @return {@code true} if the point is in the box of the tile, under its surface.
     */
    private boolean isFilled(int rank, double x, double y)
    {
        final double across = Math.abs(x - getX(rank)) * 2.0;
        final double up = Math.abs(y - getY(rank)) * 2.0;
        final boolean inside = across <= getWidth(rank) && up <= getHeight(rank);
        return inside && (getKind(rank) != SLOPE || y <= slopes[sources[order[rank]]].getSurfaceY(x));
    }

    /**
     * Places the shape of a tile.
     *
     * @param rank The rank in the sorted order.
     * @param shiftX How far to the left of its place, in meters.
     * @param shiftY How far under its place, in meters.
     * @return The shape, valid until the next call; {@code null} for a slope without anything under its surface.
     */
    ConvexShape place(int rank, double shiftX, double shiftY)
    {
        final double x = getX(rank) - shiftX;
        final double y = getY(rank) - shiftY;
        final ConvexShape shape;
        if (getKind(rank) == SLOPE)
        {
            shape = outline.place(slopes[sources[order[rank]]], x, y);
        }
        else
        {
            box.set(x, y, getWidth(rank) / 2.0, getHeight(rank) / 2.0, 0.0);
            shape = box;
        }
        return shape;
    }

    /**
     * Adds the boxes found by the last query of the buffer of boxes.
     *
     * @param found The number of boxes.
     * @param kind Their kind.
     */
    private void addBoxes(int found, int kind)
    {
        reserve(found);
        for (int i = 0; i < found; i++)
        {
            final Box tile = boxes.get(i);
            add(tile.getX(), tile.getY(), tile.getWidth(), tile.getHeight(), kind, i);
        }
    }

    /**
     * Adds the slopes.
     *
     * @param shapes The tiles.
     * @param area The area.
     */
    private void addSlopes(TileShapes shapes, Box area)
    {
        int found = shapes.querySlopes(area, slopes);
        if (found > slopes.length)
        {
            final int kept = slopes.length;
            slopes = Arrays.copyOf(slopes, Math.max(found, kept * 2));
            for (int i = kept; i < slopes.length; i++)
            {
                slopes[i] = new Slope();
            }
            found = shapes.querySlopes(area, slopes);
        }
        reserve(found);
        sloped = found > 0;
        for (int i = 0; i < found; i++)
        {
            final Slope slope = slopes[i];
            add(slope.getX(), slope.getY(), slope.getWidth(), slope.getHeight(), SLOPE, i);
        }
    }

    /**
     * Adds the cells solid on some of their sides.
     *
     * @param shapes The tiles.
     * @param area The area.
     */
    private void addCells(TileShapes shapes, Box area)
    {
        int found = shapes.querySides(area, cells);
        if (found > cells.length)
        {
            final int kept = cells.length;
            cells = Arrays.copyOf(cells, Math.max(found, kept * 2));
            for (int i = kept; i < cells.length; i++)
            {
                cells[i] = new SidedBox();
            }
            found = shapes.querySides(area, cells);
        }
        reserve(found);
        for (int i = 0; i < found; i++)
        {
            final SidedBox cell = cells[i];
            add(cell.getX(), cell.getY(), cell.getWidth(), cell.getHeight(), SIDED, i);
        }
    }

    /**
     * Adds a tile, its room reserved.
     *
     * @param x The horizontal coordinate of its center.
     * @param y The vertical coordinate of its center.
     * @param width The width.
     * @param height The height.
     * @param kind The kind.
     * @param source The index in the buffer of its kind.
     */
    private void add(double x, double y, double width, double height, int kind, int source)
    {
        final int at = count * STRIDE;
        values[at] = x;
        values[at + 1] = y;
        values[at + WIDTH] = width;
        values[at + HEIGHT] = height;
        kinds[count] = kind;
        sources[count] = source;
        count++;
    }

    /**
     * Makes room for more tiles.
     *
     * @param more The number of tiles to add.
     */
    private void reserve(int more)
    {
        if (count + more > order.length)
        {
            final int capacity = Math.max(count + more, order.length * 2);
            values = Arrays.copyOf(values, capacity * STRIDE);
            kinds = Arrays.copyOf(kinds, capacity);
            sources = Arrays.copyOf(sources, capacity);
            order = new int[capacity];
        }
    }

    /**
     * Tells whether a tile comes before another one.
     *
     * @param t The tile.
     * @param other The other tile.
     * @return {@code true} if its center is under the other one's, or at the same height and to its left.
     */
    private boolean before(int t, int other)
    {
        int comparison = Double.compare(values[t * STRIDE + 1], values[other * STRIDE + 1]);
        if (comparison == 0)
        {
            comparison = Double.compare(values[t * STRIDE], values[other * STRIDE]);
        }
        return comparison < 0;
    }
}
