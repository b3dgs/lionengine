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
import com.b3dgs.lionengine.physics.BoxBuffer;
import com.b3dgs.lionengine.physics.Ray;
import com.b3dgs.lionengine.physics.RayHit;
import com.b3dgs.lionengine.physics.ShapeQuery;
import com.b3dgs.lionengine.physics.SidedBox;
import com.b3dgs.lionengine.physics.TileSides;

/**
 * The sweep of a swept object by {@link TilePushOut}: finds the first solid shape, or platform met from above, that a
 * box meets along a displacement, among the tiles and the solid and platform objects (REQ-STD-015, REQ-STD-016,
 * ADR-0132, ADR-0210).
 *
 * <p>
 * A path is begun by {@link #begin(double, double, double, double)}; each sweep along it is started by
 * {@link #start(Collidable)}, then tested against the tiles by {@link #test(TilePass)} and
 * against each object by {@link #meet(Box, boolean, int)}, and its contact moves the path by
 * {@link #slide(double, boolean, double)}. A sided cell is met only by one of its solid sides, from outside
 * (ADR-0424). The shapes are
 * those overlapping the path box of the displacement (the union of the box at its start and at its end, grown by a few
 * ulps of their bounds, {@link #getArea()}); each one is tested by
 * {@link Ray#sweepBox(Box, double, double, Box, RayHit)}.
 * A shape the box already overlaps at the start is not met (its hit has the normal {@code (0, 0)}), and a platform is
 * met only moving down, by the top of the platform (a normal pointing up). A box moving down from at most
 * {@value SolidPass#TOLERANCE} m under the top of a platform or of a sided cell is swept from that top, so an object
 * placed on it by a sum that rounds under it is held by it (ADR-0489). The contact kept is the one at the smallest
 * fraction; on a tie, a contact below or above before one on a side (a corner lands the object, ADR-0083), then the
 * shape whose center is the nearest to the center of the box on the other axis, as the two passes of the push-out
 * measure it (at the end of the displacement for a contact below or above, at its start for a contact on a side), then
 * the first one found: the solid tiles, then the platform tiles, then the objects in ascending ID.
 * </p>
 *
 * <p>
 * Allocates nothing once its {@link BoxBuffer} of the found shapes fits (a warm-up cost).
 * </p>
 */
final class TileSweep
{
    /** Half of a size. */
    private static final double HALF = 0.5;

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
    /** The box at the start of the displacement, put on a top it is just under. */
    private final Box raised = new Box();
    /** The box of the sided cell tested. */
    private final Box sided = new Box();
    /** The found shapes. */
    private final BoxBuffer found = new BoxBuffer();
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
    /** The highest top of the solid shapes not met (a step onto them from a slope), in meters. */
    private double step = Double.NEGATIVE_INFINITY;
    /** The position of the object along its path, horizontal coordinate, in meters. */
    private double pathX;
    /** The position of the object along its path, vertical coordinate, in meters. */
    private double pathY;
    /** The target of the path, horizontal coordinate, in meters. */
    private double targetX;
    /** The target of the path, vertical coordinate, in meters. */
    private double targetY;

    /**
     * Creates the sweep.
     */
    TileSweep()
    {
        super();
    }

    /**
     * Sets the solid shapes the next sweeps do not meet: those whose top is above the bottom of the box at the start
     * and at or under a height, the shapes a mover standing on a slope steps onto (ADR-0263).
     *
     * @param top The highest top not met, in meters, {@link Double#NEGATIVE_INFINITY} to meet every shape.
     */
    void setStep(double top)
    {
        step = top;
    }

    /**
     * Begins the path of a swept object, from its previous position to its position.
     *
     * @param fromX The previous horizontal position, in meters.
     * @param fromY The previous vertical position, in meters.
     * @param toX The horizontal position, the target, in meters.
     * @param toY The vertical position, the target, in meters.
     */
    void begin(double fromX, double fromY, double toX, double toY)
    {
        pathX = fromX;
        pathY = fromY;
        targetX = toX;
        targetY = toY;
    }

    /**
     * Tells whether the position along the path is not its target.
     *
     * @return {@code true} if the position differs from the target on an axis.
     */
    boolean isMoving()
    {
        return Double.compare(pathX, targetX) != 0 || Double.compare(pathY, targetY) != 0;
    }

    /**
     * Returns the position along the path.
     *
     * @return The horizontal position, in meters.
     */
    double getPathX()
    {
        return pathX;
    }

    /**
     * Moves the path to the contact at a fraction of the last sweep: the position and the target on the stopped axis
     * set to a position, the position on the other axis moved by the fraction of the displacement, so the rest of the
     * path on that axis is swept again.
     *
     * @param fraction The fraction of the displacement of the last sweep at the contact, in {@code [0, 1]}.
     * @param vertical {@code true} if stopped on Y, {@code false} on X.
     * @param placed The position on the stopped axis, in meters.
     */
    void slide(double fraction, boolean vertical, double placed)
    {
        if (vertical)
        {
            targetY = placed;
            pathY = placed;
            pathX += fraction * dx;
        }
        else
        {
            targetX = placed;
            pathX = placed;
            pathY += fraction * dy;
        }
    }

    /**
     * Puts an object at the target of its path.
     *
     * @param transformable The position of the object.
     */
    void end(Transformable transformable)
    {
        transformable.setPosition(targetX, targetY);
    }

    /**
     * Starts a sweep of the rest of the path, no contact kept yet: the box of the object at its position along the
     * path, moved to the target.
     *
     * @param collidable The box of the object, not overlapping a solid shape at that position.
     * @return The box at the start of the displacement, owned by the sweep until the next start.
     */
    Box start(Collidable collidable)
    {
        moving.set(pathX + collidable.getOffsetX(),
                   pathY + collidable.getOffsetY(),
                   collidable.getWidth(),
                   collidable.getHeight());
        dx = targetX - pathX;
        dy = targetY - pathY;
        setArea();
        endX = moving.getX() + dx;
        startY = moving.getY();
        met = false;
        object = SolidObjects.NONE;
        return moving;
    }

    /**
     * Returns the displacement of the last sweep.
     *
     * @return The horizontal component, in meters.
     */
    double getDx()
    {
        return dx;
    }

    /**
     * Returns the displacement of the last sweep.
     *
     * @return The vertical component, in meters.
     */
    double getDy()
    {
        return dy;
    }

    /**
     * Tests the solid shapes, moving down the platforms met from above, and the sided cells met by one of their solid
     * sides from outside (REQ-MAP-021, ADR-0424).
     *
     * @param pass The static shapes.
     */
    void test(TilePass pass)
    {
        final ShapeQuery tiles = pass.getShapeQuery();
        final ShapeQuery platforms = pass.getPlatformQuery();
        final SidePass sides = pass.getSides();
        if (tiles != null)
        {
            test(tiles, false);
        }
        if (platforms != null && dy < 0.0)
        {
            test(platforms, true);
        }
        final int count = sides.find(area);
        for (int i = 0; i < count; i++)
        {
            final SidedBox cell = sides.get(i);
            cell.toBox(sided);
            if (keep(sided, cell.getSides()))
            {
                object = SolidObjects.NONE;
            }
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
        if (keep(candidate, platform ? TileSides.TOP : TileSides.ALL))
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
     * Returns the side of an object stopped by a shape, from the normal of the shape.
     *
     * @param hit The contact, its normal not {@code (0, 0)}.
     * @return {@link MoverSide#FLOOR} for a normal up, {@link MoverSide#CEILING} down, {@link MoverSide#RIGHT} left,
     *         {@link MoverSide#LEFT} right.
     */
    static MoverSide getSide(RayHit hit)
    {
        final MoverSide side;
        if (hit.getNormalY() > 0.0)
        {
            side = MoverSide.FLOOR;
        }
        else if (hit.getNormalY() < 0.0)
        {
            side = MoverSide.CEILING;
        }
        else if (hit.getNormalX() < 0.0)
        {
            side = MoverSide.RIGHT;
        }
        else
        {
            side = MoverSide.LEFT;
        }
        return side;
    }

    /**
     * Sets the velocity component of an object into the shape that stopped it to {@code 0}.
     *
     * @param movable The velocity.
     * @param side The side of the object stopped.
     */
    static void stop(Movable movable, MoverSide side)
    {
        final double vx = movable.getVelocityX();
        final double vy = movable.getVelocityY();
        final double stoppedX = switch (side)
        {
            case RIGHT -> Math.min(vx, 0.0);
            case LEFT -> Math.max(vx, 0.0);
            case FLOOR, CEILING -> vx;
        };
        final double stoppedY = switch (side)
        {
            case FLOOR -> Math.max(vy, 0.0);
            case CEILING -> Math.min(vy, 0.0);
            case LEFT, RIGHT -> vy;
        };
        movable.setVelocity(stoppedX, stoppedY);
    }

    /**
     * Tests the box against the shapes of a query overlapping the path box, keeping the first contact; a solid shape
     * stepped onto is not met.
     *
     * @param query The shapes.
     * @param platform {@code true} for platforms, met only from above.
     */
    private void test(ShapeQuery query, boolean platform)
    {
        final int count = found.query(query, area);
        for (int i = 0; i < count; i++)
        {
            final Box candidate = found.get(i);
            if ((platform || !isStep(candidate)) && keep(candidate, platform ? TileSides.TOP : TileSides.ALL))
            {
                object = SolidObjects.NONE;
            }
        }
    }

    /**
     * Tells whether a solid shape is stepped onto: its top above the bottom of the box at the start, at or under the
     * step.
     *
     * @param candidate The shape.
     * @return {@code true} if the sweep does not meet it.
     */
    private boolean isStep(Box candidate)
    {
        final double top = candidate.getMaxY();
        return top > moving.getMinY() && top <= step;
    }

    /**
     * Tests a shape, keeping its contact if it is the first one so far.
     *
     * @param candidate The shape.
     * @param faces The faces of the shape that stop the box, a mask of {@link TileSides}: {@link TileSides#ALL} for a
     *            solid shape, {@link TileSides#TOP} for a platform.
     * @return {@code true} if kept.
     */
    private boolean keep(Box candidate, int faces)
    {
        final Box from = isJustUnder(candidate, faces) ? raise(candidate) : moving;
        final boolean contact = Ray.sweepBox(from, dx, dy, candidate, probe) && (faces & getFace(probe)) != 0;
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
     * Tells whether the box moves down from just under a top it lands on, one it was placed on by a sum that rounds.
     *
     * @param candidate The shape.
     * @param faces The faces of the shape that stop the box, a mask of {@link TileSides}.
     * @return {@code true} if the bottom of the box at the start is under the top of the shape by at most {@value
     *         SolidPass#TOLERANCE} m, and this top stops it.
     */
    private boolean isJustUnder(Box candidate, int faces)
    {
        final double depth = candidate.getMaxY() - moving.getMinY();
        final boolean lands = dy < 0.0 && (faces & TileSides.TOP) != 0;
        return lands && depth > 0.0 && depth <= SolidPass.TOLERANCE;
    }

    /**
     * Returns the box at the start of the displacement, put on the top of a shape.
     *
     * @param candidate The shape.
     * @return The box, its bottom never under the top of the shape.
     */
    private Box raise(Box candidate)
    {
        final double half = moving.getHeight() * HALF;
        final double y = TilePushOut.above(candidate.getMaxY(), 0.0, half);
        raised.set(moving.getX(), y, moving.getWidth(), moving.getHeight());
        return raised;
    }

    /**
     * Returns the face of a shape a box enters by a hit: the face facing the normal of the hit.
     *
     * @param hit The hit.
     * @return The face, one of {@link TileSides}, {@link TileSides#NONE} for a shape overlapped at the start (the
     *         normal {@code (0, 0)}).
     */
    private static int getFace(RayHit hit)
    {
        final int face;
        if (hit.getNormalY() > 0.0)
        {
            face = TileSides.TOP;
        }
        else if (hit.getNormalY() < 0.0)
        {
            face = TileSides.BOTTOM;
        }
        else if (hit.getNormalX() < 0.0)
        {
            face = TileSides.LEFT;
        }
        else if (hit.getNormalX() > 0.0)
        {
            face = TileSides.RIGHT;
        }
        else
        {
            face = TileSides.NONE;
        }
        return face;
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
        PathBox.set(area,
                    Math.min(moving.getMinX(), moving.getMinX() + dx),
                    Math.min(moving.getMinY(), moving.getMinY() + dy),
                    Math.max(moving.getMaxX(), moving.getMaxX() + dx),
                    Math.max(moving.getMaxY(), moving.getMaxY() + dy));
    }
}
