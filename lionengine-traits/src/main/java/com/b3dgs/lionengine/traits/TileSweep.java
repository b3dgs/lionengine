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
import com.b3dgs.lionengine.physics.Ray;
import com.b3dgs.lionengine.physics.RayHit;
import com.b3dgs.lionengine.physics.ShapeQuery;

/**
 * The sweep of a swept object by {@link TilePushOut}: finds the first solid shape, or platform met from above, that a
 * box meets along a displacement, among the tiles and the solid and platform objects (REQ-STD-015, REQ-STD-016,
 * ADR-0132, ADR-0210).
 *
 * <p>
 * A sweep is started by {@link #start(Box, double, double)}, then tested against the tiles by
 * {@link #test(ShapeQuery, ShapeQuery)} and against each object by {@link #meet(Box, boolean, int)}. The shapes are
 * those overlapping the path box of the displacement (the union of the box at its start and at its end, grown by a few
 * ulps of their bounds, {@link #getArea()}); each one is tested by
 * {@link Ray#sweepBox(Box, double, double, Box, RayHit)}.
 * A shape the box already overlaps at the start is not met (its hit has the normal {@code (0, 0)}), and a platform is
 * met only moving down, by the top of the platform (a normal pointing up). The contact kept is the one at the smallest
 * fraction; on a tie, a contact below or above before one on a side (a corner lands the object, ADR-0083), then the
 * shape whose center is the nearest to the center of the box on the other axis, as the two passes of the push-out
 * measure it (at the end of the displacement for a contact below or above, at its start for a contact on a side), then
 * the first one found: the solid tiles, then the platform tiles, then the objects in ascending ID.
 * </p>
 *
 * <p>
 * Allocates nothing once its buffer fits: the buffer of the found shapes starts empty and grows to
 * {@code max(count, 2 * length)} boxes when a query finds more shapes than it holds (a warm-up cost), then the query
 * is repeated, as the push-out does (ADR-0083).
 * </p>
 */
final class TileSweep
{
    /** No box. */
    private static final Box[] NO_BOXES = new Box[0];
    /** Half of a size. */
    private static final double HALF = 0.5;
    /** Ulps of the bounds added around a path box. */
    private static final double MARGIN_ULPS = 4.0;

    /** The path box queried. */
    private final Box area = new Box();
    /** The hit of the shape tested. */
    private final RayHit probe = new RayHit();
    /** The hit of the contact kept. */
    private final RayHit hit = new RayHit();
    /** The shape of the contact kept. */
    private final Box shape = new Box();
    /** The box at the start of the displacement. */
    private final Box moving = new Box();
    /** The found shapes. */
    private Box[] found = NO_BOXES;
    /** {@code true} once a contact is kept. */
    private boolean met;
    /** The distance between the centers on the other axis of the contact kept, in meters. */
    private double gap;
    /** The center of the box at the end of the displacement, horizontal coordinate, in meters. */
    private double endX;
    /** The center of the box at the start of the displacement, vertical coordinate, in meters. */
    private double startY;
    /** The displacement horizontal component, in meters. */
    private double dx;
    /** The displacement vertical component, in meters. */
    private double dy;
    /** The object of the contact kept, {@link SolidObjects#NONE} for a tile. */
    private int object;

    /**
     * Creates the sweep.
     */
    TileSweep()
    {
        super();
    }

    /**
     * Starts a sweep: no contact kept yet.
     *
     * @param box The box at the start of the displacement, not overlapping a solid shape; copied.
     * @param dx The displacement horizontal component, in meters, finite.
     * @param dy The displacement vertical component, in meters, finite.
     */
    void start(Box box, double dx, double dy)
    {
        moving.set(box);
        this.dx = dx;
        this.dy = dy;
        setArea();
        endX = moving.getX() + dx;
        startY = moving.getY();
        met = false;
        object = SolidObjects.NONE;
    }

    /**
     * Tests the solid shapes and, moving down, the platforms met from above.
     *
     * @param tiles The solid shapes, {@code null} for none.
     * @param platforms The one-way platforms, {@code null} for none.
     */
    void test(ShapeQuery tiles, ShapeQuery platforms)
    {
        if (tiles != null)
        {
            test(tiles, false);
        }
        if (platforms != null && dy < 0.0)
        {
            test(platforms, true);
        }
    }

    /**
     * Tests an object, keeping its contact if it is the first one so far.
     *
     * @param candidate The box of the object.
     * @param platform {@code true} for a platform object, met only from above.
     * @param entry The object, reported by {@link #getObject()} if kept.
     */
    void meet(Box candidate, boolean platform, int entry)
    {
        if (keep(candidate, platform))
        {
            object = entry;
        }
    }

    /**
     * Returns the path box of the sweep.
     *
     * @return The area the shapes met overlap, reused.
     */
    Box getArea()
    {
        return area;
    }

    /**
     * Tells whether a shape was met since the start.
     *
     * @return {@code true} if a contact is kept: in {@link #getHit()}, its shape in {@link #getShape()}.
     */
    boolean isMet()
    {
        return met;
    }

    /**
     * Returns the object of the contact kept.
     *
     * @return The object entry, {@link SolidObjects#NONE} for a tile.
     */
    int getObject()
    {
        return object;
    }

    /**
     * Returns the contact kept since the start, if {@link #isMet()}.
     *
     * @return The hit: the fraction, the center of the box at the contact and the normal of the shape, reused.
     */
    RayHit getHit()
    {
        return hit;
    }

    /**
     * Returns the shape met since the start, if {@link #isMet()}.
     *
     * @return The shape, reused.
     */
    Box getShape()
    {
        return shape;
    }

    /**
     * Tests the box against the shapes of a query overlapping the path box, keeping the first contact.
     *
     * @param query The shapes.
     * @param platform {@code true} for platforms, met only from above.
     */
    private void test(ShapeQuery query, boolean platform)
    {
        final int count = query(query);
        for (int i = 0; i < count; i++)
        {
            if (keep(found[i], platform))
            {
                object = SolidObjects.NONE;
            }
        }
    }

    /**
     * Tests a shape, keeping its contact if it is the first one so far.
     *
     * @param candidate The shape.
     * @param platform {@code true} for a platform, met only from above.
     * @return {@code true} if kept.
     */
    private boolean keep(Box candidate, boolean platform)
    {
        final boolean contact = Ray.sweepBox(moving, dx, dy, candidate, probe) && isContact(platform);
        final boolean kept = contact && isFirst(candidate);
        if (kept)
        {
            hit.set(probe);
            shape.set(candidate);
            met = true;
        }
        return kept;
    }

    /**
     * Tells whether the probe is a contact: a shape entered, not overlapped at the start, and a platform by its top.
     *
     * @param platform {@code true} for a platform.
     * @return {@code true} for a contact.
     */
    private boolean isContact(boolean platform)
    {
        final double normalX = probe.getNormalX();
        final double normalY = probe.getNormalY();
        final boolean entered = normalX * normalX + normalY * normalY > 0.0;
        return entered && (!platform || normalY > 0.0);
    }

    /**
     * Tells whether the probe comes before the contact kept, and updates the distance of the centers if so.
     *
     * @param candidate The shape of the probe.
     * @return {@code true} if the probe is the first contact so far.
     */
    private boolean isFirst(Box candidate)
    {
        final boolean vertical = Math.abs(probe.getNormalY()) > 0.0;
        final double distance = Math.abs(vertical ? candidate.getX() - endX : candidate.getY() - startY);
        final boolean first;
        if (!met || probe.getFraction() < hit.getFraction())
        {
            first = true;
        }
        else if (probe.getFraction() > hit.getFraction())
        {
            first = false;
        }
        else
        {
            first = isNearer(vertical, distance);
        }
        if (first)
        {
            gap = distance;
        }
        return first;
    }

    /**
     * Tells whether a probe at the fraction of the contact kept comes before it.
     *
     * @param vertical {@code true} if the probe is a contact below or above.
     * @param distance The distance between the centers of the probe on the other axis.
     * @return {@code true} if the probe is vertical and the kept one is not, or both are alike and the probe is nearer.
     */
    private boolean isNearer(boolean vertical, double distance)
    {
        final boolean keptVertical = Math.abs(hit.getNormalY()) > 0.0;
        final boolean nearer;
        if (vertical == keptVertical)
        {
            nearer = distance < gap;
        }
        else
        {
            nearer = vertical;
        }
        return nearer;
    }

    /**
     * Sets the queried area to the path box of the displacement, grown by a few ulps of its bounds.
     */
    private void setArea()
    {
        final double minX = Math.min(moving.getMinX(), moving.getMinX() + dx);
        final double maxX = Math.max(moving.getMaxX(), moving.getMaxX() + dx);
        final double minY = Math.min(moving.getMinY(), moving.getMinY() + dy);
        final double maxY = Math.max(moving.getMaxY(), moving.getMaxY() + dy);
        final double magnitude = Math.max(Math.max(Math.abs(minX), Math.abs(maxX)),
                                          Math.max(Math.abs(minY), Math.abs(maxY)));
        final double margin = Math.ulp(magnitude) * MARGIN_ULPS;
        area.set((minX + maxX) * HALF, (minY + maxY) * HALF, maxX - minX + margin * 2.0, maxY - minY + margin * 2.0);
    }

    /**
     * Finds the shapes overlapping the path box, growing the buffer when they do not fit.
     *
     * @param query The shapes.
     * @return The number of shapes found, all in the buffer.
     */
    private int query(ShapeQuery query)
    {
        int count = query.query(area, found);
        if (count > found.length)
        {
            final Box[] grown = new Box[Math.max(count, found.length * 2)];
            System.arraycopy(found, 0, grown, 0, found.length);
            for (int i = found.length; i < grown.length; i++)
            {
                grown[i] = new Box();
            }
            found = grown;
            count = query.query(area, found);
        }
        return count;
    }
}
