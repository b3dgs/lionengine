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

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.ListenerArrays;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.SlottedSystem;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.BoxBuffer;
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
 * by the catch distance: {@code handsEnd - catchDistance <= line <= handsPrevious} (Y up). A line that follows a
 * surface is also caught when it was at or under the previous height of the hands at the X they come from. Of several
 * lines, the highest is caught, then the lowest index of kind. The object is put with its hands on the line (its X
 * kept), its velocity set to {@code 0}, the grounded flag of its {@link Jumpable}, if it has one, cleared; it hangs,
 * and {@link HangEvent#CATCH} is reported.</li>
 * <li><b>Hanging.</b> A hanging hanger stays with its hands on the line: the vertical move of the step is cancelled and
 * its vertical velocity set to {@code 0}. On a kind that allows moving, its horizontal move stands, its hands stopped
 * at the ends of the line (its horizontal velocity then set to {@code 0}); on another kind, its horizontal move is
 * cancelled and its horizontal velocity set to {@code 0}. A hanger with an end margin ({@link Hanger#getEndMargin()})
 * is not stopped at the ends: held at the height of the end past it, it lets go, as {@link #release(long)} does, once
 * its hands are further than the margin, within {@value #MARGIN} m. On a line that follows the surface of its cells
 * ({@link HangKind#surface()}), the hands follow it from cell to cell and across the rows, and {@link
 * Hanger#getLineY()} and {@link Hanger#getLineGradient()} are read under them. The line is read again at each step from
 * the cell under the hands, so it follows the marks added or removed; a cell under the hands that lost the marks of the
 * kind lets the hanger go, as {@link #release(long)} does.</li>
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
 * Operations, called by the game from its actions, between steps or from a system before this one: {@link
 * #climb(long)}, {@link #descend(long)}, {@link #release(long)}, {@link #jump(long, double, double)} and {@link
 * #cancel(long)}, which also ends a climb. A release, a jump, a cancel or the start of a climb down reports its event
 * in the call. The listeners ({@link #addHangListener(HangListener)}) are called synchronously.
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
 * {@link CollisionSystem} ({@value CollisionSystem#SLOT}), so that the push-out resolves the held positions. A game may
 * add it after the collision instead, with {@link World#addSystem(com.b3dgs.lionengine.ecs.GameSystem, int)}: a line is
 * then caught only where the push-out left the hands, so an object stopped by a floor or a platform catches no line
 * under its hands beyond it (ADR-0517).
 * </p>
 *
 * <p>
 * Preconditions: the trait types are registered in the given world before the system is created, which reads their
 * storages from it, {@link Jumpable} only if the world has it; the system is added to that world only, with {@link
 * World#addSystem(SlottedSystem)} or at a slot of the game; the positions, sizes and offsets are finite. It creates one
 * query at construction and allocates nothing per step once its buffers fit the objects and the cells found. Runtime
 * thread only; it owns nothing to close.
 * </p>
 *
 * @since 11.0.0
 */
public final class HangSystem implements SlottedSystem
{
    /** The slot of the system (ADR-0034). */
    public static final int SLOT = 3200;
    /** The most kinds of a system: one bit each in the kinds of a {@link Hanger}. */
    public static final int MAX_KINDS = Integer.SIZE;
    /** The time left, in seconds, under which a delay or a climb is over. */
    public static final double TIME_EPSILON = 1e-9;

    /** The margin of the area queried around the hands and of the overlap of a box that fits, in meters. */
    private static final double MARGIN = 1e-6;
    /** The name of the listeners in the messages. */
    private static final String LISTENER = "Hang";
    /** Half of a size. */
    private static final double HALF = 0.5;
    /** Objects before the first growth. */
    private static final int CAPACITY = 8;

    /** The positions. */
    private final TraitStorage<Transformable> transformables;
    /** The velocities. */
    private final TraitStorage<Movable> movables;
    /** The boxes. */
    private final TraitStorage<Collidable> collidables;
    /** The grounded flags, {@code null} if the world has none. */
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
    /** The solid shapes found around a box put on a line or hanging from it. */
    private final BoxBuffer solids = new BoxBuffer();
    /** The lines that follow the surface of their cells. */
    private final HangSurface surface = new HangSurface();
    /** The cells found by a catch. */
    private final BoxBuffer cells = new BoxBuffer();
    /** The IDs of the step, ascending. */
    private long[] ids = new long[CAPACITY];
    /** The listeners, in registration order, replaced on each change. */
    private HangListener[] listeners = new HangListener[0];
    /** The marks of the cells, {@code null} for none. */
    private MarkQuery marks;
    /** The solid shapes, {@code null} for none. */
    private ShapeQuery tiles;
    /** The marks of the cells queried. */
    private int queriedMarks;
    /** The cells having one of the marks queried, as shapes. */
    private final ShapeQuery markedCells = (queried, results) -> marks.query(queried, queriedMarks, results);
    /** The index of the cell of the line found, in {@link #cells}. */
    private int foundCell;
    /** The kind of the line found, {@link Hanger#NO_KIND} for none. */
    private int foundKind;
    /** The height of the line found, in meters. */
    private double foundY;
    /** The left end of the line found, in meters. */
    private double foundMinX;
    /** The right end of the line found, in meters. */
    private double foundMaxX;
    /** The gradient of the line found. */
    private double foundGradient;

    /**
     * Creates the system, without mark query, solid shapes, listener and excluded trait type.
     *
     * @param world The world the system is added to.
     * @param kinds The kinds of lines, by index, from {@code 1} to {@value #MAX_KINDS}; the array is copied.
     * @throws IllegalArgumentException If an argument is {@code null}, or the kinds are empty, more than
     *             {@value #MAX_KINDS} or contain {@code null}.
     * @throws IllegalStateException If the world has not registered the types of {@link Transformable},
     *             {@link Movable}, {@link Collidable} and {@link Hanger}, if called during a flush, or if the world
     *             failed.
     */
    public HangSystem(World world, HangKind[] kinds)
    {
        this(world, kinds, Storages.NONE);
    }

    /**
     * Creates the system, without mark query, solid shapes and listener, skipping the objects that carry any of the
     * excluded trait types (REQ-STD-011, ADR-0463), for example network proxies (ADR-0038).
     *
     * @param world The world the system is added to.
     * @param kinds The kinds of lines, by index, from {@code 1} to {@value #MAX_KINDS}; the array is copied.
     * @param excluded The storages of the excluded trait types in the world, possibly none; the array is not kept.
     * @throws IllegalArgumentException If an argument is {@code null}, the kinds are empty, more than
     *             {@value #MAX_KINDS} or contain {@code null}, or the excluded set contains {@code null}, a storage of
     *             another world or one of a type the system needs.
     * @throws IllegalStateException If the world has not registered the types of {@link Transformable},
     *             {@link Movable}, {@link Collidable} and {@link Hanger}, if called during a flush, or if the world
     *             failed.
     */
    public HangSystem(World world, HangKind[] kinds, TraitStorage<?>[] excluded)
    {
        this.kinds = checkKinds(kinds);
        climbKinds = getClimbKinds(this.kinds);
        transformables = Storages.getRequired(world, Transformable.TYPE);
        movables = Storages.getRequired(world, Movable.TYPE);
        collidables = Storages.getRequired(world, Collidable.TYPE);
        hangers = Storages.getRequired(world, Hanger.TYPE);
        jumpables = Storages.getOptional(world, Jumpable.TYPE);
        query = world.createQuery(new TraitStorage<?>[]
        {
            transformables, movables, collidables, hangers
        }, excluded);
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
            Checks.notNull(kind, "Hang kind");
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
        surface.setMarks(marks);
    }

    /**
     * Returns the solid shapes checked by a climb.
     *
     * @return The shapes given to {@link #setTiles(ShapeQuery)}, {@code null} for none.
     */
    public ShapeQuery getTiles()
    {
        return tiles;
    }

    /**
     * Sets the solid shapes checked by a climb: the box standing on the line, or hanging from it, must overlap none of
     * them. Give the same tiles as to the {@link CollisionSystem}, for a tile map the map itself: its solid shapes are
     * read, and the slopes of a {@link com.b3dgs.lionengine.physics.TileShapes} for the lines that follow the surface
     * of their cells ({@link HangKind#surface()}).
     *
     * @param tiles The shapes, {@code null} for none: every climb fits; kept.
     */
    public void setTiles(ShapeQuery tiles)
    {
        this.tiles = tiles;
        surface.setTiles(tiles);
    }

    /**
     * Adds a listener of the events at the end of the list; it receives them from the next one, also when added by a
     * listener.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is {@code null} or already registered.
     */
    public void addHangListener(HangListener listener)
    {
        listeners = ListenerArrays.add(listeners, listener, LISTENER);
    }

    /**
     * Removes a listener of the events; it receives none from the next one, also when removed by a listener.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is not registered.
     */
    public void removeHangListener(HangListener listener)
    {
        listeners = ListenerArrays.remove(listeners, listener, LISTENER);
    }

    /**
     * Climbs up onto the line held: the object stands on it at the end of the climb duration of its {@link Hanger}.
     *
     * <p>
     * Done only for a hanging object whose line is of a kind that allows climbing, when its box, with the middle of
     * its bottom at the X of its hands on the line, overlaps no solid shape ({@link #setTiles(ShapeQuery)}): it is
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
     * end on the line at the X of the middle of the bottom of its box, kept inside the span of the line widened by the
     * end margin ({@link Hanger#getEndMargin()}, {@code 0} when it is infinite): the mirror of a climb up, which ends
     * with the middle of the bottom of the box at the X of the hands. The climb down is done when its box hanging there
     * overlaps no solid shape ({@link #setTiles(ShapeQuery)}): the object is then climbing,
     * {@link Hanger#isDescending()} {@code true}, its velocity set to {@code 0}, the kind and the line read through its
     * {@link Hanger}, and {@link HangEvent#CLIMB} is reported in the call. Otherwise, in the air, without mark query,
     * on no such line or when the box would overlap a solid shape, nothing changes.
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
        final Jumpable jumpable = Storages.find(jumpables, objectId);
        final boolean standing = hanger.getState() == HangState.FREE && jumpable != null && jumpable.isGrounded();
        boolean started = false;
        if (standing && marks != null && findUnder(objectId, hanger))
        {
            final Box cell = cells.get(foundCell);
            final Collidable collidable = collidables.get(objectId);
            final double feetX = transformables.get(objectId).getX() + collidable.getOffsetX();
            readLine(feetX, hanger.getGrip());
            final double margin = Double.isInfinite(hanger.getEndMargin()) ? 0.0 : hanger.getEndMargin();
            final double handsX = Math.clamp(feetX, foundMinX - margin, foundMaxX + margin);
            final double height = collidable.getHeight();
            final double y = foundY - hanger.getHandsY() - height * HALF;
            if (fits(handsX - hanger.getHandsX(), y, collidable.getWidth(), height))
            {
                hanger.descend(foundKind, cell.getY(), cell.getWidth(), foundMinX, foundMaxX, foundY, handsX);
                hanger.setCell(cell.getX(), cell.getY(), cell.getHeight());
                hanger.setLine(foundY, foundGradient);
                movables.get(objectId).setVelocity(0.0, 0.0);
                report(objectId, HangEvent.CLIMB, foundKind, foundMinX, foundMaxX, foundY);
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
     * Lets go of the line at once, hanging from it or climbing onto it or down to it: for an object hit, killed or
     * moved elsewhere by the game. It is free where it is, with its velocity; its delay starts, and {@link
     * HangEvent#RELEASE} is reported. Nothing changes for a free object.
     *
     * @param objectId The ID of an object having a {@link Hanger}.
     * @return {@code true} if the object let go, {@code false} if it was free.
     * @throws IllegalArgumentException If the ID is stale or never named an object of the world.
     * @throws IllegalStateException If the object has no {@link Hanger}, or is pending.
     * @since 11.0.0
     */
    public boolean cancel(long objectId)
    {
        final Hanger hanger = hangers.get(objectId);
        final boolean held = hanger.getState() != HangState.FREE;
        if (held)
        {
            letGo(objectId, hanger, HangEvent.RELEASE);
        }
        return held;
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
        Checks.finite(velocityX, velocityY, "Jump velocity");
        final Hanger hanger = hangers.get(objectId);
        final boolean hanging = hanger.isHanging();
        if (hanging)
        {
            movables.get(objectId).setVelocity(velocityX, velocityY);
            letGo(objectId, hanger, HangEvent.JUMP);
        }
        return hanging;
    }

    @Override
    public int getSlot()
    {
        return SLOT;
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
        for (final HangListener listener : listeners)
        {
            listener.onHang(objectId, event, kind, minX, maxX, y);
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
     * Tells whether a box overlaps no solid shape by more than {@value #MARGIN} m: a box put against a shape may be
     * beyond its side by the rounding of its bounds (ADR-0463).
     *
     * @param x The horizontal center of the box, in meters.
     * @param y The vertical center of the box, in meters.
     * @param width The width of the box, in meters.
     * @param height The height of the box, in meters.
     * @return {@code true} without solid shape overlapping it.
     */
    private boolean fits(double x, double y, double width, double height)
    {
        return findSolids(x, y, Math.max(width - 2.0 * MARGIN, 0.0), height) == 0;
    }

    /**
     * Finds the solid shapes that overlap a box less the margin at its top and its bottom.
     *
     * @param x The horizontal center of the box, in meters.
     * @param y The vertical center of the box, in meters.
     * @param width The width of the area, in meters.
     * @param height The height of the box, in meters.
     * @return The number of shapes, in {@link #solids}.
     */
    private int findSolids(double x, double y, double width, double height)
    {
        int count = 0;
        if (tiles != null)
        {
            area.set(x, y, width, Math.max(height - 2.0 * MARGIN, 0.0));
            count = solids.query(tiles, area);
        }
        return count;
    }

    /**
     * Puts an object at the end of a climb without a move, its box out of the solid shapes it fitted against: a side
     * beyond the side of a shape by the rounding alone would make the push-out take the shape for a floor.
     *
     * @param transformable The position written, and the previous one.
     * @param collidable The box.
     * @param x The horizontal position wanted, in meters.
     * @param y The vertical position, in meters.
     */
    private void place(Transformable transformable, Collidable collidable, double x, double y)
    {
        final double offset = collidable.getOffsetX();
        final double half = collidable.getWidth() * HALF;
        final double centerY = y + collidable.getOffsetY();
        final int count = findSolids(x + offset, centerY, collidable.getWidth(), collidable.getHeight());
        double clear = x;
        for (int i = 0; i < count; i++)
        {
            final double left = solids.get(i).getMinX();
            final double right = solids.get(i).getMaxX();
            if (x + offset + half - left <= 2.0 * MARGIN)
            {
                clear = TilePushOut.below(left, offset, half);
            }
            else if (right - (x + offset - half) <= 2.0 * MARGIN)
            {
                clear = TilePushOut.above(right, offset, half);
            }
        }
        transformable.place(clear, y);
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
        if (!follow(hanger, kind, handsX) || isPast(hanger, handsX))
        {
            letGo(id, hanger, HangEvent.RELEASE);
        }
        else
        {
            final double minX = hanger.getLineMinX();
            final double maxX = hanger.getLineMaxX();
            if ((handsX < minX || handsX > maxX) && Double.isInfinite(hanger.getEndMargin()))
            {
                x = Math.clamp(handsX, minX, maxX) - offset;
                velocityX = 0.0;
            }
            if (kind.surface())
            {
                surface.hold(hanger, kind, x + offset);
            }
            transformable.setPosition(x, hanger.getLineY() - getHandsUp(collidable, hanger));
            movable.setVelocity(velocityX, 0.0);
        }
    }

    /**
     * Follows the line held under the hands, and writes its ends.
     *
     * @param hanger The hanger, hanging.
     * @param kind The kind of its line.
     * @param handsX The horizontal place of the hands, in meters.
     * @return {@code true} if the line is still there, {@code false} if it lost its marks.
     */
    private boolean follow(Hanger hanger, HangKind kind, double handsX)
    {
        final boolean held;
        if (kind.surface())
        {
            held = surface.follow(hanger, kind, handsX);
        }
        else
        {
            final double cellX = getCellX(hanger, handsX);
            final double cellY = hanger.getCellY();
            held = marks != null && HangLines.isOf(marks, kind.marks(), cellX, cellY);
            if (held)
            {
                final double width = hanger.getCellWidth();
                hanger.setSpan(HangLines.left(marks, kind.marks(), cellX, cellY, width),
                               HangLines.right(marks, kind.marks(), cellX, cellY, width));
            }
        }
        return held;
    }

    /**
     * Tells whether hands are past an end of their line by more than the end margin.
     *
     * @param hanger The hanger, hanging.
     * @param handsX The horizontal place of the hands, in meters.
     * @return {@code true} if they are, never without margin.
     */
    private static boolean isPast(Hanger hanger, double handsX)
    {
        final double margin = hanger.getEndMargin();
        return handsX + margin < hanger.getLineMinX() - MARGIN || handsX - margin > hanger.getLineMaxX() + MARGIN;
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
        final double half = collidable.getHeight() * HALF;
        place(transformable, collidable, x, TilePushOut.above(hanger.getLineY(), collidable.getOffsetY(), half));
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
        place(transformable, collidable, x, y);
        final int kind = hanger.getKind();
        final double minX = hanger.getLineMinX();
        final double maxX = hanger.getLineMaxX();
        final double lineY = hanger.getLineY();
        hanger.hang(kind, hanger.getCellY(), hanger.getCellWidth(), minX, maxX, lineY);
        clearGrounded(id);
        report(id, HangEvent.CATCH, kind, minX, maxX, lineY);
    }

    /**
     * Clears the grounded flag of an object, if it has one.
     *
     * @param id The ID of the object.
     */
    private void clearGrounded(long id)
    {
        final Jumpable jumpable = Storages.find(jumpables, id);
        if (jumpable != null)
        {
            jumpable.setGrounded(false);
        }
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
        if (falling && find(hanger, handsX, transformable.getPreviousX() + handsX - transformable.getX(), low, high))
        {
            final Box cell = cells.get(foundCell);
            readLine(handsX, 0.0);
            hanger.hang(foundKind, cell.getY(), cell.getWidth(), foundMinX, foundMaxX, foundY);
            hanger.setCell(cell.getX(), cell.getY(), cell.getHeight());
            hanger.setLine(foundY, foundGradient);
            transformable.setPosition(transformable.getX(), foundY - up);
            movable.setVelocity(0.0, 0.0);
            clearGrounded(id);
            report(id, HangEvent.CATCH, foundKind, foundMinX, foundMaxX, foundY);
        }
    }

    /**
     * Reads the ends and the gradient of the line found.
     *
     * @param x The horizontal place where the gradient is read, in meters.
     * @param grip The distance between the two hands, in meters, {@code 0} for a catch.
     */
    private void readLine(double x, double grip)
    {
        final Box cell = cells.get(foundCell);
        final HangKind kind = kinds[foundKind];
        final double width = cell.getWidth();
        if (kind.surface())
        {
            surface.set(kind, cell.getX(), cell.getY(), width, cell.getHeight());
            surface.sample(x, grip);
            foundGradient = surface.getHeldGradient();
            surface.end(-1);
            foundMinX = surface.getMinX();
            surface.set(kind, cell.getX(), cell.getY(), width, cell.getHeight());
            surface.end(1);
            foundMaxX = surface.getMaxX();
        }
        else
        {
            foundGradient = 0.0;
            foundMinX = HangLines.left(marks, kind.marks(), cell.getX(), cell.getY(), width);
            foundMaxX = HangLines.right(marks, kind.marks(), cell.getX(), cell.getY(), width);
        }
    }

    /**
     * Finds the line caught by hands: the highest line of a kind caught between two heights whose span holds the
     * hands, then the lowest index of kind; written to {@link #foundCell}, {@link #foundKind} and {@link #foundY}.
     *
     * @param hanger The hanger.
     * @param handsX The horizontal place of the hands, in meters.
     * @param fromX The horizontal place of the hands at the previous position, in meters.
     * @param low The lowest height of the line, in meters.
     * @param high The highest height of the line, in meters.
     * @return {@code true} if a line was found.
     */
    private boolean find(Hanger hanger, double handsX, double fromX, double low, double high)
    {
        final int allowed = hanger.getKinds();
        final int count = queryCells(allowed,
                                     handsX,
                                     2.0 * MARGIN,
                                     low - MARGIN,
                                     high + MARGIN + Math.abs(handsX - fromX));
        for (int i = 0; i < count; i++)
        {
            final Box cell = cells.get(i);
            if (handsX >= cell.getMinX() && handsX <= cell.getMaxX())
            {
                consider(allowed, i, handsX, fromX, 0.0, low, high);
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
            consider(allowed, i, x, x, hanger.getGrip(), low, high);
        }
        return foundKind != Hanger.NO_KIND;
    }

    /**
     * Queries the cells of the kinds allowed in an area, and clears the line found.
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
        queriedMarks = 0;
        for (int k = 0; k < kinds.length; k++)
        {
            if ((allowed & 1 << k) != 0)
            {
                queriedMarks |= kinds[k].marks();
            }
        }
        area.set(x, (low + high) * HALF, width, high - low);
        final int count = cells.query(markedCells, area);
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
     * @param x The horizontal place where the height of the line is read, in meters.
     * @param fromX The horizontal place the hands come from, where the line may be under the highest height instead.
     * @param grip The distance between the two hands, in meters, {@code 0} for a catch.
     * @param low The lowest height of the line, in meters.
     * @param high The highest height of the line, in meters.
     */
    private void consider(int allowed, int index, double x, double fromX, double grip, double low, double high)
    {
        final Box cell = cells.get(index);
        final int cellMarks = marks.getMarks(cell.getX(), cell.getY());
        for (int k = 0; k < kinds.length; k++)
        {
            final HangKind kind = kinds[k];
            final double y = getLineY(kind, cell, x, grip);
            final boolean between = y >= low && (y <= high || getLineY(kind, cell, fromX, grip) <= high);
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

    /**
     * Returns the height of the line of a kind in a cell.
     *
     * @param kind The kind.
     * @param cell The cell.
     * @param x The horizontal place where it is read, in meters, the ends of the line the limits.
     * @param grip The distance between the two hands, in meters.
     * @return The height, in meters, not a number for a cell that has no line of the kind.
     */
    private double getLineY(HangKind kind, Box cell, double x, double grip)
    {
        final double y;
        if (!kind.surface())
        {
            y = cell.getMinY() + kind.height() * cell.getHeight();
        }
        else if (surface.set(kind, cell.getX(), cell.getY(), cell.getWidth(), cell.getHeight()))
        {
            surface.sample(x, grip);
            y = surface.getHeldY();
        }
        else
        {
            y = Double.NaN;
        }
        return y;
    }
}
