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

import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.Circle;
import com.b3dgs.lionengine.physics.Ray;
import com.b3dgs.lionengine.physics.RayHit;

/**
 * The shapes of the colliding objects at the end of a step of {@link CollisionSystem}, by broad-phase index: the ID,
 * the center, the box size or the circle radius, the layer and the trigger flag of each object (REQ-STD-014,
 * REQ-STD-015, ADR-0210).
 *
 * <p>
 * Filled by the system at each step, after the tile push-out, and read by the exact test of the candidate pairs and by
 * the ray cast of the objects, which so test the shapes of the last step even if the game moves the objects later. The
 * arrays double when a step needs more, never shrink.
 * </p>
 */
final class ObjectShapes
{
    /** Object IDs. */
    private long[] ids;
    /** Center horizontal coordinates, in meters. */
    private double[] centerX;
    /** Center vertical coordinates, in meters. */
    private double[] centerY;
    /** Box widths, or circle diameters, in meters. */
    private double[] widths;
    /** Box heights, or circle diameters, in meters. */
    private double[] heights;
    /** Circle radii, in meters, {@code 0} for a box. */
    private double[] radii;
    /** Circle flags. */
    private boolean[] circles;
    /** Layers. */
    private int[] layers;
    /** Trigger flags. */
    private boolean[] triggers;
    /** Number of objects. */
    private int count;
    /** The box of a test. */
    private final Box box = new Box();
    /** The circle of a test. */
    private final Circle circle = new Circle();

    /**
     * Creates an empty set.
     *
     * @param capacity The objects held without growing, positive.
     */
    ObjectShapes(int capacity)
    {
        ids = new long[capacity];
        centerX = new double[capacity];
        centerY = new double[capacity];
        widths = new double[capacity];
        heights = new double[capacity];
        radii = new double[capacity];
        circles = new boolean[capacity];
        layers = new int[capacity];
        triggers = new boolean[capacity];
    }

    /**
     * Removes every object, keeping the capacity.
     */
    void clear()
    {
        count = 0;
    }

    /**
     * Adds the shape of an object at the end, and writes its bounding box.
     *
     * @param id The object ID.
     * @param transformable The position of the object.
     * @param collidable The shape of the object.
     * @param bounds The box receiving the bounding box of the shape.
     * @throws IllegalArgumentException If the position is not finite.
     */
    void add(long id, Transformable transformable, Collidable collidable, Box bounds)
    {
        if (count == ids.length)
        {
            grow();
        }
        collidable.toBox(transformable, bounds);
        ids[count] = id;
        centerX[count] = bounds.getX();
        centerY[count] = bounds.getY();
        widths[count] = collidable.getWidth();
        heights[count] = collidable.getHeight();
        radii[count] = collidable.getRadius();
        circles[count] = collidable.isCircle();
        layers[count] = collidable.getLayer();
        triggers[count] = collidable.isTrigger();
        count++;
    }

    /**
     * Returns the number of objects.
     *
     * @return The objects added since the last {@link #clear()}.
     */
    int getCount()
    {
        return count;
    }

    /**
     * Returns the ID of an object.
     *
     * @param index The index of the object.
     * @return The object ID.
     */
    long getId(int index)
    {
        return ids[index];
    }

    /**
     * Tells whether an object can be met by a ray of a mask: not a trigger, and its layer in the mask.
     *
     * @param index The index of the object.
     * @param mask The layers the ray meets.
     * @return {@code true} if the ray can meet the object.
     */
    boolean isCastable(int index, int mask)
    {
        return !triggers[index] && (layers[index] & mask) != 0;
    }

    /**
     * Tells whether the shapes of two objects overlap exactly, their bounding boxes overlapping: true for two boxes,
     * the circle test otherwise (touching excluded).
     *
     * @param a The index of the first object.
     * @param b The index of the second object.
     * @return {@code true} if the shapes overlap.
     */
    boolean overlaps(int a, int b)
    {
        final boolean overlaps;
        if (circles[a] && circles[b])
        {
            overlaps = Circle.overlaps(centerX[a], centerY[a], radii[a], centerX[b], centerY[b], radii[b]);
        }
        else if (circles[a])
        {
            box.set(centerX[b], centerY[b], widths[b], heights[b]);
            overlaps = Circle.overlaps(centerX[a], centerY[a], radii[a], box);
        }
        else if (circles[b])
        {
            box.set(centerX[a], centerY[a], widths[a], heights[a]);
            overlaps = Circle.overlaps(centerX[b], centerY[b], radii[b], box);
        }
        else
        {
            overlaps = true;
        }
        return overlaps;
    }

    /**
     * Tests a ray against the shape of an object.
     *
     * @param index The index of the object.
     * @param x The origin horizontal coordinate, in meters.
     * @param y The origin vertical coordinate, in meters.
     * @param dx The displacement horizontal component, in meters.
     * @param dy The displacement vertical component, in meters.
     * @param hit The hit receiving the first contact, unchanged if none.
     * @return {@code true} if the ray meets the shape within its displacement.
     */
    boolean cast(int index, double x, double y, double dx, double dy, RayHit hit)
    {
        final boolean met;
        if (circles[index])
        {
            circle.set(centerX[index], centerY[index], radii[index]);
            met = Ray.circle(x, y, dx, dy, circle, hit);
        }
        else
        {
            box.set(centerX[index], centerY[index], widths[index], heights[index]);
            met = Ray.box(x, y, dx, dy, box, hit);
        }
        return met;
    }

    /**
     * Doubles the capacity, keeping the objects.
     */
    private void grow()
    {
        final int capacity = ids.length * 2;
        ids = Arrays.copyOf(ids, capacity);
        centerX = Arrays.copyOf(centerX, capacity);
        centerY = Arrays.copyOf(centerY, capacity);
        widths = Arrays.copyOf(widths, capacity);
        heights = Arrays.copyOf(heights, capacity);
        radii = Arrays.copyOf(radii, capacity);
        circles = Arrays.copyOf(circles, capacity);
        layers = Arrays.copyOf(layers, capacity);
        triggers = Arrays.copyOf(triggers, capacity);
    }
}
