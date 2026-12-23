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
import com.b3dgs.lionengine.physics.ShapeQuery;
import com.b3dgs.lionengine.physics.SideQuery;
import com.b3dgs.lionengine.physics.SlopeQuery;
import com.b3dgs.lionengine.physics.TileSides;

/**
 * The static shapes in the push-out of {@link CollisionSystem}: the solid shapes, the one-way platforms, the slopes and
 * the sided cells a mover overlaps, the bounds they stop it at, and the contacts reported to the {@link
 * TileContactListener}s (REQ-STD-010, REQ-STD-016, ADR-0083, ADR-0136, ADR-0463). {@link SolidPass} does the same for
 * the objects; {@link TilePushOut} holds the rules of the axes.
 *
 * <p>
 * Allocates nothing per step once its buffers fit (a warm-up cost). Runtime thread only.
 * </p>
 */
final class TilePass
{
    /** The solid shapes found. */
    private final FoundBoxes solids = new FoundBoxes();
    /** The platforms found. */
    private final FoundBoxes platforms = new FoundBoxes();
    /** The slopes. */
    private final SlopePass slopes = new SlopePass();
    /** The sided cells. */
    private final SidePass sides = new SidePass();
    /** The tile contact listeners. */
    private final TileListeners listeners = new TileListeners();
    /** The rows of a mover in which a shape stops it on X. */
    private final Box rows = new Box();
    /** The columns of a mover in which a shape stops it on Y. */
    private final Box columns = new Box();
    /** The box of a slope reported to the listeners. */
    private final Box cell = new Box();
    /** The solid shapes, {@code null} for none. */
    private ShapeQuery shapeQuery;
    /** The one-way platforms, {@code null} for none. */
    private ShapeQuery platformQuery;

    /**
     * Creates the pass, without shapes.
     */
    TilePass()
    {
        super();
    }

    /**
     * Sets the shapes, each kind {@code null} for none.
     *
     * @param solidShapes The solid shapes.
     * @param platformShapes The one-way platforms.
     * @param slopeQuery The slopes.
     * @param sideQuery The sided cells.
     */
    void setQueries(ShapeQuery solidShapes, ShapeQuery platformShapes, SlopeQuery slopeQuery, SideQuery sideQuery)
    {
        shapeQuery = solidShapes;
        platformQuery = platformShapes;
        slopes.setQuery(slopeQuery);
        sides.setQuery(sideQuery);
    }

    /**
     * Tells whether shapes of a kind are set.
     *
     * @return {@code true} if there are solid shapes, platforms, slopes or sided cells.
     */
    boolean isSet()
    {
        return shapeQuery != null || platformQuery != null || slopes.isSet() || sides.isSet();
    }

    /**
     * Returns the solid shapes.
     *
     * @return The solid shapes, {@code null} for none.
     */
    ShapeQuery getShapeQuery()
    {
        return shapeQuery;
    }

    /**
     * Returns the one-way platforms.
     *
     * @return The platforms, {@code null} for none.
     */
    ShapeQuery getPlatformQuery()
    {
        return platformQuery;
    }

    /**
     * Returns the slopes.
     *
     * @return The slope pass, possibly without query.
     */
    SlopePass getSlopes()
    {
        return slopes;
    }

    /**
     * Returns the sided cells.
     *
     * @return The side pass, possibly without query.
     */
    SidePass getSides()
    {
        return sides;
    }

    /**
     * Returns the listeners.
     *
     * @return The tile contact listeners.
     */
    TileListeners getListeners()
    {
        return listeners;
    }

    /**
     * Tells whether a box overlaps a solid shape.
     *
     * @param box The box.
     * @return {@code true} if a solid shape overlaps it.
     */
    boolean overlaps(Box box)
    {
        return solids.find(shapeQuery, box) > 0;
    }

    /**
     * Returns the side that stops a mover moving on X: the nearest one of the solid shapes it does not step onto and of
     * the sided cells it was beyond, those in its rows only ({@link TilePushOut#toRows(Box, Box)}).
     *
     * @param end The box of the mover at its end X and its vertical reference.
     * @param mover The mover.
     * @param step The highest top of the solid shapes it steps onto, in meters, {@link Double#NEGATIVE_INFINITY} for
     *            none.
     * @param right {@code true} for a mover moving right, {@code false} left.
     * @return The side, in meters, {@link Double#POSITIVE_INFINITY} moving right or {@link Double#NEGATIVE_INFINITY}
     *         moving left if none.
     */
    double wall(Box end, Mover mover, double step, boolean right)
    {
        TilePushOut.toRows(end, rows);
        solids.find(shapeQuery, rows);
        solids.keepAbove(step);
        final double wall;
        if (right)
        {
            final FoundBoxes cells = sides.block(rows, TileSides.LEFT, mover.getStartMaxX());
            wall = Math.min(solids.lowest(false, Double.NEGATIVE_INFINITY),
                            cells.lowest(false, Double.NEGATIVE_INFINITY));
        }
        else
        {
            final FoundBoxes cells = sides.block(rows, TileSides.RIGHT, mover.getStartMinX());
            wall = Math.max(solids.highest(false, Double.POSITIVE_INFINITY),
                            cells.highest(false, Double.POSITIVE_INFINITY));
        }
        return wall;
    }

    /**
     * Tells whether a solid shape blocks the mover of the last {@link #wall(Box, Mover, double, boolean)}, a sided cell
     * left out.
     *
     * @return {@code true} if a solid shape blocks it.
     */
    boolean hasSolid()
    {
        return solids.getCount() > 0;
    }

    /**
     * Returns the highest floor a mover moving down lands on: the solid shapes, the platforms and the sided cells whose
     * top it was not under by more than {@value SolidPass#TOLERANCE} m, those in its columns only ({@link
     * TilePushOut#toColumns(Box, Box)}). The slopes are apart ({@link SlopePass#floor(Box, double, double, boolean,
     * double)}).
     *
     * @param end The box of the mover at its end position, extended down by its snap reach.
     * @param under The highest top of a solid shape accepted, in meters.
     * @param bottom The bottom of the mover at its vertical reference, in meters.
     * @return The top, in meters, {@link Double#NEGATIVE_INFINITY} if none.
     */
    double floor(Box end, double under, double bottom)
    {
        TilePushOut.toColumns(end, columns);
        solids.find(shapeQuery, columns);
        platforms.find(platformQuery, columns);
        final double floor = Math.max(solids.highest(true, under),
                                      platforms.highest(true, bottom + SolidPass.TOLERANCE));
        return Math.max(floor, sides.block(columns, TileSides.TOP, bottom).highest(true, Double.POSITIVE_INFINITY));
    }

    /**
     * Returns the lowest ceiling a mover moving up meets: the solid shapes and the sided cells it was under, those in
     * its columns only ({@link TilePushOut#toColumns(Box, Box)}).
     *
     * @param end The box of the mover at its end position.
     * @param over The lowest bottom of a solid shape accepted, in meters.
     * @param top The top of the mover at its vertical reference, in meters.
     * @return The bottom, in meters, {@link Double#POSITIVE_INFINITY} if none.
     */
    double ceiling(Box end, double over, double top)
    {
        TilePushOut.toColumns(end, columns);
        solids.find(shapeQuery, columns);
        final FoundBoxes cells = sides.block(columns, TileSides.BOTTOM, top);
        return Math.min(solids.lowest(true, over), cells.lowest(true, Double.NEGATIVE_INFINITY));
    }

    /**
     * Reports to the listeners the solid shape or the sided cell of the last {@link #wall(Box, Mover, double, boolean)}
     * or {@link #ceiling(Box, double, double)} at the bound a mover was put against, if any.
     *
     * @param id The mover.
     * @param side The side of the mover stopped.
     * @param limit The bound, in meters.
     * @param center The center of the mover on the other axis, in meters.
     */
    void report(long id, MoverSide side, double limit, double center)
    {
        final boolean vertical = Mover.isVertical(side);
        final Box shape = listeners.find(solids, vertical, limit, center, Double.POSITIVE_INFINITY);
        final Box sided = listeners.find(sides.getBlocking(), vertical, limit, center, Double.POSITIVE_INFINITY);
        listeners.contact(id, side, closer(shape, sided, vertical, center));
    }

    /**
     * Reports to the listeners the solid shape, the platform or the sided cell of the last {@link #floor(Box, double,
     * double)} at the top a mover was put on, if any.
     *
     * @param id The mover.
     * @param top The top, in meters.
     * @param center The center of the mover on X, in meters.
     * @param under The highest top of a solid shape accepted, in meters.
     * @param bottom The bottom of the mover at its vertical reference, in meters.
     */
    void reportFloor(long id, double top, double center, double under, double bottom)
    {
        final Box floor = listeners.find(solids, true, top, center, under);
        final Box platform = listeners.find(platforms, true, top, center, bottom + SolidPass.TOLERANCE);
        final Box sided = listeners.find(sides.getBlocking(), true, top, center, Double.POSITIVE_INFINITY);
        listeners.contact(id, MoverSide.FLOOR, closer(closer(floor, platform, true, center), sided, true, center));
    }

    /**
     * Reports to the listeners a contact below with the slope last found by {@link #getSlopes()}.
     *
     * @param id The mover.
     */
    void reportSlope(long id)
    {
        slopes.toBox(cell);
        listeners.contact(id, MoverSide.FLOOR, cell);
    }

    /**
     * Returns the shape whose center is nearer to a center on an axis, the first on a tie.
     *
     * @param first The first shape, {@code null} if none.
     * @param second The second shape, {@code null} if none.
     * @param vertical {@code true} for shapes met on Y, compared on X, {@code false} for shapes met on X.
     * @param center The center on the axis compared, in meters.
     * @return The nearer shape, {@code null} if both are {@code null}.
     */
    private static Box closer(Box first, Box second, boolean vertical, double center)
    {
        final Box found;
        if (first == null)
        {
            found = second;
        }
        else
        {
            final boolean firstNearer = second == null || gap(first, vertical, center) <= gap(second, vertical, center);
            found = firstNearer ? first : second;
        }
        return found;
    }

    /**
     * Returns the distance from the center of a shape to a center on an axis.
     *
     * @param shape The shape.
     * @param vertical {@code true} for a shape met on Y, compared on X, {@code false} for a shape met on X.
     * @param center The center on the axis compared, in meters.
     * @return The distance, in meters.
     */
    private static double gap(Box shape, boolean vertical, double center)
    {
        return Math.abs((vertical ? shape.getX() : shape.getY()) - center);
    }
}
