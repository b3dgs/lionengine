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
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.BroadPhase;

/**
 * The solid, platform and pushable objects in the push-out of {@link CollisionSystem}: the solid and platform ones
 * carry and push the movers, all block them in their own resolution, and the contacts and the crushes are reported
 * (REQ-STD-016, REQ-STD-017, ADR-0210).
 *
 * <p>
 * A mover is a non-trigger object of role {@link CollisionRole#NONE} or {@link CollisionRole#PUSHABLE} of the push-out
 * query (it has a {@link Movable}). Each step, {@link #prepare(Query, TraitReader, TraitReader, Query, TraitReader,
 * TraitReader)} collects the solid, platform and pushable objects ({@link SolidObjects}) and, if there is one, sorts
 * the movers by ID and orders their resolution, the pushables first; {@link #move(Query, TraitReader, TraitReader)}
 * then runs the solids step: for each moving solid or platform object in ascending ID, and each mover in ascending ID
 * whose layers and mask accept it:
 * </p>
 * <ul>
 * <li>a mover not yet carried during the step whose box at its previous position stood on the box of the object at its
 * previous position (its bottom at the top within {@value #TOLERANCE} m, the two overlapping strictly on X) is a rider:
 * the displacement of the object is added to its position, and its vertical reference (the previous position from
 * which its own resolution measures its vertical displacement) is moved by the vertical displacement, so it falls onto
 * the object as onto a resting floor; for a box whose size changed during the step (the bounding box of a turning
 * body), the vertical displacement is that of its top, so the rider does not sink into it;</li>
 * <li>any other mover is pushed out of the object on X, then on Y: on X, if the box of a {@link CollisionRole#SOLID}
 * object at its end X and its previous Y overlaps the mover and the mover was on the side the object moves toward at
 * the previous positions (within {@value #TOLERANCE} m), the mover is put against that side; on Y the same with the
 * box of the object at its end position, a {@link CollisionRole#PLATFORM} pushing only moving up, and only a mover
 * whose bottom was at or above its top at the previous positions. A mover lifted by an object is grounded. For a box
 * whose size changed during the step, the object moves toward a side when that side moves outward (for a mover inside
 * it, both sides moving outward, the direction of its center decides), so a box growing toward a mover pushes it
 * instead of covering it.</li>
 * </ul>
 *
 * <p>
 * A body of the {@link SolidBodies} meets a mover by its real shape (ADR-0307): a body with an outline (a polygon) is
 * seen from each mover as the box of its outline within the rows and the columns of the mover box ({@link
 * BodyOutlines}), not as the bounding box of the turned shape, and the side of the body a mover is on is decided by the
 * separating axes of the outline and the mover box; in the solids step, a mover is pushed only along the axis of the
 * largest component of that direction. A body without an outline (a circle) is seen by its box. A mover that starts
 * the step inside a body (deeper than {@value #BODY_SLOP} m on every separating axis, or on both axes for a box) is
 * neither carried, pushed, blocked nor crushed by it during the step; in the resolution of the mover, a body blocks a
 * move on an axis only if the mover was on the side of the body the move comes from at the start of the step ({@link
 * #keepAhead(int, boolean, boolean)}), so a mover is never thrown through or out of a body. The other solid objects
 * keep the rules above.
 * </p>
 *
 * <p>
 * A carried or pushed mover keeps its velocity; each push is reported with the side of the mover that touches the
 * object. A mover the object moves away from, or that overlapped it already at the previous positions, is not pushed
 * and is left to its own resolution. Two uniform grids of the cell size of the system ({@link BroadPhase}) find the
 * candidates: one of the solid, platform and pushable objects at their end positions (a pushable added again at each of
 * its moves, its older boxes skipped), queried by each pass of a mover, and one of the movers (the union of their box
 * at their vertical reference and at the current position, added again at each move by an object, then their box once
 * resolved), queried by each moving object and by each pushable a mover pushes; so the cost grows with the objects near
 * each other, not with their product. Nothing is allocated per step once the arrays and grids fit the busiest step (a
 * warm-up cost). Runtime thread only.
 * </p>
 */
final class SolidPass
{
    /** The tolerance of the rider and side tests, in meters. */
    static final double TOLERANCE = 1.0E-6;
    /** The overlap of a mover and a body under which the mover is beside the body, in meters (ADR-0307). */
    static final double BODY_SLOP = MoverStarts.SLOP;

    /** No listener. */
    private static final SolidContactListener[] NO_LISTENERS = new SolidContactListener[0];
    /** Half of a size. */
    private static final double HALF = 0.5;

    /** The solid and platform objects of the step. */
    private final SolidObjects solids = new SolidObjects();
    /** Displacement of the sides of the solids. */
    private final SolidShift shifts = new SolidShift(solids);
    /** The grid of the solid, platform and pushable objects at their end positions, mapped to their entries. */
    private final MappedGrid solidGrid;
    /** The pushable entry of each mover, by query position, {@link SolidObjects#NONE} if not a pushable. */
    private int[] pushableOf = new int[0];
    /** The query positions of the movers in the order of their resolution: the pushables, then the others. */
    private int[] resolution = new int[0];
    /** The pushable entries a mover walks into. */
    private int[] shoved = new int[0];
    /** The grid of the movers, mapped to their query positions. */
    private final MappedGrid moverGrid;
    /** The area of a grid query. */
    private final Box area = new Box();
    /** The rank of each mover in ascending ID, by query position. */
    private int[] ranks = new int[0];
    /** The boxes found by a query of a grid. */
    private int[] candidates = new int[0];
    /** The box of a mover. */
    private final Box box = new Box();
    /** The box of a mover at its previous position. */
    private final Box start = new Box();
    /** The box of an object at its end X and previous Y. */
    private final Box probe = new Box();
    /** The query positions of the movers, in ascending ID. */
    private int[] order = new int[0];
    /** The IDs of the movers, sorted with their positions. */
    private long[] keys = new long[0];
    /** The entry that carried each mover, by query position, {@link SolidObjects#NONE} if none. */
    private int[] carriers = new int[0];
    /** The last entry that pushed or carried each mover, by query position, {@link SolidObjects#NONE} if none. */
    private int[] pushers = new int[0];
    /** The vertical displacement of the carrier of each mover, by query position, in meters. */
    private double[] carriedY = new double[0];
    /** The movers lifted by an object, by query position. */
    private boolean[] lifted = new boolean[0];
    /** The movers resolved in the step, by query position. */
    private boolean[] resolved = new boolean[0];
    /** The boxes of the movers at their previous positions. */
    private final MoverStarts starts = new MoverStarts();
    /** The boxes of the found objects, as seen from the area of the last query (ADR-0307). */
    private Box[] seen = new Box[0];
    /** The box of the object moving the mover at the start of the step, as seen from the mover. */
    private final Box seenBefore = new Box();
    /** The box of the object moving the mover at the end of the step, as seen from the mover. */
    private final Box seenAfter = new Box();
    /** The box of the object moving the mover at the start of the step, as seen from the mover at its position. */
    private final Box seenNow = new Box();
    /**
     * The side of the outline of the object moving the mover the mover is on at the start of the step: the side of the
     * largest component of the separating direction only.
     */
    private int startSide;
    /** The box of a mover at its previous position. */
    private final Box moverStart = new Box();
    /** The box of an object at the start of the step as seen from {@link #moverStart}. */
    private final Box seenStart = new Box();
    /** The box of the object moving the mover at the start of the step: its box, or {@link #seenBefore}. */
    private Box before = seenBefore;
    /** The entries found by the last query. */
    private int[] found = new int[0];
    /** The number of entries found by the last query. */
    private int foundCount;
    /** {@code true} if the step has a solid or platform object. */
    private boolean active;
    /** The bodies of the step seen as solid objects, {@code null} for none. */
    private SolidBodies bodies;
    /** The listeners, in registration order, replaced on each change. */
    private SolidContactListener[] listeners = NO_LISTENERS;

    /**
     * Creates the pass.
     *
     * @param cellSize The cell size of the grids, in meters, positive and finite.
     * @throws IllegalArgumentException If the cell size is not positive and finite.
     */
    SolidPass(double cellSize)
    {
        solidGrid = new MappedGrid(cellSize);
        moverGrid = new MappedGrid(cellSize);
    }

    /**
     * Collects the solid and platform objects of the step and, if there is one, resets the state of the movers and
     * sorts them by ID.
     *
     * @param colliding The colliding objects.
     * @param transformables The transformables of the colliding objects.
     * @param collidables The collidables of the colliding objects.
     * @param pushed The movers and the other objects of the push-out.
     * @param pushedTransformables The transformables of the push-out query.
     * @param pushedCollidables The collidables of the push-out query.
     * @param bodies The bodies seen as solid objects, {@code null} for none.
     * @return {@code true} if the step has a solid or platform object.
     * @throws IllegalArgumentException If the position of a solid or platform object is not finite.
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    boolean prepare(Query colliding,
                    TraitReader<Transformable> transformables,
                    TraitReader<Collidable> collidables,
                    Query pushed,
                    TraitReader<Transformable> pushedTransformables,
                    TraitReader<Collidable> pushedCollidables,
                    SolidBodies bodies)
    {
        this.bodies = bodies;
        active = solids.collect(colliding,
                                transformables,
                                collidables,
                                pushed,
                                pushedTransformables,
                                pushedCollidables,
                                bodies);
        if (active)
        {
            addEntries();
            final int count = pushed.getCount();
            resetMovers(pushed, count);
            HeapSort.sort(keys, order, count);
            moverGrid.clear();
            for (int rank = 0; rank < count; rank++)
            {
                final int position = order[rank];
                ranks[position] = rank;
                final Collidable collidable = pushedCollidables.get(position);
                if (isMover(collidable))
                {
                    final Transformable transformable = pushedTransformables.get(position);
                    addMover(position, transformable, collidable, true);
                    starts.set(position, start);
                }
            }
            orderResolution(count);
        }
        return active;
    }

    /**
     * Fills the solid grid with the end boxes of the objects of the step.
     */
    private void addEntries()
    {
        final int entries = solids.getCount();
        if (found.length < entries)
        {
            found = new int[Math.max(entries, found.length * 2)];
            shoved = new int[found.length];
            final Box[] grown = new Box[found.length];
            System.arraycopy(seen, 0, grown, 0, seen.length);
            for (int i = seen.length; i < grown.length; i++)
            {
                grown[i] = new Box();
            }
            seen = grown;
        }
        solidGrid.clear();
        for (int entry = 0; entry < entries; entry++)
        {
            solidGrid.add(solids.getEnd(entry), entry);
        }
    }

    /**
     * Resets the state of the movers of the step, in query order, and maps the pushables to their entries.
     *
     * @param pushed The movers and the other objects of the push-out.
     * @param count The number of objects of the push-out query.
     */
    private void resetMovers(Query pushed, int count)
    {
        if (order.length < count)
        {
            grow(Math.max(count, order.length * 2));
        }
        for (int i = 0; i < count; i++)
        {
            order[i] = i;
            keys[i] = pushed.getId(i);
            carriers[i] = SolidObjects.NONE;
            pushers[i] = SolidObjects.NONE;
            pushableOf[i] = SolidObjects.NONE;
            carriedY[i] = 0.0;
            lifted[i] = false;
            resolved[i] = false;
        }
        final int entries = solids.getCount();
        for (int entry = 0; entry < entries; entry++)
        {
            if (solids.isPushable(entry))
            {
                pushableOf[solids.getPosition(entry)] = entry;
            }
        }
    }

    /**
     * Returns the query position of the mover of a rank: in a step with a solid, platform or pushable object, the
     * pushables in ascending ID then the other objects in ascending ID, in the order of the query otherwise.
     *
     * @param rank The rank, in [0, count of the query).
     * @return The query position.
     */
    int getPosition(int rank)
    {
        return active ? resolution[rank] : rank;
    }

    /**
     * Runs the solids step: carries the riders of the moving solid and platform objects and pushes the movers in their
     * way.
     *
     * @param pushed The movers and the other objects of the push-out.
     * @param transformables The transformables of the push-out query.
     * @param collidables The collidables of the push-out query.
     */
    void move(Query pushed, TraitReader<Transformable> transformables, TraitReader<Collidable> collidables)
    {
        if (!active)
        {
            return;
        }
        final int entries = solids.getCount();
        for (int entry = 0; entry < entries; entry++)
        {
            if (!solids.isPushable(entry) && isMoving(entry))
            {
                moveMovers(entry, pushed, transformables, collidables);
            }
        }
        for (int entry = 0; entry < entries; entry++)
        {
            final int position = solids.getPosition(entry);
            if (position != SolidObjects.NONE && pushers[position] != SolidObjects.NONE)
            {
                update(position, transformables.get(position), collidables.get(position));
            }
        }
    }

    /**
     * Carries and pushes the movers an object meets in its movement.
     *
     * @param entry The moving object.
     * @param pushed The push-out query.
     * @param transformables The transformables of the push-out query.
     * @param collidables The collidables of the push-out query.
     */
    private void moveMovers(int entry,
                            Query pushed,
                            TraitReader<Transformable> transformables,
                            TraitReader<Collidable> collidables)
    {
        final int count = queryMovers(entry);
        for (int i = 0; i < count; i++)
        {
            final int position = candidates[i];
            final Collidable collidable = collidables.get(position);
            if (solids.accepts(entry, collidable))
            {
                move(entry, pushed.getId(position), position, transformables.get(position), collidable);
            }
        }
    }

    /**
     * Records the current position of a mover after the push-out moved it: the end box of a pushable is moved there,
     * another mover is marked resolved and its box added to the mover grid ({@link #getMoverGrid()}).
     *
     * @param position The query position of the mover.
     * @param transformable The position of the mover.
     * @param collidable The shape of the mover.
     */
    void update(int position, Transformable transformable, Collidable collidable)
    {
        if (active && pushableOf[position] != SolidObjects.NONE)
        {
            final int entry = pushableOf[position];
            solids.update(entry, transformable, collidable);
            solidGrid.add(solids.getEnd(entry), entry);
        }
        else if (active)
        {
            resolved[position] = true;
            addMover(position, transformable, collidable, false);
        }
    }

    /**
     * Returns the grid of the movers, mapped to their query positions: a query of an area finds a superset of the
     * movers whose box at their reference position ({@link #isResolved(int)}) overlaps it. Valid only in a step with a
     * solid, platform or pushable object.
     *
     * @return The grid of the movers of the step.
     */
    MappedGrid getMoverGrid()
    {
        return moverGrid;
    }

    /**
     * Tells whether a mover was resolved in the step: its box is then at its current position, else at its current X
     * and its vertical reference, its previous Y plus the displacement of its carrier ({@link #getCarriedY(int)}).
     *
     * @param position The query position of the mover.
     * @return {@code true} once the push-out resolved it.
     */
    boolean isResolved(int position)
    {
        return resolved[position];
    }

    /**
     * Tells whether a collidable is a mover.
     *
     * @param collidable The collidable of an object of the push-out query.
     * @return {@code true} for a non-trigger object of role {@link CollisionRole#NONE} or
     *         {@link CollisionRole#PUSHABLE}.
     */
    static boolean isMover(Collidable collidable)
    {
        final CollisionRole role = collidable.getRole();
        return !collidable.isTrigger() && (role == CollisionRole.NONE || role == CollisionRole.PUSHABLE);
    }

    /**
     * Returns the vertical displacement of the carrier of a mover.
     *
     * @param position The query position of the mover.
     * @return The displacement added to the vertical reference of the mover, in meters, {@code 0} if not carried.
     */
    double getCarriedY(int position)
    {
        return active ? carriedY[position] : 0.0;
    }

    /**
     * Tells whether a mover was carried during the step.
     *
     * @param position The query position of the mover.
     * @return {@code true} if a solid or platform object carried it.
     */
    boolean isCarried(int position)
    {
        return active && carriers[position] != SolidObjects.NONE;
    }

    /**
     * Tells whether a mover was lifted by an object during the step.
     *
     * @param position The query position of the mover.
     * @return {@code true} if an object moving up pushed it up.
     */
    boolean isLifted(int position)
    {
        return active && lifted[position];
    }

    /**
     * Finds the solid and pushable objects whose box at the end position overlaps an area and that block a mover, the
     * mover itself excepted.
     *
     * @param area The area.
     * @param mover The collidable of the mover.
     * @param position The query position of the mover.
     * @param excludeCarrier {@code true} to skip the object that carried the mover (a rider may overlap its carrier by
     *            rounding, which must not stop it on X nor crush it).
     * @return The number of objects found.
     */
    int findSolids(Box area, Collidable mover, int position, boolean excludeCarrier)
    {
        foundCount = 0;
        if (active)
        {
            final int excluded = excludeCarrier ? carriers[position] : SolidObjects.NONE;
            final int self = pushableOf[position];
            final int count = queryEntries(area);
            for (int i = 0; i < count; i++)
            {
                final int entry = candidates[i];
                final boolean other = entry != excluded && entry != self && !isInside(entry, position);
                if (other && !solids.isPlatform(entry) && solids.accepts(entry, mover) && isSeen(entry, area))
                {
                    found[foundCount] = entry;
                    foundCount++;
                }
            }
        }
        return foundCount;
    }

    /**
     * Keeps, among the objects of the last {@link #findSolids(Box, Collidable, int, boolean)}, the objects that block a
     * mover moving on an axis (ADR-0307): every object that is not a body, and the bodies on the side the mover moves
     * toward at the start of the step: the body beyond the side of the mover box at its previous position (its box
     * within {@value #BODY_SLOP} m, or its outline by the separating axes of {@link BodyOutlines}). A body on another
     * side, or that held the mover, does not block it on that axis: the solids step pushed the mover if the body moved
     * into it, so its own resolution never moves it through a body.
     *
     * @param position The query position of the mover.
     * @param vertical {@code true} for a move on Y, {@code false} on X.
     * @param positive {@code true} for a move right or up, {@code false} left or down.
     * @return The number of objects kept.
     */
    int keepAhead(int position, boolean vertical, boolean positive)
    {
        int kept = 0;
        for (int i = 0; i < foundCount; i++)
        {
            final int entry = found[i];
            if (isBeyond(entry, position, vertical, positive))
            {
                final Box keep = seen[i];
                seen[i] = seen[kept];
                seen[kept] = keep;
                found[kept] = entry;
                kept++;
            }
        }
        foundCount = kept;
        return kept;
    }

    /**
     * Adds to the found objects the platform objects whose box at the end position overlaps an area and that a mover
     * moving down lands on: its carrier, or those whose top at the previous position is at or under its previous
     * bottom (within {@value #TOLERANCE} m).
     *
     * @param area The area.
     * @param mover The collidable of the mover.
     * @param position The query position of the mover.
     * @param bottom The bottom of the mover at its vertical reference, in meters.
     * @return The number of objects found, those of the last {@link #findSolids(Box, Collidable, int, boolean)}
     *         included.
     */
    int addPlatforms(Box area, Collidable mover, int position, double bottom)
    {
        if (active)
        {
            final int count = queryEntries(area);
            for (int i = 0; i < count; i++)
            {
                final int entry = candidates[i];
                if (solids.isPlatform(entry) && solids.accepts(entry, mover) && isUnder(entry, position, bottom))
                {
                    seen[foundCount].set(solids.getEnd(entry));
                    found[foundCount] = entry;
                    foundCount++;
                }
            }
        }
        return foundCount;
    }

    /**
     * Keeps, among the objects of the last {@link #findSolids(Box, Collidable, int, boolean)}, the pushables a mover
     * walks into on X: those whose box is beyond the side of the mover box at its previous position that the mover
     * moves toward (within {@value #TOLERANCE} m).
     *
     * @param minX The left of the mover box at its previous position, in meters.
     * @param maxX The right of the mover box at its previous position, in meters.
     * @param right {@code true} for a mover moving right, {@code false} left.
     * @return The number of pushables kept, read by {@link #getShoved(int)}, in ascending ID.
     */
    int findShoved(double minX, double maxX, boolean right)
    {
        int count = 0;
        for (int i = 0; i < foundCount; i++)
        {
            final int entry = found[i];
            final Box pushable = solids.getEnd(entry);
            final boolean ahead;
            if (right)
            {
                ahead = pushable.getMinX() >= maxX - TOLERANCE;
            }
            else
            {
                ahead = pushable.getMaxX() <= minX + TOLERANCE;
            }
            if (solids.isPushable(entry) && ahead)
            {
                shoved[count] = entry;
                count++;
            }
        }
        return count;
    }

    /**
     * Returns a pushable kept by the last {@link #findShoved(double, double, boolean)}.
     *
     * @param index The index, in [0, its result).
     * @return The entry.
     */
    int getShoved(int index)
    {
        return shoved[index];
    }

    /**
     * Returns the query position of a pushable entry in the push-out query.
     *
     * @param entry The pushable entry.
     * @return The query position.
     */
    int getPushablePosition(int entry)
    {
        return solids.getPosition(entry);
    }

    /**
     * Returns the ID of an entry.
     *
     * @param entry The entry.
     * @return The object ID.
     */
    long getId(int entry)
    {
        return solids.getId(entry);
    }

    /**
     * Returns the lowest lower bound of the found objects on an axis, among those whose lower bound is at or over a
     * value.
     *
     * @param vertical {@code true} for Y, {@code false} for X.
     * @param over The lowest lower bound accepted, {@link Double#NEGATIVE_INFINITY} for every object.
     * @return The lowest lower bound, in meters, {@link Double#POSITIVE_INFINITY} if none.
     */
    double lowest(boolean vertical, double over)
    {
        double limit = Double.POSITIVE_INFINITY;
        for (int i = 0; i < foundCount; i++)
        {
            final Box shape = seen[i];
            final double bound = vertical ? shape.getMinY() : shape.getMinX();
            if (bound >= over)
            {
                limit = Math.min(limit, bound);
            }
        }
        return limit;
    }

    /**
     * Returns the highest upper bound of the found objects on an axis, among those whose upper bound is at or under a
     * value.
     *
     * @param vertical {@code true} for Y, {@code false} for X.
     * @param under The highest upper bound accepted, {@link Double#POSITIVE_INFINITY} for every object.
     * @return The highest upper bound, in meters, {@link Double#NEGATIVE_INFINITY} if none.
     */
    double highest(boolean vertical, double under)
    {
        double limit = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < foundCount; i++)
        {
            final Box shape = seen[i];
            final double bound = vertical ? shape.getMaxY() : shape.getMaxX();
            if (bound <= under)
            {
                limit = Math.max(limit, bound);
            }
        }
        return limit;
    }

    /**
     * Reports to the listeners the found object a mover was put against: the one whose bound on the axis of the side
     * is the limit, the nearest to the center of the mover on the other axis, the lower ID on a tie.
     *
     * @param id The mover.
     * @param side The side of the mover stopped.
     * @param limit The bound the mover was put against, in meters.
     * @param center The center of the mover on the other axis, in meters.
     */
    void report(long id, TileSide side, double limit, double center)
    {
        if (listeners.length == 0)
        {
            return;
        }
        final int nearest = nearest(side == TileSide.FLOOR || side == TileSide.CEILING, limit, center);
        if (nearest != SolidObjects.NONE)
        {
            report(id, found[nearest], side);
        }
    }

    /**
     * Tells the body a mover of role {@link CollisionRole#NONE} was put against on X, if the found object at the
     * limit is a body: the one whose side is the limit, the nearest to the center of the mover on Y, the lower ID on a
     * tie. The contact point is on that side, in the middle of the overlap of the two boxes on Y.
     *
     * @param id The mover.
     * @param velocityX The horizontal velocity of the mover before the stop, in meters per second.
     * @param limit The bound the mover was put against, in meters.
     * @param mover The box of the mover on Y.
     * @return {@code true} if the object is a body that gives way, {@code false} otherwise.
     */
    boolean push(long id, double velocityX, double limit, Box mover)
    {
        final int nearest = nearest(false, limit, mover.getY());
        if (nearest == SolidObjects.NONE || solids.getBodyIndex(found[nearest]) == SolidObjects.NONE)
        {
            return false;
        }
        final Box shape = seen[nearest];
        final double bottom = Math.max(mover.getMinY(), shape.getMinY());
        final double top = Math.min(mover.getMaxY(), shape.getMaxY());
        return bodies.push(solids.getBodyIndex(found[nearest]), id, velocityX, limit, (bottom + top) * HALF);
    }

    /**
     * Returns the found object whose bound on an axis is a limit, the nearest to a center on the other axis, the
     * lower ID on a tie.
     *
     * @param vertical {@code true} for a bound on Y, {@code false} on X.
     * @param limit The bound, in meters.
     * @param center The center on the other axis, in meters.
     * @return The index among the found objects, {@link SolidObjects#NONE} if none.
     */
    private int nearest(boolean vertical, double limit, double center)
    {
        int nearest = SolidObjects.NONE;
        double distance = Double.POSITIVE_INFINITY;
        for (int i = 0; i < foundCount; i++)
        {
            final Box shape = seen[i];
            final double gap = Math.abs((vertical ? shape.getX() : shape.getY()) - center);
            if (SolidShift.isAt(shape, vertical, limit) && gap < distance)
            {
                distance = gap;
                nearest = i;
            }
        }
        return nearest;
    }

    /**
     * Reports a contact with an object to the listeners current at its start.
     *
     * @param id The mover.
     * @param entry The object.
     * @param side The side of the mover that touches the object.
     */
    void report(long id, int entry, TileSide side)
    {
        final long solid = solids.getId(entry);
        for (final SolidContactListener listener : listeners)
        {
            listener.onSolidContact(id, solid, side);
        }
    }

    /**
     * Tells whether a mover was pushed or carried by an object during the step.
     *
     * @param position The query position of the mover.
     * @return {@code true} if a solid or platform object pushed or carried it.
     */
    boolean isPushed(int position)
    {
        return active && pushers[position] != SolidObjects.NONE;
    }

    /**
     * Reports a mover crushed to the listeners: pushed or carried by an object during the step, it still overlaps a
     * solid shape.
     *
     * @param id The mover.
     * @param position The query position of the mover, {@link #isPushed(int)}.
     */
    void crushed(long id, int position)
    {
        final long solid = solids.getId(pushers[position]);
        for (final SolidContactListener listener : listeners)
        {
            listener.onCrushed(id, solid);
        }
    }

    /**
     * Tests the solid and platform objects that block a mover against a sweep started by
     * {@link TileSweep#start(Box, double, double)}.
     *
     * @param sweep The sweep.
     * @param mover The collidable of the mover.
     * @param position The query position of the mover, not met by its own sweep.
     */
    void sweep(TileSweep sweep, Collidable mover, int position)
    {
        if (active)
        {
            final int count = queryEntries(sweep.getArea());
            for (int i = 0; i < count; i++)
            {
                final int entry = candidates[i];
                final boolean other = entry != pushableOf[position] && !isInside(entry, position);
                if (other && solids.accepts(entry, mover))
                {
                    sweep.meet(solids.getEnd(entry), solids.isPlatform(entry), entry);
                }
            }
        }
    }

    /**
     * Adds a listener at the end of the list; it receives the contacts from the next step.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is {@code null} or already registered.
     */
    void addListener(SolidContactListener listener)
    {
        if (listener == null || indexOf(listener) >= 0)
        {
            throw new IllegalArgumentException("Solid contact listener is null or already registered");
        }
        final SolidContactListener[] grown = new SolidContactListener[listeners.length + 1];
        System.arraycopy(listeners, 0, grown, 0, listeners.length);
        grown[listeners.length] = listener;
        listeners = grown;
    }

    /**
     * Removes a listener; it receives no contact from the next step.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is not registered.
     */
    void removeListener(SolidContactListener listener)
    {
        final int index = indexOf(listener);
        if (index < 0)
        {
            throw new IllegalArgumentException("Solid contact listener not registered");
        }
        final SolidContactListener[] shrunk = new SolidContactListener[listeners.length - 1];
        System.arraycopy(listeners, 0, shrunk, 0, index);
        System.arraycopy(listeners, index + 1, shrunk, index, shrunk.length - index);
        listeners = shrunk;
    }

    /**
     * Carries a rider or pushes a mover by a moving object.
     *
     * @param entry The object.
     * @param id The mover.
     * @param position The query position of the mover.
     * @param transformable The position of the mover.
     * @param collidable The shape of the mover.
     */
    private void move(int entry, long id, int position, Transformable transformable, Collidable collidable)
    {
        start.set(transformable.getPreviousX() + collidable.getOffsetX(),
                  transformable.getPreviousY() + carriedY[position] + collidable.getOffsetY(),
                  collidable.getWidth(),
                  collidable.getHeight());
        final boolean outline = solids.hasOutline(entry);
        if (outline)
        {
            solids.toSeen(entry, false, start, seenBefore);
            startSide = solids.getSide(entry, false, start, true);
            before = seenBefore;
        }
        else
        {
            before = solids.getPrevious(entry);
        }
        if (carriers[position] == SolidObjects.NONE && isRider(outline))
        {
            if (outline)
            {
                box.set(transformable.getX() + solids.getDisplacementX(entry) + collidable.getOffsetX(),
                        start.getY(),
                        collidable.getWidth(),
                        collidable.getHeight());
                solids.toSeen(entry, true, box, seenAfter);
            }
            final double displacementY = shift(entry, before, true, true);
            transformable.setPosition(transformable.getX() + solids.getDisplacementX(entry),
                                      transformable.getY() + displacementY);
            carriers[position] = entry;
            pushers[position] = entry;
            carriedY[position] = displacementY;
            addMover(position, transformable, collidable, true);
        }
        else if (carriers[position] != entry && !isInside(entry, position))
        {
            pushX(entry, id, position, transformable, collidable);
            pushY(entry, id, position, transformable, collidable);
            if (pushers[position] == entry)
            {
                addMover(position, transformable, collidable, true);
            }
        }
    }

    /**
     * Tells whether the mover box at its previous position stood on the box of the moving object at its previous
     * position ({@link #before}).
     *
     * @param outline {@code true} for a body with an outline: the mover must also be above it ({@link #startSide}).
     * @return {@code true} if its bottom is at the top within {@value #TOLERANCE} m and the two overlap strictly on X.
     */
    private boolean isRider(boolean outline)
    {
        final Box solid = before;
        if (outline && (startSide & BodyOutlines.ABOVE) == 0)
        {
            return false;
        }
        return Math.abs(start.getMinY() - solid.getMaxY()) <= TOLERANCE
               && start.getMinX() < solid.getMaxX()
               && solid.getMinX() < start.getMaxX();
    }

    /**
     * Pushes a mover out of a {@link CollisionRole#SOLID} object on X, the object box at its end X and previous Y.
     *
     * @param entry The object.
     * @param id The mover.
     * @param position The query position of the mover.
     * @param transformable The position of the mover.
     * @param collidable The shape of the mover.
     */
    private void pushX(int entry, long id, int position, Transformable transformable, Collidable collidable)
    {
        collidable.toBox(transformable, box);
        if (solids.hasOutline(entry))
        {
            solids.toSeen(entry, true, box, seenAfter);
            solids.toSeen(entry, false, box, seenNow);
            probe.set(seenAfter);
        }
        else
        {
            final Box solid = solids.getEnd(entry);
            probe.set(solid.getX(), before.getY(), solid.getWidth(), solid.getHeight());
        }
        if (solids.isPlatform(entry) || !probe.overlaps(box))
        {
            return;
        }
        final boolean right = shift(entry, seenNow, false, true) > 0.0 && isAhead(entry, false, true);
        final boolean left = shift(entry, seenNow, false, false) < 0.0 && isAhead(entry, false, false);
        final double offset = collidable.getOffsetX();
        final double half = collidable.getWidth() * HALF;
        if (SolidShift.isFirst(right, left, solids.getDisplacementX(entry)))
        {
            transformable.setPosition(TilePushOut.above(probe.getMaxX(), offset, half), transformable.getY());
            pushed(id, position, entry, TileSide.LEFT);
        }
        else if (left)
        {
            transformable.setPosition(TilePushOut.below(probe.getMinX(), offset, half), transformable.getY());
            pushed(id, position, entry, TileSide.RIGHT);
        }
    }

    /**
     * Pushes a mover out of an object on Y, the object box at its end position; a platform only moving up.
     *
     * @param entry The object.
     * @param id The mover.
     * @param position The query position of the mover.
     * @param transformable The position of the mover.
     * @param collidable The shape of the mover.
     */
    private void pushY(int entry, long id, int position, Transformable transformable, Collidable collidable)
    {
        collidable.toBox(transformable, box);
        final Box solid;
        if (solids.hasOutline(entry))
        {
            solids.toSeen(entry, true, box, seenAfter);
            solids.toSeen(entry, false, box, seenNow);
            solid = seenAfter;
        }
        else
        {
            solid = solids.getEnd(entry);
        }
        final double upward = shift(entry, seenNow, true, true);
        final double downward = shift(entry, seenNow, true, false);
        if (upward <= 0.0 && downward >= 0.0 || !solid.overlaps(box))
        {
            return;
        }
        final boolean up = upward > 0.0 && isAhead(entry, true, true);
        final boolean down = downward < 0.0 && !solids.isPlatform(entry) && isAhead(entry, true, false);
        final double offset = collidable.getOffsetY();
        final double half = collidable.getHeight() * HALF;
        if (SolidShift.isFirst(up, down, solids.getDisplacementY(entry)))
        {
            transformable.setPosition(transformable.getX(), TilePushOut.above(solid.getMaxY(), offset, half));
            lifted[position] = true;
            pushed(id, position, entry, TileSide.FLOOR);
        }
        else if (down)
        {
            transformable.setPosition(transformable.getX(), TilePushOut.below(solid.getMinY(), offset, half));
            pushed(id, position, entry, TileSide.CEILING);
        }
    }

    /**
     * Tells whether a mover at its previous position is on the side an object moves toward, or inside a solid object.
     *
     * @param entry The object.
     * @param vertical {@code true} for a displacement on Y, {@code false} on X.
     * @param positive {@code true} for a displacement right or up.
     * @return {@code true} if the mover box at its previous position is beyond the leading side of the object box at
     *         its previous position (within {@value #TOLERANCE} m), or overlaps that box and the object is solid.
     */
    private boolean isAhead(int entry, boolean vertical, boolean positive)
    {
        if (solids.hasOutline(entry))
        {
            return (startSide & BodyOutlines.toSide(vertical, positive)) != 0;
        }
        final boolean ahead;
        if (vertical)
        {
            ahead = positive ? start.getMinY() >= before.getMaxY() - TOLERANCE
                             : start.getMaxY() <= before.getMinY() + TOLERANCE;
        }
        else
        {
            ahead = positive ? start.getMinX() >= before.getMaxX() - TOLERANCE
                             : start.getMaxX() <= before.getMinX() + TOLERANCE;
        }
        final boolean game = solids.getBodyIndex(entry) == SolidObjects.NONE;
        return ahead || !solids.isPlatform(entry) && game && start.overlaps(before);
    }

    /**
     * Tells whether a mover started the step inside a body (ADR-0307): the object is a body of the {@link SolidBodies},
     * and the box of the mover at its previous position and the box of the body at the start of the step overlap by
     * more than {@value #BODY_SLOP} m on both axes. The body then neither pushes, carries, blocks nor crushes the mover
     * during the step, which leaves it freely; it meets the body again once out of its box.
     *
     * @param entry The object.
     * @param position The query position of the mover.
     * @return {@code true} if the object is a body whose box held the mover at the start of the step.
     */
    private boolean isInside(int entry, int position)
    {
        final boolean inside;
        if (solids.getBodyIndex(entry) == SolidObjects.NONE)
        {
            inside = false;
        }
        else if (solids.hasOutline(entry))
        {
            starts.toBox(position, moverStart);
            inside = solids.getSide(entry, false, moverStart, false) == BodyOutlines.INSIDE;
        }
        else
        {
            inside = starts.isInside(position, startSeen(entry, position));
        }
        return inside;
    }

    /**
     * Tells whether an object blocks a mover moving on an axis in its own resolution (ADR-0307): an object that is not
     * a body, or a body on the side the mover moves toward at the start of the step.
     *
     * @param entry The object.
     * @param position The query position of the mover.
     * @param vertical {@code true} for a move on Y, {@code false} on X.
     * @param positive {@code true} for a move right or up, {@code false} left or down.
     * @return {@code true} if the object blocks the mover on that axis.
     */
    private boolean isBeyond(int entry, int position, boolean vertical, boolean positive)
    {
        final boolean beyond;
        if (solids.getBodyIndex(entry) == SolidObjects.NONE)
        {
            beyond = true;
        }
        else if (solids.hasOutline(entry))
        {
            starts.toBox(position, moverStart);
            beyond = (solids.getSide(entry, false, moverStart, false) & BodyOutlines.toSide(vertical, !positive)) != 0;
        }
        else
        {
            beyond = starts.isBeyond(position, startSeen(entry, position), vertical, positive);
        }
        return beyond;
    }

    /**
     * Returns the box of an object at the start of the step as seen from the box of a mover at its previous position.
     *
     * @param entry The object.
     * @param position The query position of the mover.
     * @return The box, {@link #seenStart} reused.
     */
    private Box startSeen(int entry, int position)
    {
        starts.toBox(position, moverStart);
        solids.toSeen(entry, false, moverStart, seenStart);
        return seenStart;
    }

    /**
     * Tells whether an object found by a query overlaps its area, and writes the box it is seen as from the area.
     *
     * @param entry The object.
     * @param area The area.
     * @return {@code true} if its box, or its outline, overlaps the area.
     */
    private boolean isSeen(int entry, Box area)
    {
        solids.toSeen(entry, true, area, seen[foundCount]);
        return !solids.hasOutline(entry) || seen[foundCount].overlaps(area);
    }

    /**
     * Returns the displacement of a side of the moving object: by {@link SolidShift} for an object seen by its box,
     * from a box to {@link #seenAfter} for a body with an outline.
     *
     * @param entry The object.
     * @param from The box of a body with an outline at the start of the step, as seen from the mover.
     * @param vertical {@code true} for a side on Y, {@code false} on X.
     * @param positive {@code true} for the right or top side, {@code false} for the left or bottom side.
     * @return The displacement of the side, in meters, positive right or up.
     */
    private double shift(int entry, Box from, boolean vertical, boolean positive)
    {
        if (solids.hasOutline(entry))
        {
            return SolidShift.getSide(from, seenAfter, vertical, positive);
        }
        return shifts.getShift(entry, vertical, positive);
    }

    /**
     * Marks a mover pushed by an object and reports the contact.
     *
     * @param id The mover.
     * @param position The query position of the mover.
     * @param entry The object.
     * @param side The side of the mover that touches the object.
     */
    private void pushed(long id, int position, int entry, TileSide side)
    {
        pushers[position] = entry;
        report(id, entry, side);
    }

    /**
     * Tells whether an object moved during the step.
     *
     * @param entry The object.
     * @return {@code true} if its displacement is not {@code (0, 0)} or its box changed size (a body turning).
     */
    private boolean isMoving(int entry)
    {
        final boolean turned = solids.hasOutline(entry) && solids.isOutlineMoved(entry);
        return turned
               || Math.abs(solids.getDisplacementX(entry)) > 0.0
               || Math.abs(solids.getDisplacementY(entry)) > 0.0
               || !shifts.isSameSize(entry);
    }

    /**
     * Finds the objects whose box at the end position overlaps an area: the boxes of the solid grid overlapping it,
     * each entry once, a pushable only if its current box overlaps it (the grid keeps its boxes before its moves).
     *
     * @param query The area.
     * @return The number of entries found, in {@link #candidates}, in ascending order.
     */
    private int queryEntries(Box query)
    {
        final int count = solidGrid.query(query);
        reserve(count);
        int entries = 0;
        for (int i = 0; i < count; i++)
        {
            final int entry = solidGrid.get(i);
            if (!solids.isPushable(entry) || solids.getEnd(entry).overlaps(query))
            {
                candidates[entries] = entry;
                entries++;
            }
        }
        sort(candidates, entries);
        return entries;
    }

    /**
     * Orders the resolution of the movers: the pushables in ascending ID, then the other objects in ascending ID.
     *
     * @param count The number of objects of the push-out query.
     */
    private void orderResolution(int count)
    {
        int rank = 0;
        for (int i = 0; i < count; i++)
        {
            if (pushableOf[order[i]] != SolidObjects.NONE)
            {
                resolution[rank] = order[i];
                rank++;
            }
        }
        for (int i = 0; i < count; i++)
        {
            if (pushableOf[order[i]] == SolidObjects.NONE)
            {
                resolution[rank] = order[i];
                rank++;
            }
        }
    }

    /**
     * Finds the movers a moving object may carry or push: those whose box in the mover grid overlaps the union of the
     * object boxes at its previous and end positions, grown by {@value #TOLERANCE} m.
     *
     * @param entry The moving object.
     * @return The number of movers found, their query positions in {@link #candidates}, in ascending ID.
     */
    private int queryMovers(int entry)
    {
        union(solids.getPrevious(entry), solids.getEnd(entry));
        final int movers = moverGrid.query(area);
        reserve(movers);
        for (int i = 0; i < movers; i++)
        {
            candidates[i] = ranks[moverGrid.get(i)];
        }
        sort(candidates, movers);
        for (int i = 0; i < movers; i++)
        {
            candidates[i] = order[candidates[i]];
        }
        return movers;
    }

    /**
     * Adds the box of a mover to the mover grid.
     *
     * @param position The query position of the mover.
     * @param transformable The position of the mover.
     * @param collidable The shape of the mover.
     * @param withStart {@code true} to add the union of its box at the current position and at its vertical reference
     *            (its previous position, raised by the displacement of its carrier), {@code false} for the current
     *            one only.
     */
    private void addMover(int position, Transformable transformable, Collidable collidable, boolean withStart)
    {
        collidable.toBox(transformable, box);
        if (withStart)
        {
            start.set(transformable.getPreviousX() + collidable.getOffsetX(),
                      transformable.getPreviousY() + carriedY[position] + collidable.getOffsetY(),
                      collidable.getWidth(),
                      collidable.getHeight());
            union(start, box);
        }
        else
        {
            union(box, box);
        }
        moverGrid.add(area, position);
    }

    /**
     * Grows the candidates to hold a count.
     *
     * @param count The count.
     */
    private void reserve(int count)
    {
        if (candidates.length < count)
        {
            candidates = new int[Math.max(count, candidates.length * 2)];
        }
    }

    /**
     * Sets the area to the union of two boxes, grown by {@value #TOLERANCE} m on each side.
     *
     * @param a The first box.
     * @param b The second box.
     */
    private void union(Box a, Box b)
    {
        final double minX = Math.min(a.getMinX(), b.getMinX()) - TOLERANCE;
        final double maxX = Math.max(a.getMaxX(), b.getMaxX()) + TOLERANCE;
        final double minY = Math.min(a.getMinY(), b.getMinY()) - TOLERANCE;
        final double maxY = Math.max(a.getMaxY(), b.getMaxY()) + TOLERANCE;
        area.set((minX + maxX) * HALF, (minY + maxY) * HALF, maxX - minX, maxY - minY);
    }

    /**
     * Sorts the first values of an array in ascending order, in place (insertion sort, the lists being short).
     *
     * @param values The values.
     * @param length The number of values sorted.
     */
    private static void sort(int[] values, int length)
    {
        for (int i = 1; i < length; i++)
        {
            final int value = values[i];
            int j = i - 1;
            while (j >= 0 && values[j] > value)
            {
                values[j + 1] = values[j];
                j--;
            }
            values[j + 1] = value;
        }
    }

    /**
     * Tells whether a platform object is under a mover moving down.
     *
     * @param entry The platform object.
     * @param position The query position of the mover.
     * @param bottom The bottom of the mover at its vertical reference, in meters.
     * @return {@code true} if the object carried the mover, or its previous top is at or under the bottom within
     *         {@value #TOLERANCE} m.
     */
    private boolean isUnder(int entry, int position, double bottom)
    {
        return carriers[position] == entry || bottom >= solids.getPrevious(entry).getMaxY() - TOLERANCE;
    }

    /**
     * Returns the position of a listener, by identity.
     *
     * @param listener The listener looked for, possibly {@code null}.
     * @return The position, {@code -1} if absent.
     */
    private int indexOf(SolidContactListener listener)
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
     * Grows the arrays of the movers.
     *
     * @param capacity The new capacity.
     */
    private void grow(int capacity)
    {
        order = new int[capacity];
        keys = new long[capacity];
        ranks = new int[capacity];
        carriers = new int[capacity];
        pushers = new int[capacity];
        pushableOf = new int[capacity];
        resolution = new int[capacity];
        carriedY = new double[capacity];
        lifted = new boolean[capacity];
        resolved = new boolean[capacity];
        starts.grow(capacity);
    }
}
