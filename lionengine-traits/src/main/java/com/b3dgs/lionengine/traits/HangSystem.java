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

import com.b3dgs.lionengine.ecs.GameSystem;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.MarkQuery;
import com.b3dgs.lionengine.physics.ShapeQuery;

/**
 * Standard system {@code Hang}: the hands of the {@link Hanger}s catch the horizontal lines marked on the cells (a
 * rope, a climbing edge) while they fall past them, hold them on the lines, move them along, and lets them climb up,
 * let go and jump from them, and climb down from a line they stand on to hang from it, by its operations (REQ-STD-024,
 * ADR-0426, ADR-0444).
 *
 * <p>
 * Lines: the game declares the kinds of lines ({@link HangKind}) at construction, and gives the marks of the cells
 * ({@link #setMarkQuery(MarkQuery)}, none by default: nothing is caught; for a tile map, its {@code TileMarks}). A line
 * is a run of consecutive cells of one row whose marks meet the marks of one kind; it spans from the left edge of its
 * first cell to the right edge of its last cell, at the height of its kind in its cells. The hands of an object are at
 * the middle of the top of the box of its {@link Collidable} plus the place of the hands of its {@link Hanger}.
 * </p>
 *
 * <p>
 * At each step, for each object having a {@link Transformable}, a {@link Movable}, a {@link Collidable} and a
 * {@link Hanger}, in ascending ID:
 * </p>
 * <ol>
 * <li><b>Catch.</b> A free hanger first counts the step off its delay; once the delay is over (less than
 * {@value #TIME_EPSILON} s left), with a vertical velocity that is not upward, it catches a line of a kind it catches
 * ({@link Hanger#getKinds()}) when the X of its hands at the end of the step is inside the span of the line, its ends
 * included, and the line is between its hands at the previous position and its hands at the end of the step, widened
 * by the catch distance: {@code handsEnd - catchDistance <= line <= handsPrevious} (Y up). Of several lines, the
 * highest is caught, then the lowest index of kind. The object is put with its hands on the line (its X kept), its
 * velocity set to {@code 0}, the grounded flag of its {@link Jumpable}, if it has one, cleared; it hangs, and
 * {@link HangEvent#CATCH} is reported.</li>
 * <li><b>Hanging.</b> A hanging hanger stays with its hands on the line: the vertical move of the step is cancelled
 * and its vertical velocity set to {@code 0}. On a kind that allows moving, its horizontal move stands, its hands
 * stopped at the ends of the line (its horizontal velocity then set to {@code 0}); on another kind, its horizontal move
 * is cancelled and its horizontal velocity set to {@code 0}. The line is read again at each step from the cell under
 * the hands, so it follows the marks added or removed; a cell under the hands that lost the marks of the kind lets the
 * hanger go, as {@link #release(long)} does.</li>
 * <li><b>Climbing.</b> A climbing hanger counts the step off its climb; until it is over, it is held where it was at
 * the previous position, its velocity {@code 0}, so the push-out has no move to resolve and the gravity makes it
 * neither fall nor land. At the end of a climb up, its box is put with the middle of its bottom at the X of its hands
 * on the line, its previous position set to it too (no move for the push-out), its velocity {@code 0}; it is free,
 * without delay, and {@link HangEvent#CLIMB} is reported. Its {@link Jumpable} is grounded by the push-out of the next
 * step, once its gravity moves it into the floor. At the end of a climb down ({@link Hanger#isDescending()}), it is
 * put with its hands on the line at the X its climb down fixed, its previous position set to it too, its velocity
 * {@code 0}, the grounded flag of its {@link Jumpable}, if it has one, cleared; it hangs, and {@link HangEvent#CATCH}
 * is reported.</li>
 * </ol>
 *
 * <p>
 * Operations, called by the game from its actions, between steps or from a system before this one:
 * {@link #climb(long)}, {@link #descend(long)}, {@link #release(long)} and {@link #jump(long, double, double)}. A
 * release, a jump or the start of a climb down reports its event in the call. The listeners
 * ({@link #addListener(HangListener)}) are called synchronously.
 * </p>
 *
 * <p>
 * With the collision: a hanging or climbing hanger is still a mover of the push-out of {@link CollisionSystem}, which
 * stops it on X against a wall; since its vertical move is cancelled, it has no Y pass and is never grounded while
 * hanging. A catch happens before the push-out of the same step.
 * </p>
 *
 * <p>
 * Units: meters, seconds, meters per second. The result depends only on the positions, the velocities, the marks, the
 * solid shapes and the IDs, never on rendering or a frontend.
 * </p>
 *
 * <p>
 * Slot: {@value #SLOT} (ADR-0034), after {@link MovementSystem} ({@value MovementSystem#SLOT}) and
 * {@link TrackSystem} ({@value TrackSystem#SLOT}), so that the hands are read where the step moved them, and before
 * {@link CollisionSystem} ({@value CollisionSystem#SLOT}), so that the push-out resolves the held positions.
 * </p>
 *
 * <p>
 * Preconditions: the storages are the ones {@link World#register(com.b3dgs.lionengine.ecs.TraitType)} returned in the
 * given world; the system is added to that world only, with {@link World#addSystem(GameSystem, int)} and
 * {@link #SLOT}; the positions, sizes and offsets are finite. It creates one query at construction and allocates
 * nothing per step once its buffers fit the objects and the cells found; its listeners are kept in a list that grows.
 * Runtime thread only; it owns nothing to close.
 * </p>
 *
 * @since 11.0.0
 */
public final class HangSystem implements GameSystem
{
    /** The slot of the system (ADR-0034). */
    public static final int SLOT = 3200;
    /** The most kinds of a system: one bit each in the kinds of a {@link Hanger}. */
    public static final int MAX_KINDS = Integer.SIZE;
    /** The time left, in seconds, under which a delay or a climb is over. */
    public static final double TIME_EPSILON = 1e-9;

    /** The margin of the area of the cells queried around the hands, in meters. */
    private static final double MARGIN = 1e-6;
    /** Half of a size. */
    private static final double HALF = 0.5;
    /** Cells and objects before the first growth. */
    private static final int CAPACITY = 8;

    /** The positions. */
    private final TraitStorage<Transformable> transformables;
    /** The velocities. */
    private final TraitStorage<Movable> movables;
    /** The boxes. */
    private final TraitStorage<Collidable> collidables;
    /** The grounded flags. */
    private final TraitStorage<Jumpable> jumpables;
    /** The hangers. */
    private final TraitStorage<Hanger> hangers;
    /** The hanging objects. */
    private final Query query;
    /** The kinds, by index. */
    private final HangKind[] kinds;
    /** The mask of the indexes of the kinds that allow climbing, the kind {@code i} the bit {@code 1 << i}. */
    private final int climbKinds;
    /** The area queried. */
    private final Box area = new Box();
    /** The solid shapes found by the climb check. */
    private final Box[] fit =
    {
        new Box()
    };
    /** The cells found by a catch. */
    private Box[] cells = createBoxes(CAPACITY);
    /** The IDs of the step, ascending. */
    private long[] ids = new long[CAPACITY];
    /** The listeners. */
    private HangListener[] listeners = new HangListener[CAPACITY];
    /** Number of listeners. */
    private int listenerCount;
    /** The marks of the cells, {@code null} for none. */
    private MarkQuery marks;
    /** The solid shapes, {@code null} for none. */
    private ShapeQuery shapes;
    /** The index of the cell of the line found, in {@link #cells}. */
    private int foundCell;
    /** The kind of the line found, {@link Hanger#NO_KIND} for none. */
    private int foundKind;
    /** The height of the line found, in meters. */
    private double foundY;

    /**
     * Creates the system, without mark query, solid shapes and listener.
     *
     * @param world The world the system is added to.
     * @param transformables The storage of {@link Transformable#TYPE} in the world.
     * @param movables The storage of {@link Movable#TYPE} in the world.
     * @param collidables The storage of {@link Collidable#TYPE} in the world.
     * @param jumpables The storage of {@link Jumpable#TYPE} in the world, whose flags a catch clears; a hanger needs
     *            no {@link Jumpable}.
     * @param hangers The storage of {@link Hanger#TYPE} in the world.
     * @param kinds The kinds of lines, by index, from {@code 1} to {@value #MAX_KINDS}; the array is copied.
     * @throws IllegalArgumentException If an argument is {@code null}, the kinds are empty, more than
     *             {@value #MAX_KINDS} or contain {@code null}, or a storage belongs to another world.
     * @throws IllegalStateException If called during a flush, or if the world failed.
     */
    public HangSystem(World world,
                      TraitStorage<Transformable> transformables,
                      TraitStorage<Movable> movables,
                      TraitStorage<Collidable> collidables,
                      TraitStorage<Jumpable> jumpables,
                      TraitStorage<Hanger> hangers,
                      HangKind[] kinds)
    {
        MovementSystem.check(world, transformables, "Transformable");
        MovementSystem.check(world, movables, "Movable");
        MovementSystem.check(world, collidables, "Collidable");
        MovementSystem.check(world, jumpables, "Jumpable");
        MovementSystem.check(world, hangers, "Hanger");
        this.kinds = checkKinds(kinds);
        climbKinds = getClimbKinds(this.kinds);
        query = world.createQuery(transformables, movables, collidables, hangers);
        this.transformables = transformables;
        this.movables = movables;
        this.collidables = collidables;
        this.jumpables = jumpables;
        this.hangers = hangers;
    }

    /**
     * Checks and copies the kinds.
     *
     * @param kinds The kinds.
     * @return The copy.
     * @throws IllegalArgumentException If the kinds are {@code null}, empty, too many or contain {@code null}.
     */
    private static HangKind[] checkKinds(HangKind[] kinds)
    {
        if (kinds == null || kinds.length == 0 || kinds.length > MAX_KINDS)
        {
            throw new IllegalArgumentException("Hang kinds null, empty or more than " + MAX_KINDS);
        }
        final HangKind[] copy = kinds.clone();
        for (final HangKind kind : copy)
        {
            if (kind == null)
            {
                throw new IllegalArgumentException("Hang kind is null");
            }
        }
        return copy;
    }

    /**
     * Returns the kinds that allow climbing.
     *
     * @param kinds The kinds, by index.
     * @return The mask of their indexes, the kind {@code i} the bit {@code 1 << i}.
     */
    private static int getClimbKinds(HangKind[] kinds)
    {
        int mask = 0;
        for (int k = 0; k < kinds.length; k++)
        {
            if (kinds[k].climb())
            {
                mask |= 1 << k;
            }
        }
        return mask;
    }

    /**
     * Creates boxes.
     *
     * @param count The number of boxes.
     * @return The boxes.
     */
    private static Box[] createBoxes(int count)
    {
        final Box[] boxes = new Box[count];
        for (int i = 0; i < count; i++)
        {
            boxes[i] = new Box();
        }
        return boxes;
    }

    /**
     * Returns the height of the hands over the position of an object.
     *
     * @param collidable The box of the object.
     * @param hanger The hanger of the object.
     * @return The vertical distance from the position to the hands, in meters.
     */
    private static double getHandsUp(Collidable collidable, Hanger hanger)
    {
        return collidable.getOffsetY() + collidable.getHeight() * HALF + hanger.getHandsY();
    }

    /**
     * Returns the center of the cell of the line held under the hands, the hands kept on the line.
     *
     * @param hanger The hanger, hanging.
     * @param handsX The horizontal place of the hands, in meters.
     * @return The horizontal center of the cell, in meters.
     */
    private static double getCellX(Hanger hanger, double handsX)
    {
        final double width = hanger.getCellWidth();
        final double minX = hanger.getLineMinX();
        final double count = Math.max(1.0, Math.rint((hanger.getLineMaxX() - minX) / width));
        final double column = Math.clamp(Math.floor((handsX - minX) / width), 0.0, count - 1.0);
        return minX + (column + HALF) * width;
    }

    /**
     * Returns the hanging objects.
     *
     * @return The query of the objects having a {@link Transformable}, a {@link Movable}, a {@link Collidable} and a
     *         {@link Hanger}.
     */
    public Query getQuery()
    {
        return query;
    }

    /**
     * Returns the number of kinds.
     *
     * @return The number of kinds given at construction.
     */
    public int getKindCount()
    {
        return kinds.length;
    }

    /**
     * Returns a kind.
     *
     * @param index The index of the kind, in {@code [0, }{@link #getKindCount()}{@code )}.
     * @return The kind.
     * @throws IndexOutOfBoundsException If the index is outside its range.
     */
    public HangKind getKind(int index)
    {
        return kinds[index];
    }

    /**
     * Returns the marks of the cells.
     *
     * @return The mark query, {@code null} for none.
     */
    public MarkQuery getMarkQuery()
    {
        return marks;
    }

    /**
     * Sets the marks of the cells, read from the next step; without them nothing is caught and the lines held are let
     * go at the next step.
     *
     * @param marks The mark query, {@code null} for none; kept.
     */
    public void setMarkQuery(MarkQuery marks)
    {
        this.marks = marks;
    }

    /**
     * Returns the solid shapes checked by a climb.
     *
     * @return The shape query, {@code null} for none.
     */
    public ShapeQuery getShapeQuery()
    {
        return shapes;
    }

    /**
     * Sets the solid shapes checked by a climb: the box standing on the line must overlap none of them. Give the
     * same solid shapes as the {@link CollisionSystem}, for a tile map the map itself.
     *
     * @param shapes The shape query, {@code null} for none: every climb fits; kept.
     */
    public void setShapeQuery(ShapeQuery shapes)
    {
        this.shapes = shapes;
    }

    /**
     * Adds a listener of the events.
     *
     * @param listener The listener, not {@code null}, not added yet.
     * @throws IllegalArgumentException If the listener is {@code null} or already added.
     */
    public void addListener(HangListener listener)
    {
        if (listener == null || indexOf(listener) >= 0)
        {
            throw new IllegalArgumentException("Hang listener null or already added");
        }
        if (listenerCount == listeners.length)
        {
            final HangListener[] grown = new HangListener[listeners.length * 2];
            System.arraycopy(listeners, 0, grown, 0, listenerCount);
            listeners = grown;
        }
        listeners[listenerCount] = listener;
        listenerCount++;
    }

    /**
     * Removes a listener of the events; nothing happens for a listener not added.
     *
     * @param listener The listener.
     */
    public void removeListener(HangListener listener)
    {
        final int index = indexOf(listener);
        if (index >= 0)
        {
            System.arraycopy(listeners, index + 1, listeners, index, listenerCount - index - 1);
            listenerCount--;
            listeners[listenerCount] = null;
        }
    }

    /**
     * Climbs up onto the line held: the object stands on it at the end of the climb duration of its {@link Hanger}.
     *
     * <p>
     * Done only for a hanging object whose line is of a kind that allows climbing, when its box, with the middle of
     * its bottom at the X of its hands on the line, overlaps no solid shape ({@link #setShapeQuery(ShapeQuery)}): it is
     * then climbing, its velocity set to {@code 0}. Otherwise nothing changes.
     * </p>
     *
     * @param objectId The ID of an object having a {@link Hanger}.
     * @return {@code true} if the climb started.
     * @throws IllegalArgumentException If the ID is stale or never named an object of the world.
     * @throws IllegalStateException If the object has no {@link Hanger}, or is pending.
     */
    public boolean climb(long objectId)
    {
        final Hanger hanger = hangers.get(objectId);
        boolean started = false;
        if (hanger.isHanging() && kinds[hanger.getKind()].climb())
        {
            final Collidable collidable = collidables.get(objectId);
            final double x = transformables.get(objectId).getX() + collidable.getOffsetX() + hanger.getHandsX();
            final double height = collidable.getHeight();
            if (fits(x, hanger.getLineY() + height * HALF, collidable.getWidth(), height))
            {
                hanger.climb();
                movables.get(objectId).setVelocity(0.0, 0.0);
                started = true;
            }
        }
        return started;
    }

    /**
     * Climbs down from a line the object stands on, to hang from it at the end of the climb duration of its
     * {@link Hanger}: the mirror of {@link #climb(long)}.
     *
     * <p>
     * Done only for a free object whose {@link Jumpable} is grounded, standing on a line: the cells under the bottom of
     * its box whose marks meet the marks of a kind that allows climbing and that its {@link Hanger} catches
     * ({@link Hanger#getKinds()}), the line of the kind at the height of the bottom of the box, at its position or at
     * its previous one (so that a call from a system after {@link MovementSystem} in the step reads it where it stood),
     * within {@code 1e-6} m. Of several lines, the highest is taken, then the lowest index of kind. Its hands are to
     * end on the line at the X of the middle of the bottom of its box, kept inside the span of the line: the mirror of
     * a climb up, which ends with the middle of the bottom of the box at the X of the hands. The climb down is done
     * when its box hanging there overlaps no solid shape ({@link #setShapeQuery(ShapeQuery)}): the object is then
     * climbing, {@link Hanger#isDescending()} {@code true}, its velocity set to {@code 0}, the kind and the line read
     * through its {@link Hanger}, and {@link HangEvent#CLIMB} is reported in the call. Otherwise, in the air, without
     * mark query, on no such line or when the box would overlap a solid shape, nothing changes.
     * </p>
     *
     * <p>
     * Until the end of the climb the object is held where it stood (rule "Climbing" of the system); then it hangs from
     * the line, its velocity {@code 0}, not grounded, and {@link HangEvent#CATCH} is reported. A standing object
     * reaches a rope only if the game gives the cell of the rope a floor, such as a one-way platform: a solid tile
     * under the line is a solid shape the hanging box overlaps.
     * </p>
     *
     * @param objectId The ID of an object having a {@link Hanger}.
     * @return {@code true} if the climb down started.
     * @throws IllegalArgumentException If the ID is stale or never named an object of the world.
     * @throws IllegalStateException If the object has no {@link Hanger}, or is pending, or is free and grounded without
     *             a {@link Transformable}, a {@link Movable} or a {@link Collidable}.
     */
    public boolean descend(long objectId)
    {
        final Hanger hanger = hangers.get(objectId);
        final boolean standing = hanger.getState() == HangState.FREE
                                 && jumpables.has(objectId)
                                 && jumpables.get(objectId).isGrounded();
        boolean started = false;
        if (standing && marks != null && findUnder(objectId, hanger))
        {
            final Box cell = cells[foundCell];
            final int mask = kinds[foundKind].marks();
            final double width = cell.getWidth();
            final double minX = HangLines.left(marks, mask, cell.getX(), cell.getY(), width);
            final double maxX = HangLines.right(marks, mask, cell.getX(), cell.getY(), width);
            final Collidable collidable = collidables.get(objectId);
            final double feetX = transformables.get(objectId).getX() + collidable.getOffsetX();
            final double handsX = Math.clamp(feetX, minX, maxX);
            final double height = collidable.getHeight();
            final double y = foundY - hanger.getHandsY() - height * HALF;
            if (fits(handsX - hanger.getHandsX(), y, collidable.getWidth(), height))
            {
                hanger.descend(foundKind, cell.getY(), width, minX, maxX, foundY, handsX);
                movables.get(objectId).setVelocity(0.0, 0.0);
                report(objectId, HangEvent.CLIMB, foundKind, minX, maxX, foundY);
                started = true;
            }
        }
        return started;
    }

    /**
     * Lets go of the line held: the object is free and falls with its velocity; its delay starts, and
     * {@link HangEvent#RELEASE} is reported. Nothing changes for an object that does not hang (free or climbing).
     *
     * @param objectId The ID of an object having a {@link Hanger}.
     * @return {@code true} if the object let go.
     * @throws IllegalArgumentException If the ID is stale or never named an object of the world.
     * @throws IllegalStateException If the object has no {@link Hanger}, or is pending.
     */
    public boolean release(long objectId)
    {
        final Hanger hanger = hangers.get(objectId);
        final boolean hanging = hanger.isHanging();
        if (hanging)
        {
            letGo(objectId, hanger, HangEvent.RELEASE);
        }
        return hanging;
    }

    /**
     * Jumps from the line held: the object is free with the given velocity; its delay starts, and
     * {@link HangEvent#JUMP} is reported. Nothing changes for an object that does not hang (free or climbing).
     *
     * @param objectId The ID of an object having a {@link Hanger} and a {@link Movable}.
     * @param velocityX The horizontal velocity of the jump, in meters per second, finite.
     * @param velocityY The vertical velocity of the jump, in meters per second, finite, positive up.
     * @return {@code true} if the object jumped.
     * @throws IllegalArgumentException If a velocity is infinite or not a number, or the ID is stale or never named an
     *             object of the world.
     * @throws IllegalStateException If the object has no {@link Hanger} or no {@link Movable}, or is pending.
     */
    public boolean jump(long objectId, double velocityX, double velocityY)
    {
        if (!Double.isFinite(velocityX) || !Double.isFinite(velocityY))
        {
            throw new IllegalArgumentException("Jump velocity is not finite: " + velocityX + ", " + velocityY);
        }
        final Hanger hanger = hangers.get(objectId);
        final boolean hanging = hanger.isHanging();
        if (hanging)
        {
            movables.get(objectId).setVelocity(velocityX, velocityY);
            letGo(objectId, hanger, HangEvent.JUMP);
        }
        return hanging;
    }

    /**
     * Catches the lines, holds the hangers on them and ends the climbs, in ascending ID.
     *
     * @param stepSeconds The constant step, in seconds, positive and finite (ADR-0017).
     */
    @Override
    public void update(double stepSeconds)
    {
        final int count = query.getCount();
        if (ids.length < count)
        {
            ids = new long[Math.max(count, ids.length * 2)];
        }
        query.copySortedIds(ids);
        for (int i = 0; i < count; i++)
        {
            final long id = ids[i];
            final Hanger hanger = hangers.get(id);
            final HangState state = hanger.getState();
            if (state == HangState.HANGING)
            {
                hold(id, hanger);
            }
            else if (state == HangState.CLIMBING)
            {
                climbing(id, hanger, stepSeconds);
            }
            else if (hanger.tickDelay(stepSeconds, TIME_EPSILON) && marks != null)
            {
                catchLine(id, hanger);
            }
        }
    }

    /**
     * Returns the index of a listener.
     *
     * @param listener The listener.
     * @return The index, {@code -1} if not added.
     */
    private int indexOf(HangListener listener)
    {
        int index = -1;
        for (int i = 0; i < listenerCount && index < 0; i++)
        {
            if (listeners[i] == listener)
            {
                index = i;
            }
        }
        return index;
    }

    /**
     * Reports an event to the listeners.
     *
     * @param objectId The ID of the object.
     * @param event The event.
     * @param kind The index of the kind of the line.
     * @param minX The left end of the line, in meters.
     * @param maxX The right end of the line, in meters.
     * @param y The height of the line, in meters.
     */
    private void report(long objectId, HangEvent event, int kind, double minX, double maxX, double y)
    {
        for (int i = 0; i < listenerCount; i++)
        {
            listeners[i].onHang(objectId, event, kind, minX, maxX, y);
        }
    }

    /**
     * Lets a hanger go, its delay started, and reports it.
     *
     * @param objectId The ID of the object.
     * @param hanger The hanger, hanging.
     * @param event The event reported.
     */
    private void letGo(long objectId, Hanger hanger, HangEvent event)
    {
        final int kind = hanger.getKind();
        final double minX = hanger.getLineMinX();
        final double maxX = hanger.getLineMaxX();
        final double y = hanger.getLineY();
        hanger.release();
        report(objectId, event, kind, minX, maxX, y);
    }

    /**
     * Tells whether a box overlaps no solid shape.
     *
     * @param x The horizontal center of the box, in meters.
     * @param y The vertical center of the box, in meters.
     * @param width The width of the box, in meters.
     * @param height The height of the box, in meters.
     * @return {@code true} without solid shape overlapping it.
     */
    private boolean fits(double x, double y, double width, double height)
    {
        boolean free = true;
        if (shapes != null)
        {
            area.set(x, y, width, height);
            free = shapes.query(area, fit) == 0;
        }
        return free;
    }

    /**
     * Holds a hanging hanger on its line, moves it along when its kind allows it, and lets it go when its line lost
     * its marks.
     *
     * @param id The ID of the object.
     * @param hanger The hanger, hanging.
     */
    private void hold(long id, Hanger hanger)
    {
        final Transformable transformable = transformables.get(id);
        final Movable movable = movables.get(id);
        final Collidable collidable = collidables.get(id);
        final HangKind kind = kinds[hanger.getKind()];
        final boolean move = kind.move();
        double x = move ? transformable.getX() : transformable.getPreviousX();
        double velocityX = move ? movable.getVelocityX() : 0.0;
        final double offset = collidable.getOffsetX() + hanger.getHandsX();
        final double handsX = x + offset;
        final double cellX = getCellX(hanger, handsX);
        final double cellY = hanger.getCellY();
        if (marks == null || !HangLines.isOf(marks, kind.marks(), cellX, cellY))
        {
            letGo(id, hanger, HangEvent.RELEASE);
        }
        else
        {
            final double width = hanger.getCellWidth();
            final double minX = HangLines.left(marks, kind.marks(), cellX, cellY, width);
            final double maxX = HangLines.right(marks, kind.marks(), cellX, cellY, width);
            hanger.setSpan(minX, maxX);
            if (handsX < minX || handsX > maxX)
            {
                x = Math.clamp(handsX, minX, maxX) - offset;
                velocityX = 0.0;
            }
            transformable.setPosition(x, hanger.getLineY() - getHandsUp(collidable, hanger));
            movable.setVelocity(velocityX, 0.0);
        }
    }

    /**
     * Holds a climbing hanger, and puts it on its line, or hanging from it, at the end of the climb.
     *
     * @param id The ID of the object.
     * @param hanger The hanger, climbing.
     * @param stepSeconds The step, in seconds.
     */
    private void climbing(long id, Hanger hanger, double stepSeconds)
    {
        final Transformable transformable = transformables.get(id);
        movables.get(id).setVelocity(0.0, 0.0);
        if (!hanger.tickClimb(stepSeconds, TIME_EPSILON))
        {
            transformable.setPosition(transformable.getPreviousX(), transformable.getPreviousY());
        }
        else if (hanger.isDescending())
        {
            endDescent(id, hanger, transformable);
        }
        else
        {
            endClimb(id, hanger, transformable);
        }
    }

    /**
     * Puts a hanger that climbed up standing on its line, free.
     *
     * @param id The ID of the object.
     * @param hanger The hanger, at the end of its climb up.
     * @param transformable The position of the object.
     */
    private void endClimb(long id, Hanger hanger, Transformable transformable)
    {
        final Collidable collidable = collidables.get(id);
        final double x = transformable.getPreviousX() + hanger.getHandsX();
        final double y = hanger.getLineY() - collidable.getOffsetY() + collidable.getHeight() * HALF;
        transformable.setPosition(x, y);
        transformable.setPreviousPosition(x, y);
        final int kind = hanger.getKind();
        final double minX = hanger.getLineMinX();
        final double maxX = hanger.getLineMaxX();
        final double lineY = hanger.getLineY();
        hanger.land();
        report(id, HangEvent.CLIMB, kind, minX, maxX, lineY);
    }

    /**
     * Puts a hanger that climbed down hanging from its line, its hands on it.
     *
     * @param id The ID of the object.
     * @param hanger The hanger, at the end of its climb down.
     * @param transformable The position of the object.
     */
    private void endDescent(long id, Hanger hanger, Transformable transformable)
    {
        final Collidable collidable = collidables.get(id);
        final double x = hanger.getDescentX() - collidable.getOffsetX() - hanger.getHandsX();
        final double y = hanger.getLineY() - getHandsUp(collidable, hanger);
        transformable.setPosition(x, y);
        transformable.setPreviousPosition(x, y);
        final int kind = hanger.getKind();
        final double minX = hanger.getLineMinX();
        final double maxX = hanger.getLineMaxX();
        final double lineY = hanger.getLineY();
        hanger.hang(kind, hanger.getCellY(), hanger.getCellWidth(), minX, maxX, lineY);
        if (jumpables.has(id))
        {
            jumpables.get(id).setGrounded(false);
        }
        report(id, HangEvent.CATCH, kind, minX, maxX, lineY);
    }

    /**
     * Catches the line a free hanger falls past, if any.
     *
     * @param id The ID of the object.
     * @param hanger The hanger, free, its delay over.
     */
    private void catchLine(long id, Hanger hanger)
    {
        final Movable movable = movables.get(id);
        final Transformable transformable = transformables.get(id);
        final Collidable collidable = collidables.get(id);
        final double up = getHandsUp(collidable, hanger);
        final double handsX = transformable.getX() + collidable.getOffsetX() + hanger.getHandsX();
        final double high = transformable.getPreviousY() + up;
        final double low = transformable.getY() + up - hanger.getCatchDistance();
        final boolean falling = movable.getVelocityY() <= 0.0 && low <= high;
        if (falling && find(hanger, handsX, low, high))
        {
            final Box cell = cells[foundCell];
            final int mask = kinds[foundKind].marks();
            final double width = cell.getWidth();
            final double minX = HangLines.left(marks, mask, cell.getX(), cell.getY(), width);
            final double maxX = HangLines.right(marks, mask, cell.getX(), cell.getY(), width);
            hanger.hang(foundKind, cell.getY(), width, minX, maxX, foundY);
            transformable.setPosition(transformable.getX(), foundY - up);
            movable.setVelocity(0.0, 0.0);
            if (jumpables.has(id))
            {
                jumpables.get(id).setGrounded(false);
            }
            report(id, HangEvent.CATCH, foundKind, minX, maxX, foundY);
        }
    }

    /**
     * Finds the line caught by hands: the highest line of a kind caught between two heights whose span holds the
     * hands, then the lowest index of kind; written to {@link #foundCell}, {@link #foundKind} and {@link #foundY}.
     *
     * @param hanger The hanger.
     * @param handsX The horizontal place of the hands, in meters.
     * @param low The lowest height of the line, in meters.
     * @param high The highest height of the line, in meters.
     * @return {@code true} if a line was found.
     */
    private boolean find(Hanger hanger, double handsX, double low, double high)
    {
        final int allowed = hanger.getKinds();
        final int count = queryCells(allowed, handsX, 2.0 * MARGIN, low - MARGIN, high + MARGIN);
        for (int i = 0; i < count; i++)
        {
            final Box cell = cells[i];
            if (handsX >= cell.getMinX() && handsX <= cell.getMaxX())
            {
                consider(allowed, i, marks.getMarks(cell.getX(), cell.getY()), low, high);
            }
        }
        return foundKind != Hanger.NO_KIND;
    }

    /**
     * Finds the line under the feet of a standing object: the highest line of a kind that allows climbing and that its
     * hanger catches, in the cells under the bottom of its box, at the height of the bottom at its position or at its
     * previous one within {@value #MARGIN} m, then the lowest index of kind; written to {@link #foundCell},
     * {@link #foundKind} and {@link #foundY}.
     *
     * @param id The ID of the object.
     * @param hanger The hanger, free.
     * @return {@code true} if a line was found.
     */
    private boolean findUnder(long id, Hanger hanger)
    {
        final int allowed = hanger.getKinds() & climbKinds;
        final Transformable transformable = transformables.get(id);
        final Collidable collidable = collidables.get(id);
        final double down = collidable.getOffsetY() - collidable.getHeight() * HALF;
        final double bottom = transformable.getY() + down;
        final double previous = transformable.getPreviousY() + down;
        final double low = Math.min(bottom, previous) - MARGIN;
        final double high = Math.max(bottom, previous) + MARGIN;
        final double x = transformable.getX() + collidable.getOffsetX();
        final int count = allowed == 0 ? 0 : queryCells(allowed, x, collidable.getWidth(), low, high);
        for (int i = 0; i < count; i++)
        {
            final Box cell = cells[i];
            consider(allowed, i, marks.getMarks(cell.getX(), cell.getY()), low, high);
        }
        return foundKind != Hanger.NO_KIND;
    }

    /**
     * Queries the cells of the kinds allowed in an area, the buffer grown to hold them, and clears the line found.
     *
     * @param allowed The mask of the indexes of the kinds allowed.
     * @param x The horizontal center of the area, in meters.
     * @param width The width of the area, in meters.
     * @param low The bottom of the area, in meters.
     * @param high The top of the area, in meters.
     * @return The number of cells found, in {@link #cells}.
     */
    private int queryCells(int allowed, double x, double width, double low, double high)
    {
        int mask = 0;
        for (int k = 0; k < kinds.length; k++)
        {
            if ((allowed & 1 << k) != 0)
            {
                mask |= kinds[k].marks();
            }
        }
        area.set(x, (low + high) * HALF, width, high - low);
        int count = marks.query(area, mask, cells);
        if (count > cells.length)
        {
            cells = createBoxes(Math.max(count, cells.length * 2));
            count = marks.query(area, mask, cells);
        }
        foundKind = Hanger.NO_KIND;
        foundY = Double.NEGATIVE_INFINITY;
        return count;
    }

    /**
     * Keeps the line of a cell for each kind allowed of its marks, if higher than the line found, or as high with a
     * lower index of kind.
     *
     * @param allowed The mask of the indexes of the kinds allowed.
     * @param index The index of the cell in {@link #cells}.
     * @param cellMarks The marks of the cell.
     * @param low The lowest height of the line, in meters.
     * @param high The highest height of the line, in meters.
     */
    private void consider(int allowed, int index, int cellMarks, double low, double high)
    {
        final Box cell = cells[index];
        for (int k = 0; k < kinds.length; k++)
        {
            final HangKind kind = kinds[k];
            final double y = cell.getMinY() + kind.height() * cell.getHeight();
            final boolean between = y >= low && y <= high;
            final int order = Double.compare(y, foundY);
            final boolean better = order > 0 || order == 0 && k < foundKind;
            final boolean kindAllowed = (allowed & 1 << k) != 0;
            final boolean caught = kindAllowed && (cellMarks & kind.marks()) != 0;
            if (between && better && caught)
            {
                foundCell = index;
                foundKind = k;
                foundY = y;
            }
        }
    }
}
