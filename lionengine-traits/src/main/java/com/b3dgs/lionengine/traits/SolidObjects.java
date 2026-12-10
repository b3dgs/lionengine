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

import java.util.Arrays;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitReader;
import com.b3dgs.lionengine.physics.Box;

/**
 * The solid, platform and pushable objects of a step of {@link CollisionSystem}, in ascending ID (REQ-STD-016,
 * REQ-STD-017, ADR-0210).
 *
 * <p>
 * Each step the push-out collects, among the colliding objects, the non-trigger ones of role
 * {@link CollisionRole#SOLID} or {@link CollisionRole#PLATFORM} and, among the objects of the push-out (those with a
 * {@link Movable}), the non-trigger ones of role {@link CollisionRole#PUSHABLE} with their query position, then the
 * bodies of the {@link SolidBodies} of the system, as solid objects (ADR-0257): their ID, layer, mask and role, their
 * box at the previous position (captured at the step start by {@link TransformCaptureSystem}) and at the end position
 * (the bounding box of a circle; for a body, the boxes it gives), and their displacement of the step (for a body, the
 * displacement of the center of its box) and, for a body, its outline ({@link BodyOutlines}, ADR-0307). The end box
 * of a pushable follows it when the push-out moves it ({@link #update(int, Transformable, Collidable)}). The entries
 * are sorted by ID, so an entry index is the rank of its object and every loop over them runs in ascending ID.
 * </p>
 *
 * <p>
 * Allocates nothing per step once its arrays fit the busiest step: they start empty and double when a step has more
 * solid objects (a warm-up cost), never shrinking. The sort is an insertion sort, linear on the order of the query
 * that changes little between steps. Runtime thread only.
 * </p>
 */
final class SolidObjects
{
    /** No entry. */
    static final int NONE = -1;

    /** No box. */
    private static final Box[] NO_BOXES = new Box[0];

    /** The IDs. */
    private long[] ids = new long[0];
    /** The layers. */
    private int[] layers = new int[0];
    /** The masks. */
    private int[] masks = new int[0];
    /** The platform flags. */
    private boolean[] platforms = new boolean[0];
    /** The pushable flags. */
    private boolean[] pushables = new boolean[0];
    /** The query positions of the pushables in the push-out query, {@link #NONE} for the other entries. */
    private int[] positions = new int[0];
    /** The indices of the bodies in their {@link SolidBodies}, {@link #NONE} for the other entries. */
    private int[] bodyIndexes = new int[0];
    /** The horizontal displacements, in meters. */
    private double[] displacementsX = new double[0];
    /** The vertical displacements, in meters. */
    private double[] displacementsY = new double[0];
    /** The boxes at the previous positions. */
    private Box[] previous = NO_BOXES;
    /** The boxes at the end positions. */
    private Box[] end = NO_BOXES;
    /** The outlines of the bodies, by body index. */
    private final BodyOutlines outlines = new BodyOutlines();
    /** The number of entries. */
    private int count;

    /**
     * Creates the empty set.
     */
    SolidObjects()
    {
        super();
    }

    /**
     * Collects the solid and platform objects of the colliding objects, the pushable objects of the push-out and the
     * bodies, sorted by ID.
     *
     * @param colliding The colliding objects.
     * @param transformables The transformables of the colliding objects.
     * @param collidables The collidables of the colliding objects.
     * @param pushed The objects of the push-out.
     * @param pushedTransformables The transformables of the push-out query.
     * @param pushedCollidables The collidables of the push-out query.
     * @param bodies The bodies seen as solid objects, {@code null} for none.
     * @return {@code true} if there is at least one entry.
     * @throws IllegalArgumentException If the position of a collected object is not finite.
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    boolean collect(Query colliding,
                    TraitReader<Transformable> transformables,
                    TraitReader<Collidable> collidables,
                    Query pushed,
                    TraitReader<Transformable> pushedTransformables,
                    TraitReader<Collidable> pushedCollidables,
                    SolidBodies bodies)
    {
        count = 0;
        final int objects = colliding.getCount();
        for (int i = 0; i < objects; i++)
        {
            final Collidable collidable = collidables.get(i);
            final CollisionRole role = collidable.getRole();
            if ((role == CollisionRole.SOLID || role == CollisionRole.PLATFORM) && !collidable.isTrigger())
            {
                add(colliding.getId(i), transformables.get(i), collidable, NONE);
            }
        }
        final int movers = pushed.getCount();
        for (int i = 0; i < movers; i++)
        {
            final Collidable collidable = pushedCollidables.get(i);
            if (collidable.getRole() == CollisionRole.PUSHABLE && !collidable.isTrigger())
            {
                add(pushed.getId(i), pushedTransformables.get(i), collidable, i);
            }
        }
        if (bodies != null)
        {
            addBodies(bodies);
        }
        sort();
        return count > 0;
    }

    /**
     * Returns the number of entries.
     *
     * @return The entries of the last collect.
     */
    int getCount()
    {
        return count;
    }

    /**
     * Returns the ID of an entry.
     *
     * @param entry The entry, in [0, {@link #getCount()}).
     * @return The object ID.
     */
    long getId(int entry)
    {
        return ids[entry];
    }

    /**
     * Tells whether an entry is a platform.
     *
     * @param entry The entry.
     * @return {@code true} for {@link CollisionRole#PLATFORM}, {@code false} for {@link CollisionRole#SOLID} and
     *         {@link CollisionRole#PUSHABLE}.
     */
    boolean isPlatform(int entry)
    {
        return platforms[entry];
    }

    /**
     * Tells whether an entry is a pushable.
     *
     * @param entry The entry.
     * @return {@code true} for {@link CollisionRole#PUSHABLE}.
     */
    boolean isPushable(int entry)
    {
        return pushables[entry];
    }

    /**
     * Returns the query position of a pushable in the push-out query.
     *
     * @param entry The entry.
     * @return The query position, {@link #NONE} if the entry is not a pushable.
     */
    int getPosition(int entry)
    {
        return positions[entry];
    }

    /**
     * Returns the index of a body entry in its {@link SolidBodies}.
     *
     * @param entry The entry.
     * @return The body index, {@link #NONE} if the entry is not a body.
     */
    int getBodyIndex(int entry)
    {
        return bodyIndexes[entry];
    }

    /**
     * Sets the end box of an entry to the box of its object at its current position.
     *
     * @param entry The entry.
     * @param transformable The position of its object.
     * @param collidable The shape of its object.
     */
    void update(int entry, Transformable transformable, Collidable collidable)
    {
        collidable.toBox(transformable, end[entry]);
    }

    /**
     * Returns the horizontal displacement of an entry.
     *
     * @param entry The entry.
     * @return The displacement of the step, in meters.
     */
    double getDisplacementX(int entry)
    {
        return displacementsX[entry];
    }

    /**
     * Returns the vertical displacement of an entry.
     *
     * @param entry The entry.
     * @return The displacement of the step, in meters.
     */
    double getDisplacementY(int entry)
    {
        return displacementsY[entry];
    }

    /**
     * Returns the box of an entry at its previous position.
     *
     * @param entry The entry.
     * @return The box, reused.
     */
    Box getPrevious(int entry)
    {
        return previous[entry];
    }

    /**
     * Returns the box of an entry at its end position.
     *
     * @param entry The entry.
     * @return The box, reused.
     */
    Box getEnd(int entry)
    {
        return end[entry];
    }

    /**
     * Tells whether an entry is a body with an outline: the movers collide with its outline (ADR-0307).
     *
     * @param entry The entry.
     * @return {@code true} for a body with an outline, {@code false} for an object or a body seen by its box.
     */
    boolean hasOutline(int entry)
    {
        return bodyIndexes[entry] != NONE && outlines.has(bodyIndexes[entry]);
    }

    /**
     * Tells whether the outline of an entry moved during the step.
     *
     * @param entry The entry, {@link #hasOutline(int)}.
     * @return {@code true} if a corner moved.
     */
    boolean isOutlineMoved(int entry)
    {
        return outlines.isMoved(bodyIndexes[entry]);
    }

    /**
     * Returns the side of the outline of an entry a mover box is on ({@link BodyOutlines#side(int, boolean, Box)}).
     *
     * @param entry The entry, {@link #hasOutline(int)}.
     * @param atEnd {@code true} at the end of the step, {@code false} at the start.
     * @param mover The box of the mover.
     * @param principal {@code true} to keep only the side of the largest component of the direction.
     * @return The side, one of the sides of {@link BodyOutlines}.
     */
    int getSide(int entry, boolean atEnd, Box mover, boolean principal)
    {
        return outlines.side(bodyIndexes[entry], atEnd, mover, principal);
    }

    /**
     * Writes the box of an entry seen from a mover: its box, or for a body with an outline the extent of its outline
     * within the rows and the columns of the mover box ({@link BodyOutlines}).
     *
     * @param entry The entry.
     * @param atEnd {@code true} at the end of the step, {@code false} at the start.
     * @param mover The box of the mover.
     * @param seen The box seen from the mover, written.
     */
    void toSeen(int entry, boolean atEnd, Box mover, Box seen)
    {
        final Box bounds = atEnd ? end[entry] : previous[entry];
        if (hasOutline(entry))
        {
            outlines.toBox(bodyIndexes[entry], atEnd, mover, bounds, seen);
        }
        else
        {
            seen.set(bounds);
        }
    }

    /**
     * Tells whether an entry and a mover collide by their layers: each mask includes the other's layer.
     *
     * @param entry The entry.
     * @param mover The collidable of the mover.
     * @return {@code true} if the entry blocks the mover.
     */
    boolean accepts(int entry, Collidable mover)
    {
        return (masks[entry] & mover.getLayer()) != 0 && (mover.getMask() & layers[entry]) != 0;
    }

    /**
     * Adds an entry, growing the arrays when they are full.
     *
     * @param id The object.
     * @param transformable The position.
     * @param collidable The shape.
     * @param position The query position of a pushable, {@link #NONE} for a solid or platform object.
     */
    private void add(long id, Transformable transformable, Collidable collidable, int position)
    {
        if (count == ids.length)
        {
            grow(Math.max(1, count * 2));
        }
        bodyIndexes[count] = NONE;
        ids[count] = id;
        layers[count] = collidable.getLayer();
        masks[count] = collidable.getMask();
        platforms[count] = collidable.getRole() == CollisionRole.PLATFORM;
        pushables[count] = position != NONE;
        positions[count] = position;
        displacementsX[count] = transformable.getX() - transformable.getPreviousX();
        displacementsY[count] = transformable.getY() - transformable.getPreviousY();
        previous[count].set(transformable.getPreviousX() + collidable.getOffsetX(),
                            transformable.getPreviousY() + collidable.getOffsetY(),
                            collidable.getWidth(),
                            collidable.getHeight());
        collidable.toBox(transformable, end[count]);
        count++;
    }

    /**
     * Adds the bodies as solid entries, growing the arrays when they are full.
     *
     * @param bodies The bodies.
     */
    private void addBodies(SolidBodies bodies)
    {
        final int total = bodies.getSolidCount();
        for (int i = 0; i < total; i++)
        {
            if (count == ids.length)
            {
                grow(Math.max(1, count * 2));
            }
            ids[count] = bodies.getSolidId(i);
            layers[count] = bodies.getSolidLayer(i);
            masks[count] = bodies.getSolidMask(i);
            platforms[count] = false;
            pushables[count] = false;
            positions[count] = NONE;
            bodyIndexes[count] = i;
            bodies.getSolidBoxes(i, previous[count], end[count]);
            outlines.read(bodies, i);
            displacementsX[count] = end[count].getX() - previous[count].getX();
            displacementsY[count] = end[count].getY() - previous[count].getY();
            count++;
        }
    }

    /**
     * Sorts the entries by ID, in place (insertion sort).
     */
    private void sort()
    {
        for (int i = 1; i < count; i++)
        {
            for (int j = i; j > 0 && ids[j - 1] > ids[j]; j--)
            {
                swap(j - 1, j);
            }
        }
    }

    /**
     * Swaps two entries.
     *
     * @param a The first entry.
     * @param b The second entry.
     */
    private void swap(int a, int b)
    {
        final long id = ids[a];
        ids[a] = ids[b];
        ids[b] = id;
        final int layer = layers[a];
        layers[a] = layers[b];
        layers[b] = layer;
        final int mask = masks[a];
        masks[a] = masks[b];
        masks[b] = mask;
        final boolean platform = platforms[a];
        platforms[a] = platforms[b];
        platforms[b] = platform;
        final boolean pushable = pushables[a];
        pushables[a] = pushables[b];
        pushables[b] = pushable;
        swapMotion(a, b);
    }

    /**
     * Swaps the query positions, body indices, displacements and boxes of two entries.
     *
     * @param a The first entry.
     * @param b The second entry.
     */
    private void swapMotion(int a, int b)
    {
        final int position = positions[a];
        positions[a] = positions[b];
        positions[b] = position;
        final int bodyIndex = bodyIndexes[a];
        bodyIndexes[a] = bodyIndexes[b];
        bodyIndexes[b] = bodyIndex;
        final double displacementX = displacementsX[a];
        displacementsX[a] = displacementsX[b];
        displacementsX[b] = displacementX;
        final double displacementY = displacementsY[a];
        displacementsY[a] = displacementsY[b];
        displacementsY[b] = displacementY;
        final Box previousBox = previous[a];
        previous[a] = previous[b];
        previous[b] = previousBox;
        final Box endBox = end[a];
        end[a] = end[b];
        end[b] = endBox;
    }

    /**
     * Grows the arrays.
     *
     * @param capacity The new capacity, greater than the current one.
     */
    private void grow(int capacity)
    {
        ids = Arrays.copyOf(ids, capacity);
        layers = Arrays.copyOf(layers, capacity);
        masks = Arrays.copyOf(masks, capacity);
        platforms = Arrays.copyOf(platforms, capacity);
        pushables = Arrays.copyOf(pushables, capacity);
        positions = Arrays.copyOf(positions, capacity);
        bodyIndexes = Arrays.copyOf(bodyIndexes, capacity);
        displacementsX = Arrays.copyOf(displacementsX, capacity);
        displacementsY = Arrays.copyOf(displacementsY, capacity);
        previous = grow(previous, capacity);
        end = grow(end, capacity);
    }

    /**
     * Grows a box array, filling the new elements.
     *
     * @param boxes The boxes.
     * @param capacity The new capacity.
     * @return The grown array.
     */
    private static Box[] grow(Box[] boxes, int capacity)
    {
        final Box[] grown = Arrays.copyOf(boxes, capacity);
        for (int i = boxes.length; i < capacity; i++)
        {
            grown[i] = new Box();
        }
        return grown;
    }
}
