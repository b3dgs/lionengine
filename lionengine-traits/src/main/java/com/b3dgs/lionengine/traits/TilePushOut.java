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

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitReader;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.RayHit;
import com.b3dgs.lionengine.physics.ShapeQuery;

/**
 * The tile push-out of {@link CollisionSystem}: moves the objects out of the solid shapes of a {@link ShapeQuery}, one
 * axis after the other, lands the falling objects on the one-way platforms of another one, and writes their grounded
 * flag (REQ-STD-010, REQ-MAP-008, REQ-MAP-009, REQ-STD-015, ADR-0028, ADR-0030, decisions 6 and 7, ADR-0083, ADR-0132,
 * ADR-0210).
 *
 * <p>
 * For each non-trigger object of its query (a {@link Transformable}, a {@link Collidable} and a {@link Movable}, none
 * of the excluded trait types), with its displacement of the step measured from its previous position:
 * </p>
 * <ol>
 * <li>X pass: the box at {@code (x, previousY)}; if the object moved right, every solid shape overlapping it puts the
 * box at the left of the leftmost one, if it moved left at the right of the rightmost one; no X displacement, no X
 * pass;</li>
 * <li>Y pass: the box at the resolved X and {@code y}; moving down, above the highest overlapping shape (the object is
 * then grounded), moving up, under the lowest one; no Y displacement, no Y pass;</li>
 * <li>platforms: moving down, a one-way platform overlapping the box of the Y pass whose top is at or under the bottom
 * of the box at the previous position, {@code (previousY + offsetY) - height / 2}, counts as a shape of the Y pass
 * (the object lands on the highest of all); a platform is never met on X, moving up or by an object already lower
 * than its top, so an object jumps through it from below and walks through it from the sides;</li>
 * <li>a velocity component pointing into a shape that stopped the object is set to {@code 0};</li>
 * <li>the {@link Jumpable} of the object, if any, is grounded if and only if the Y pass pushed it up; with neither
 * shapes nor platforms, nothing is pushed and the flags are not written;</li>
 * <li>each pass that stopped the object reports the side and the shape to the {@link TileContactListener}s, the shape
 * at the bound nearest to the center of the object on the other axis (ADR-0136).</li>
 * </ol>
 *
 * <p>
 * A pushed box ends exactly touching the shape, never overlapping it (the position is moved by the last ulps if the
 * {@code double} rounding would leave an overlap), so a resting object does not catch on the seams between floor tiles
 * in the next X pass. The shapes are found by the strict overlap of {@link Box#overlaps(Box)}: a box resting on a floor
 * touches it and does not overlap it, so a grounded object is the one gravity moved down into the floor during the
 * step.
 * </p>
 *
 * <p>
 * A swept object ({@link Collidable#isSwept()}) whose box at its previous position overlaps no solid shape is moved
 * along its path instead of the two passes (ADR-0210): its box is swept from its previous position along its
 * displacement by a {@link TileSweep}; at the first contact it is put touching the shape on the axis of the normal
 * (never overlapping it, as above), its velocity component into the shape is set to {@code 0}, the contact is reported
 * with the side of the normal (a contact below grounds it), and the rest of its displacement on the other axis is swept
 * again from there, so it slides along the shape; at most two contacts, one per axis. With no contact its position is
 * left as is. A swept object overlapping a solid shape at its previous position is resolved by the two passes.
 * </p>
 *
 * <p>
 * Allocates nothing per step: the result buffer of the queries starts empty and grows to
 * {@code max(count, 2 * length)} boxes when a query returns more shapes than it holds (a warm-up cost), then the query
 * is repeated.
 * </p>
 */
final class TilePushOut
{
    /** No box. */
    private static final Box[] NO_BOXES = new Box[0];
    /** No listener. */
    private static final TileContactListener[] NO_LISTENERS = new TileContactListener[0];
    /** Half of a size. */
    private static final double HALF = 0.5;

    /** The transformables. */
    private final TraitReader<Transformable> transformables;
    /** The collidables. */
    private final TraitReader<Collidable> collidables;
    /** The movables. */
    private final TraitReader<Movable> movables;
    /** The jumpables. */
    private final TraitStorage<Jumpable> jumpables;
    /** The pushed objects. */
    private final Query pushed;
    /** The queried box. */
    private final Box box = new Box();
    /** The solid shapes found. */
    private Box[] solids = NO_BOXES;
    /** The platforms found. */
    private Box[] platformBoxes = NO_BOXES;
    /** The solid shapes, {@code null} for none. */
    private ShapeQuery tiles;
    /** The one-way platforms, {@code null} for none. */
    private ShapeQuery platforms;
    /** The platforms found by the last query. */
    private int platformCount;
    /** The shape reported to the listeners. */
    private final Box contact = new Box();
    /** The sweep of the swept objects. */
    private final TileSweep sweep = new TileSweep();
    /** The tile contact listeners, in registration order, replaced on each change. */
    private TileContactListener[] listeners = NO_LISTENERS;

    /**
     * Creates the push-out.
     *
     * @param world The world.
     * @param transformables The storage of {@link Transformable#TYPE} in the world.
     * @param collidables The storage of {@link Collidable#TYPE} in the world.
     * @param movables The storage of {@link Movable#TYPE} in the world.
     * @param jumpables The storage of {@link Jumpable#TYPE} in the world.
     * @param excluded The storages of the excluded trait types in the world, not kept.
     * @throws IllegalArgumentException If an argument is {@code null}, the excluded set contains {@code null} or an
     *             included storage, or a storage belongs to another world.
     */
    TilePushOut(World world,
                TraitStorage<Transformable> transformables,
                TraitStorage<Collidable> collidables,
                TraitStorage<Movable> movables,
                TraitStorage<Jumpable> jumpables,
                TraitStorage<?>[] excluded)
    {
        MovementSystem.check(world, movables, "Movable");
        MovementSystem.check(world, jumpables, "Jumpable");
        this.jumpables = jumpables;
        pushed = world.createQuery(new TraitStorage<?>[]
        {
            transformables, collidables, movables
        }, excluded);
        this.transformables = transformables.createReader(pushed);
        this.collidables = collidables.createReader(pushed);
        this.movables = movables.createReader(pushed);
    }

    /**
     * Returns the pushed objects.
     *
     * @return The query of the objects having a {@link Transformable}, a {@link Collidable}, a {@link Movable} and no
     *         excluded trait; the triggers among them are skipped.
     */
    Query getQuery()
    {
        return pushed;
    }

    /**
     * Returns the solid shapes.
     *
     * @return The solid shapes, {@code null} for none.
     */
    ShapeQuery getShapeQuery()
    {
        return tiles;
    }

    /**
     * Sets the solid shapes.
     *
     * @param tiles The solid shapes, {@code null} for none.
     */
    void setShapeQuery(ShapeQuery tiles)
    {
        this.tiles = tiles;
    }

    /**
     * Returns the one-way platforms.
     *
     * @return The platform query, {@code null} for none.
     */
    ShapeQuery getPlatformQuery()
    {
        return platforms;
    }

    /**
     * Sets the one-way platforms.
     *
     * @param platforms The platform query, {@code null} for none.
     */
    void setPlatformQuery(ShapeQuery platforms)
    {
        this.platforms = platforms;
    }

    /**
     * Pushes every non-trigger object out of the solid shapes, lands it on the platforms and writes its grounded flag;
     * does nothing without shapes and platforms.
     *
     * @throws IllegalArgumentException If the position of a pushed object is not finite.
     */
    void update()
    {
        if (tiles == null && platforms == null)
        {
            return;
        }
        final int count = pushed.getCount();
        for (int i = 0; i < count; i++)
        {
            final Collidable collidable = collidables.get(i);
            if (!collidable.isTrigger())
            {
                final long id = pushed.getId(i);
                final Transformable transformable = transformables.get(i);
                final Movable movable = movables.get(i);
                final boolean grounded;
                if (collidable.isSwept() && isClear(transformable, collidable))
                {
                    grounded = sweep(id, transformable, collidable, movable);
                }
                else
                {
                    pushX(id, transformable, collidable, movable);
                    grounded = pushY(id, transformable, collidable, movable);
                }
                if (jumpables.has(id))
                {
                    jumpables.get(id).setGrounded(grounded);
                }
            }
        }
    }

    /**
     * Tells whether the box of an object at its previous position overlaps no solid shape.
     *
     * @param transformable The position.
     * @param collidable The box.
     * @return {@code true} if no solid shape overlaps it.
     */
    private boolean isClear(Transformable transformable, Collidable collidable)
    {
        boolean clear = true;
        if (tiles != null)
        {
            box.set(transformable.getPreviousX() + collidable.getOffsetX(),
                    transformable.getPreviousY() + collidable.getOffsetY(),
                    collidable.getWidth(),
                    collidable.getHeight());
            clear = find(tiles, false) == 0;
        }
        return clear;
    }

    /**
     * Moves a swept object along its path from its previous position, stopping it at the first shapes it meets, at most
     * one contact per axis, and sliding it on the other axis.
     *
     * @param id The object.
     * @param transformable The position.
     * @param collidable The box.
     * @param movable The velocity.
     * @return {@code true} if a contact below stopped it.
     */
    private boolean sweep(long id, Transformable transformable, Collidable collidable, Movable movable)
    {
        double x = transformable.getPreviousX();
        double y = transformable.getPreviousY();
        double targetX = transformable.getX();
        double targetY = transformable.getY();
        boolean grounded = false;
        boolean stopped = false;
        for (int i = 0; i < 2 && isMoving(x, y, targetX, targetY); i++)
        {
            box.set(x + collidable.getOffsetX(),
                    y + collidable.getOffsetY(),
                    collidable.getWidth(),
                    collidable.getHeight());
            final double dx = targetX - x;
            final double dy = targetY - y;
            if (!sweep.find(tiles, platforms, box, dx, dy))
            {
                break;
            }
            final RayHit hit = sweep.getHit();
            final TileSide side = getSide(hit);
            stop(movable, side);
            report(id, side, sweep.getShape());
            stopped = true;
            if (side == TileSide.FLOOR || side == TileSide.CEILING)
            {
                grounded |= side == TileSide.FLOOR;
                targetY = place(sweep.getShape(), side, collidable.getOffsetY(), collidable.getHeight() * HALF);
                y = targetY;
                x += hit.getFraction() * dx;
            }
            else
            {
                targetX = place(sweep.getShape(), side, collidable.getOffsetX(), collidable.getWidth() * HALF);
                x = targetX;
                y += hit.getFraction() * dy;
            }
        }
        if (stopped)
        {
            transformable.setPosition(targetX, targetY);
        }
        return grounded;
    }

    /**
     * Tells whether a position is not its target.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     * @param targetX The horizontal target.
     * @param targetY The vertical target.
     * @return {@code true} if the position differs from the target on an axis.
     */
    private static boolean isMoving(double x, double y, double targetX, double targetY)
    {
        return Double.compare(x, targetX) != 0 || Double.compare(y, targetY) != 0;
    }

    /**
     * Returns the side of an object stopped by a shape, from the normal of the shape.
     *
     * @param hit The contact, its normal not {@code (0, 0)}.
     * @return {@link TileSide#FLOOR} for a normal up, {@link TileSide#CEILING} down, {@link TileSide#RIGHT} left,
     *         {@link TileSide#LEFT} right.
     */
    private static TileSide getSide(RayHit hit)
    {
        final TileSide side;
        if (hit.getNormalY() > 0.0)
        {
            side = TileSide.FLOOR;
        }
        else if (hit.getNormalY() < 0.0)
        {
            side = TileSide.CEILING;
        }
        else if (hit.getNormalX() < 0.0)
        {
            side = TileSide.RIGHT;
        }
        else
        {
            side = TileSide.LEFT;
        }
        return side;
    }

    /**
     * Sets the velocity component of an object into the shape that stopped it to {@code 0}.
     *
     * @param movable The velocity.
     * @param side The side of the object stopped.
     */
    private static void stop(Movable movable, TileSide side)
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
     * Returns the position on the axis of a side putting the box against the shape.
     *
     * @param shape The shape.
     * @param side The side of the object stopped by the shape.
     * @param offset The offset of the box center from the position on that axis, in meters.
     * @param half The half size of the box on that axis, in meters.
     * @return The position, the box touching the shape without overlapping it.
     */
    private static double place(Box shape, TileSide side, double offset, double half)
    {
        return switch (side)
        {
            case FLOOR -> above(shape.getMaxY(), offset, half);
            case CEILING -> below(shape.getMinY(), offset, half);
            case RIGHT -> below(shape.getMinX(), offset, half);
            case LEFT -> above(shape.getMaxX(), offset, half);
        };
    }

    /**
     * Pushes an object out of the shapes on X, its box at its previous Y.
     *
     * @param id The object.
     * @param transformable The position.
     * @param collidable The box.
     * @param movable The velocity.
     */
    private void pushX(long id, Transformable transformable, Collidable collidable, Movable movable)
    {
        final double x = transformable.getX();
        final double previousX = transformable.getPreviousX();
        if (tiles == null || Double.compare(x, previousX) == 0)
        {
            return;
        }
        box.set(x + collidable.getOffsetX(),
                transformable.getPreviousY() + collidable.getOffsetY(),
                collidable.getWidth(),
                collidable.getHeight());
        final int count = find(tiles, false);
        if (count > 0)
        {
            final double offsetX = collidable.getOffsetX();
            final double half = collidable.getWidth() * HALF;
            final double center = box.getY();
            if (x > previousX)
            {
                final double limit = lowest(count, false);
                transformable.setPosition(below(limit, offsetX, half), transformable.getY());
                movable.setVelocity(Math.min(movable.getVelocityX(), 0.0), movable.getVelocityY());
                report(id, TileSide.RIGHT, nearest(solids, count, false, limit, center, Double.POSITIVE_INFINITY));
            }
            else
            {
                final double limit = highest(count, false);
                transformable.setPosition(above(limit, offsetX, half), transformable.getY());
                movable.setVelocity(Math.max(movable.getVelocityX(), 0.0), movable.getVelocityY());
                report(id, TileSide.LEFT, nearest(solids, count, false, limit, center, Double.POSITIVE_INFINITY));
            }
        }
    }

    /**
     * Pushes an object out of the shapes on Y, its box at its resolved X, and lands it on the platforms it falls onto.
     *
     * @param id The object.
     * @param transformable The position.
     * @param collidable The box.
     * @param movable The velocity.
     * @return {@code true} if the object was pushed up (a contact below).
     */
    private boolean pushY(long id, Transformable transformable, Collidable collidable, Movable movable)
    {
        final double y = transformable.getY();
        final double previousY = transformable.getPreviousY();
        if (Double.compare(y, previousY) == 0)
        {
            return false;
        }
        final double offsetY = collidable.getOffsetY();
        final double half = collidable.getHeight() * HALF;
        box.set(transformable.getX() + collidable.getOffsetX(),
                y + offsetY,
                collidable.getWidth(),
                collidable.getHeight());
        final int count = tiles == null ? 0 : find(tiles, false);
        boolean grounded = false;
        final double center = box.getX();
        if (y < previousY)
        {
            final double bottom = previousY + offsetY - half;
            final double solid = count > 0 ? highest(count, true) : Double.NEGATIVE_INFINITY;
            final double top = Math.max(solid, highestPlatform(bottom));
            if (top > Double.NEGATIVE_INFINITY)
            {
                transformable.setPosition(transformable.getX(), above(top, offsetY, half));
                movable.setVelocity(movable.getVelocityX(), Math.max(movable.getVelocityY(), 0.0));
                grounded = true;
                final Box floor = nearest(solids, count, true, top, center, Double.POSITIVE_INFINITY);
                final Box platform = nearest(platformBoxes, platformCount, true, top, center, bottom);
                report(id, TileSide.FLOOR, closer(floor, platform, center));
            }
        }
        else if (count > 0)
        {
            final double limit = lowest(count, true);
            transformable.setPosition(transformable.getX(), below(limit, offsetY, half));
            movable.setVelocity(movable.getVelocityX(), Math.min(movable.getVelocityY(), 0.0));
            report(id, TileSide.CEILING, nearest(solids, count, true, limit, center, Double.POSITIVE_INFINITY));
        }
        return grounded;
    }

    /**
     * Returns the highest top of the platforms overlapping the box that are at or under the previous bottom of the
     * object.
     *
     * @param bottom The bottom of the box at the previous position, in meters.
     * @return The highest top, in meters, {@link Double#NEGATIVE_INFINITY} if none.
     */
    private double highestPlatform(double bottom)
    {
        double limit = Double.NEGATIVE_INFINITY;
        platformCount = 0;
        if (platforms != null)
        {
            final int count = find(platforms, true);
            platformCount = count;
            for (int i = 0; i < count; i++)
            {
                final double top = platformBoxes[i].getMaxY();
                if (top <= bottom)
                {
                    limit = Math.max(limit, top);
                }
            }
        }
        return limit;
    }

    /**
     * Returns the lowest lower bound of the found shapes on an axis.
     *
     * @param count The found shapes, at least one.
     * @param vertical {@code true} for Y, {@code false} for X.
     * @return The lowest lower bound, in meters.
     */
    private double lowest(int count, boolean vertical)
    {
        double limit = Double.POSITIVE_INFINITY;
        for (int i = 0; i < count; i++)
        {
            limit = Math.min(limit, vertical ? solids[i].getMinY() : solids[i].getMinX());
        }
        return limit;
    }

    /**
     * Returns the highest upper bound of the found shapes on an axis.
     *
     * @param count The found shapes, at least one.
     * @param vertical {@code true} for Y, {@code false} for X.
     * @return The highest upper bound, in meters.
     */
    private double highest(int count, boolean vertical)
    {
        double limit = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < count; i++)
        {
            limit = Math.max(limit, vertical ? solids[i].getMaxY() : solids[i].getMaxX());
        }
        return limit;
    }

    /**
     * Adds a tile contact listener at the end of the list; it receives the contacts from the next step.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is {@code null} or already registered.
     */
    void addListener(TileContactListener listener)
    {
        if (listener == null || indexOf(listener) >= 0)
        {
            throw new IllegalArgumentException("Tile contact listener is null or already registered");
        }
        final TileContactListener[] grown = new TileContactListener[listeners.length + 1];
        System.arraycopy(listeners, 0, grown, 0, listeners.length);
        grown[listeners.length] = listener;
        listeners = grown;
    }

    /**
     * Removes a tile contact listener; it receives no contact from the next one.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is not registered.
     */
    void removeListener(TileContactListener listener)
    {
        final int index = indexOf(listener);
        if (index < 0)
        {
            throw new IllegalArgumentException("Tile contact listener not registered");
        }
        final TileContactListener[] shrunk = new TileContactListener[listeners.length - 1];
        System.arraycopy(listeners, 0, shrunk, 0, index);
        System.arraycopy(listeners, index + 1, shrunk, index, shrunk.length - index);
        listeners = shrunk;
    }

    /**
     * Returns the position of a listener, by identity.
     *
     * @param listener The listener looked for, possibly {@code null}.
     * @return The position, {@code -1} if absent.
     */
    private int indexOf(TileContactListener listener)
    {
        for (int i = 0; i < listeners.length; i++)
        {
            if (listeners[i] == listener)
            {
                return i;
            }
        }
        return -1;
    }

    /**
     * Reports a contact to the listeners current at its start.
     *
     * @param id The object.
     * @param side The side of the object.
     * @param shape The shape that stopped it, {@code null} to report nothing.
     */
    private void report(long id, TileSide side, Box shape)
    {
        if (shape != null)
        {
            final TileContactListener[] current = listeners;
            for (final TileContactListener listener : current)
            {
                contact.set(shape);
                listener.onTileContact(id, side, contact);
            }
        }
    }

    /**
     * Returns the found shape whose bound on an axis is a limit, the nearest to a center on the other axis.
     *
     * @param boxes The found shapes.
     * @param count The number of found shapes.
     * @param vertical {@code true} for a bound on Y (a floor or a ceiling), {@code false} on X (a wall).
     * @param limit The bound the object was put against.
     * @param center The center of the object on the other axis.
     * @param under The highest top of an accepted shape, {@link Double#POSITIVE_INFINITY} for no condition.
     * @return The shape, {@code null} without listener or shape at the limit.
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    private Box nearest(Box[] boxes, int count, boolean vertical, double limit, double center, double under)
    {
        Box found = null;
        if (listeners.length > 0)
        {
            double distance = Double.POSITIVE_INFINITY;
            for (int i = 0; i < count; i++)
            {
                final Box shape = boxes[i];
                final double gap = Math.abs((vertical ? shape.getX() : shape.getY()) - center);
                if (isAt(shape, vertical, limit) && shape.getMaxY() <= under && gap < distance)
                {
                    distance = gap;
                    found = shape;
                }
            }
        }
        return found;
    }

    /**
     * Tells whether a bound of a shape is a limit.
     *
     * @param shape The shape.
     * @param vertical {@code true} for the bounds on Y, {@code false} on X.
     * @param limit The limit.
     * @return {@code true} if its lower or its upper bound on the axis is the limit.
     */
    private static boolean isAt(Box shape, boolean vertical, double limit)
    {
        final double min = vertical ? shape.getMinY() : shape.getMinX();
        final double max = vertical ? shape.getMaxY() : shape.getMaxX();
        return Double.compare(min, limit) == 0 || Double.compare(max, limit) == 0;
    }

    /**
     * Returns the shape whose center is nearer to a center on X, the first on a tie.
     *
     * @param first The first shape, {@code null} if none.
     * @param second The second shape, {@code null} if none.
     * @param center The center, in meters.
     * @return The nearer shape, {@code null} if both are {@code null}.
     */
    private static Box closer(Box first, Box second, double center)
    {
        final Box found;
        if (first == null)
        {
            found = second;
        }
        else
        {
            final boolean firstNearer = second == null
                                        || Math.abs(first.getX() - center) <= Math.abs(second.getX() - center);
            found = firstNearer ? first : second;
        }
        return found;
    }

    /**
     * Finds the shapes overlapping the box, growing the buffer when they do not fit.
     *
     * @param query The shapes or the platforms.
     * @param platform {@code true} to write the platform buffer, {@code false} the solid one.
     * @return The number of shapes found, all in the buffer.
     */
    private int find(ShapeQuery query, boolean platform)
    {
        Box[] buffer = platform ? platformBoxes : solids;
        int count = query.query(box, buffer);
        if (count > buffer.length)
        {
            final Box[] grown = new Box[Math.max(count, buffer.length * 2)];
            System.arraycopy(buffer, 0, grown, 0, buffer.length);
            for (int i = buffer.length; i < grown.length; i++)
            {
                grown[i] = new Box();
            }
            buffer = grown;
            if (platform)
            {
                platformBoxes = grown;
            }
            else
            {
                solids = grown;
            }
            count = query.query(box, buffer);
        }
        return count;
    }

    /**
     * Returns the position putting the upper bound of a box at or under a limit, as close as the {@code double} values
     * allow.
     *
     * @param limit The limit, in meters.
     * @param offset The offset of the box center from the position, in meters.
     * @param half The half size of the box, in meters.
     * @return The position, whose box bound {@code (position + offset) + half} is not greater than the limit.
     */
    private static double below(double limit, double offset, double half)
    {
        double position = limit - half - offset;
        while (position + offset + half > limit)
        {
            position = Math.nextAfter(position, Double.NEGATIVE_INFINITY);
        }
        return position;
    }

    /**
     * Returns the position putting the lower bound of a box at or over a limit, as close as the {@code double} values
     * allow.
     *
     * @param limit The limit, in meters.
     * @param offset The offset of the box center from the position, in meters.
     * @param half The half size of the box, in meters.
     * @return The position, whose box bound {@code (position + offset) - half} is not lower than the limit.
     */
    private static double above(double limit, double offset, double half)
    {
        double position = limit + half - offset;
        while (position + offset - half < limit)
        {
            position = Math.nextUp(position);
        }
        return position;
    }
}
