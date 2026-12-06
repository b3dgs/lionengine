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
 * The solid and platform objects of a step of {@link CollisionSystem}, in ascending ID (REQ-STD-016, ADR-0210).
 *
 * <p>
 * Each step the push-out collects, among the colliding objects, the non-trigger ones of role
 * {@link CollisionRole#SOLID} or {@link CollisionRole#PLATFORM}: their ID, layer, mask and role, their box at the
 * previous position (captured at the step start by {@link TransformCaptureSystem}) and at the end position (the
 * bounding box of a circle), and their displacement of the step. The entries are sorted by ID, so an entry index is the
 * rank of its object and every loop over them runs in ascending ID.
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
    /** The horizontal displacements, in meters. */
    private double[] displacementsX = new double[0];
    /** The vertical displacements, in meters. */
    private double[] displacementsY = new double[0];
    /** The boxes at the previous positions. */
    private Box[] previous = NO_BOXES;
    /** The boxes at the end positions. */
    private Box[] end = NO_BOXES;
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
     * Collects the solid and platform objects of a query, sorted by ID.
     *
     * @param colliding The colliding objects.
     * @param transformables The transformables of the query.
     * @param collidables The collidables of the query.
     * @return {@code true} if there is at least one entry.
     * @throws IllegalArgumentException If the position of a collected object is not finite.
     */
    boolean collect(Query colliding, TraitReader<Transformable> transformables, TraitReader<Collidable> collidables)
    {
        count = 0;
        final int objects = colliding.getCount();
        for (int i = 0; i < objects; i++)
        {
            final Collidable collidable = collidables.get(i);
            if (collidable.getRole() != CollisionRole.NONE && !collidable.isTrigger())
            {
                add(colliding.getId(i), transformables.get(i), collidable);
            }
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
     * @return {@code true} for {@link CollisionRole#PLATFORM}, {@code false} for {@link CollisionRole#SOLID}.
     */
    boolean isPlatform(int entry)
    {
        return platforms[entry];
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
     */
    private void add(long id, Transformable transformable, Collidable collidable)
    {
        if (count == ids.length)
        {
            grow(Math.max(1, count * 2));
        }
        ids[count] = id;
        layers[count] = collidable.getLayer();
        masks[count] = collidable.getMask();
        platforms[count] = collidable.getRole() == CollisionRole.PLATFORM;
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
