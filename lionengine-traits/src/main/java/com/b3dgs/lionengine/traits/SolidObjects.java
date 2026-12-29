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
 * are sorted by ID, the shapes of one body in the order of the body, so every loop over them runs in ascending ID.
 * </p>
 *
 * <p>
 * Allocates nothing per step once its arrays fit the busiest step: they start empty and double when a step has more
 * solid objects (a warm-up cost), never shrinking. The IDs are sorted first, with the place each object is read from,
 * then each entry is written once at its rank: a scene that mixes the kinds costs no move of their values (ADR-0476).
 * Runtime thread only.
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
    /**
     * The place each entry is read from: the query position of a solid or platform object, then those of the pushables
     * after the number of colliding objects, then the body indices after both.
     */
    private int[] sources = new int[0];
    /** Whether the IDs were given in ascending order. */
    private boolean ascending;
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
        ascending = true;
        findSolids(colliding, collidables);
        final int objects = colliding.getCount();
        findPushables(pushed, pushedCollidables, objects);
        final int first = objects + pushed.getCount();
        if (bodies != null)
        {
            findBodies(bodies, first);
        }
        sort();
        for (int entry = 0; entry < count; entry++)
        {
            final int source = sources[entry];
            if (source < objects)
            {
                read(entry, transformables.get(source), collidables.get(source), NONE);
            }
            else if (source < first)
            {
                final int position = source - objects;
                read(entry, pushedTransformables.get(position), pushedCollidables.get(position), position);
            }
        }
        if (bodies != null)
        {
            readBodies(bodies, first);
        }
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
     * Adds the solid and platform objects.
     *
     * @param colliding The colliding objects.
     * @param collidables Their collidables.
     */
    private void findSolids(Query colliding, TraitReader<Collidable> collidables)
    {
        final int objects = colliding.getCount();
        for (int i = 0; i < objects; i++)
        {
            final Collidable collidable = collidables.get(i);
            final CollisionRole role = collidable.getRole();
            if ((role == CollisionRole.SOLID || role == CollisionRole.PLATFORM) && !collidable.isTrigger())
            {
                find(colliding.getId(i), i);
            }
        }
    }

    /**
     * Adds the pushable objects.
     *
     * @param pushed The objects of the push-out.
     * @param collidables Their collidables.
     * @param first The place of the first object of the push-out.
     */
    private void findPushables(Query pushed, TraitReader<Collidable> collidables, int first)
    {
        final int movers = pushed.getCount();
        for (int i = 0; i < movers; i++)
        {
            final Collidable collidable = collidables.get(i);
            if (collidable.getRole() == CollisionRole.PUSHABLE && !collidable.isTrigger())
            {
                find(pushed.getId(i), first + i);
            }
        }
    }

    /**
     * Adds an entry, not read yet.
     *
     * @param id The object.
     * @param source The place it is read from.
     */
    private void find(long id, int source)
    {
        if (count == sources.length)
        {
            final int capacity = Math.max(1, count * 2);
            ids = Arrays.copyOf(ids, capacity);
            sources = Arrays.copyOf(sources, capacity);
        }
        ascending = ascending && (count == 0 || ids[count - 1] <= id);
        ids[count] = id;
        sources[count] = source;
        count++;
    }

    /**
     * Adds the bodies, their outlines read.
     *
     * @param bodies The bodies.
     * @param first The place of the first body.
     */
    private void findBodies(SolidBodies bodies, int first)
    {
        final int total = bodies.getSolidCount();
        for (int i = 0; i < total; i++)
        {
            find(bodies.getSolidId(i), first + i);
            outlines.read(bodies, i);
        }
    }

    /**
     * Sorts the entries by ID, then by the place they are read from, unless they are, and makes room for their values.
     */
    private void sort()
    {
        if (!ascending)
        {
            HeapSort.sort(ids, sources, count);
        }
        if (layers.length < count)
        {
            grow(sources.length);
        }
    }

    /**
     * Reads an object into its entry.
     *
     * @param entry The entry.
     * @param transformable The position.
     * @param collidable The shape.
     * @param position The query position of a pushable, {@link #NONE} for a solid or platform object.
     */
    private void read(int entry, Transformable transformable, Collidable collidable, int position)
    {
        bodyIndexes[entry] = NONE;
        layers[entry] = collidable.getLayer();
        masks[entry] = collidable.getMask();
        platforms[entry] = collidable.getRole() == CollisionRole.PLATFORM;
        pushables[entry] = position != NONE;
        positions[entry] = position;
        displacementsX[entry] = transformable.getX() - transformable.getPreviousX();
        displacementsY[entry] = transformable.getY() - transformable.getPreviousY();
        previous[entry].set(transformable.getPreviousX() + collidable.getOffsetX(),
                            transformable.getPreviousY() + collidable.getOffsetY(),
                            collidable.getWidth(),
                            collidable.getHeight());
        collidable.toBox(transformable, end[entry]);
    }

    /**
     * Reads the bodies into their entries.
     *
     * @param bodies The bodies.
     * @param first The place of the first body.
     */
    private void readBodies(SolidBodies bodies, int first)
    {
        for (int entry = 0; entry < count; entry++)
        {
            if (sources[entry] >= first)
            {
                read(entry, bodies, sources[entry] - first);
            }
        }
    }

    /**
     * Reads a body into its entry.
     *
     * @param entry The entry.
     * @param bodies The bodies.
     * @param index The body index.
     */
    private void read(int entry, SolidBodies bodies, int index)
    {
        layers[entry] = bodies.getSolidLayer(index);
        masks[entry] = bodies.getSolidMask(index);
        platforms[entry] = false;
        pushables[entry] = false;
        positions[entry] = NONE;
        bodyIndexes[entry] = index;
        bodies.getSolidBoxes(index, previous[entry], end[entry]);
        displacementsX[entry] = end[entry].getX() - previous[entry].getX();
        displacementsY[entry] = end[entry].getY() - previous[entry].getY();
    }

    /**
     * Grows the arrays of the values read.
     *
     * @param capacity The new capacity, greater than theirs.
     */
    private void grow(int capacity)
    {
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
