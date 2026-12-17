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
package com.b3dgs.lionengine.traits;

import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.MarkQuery;
import com.b3dgs.lionengine.physics.ShapeQuery;
import com.b3dgs.lionengine.physics.SideQuery;
import com.b3dgs.lionengine.physics.SidedBox;
import com.b3dgs.lionengine.physics.Slope;
import com.b3dgs.lionengine.physics.SlopeQuery;
import com.b3dgs.lionengine.physics.TileSides;

/**
 * The ground under the feet of a character, over the queries of a {@link CollisionSystem}: its solid shapes, its
 * platforms, its sided cells, its slopes and its marks (REQ-STD-023, ADR-0423).
 *
 * <p>
 * For a position {@code x}, the bottom of a box and a width of the feet, the two feet are the points {@code x - width
 * / 2} ({@link GroundContact#LEFT}) and {@code x + width / 2} ({@link GroundContact#RIGHT}), the same point {@code x}
 * for a width of {@code 0}. For each foot the probe finds the highest floor at its X whose top is within a window from
 * {@code up} meters above the bottom to {@code down} meters under it, edges included: the top of a solid shape or of a
 * platform whose box holds the X of the foot (its edges included), the top of a sided cell with a solid
 * {@link TileSides#TOP}, or the floor of a slope at that X where it has one ({@link Slope#hasFloor(double)}). On a tie
 * the first kind of {@link GroundKind} is kept (solid, platform, side, slope). It writes for each foot the height, the
 * kind and the marks of the floor found, the marks given by the mark query of the system at the center of the box of
 * the floor (its cell for a tile map), {@code 0} without mark query.
 * </p>
 *
 * <p>
 * Read only: the probe moves nothing and changes no flag; the push-out keeps its one point (the middle of the bottom of
 * the box). The queries are read from the system at each probe, so a query set on the system is used by the next
 * probe. The solid and platform objects are not probed (the grounded flag of {@link Jumpable} tells a game it stands on
 * one). Allocates nothing per probe: the result buffers start empty and grow to {@code max(count, 2 * length)} entries
 * when a query returns more than they hold (a warm-up cost). Runtime thread only, after the step of the system.
 * </p>
 *
 * @since 11.0.0
 */
public final class GroundProbe
{
    /** The separator of the values of a message. */
    private static final String SEPARATOR = ", ";
    /** The margin of the query area around a foot, in meters. */
    private static final double MARGIN = 1.0E-6;
    /** Half of a size. */
    private static final double HALF = 0.5;
    /** No box. */
    private static final Box[] NO_BOXES = new Box[0];
    /** No sided cell. */
    private static final SidedBox[] NO_CELLS = new SidedBox[0];
    /** No slope. */
    private static final Slope[] NO_SLOPES = new Slope[0];

    /** The system whose queries are probed. */
    private final CollisionSystem system;
    /** The queried area. */
    private final Box area = new Box();
    /** The boxes found. */
    private Box[] boxes = NO_BOXES;
    /** The sided cells found. */
    private SidedBox[] cells = NO_CELLS;
    /** The slopes found. */
    private Slope[] slopes = NO_SLOPES;
    /** The X of the probed foot, in meters. */
    private double footX;
    /** The lowest top accepted, in meters. */
    private double low;
    /** The highest top accepted, in meters. */
    private double high;
    /** The height of the floor found, in meters. */
    private double best;
    /** The kind of the floor found. */
    private GroundKind kind;
    /** The horizontal center of the box of the floor found, in meters. */
    private double cellX;
    /** The vertical center of the box of the floor found, in meters. */
    private double cellY;

    /**
     * Creates a probe over the queries of a collision system.
     *
     * @param system The collision system, created with the tile storages, kept.
     * @throws IllegalArgumentException If the system is {@code null}.
     * @throws IllegalStateException If the system was created without the tile storages.
     */
    public GroundProbe(CollisionSystem system)
    {
        super();

        if (system == null)
        {
            throw new IllegalArgumentException("Collision system is null");
        }
        system.getShapeQuery();
        this.system = system;
    }

    /**
     * Finds the ground under the two feet of a box. Allocates nothing in steady state.
     *
     * @param x The horizontal center of the feet, in meters, finite.
     * @param bottom The bottom of the box, in meters, finite.
     * @param width The distance between the feet, in meters, zero or positive and finite.
     * @param up The highest top of a floor above the bottom, in meters, zero or positive and finite.
     * @param down The lowest top of a floor under the bottom, in meters, zero or positive and finite.
     * @param result The contact written, whole.
     * @throws IllegalArgumentException If the position is not finite, the width, {@code up} or {@code down} is negative
     *             or not finite, or the result is {@code null}; the result is left unchanged.
     * @since 11.0.0
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    public void probe(double x, double bottom, double width, double up, double down, GroundContact result)
    {
        if (!Double.isFinite(x) || !Double.isFinite(bottom))
        {
            throw new IllegalArgumentException("Probe position is not finite: " + x + SEPARATOR + bottom);
        }
        if (!isSize(width) || !isSize(up) || !isSize(down))
        {
            throw new IllegalArgumentException("Probe width, up or down negative or not finite: "
                                               + width
                                               + SEPARATOR
                                               + up
                                               + SEPARATOR
                                               + down);
        }
        if (result == null)
        {
            throw new IllegalArgumentException("Ground contact is null");
        }
        result.clear();
        low = bottom - down;
        high = bottom + up;
        final double half = width * HALF;
        probe(x - half, GroundContact.LEFT, result);
        probe(x + half, GroundContact.RIGHT, result);
    }

    /**
     * Tells whether a value is a size: zero or positive and finite.
     *
     * @param value The value.
     * @return {@code true} for a size.
     */
    private static boolean isSize(double value)
    {
        return value >= 0.0 && value < Double.POSITIVE_INFINITY;
    }

    /**
     * Finds the ground under a foot and writes it.
     *
     * @param x The X of the foot, in meters.
     * @param foot The foot.
     * @param result The contact written.
     */
    private void probe(double x, int foot, GroundContact result)
    {
        footX = x;
        best = Double.NEGATIVE_INFINITY;
        kind = GroundKind.NONE;
        area.set(x, (low + high) * HALF, 2.0 * MARGIN, high - low + 2.0 * MARGIN);
        findBoxes(system.getShapeQuery(), GroundKind.SOLID);
        findBoxes(system.getPlatformQuery(), GroundKind.PLATFORM);
        findSides(system.getSideQuery());
        findSlopes(system.getSlopeQuery());
        if (kind != GroundKind.NONE)
        {
            final MarkQuery marks = system.getMarkQuery();
            result.set(foot, kind, best, marks == null ? 0 : marks.getMarks(cellX, cellY));
        }
    }

    /**
     * Keeps a floor if it is in the window and strictly higher than the floor kept.
     *
     * @param top The top of the floor, in meters.
     * @param found The kind of the floor.
     * @param x The horizontal center of its box, in meters.
     * @param y The vertical center of its box, in meters.
     */
    private void consider(double top, GroundKind found, double x, double y)
    {
        if (top >= low && top <= high && top > best)
        {
            best = top;
            kind = found;
            cellX = x;
            cellY = y;
        }
    }

    /**
     * Tells whether the foot is over a box, its edges included.
     *
     * @param minX The left edge of the box, in meters.
     * @param maxX The right edge of the box, in meters.
     * @return {@code true} if the X of the foot is in {@code [minX, maxX]}.
     */
    private boolean isOver(double minX, double maxX)
    {
        return footX >= minX && footX <= maxX;
    }

    /**
     * Considers the tops of the boxes of a query under the foot.
     *
     * @param query The solid shapes or the platforms, {@code null} for none.
     * @param found The kind of their tops.
     */
    private void findBoxes(ShapeQuery query, GroundKind found)
    {
        if (query != null)
        {
            int count = query.query(area, boxes);
            if (count > boxes.length)
            {
                final Box[] grown = new Box[Math.max(count, boxes.length * 2)];
                System.arraycopy(boxes, 0, grown, 0, boxes.length);
                for (int i = boxes.length; i < grown.length; i++)
                {
                    grown[i] = new Box();
                }
                boxes = grown;
                count = query.query(area, boxes);
            }
            for (int i = 0; i < count; i++)
            {
                final Box box = boxes[i];
                if (isOver(box.getMinX(), box.getMaxX()))
                {
                    consider(box.getMaxY(), found, box.getX(), box.getY());
                }
            }
        }
    }

    /**
     * Considers the solid tops of the sided cells under the foot.
     *
     * @param query The sided cells, {@code null} for none.
     */
    private void findSides(SideQuery query)
    {
        if (query != null)
        {
            int count = query.query(area, cells);
            if (count > cells.length)
            {
                final SidedBox[] grown = new SidedBox[Math.max(count, cells.length * 2)];
                System.arraycopy(cells, 0, grown, 0, cells.length);
                for (int i = cells.length; i < grown.length; i++)
                {
                    grown[i] = new SidedBox();
                }
                cells = grown;
                count = query.query(area, cells);
            }
            for (int i = 0; i < count; i++)
            {
                final SidedBox cell = cells[i];
                if (cell.has(TileSides.TOP) && isOver(cell.getMinX(), cell.getMaxX()))
                {
                    consider(cell.getMaxY(), GroundKind.SIDE, cell.getX(), cell.getY());
                }
            }
        }
    }

    /**
     * Considers the floors of the slopes under the foot.
     *
     * @param query The slopes, {@code null} for none.
     */
    private void findSlopes(SlopeQuery query)
    {
        if (query != null)
        {
            int count = query.query(area, slopes);
            if (count > slopes.length)
            {
                final Slope[] grown = new Slope[Math.max(count, slopes.length * 2)];
                System.arraycopy(slopes, 0, grown, 0, slopes.length);
                for (int i = slopes.length; i < grown.length; i++)
                {
                    grown[i] = new Slope();
                }
                slopes = grown;
                count = query.query(area, slopes);
            }
            for (int i = 0; i < count; i++)
            {
                final Slope slope = slopes[i];
                if (isOver(slope.getMinX(), slope.getMaxX()) && slope.hasFloor(footX))
                {
                    consider(slope.getSurfaceY(footX), GroundKind.SLOPE, slope.getX(), slope.getY());
                }
            }
        }
    }
}
