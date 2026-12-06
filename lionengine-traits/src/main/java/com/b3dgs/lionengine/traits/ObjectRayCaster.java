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
import com.b3dgs.lionengine.physics.BroadPhase;
import com.b3dgs.lionengine.physics.RayCaster;
import com.b3dgs.lionengine.physics.RayHit;

/**
 * The ray cast of the objects of {@link CollisionSystem}: the nearest object of the last step a ray meets (REQ-STD-015,
 * ADR-0210).
 *
 * <p>
 * The ray is cut into pieces of at most one cell of the broad phase (at most {@link RayCaster#MAX_PIECES} pieces),
 * nearest first; the boxes of the broad phase overlapping the box around a piece (grown by a few ulps) are tested
 * against the whole ray by their exact shape, a box or a circle, and the cast stops after the first piece whose end the
 * nearest hit does not pass. On a tie, the lower object ID. The objects are those of the last step: their shapes, IDs,
 * layers and trigger flags as {@link ObjectShapes} holds them. The buffer of the found boxes starts empty and grows to
 * {@code max(count, 2 * length)} indices, then the cast allocates nothing.
 * </p>
 */
final class ObjectRayCaster
{
    /** No object. */
    static final long NO_OBJECT = -1L;

    /** No index. */
    private static final int[] NO_INDICES = new int[0];
    /** No contact. */
    private static final double NONE = Double.POSITIVE_INFINITY;
    /** Half of a size. */
    private static final double HALF = 0.5;
    /** Separator of two values in a message. */
    private static final String SEPARATOR = ", ";
    /** Ulps of the coordinates added around a queried piece. */
    private static final double MARGIN_ULPS = 4.0;

    /** The broad phase holding the boxes of the objects (bounding or path boxes), by index. */
    private final BroadPhase broadPhase;
    /** The shapes of the objects, by the same index. */
    private final ObjectShapes shapes;
    /** The queried area. */
    private final Box area = new Box();
    /** The hit of the shape tested. */
    private final RayHit probe = new RayHit();
    /** The nearest hit found. */
    private final RayHit nearest = new RayHit();
    /** The found boxes. */
    private int[] found = NO_INDICES;
    /** The fraction of the nearest hit, {@link #NONE} for none. */
    private double nearestFraction;
    /** The object of the nearest hit, {@link #NO_OBJECT} for none. */
    private long nearestId;
    /** The origin horizontal coordinate of the cast ray. */
    private double rayX;
    /** The origin vertical coordinate of the cast ray. */
    private double rayY;
    /** The displacement horizontal component of the cast ray. */
    private double rayDx;
    /** The displacement vertical component of the cast ray. */
    private double rayDy;
    /** The layers the cast ray meets. */
    private int rayMask;

    /**
     * Creates a caster.
     *
     * @param broadPhase The broad phase holding the boxes of the objects (bounding or path boxes), by index.
     * @param capacity The objects held without growing, positive.
     */
    ObjectRayCaster(BroadPhase broadPhase, int capacity)
    {
        this.broadPhase = broadPhase;
        shapes = new ObjectShapes(capacity);
    }

    /**
     * Returns the shapes of the objects, filled by the collision system at each step.
     *
     * @return The shapes, by the index of the broad phase.
     */
    ObjectShapes getShapes()
    {
        return shapes;
    }

    /**
     * Casts a ray against the objects of the last step.
     *
     * @param x The origin horizontal coordinate, in meters, finite.
     * @param y The origin vertical coordinate, in meters, finite.
     * @param dx The displacement horizontal component, in meters, finite.
     * @param dy The displacement vertical component, in meters, finite.
     * @param mask The layers the ray meets.
     * @param hit The hit receiving the nearest contact, unchanged if none.
     * @return The ID of the nearest object met, {@link #NO_OBJECT} if none.
     * @throws IllegalArgumentException If a value is not finite or the hit is {@code null}.
     */
    long cast(double x, double y, double dx, double dy, int mask, RayHit hit)
    {
        if (hit == null)
        {
            throw new IllegalArgumentException("Hit is null");
        }
        checkRay(x, y, dx, dy);
        rayX = x;
        rayY = y;
        rayDx = dx;
        rayDy = dy;
        rayMask = mask;
        nearestFraction = NONE;
        nearestId = NO_OBJECT;
        final int pieces = getPieces(Math.sqrt(dx * dx + dy * dy), broadPhase.getCellSize());
        boolean done = false;
        for (int i = 0; i < pieces && !done; i++)
        {
            done = castPiece((double) i / pieces, (double) (i + 1) / pieces);
        }
        if (nearestId != NO_OBJECT)
        {
            hit.set(nearest);
        }
        return nearestId;
    }

    /**
     * Checks that a ray is finite.
     *
     * @param x The origin horizontal coordinate.
     * @param y The origin vertical coordinate.
     * @param dx The displacement horizontal component.
     * @param dy The displacement vertical component.
     * @throws IllegalArgumentException If a value is not finite.
     */
    private static void checkRay(double x, double y, double dx, double dy)
    {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(dx) || !Double.isFinite(dy))
        {
            throw new IllegalArgumentException("Ray is not finite: "
                                               + x
                                               + SEPARATOR
                                               + y
                                               + SEPARATOR
                                               + dx
                                               + SEPARATOR
                                               + dy);
        }
    }

    /**
     * Returns the number of pieces of a ray.
     *
     * @param length The length of the ray, in meters.
     * @param cellSize The cell size of the broad phase, in meters.
     * @return The number of pieces, from {@code 1} to {@link RayCaster#MAX_PIECES}.
     */
    private static int getPieces(double length, double cellSize)
    {
        final double pieces = Math.min(Math.ceil(length / cellSize), RayCaster.MAX_PIECES);
        return Math.max((int) pieces, 1);
    }

    /**
     * Queries the objects around a piece of the ray and keeps the nearest hit.
     *
     * @param start The fraction of the ray at the start of the piece.
     * @param end The fraction of the ray at the end of the piece.
     * @return {@code true} if the nearest hit found so far is not after the end of the piece.
     */
    private boolean castPiece(double start, double end)
    {
        setArea(rayX + start * rayDx, rayY + start * rayDy, rayX + end * rayDx, rayY + end * rayDy);
        int count = broadPhase.query(area, found);
        if (count > found.length)
        {
            found = new int[Math.max(count, found.length * 2)];
            count = broadPhase.query(area, found);
        }
        for (int i = 0; i < count; i++)
        {
            final int index = found[i];
            if (shapes.isCastable(index, rayMask) && shapes.cast(index, rayX, rayY, rayDx, rayDy, probe))
            {
                keep(shapes.getId(index));
            }
        }
        return nearestFraction <= end;
    }

    /**
     * Keeps the hit of the probe if it is nearer than the nearest one, or as near with a lower ID.
     *
     * @param id The object of the probe.
     */
    private void keep(long id)
    {
        final int order = Double.compare(probe.getFraction(), nearestFraction);
        if (order < 0 || order == 0 && id < nearestId)
        {
            nearestFraction = probe.getFraction();
            nearestId = id;
            nearest.set(probe);
        }
    }

    /**
     * Sets the queried area to the box around two points, grown by a few ulps of their coordinates.
     *
     * @param ax The first point horizontal coordinate.
     * @param ay The first point vertical coordinate.
     * @param bx The second point horizontal coordinate.
     * @param by The second point vertical coordinate.
     */
    private void setArea(double ax, double ay, double bx, double by)
    {
        final double magnitude = Math.max(Math.max(Math.abs(ax), Math.abs(bx)), Math.max(Math.abs(ay), Math.abs(by)));
        final double margin = Math.ulp(magnitude) * MARGIN_ULPS;
        final double minX = Math.min(ax, bx) - margin;
        final double maxX = Math.max(ax, bx) + margin;
        final double minY = Math.min(ay, by) - margin;
        final double maxY = Math.max(ay, by) + margin;
        area.set((minX + maxX) * HALF, (minY + maxY) * HALF, maxX - minX, maxY - minY);
    }
}
