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
 * the center at the end and at the previous position, the box size or the circle radius, the layer, the trigger and the
 * swept flags of each object (REQ-STD-014, REQ-STD-015, ADR-0210).
 *
 * <p>
 * Filled by the system at each step, after the tile push-out, and read by the exact test of the candidate pairs and by
 * the ray cast of the objects, which so test the shapes of the last step even if the game moves the objects later. The
 * arrays double when a step needs more, never shrink.
 * </p>
 *
 * <p>
 * In a step with a swept object, the box given to the broad phase for every object is its path box, the union of its
 * bounding boxes at the previous and the end positions, grown by a few ulps so that rounding never misses an object it
 * crossed, so that the objects crossing by their relative motion are candidates: the exact test of a pair then checks
 * the boxes at the end too, and keeps a pair with a swept object whose shapes do not overlap at the end if the swept
 * shape entered the other one during the step, by the sweep of {@link Ray} from the previous positions along the
 * relative displacement.
 * </p>
 */
final class ObjectShapes
{
    /** Half of a size. */
    private static final double HALF = 0.5;
    /** Ulps of the bounds added around a path box. */
    private static final double MARGIN_ULPS = 4.0;

    /** Object IDs. */
    private long[] ids;
    /** Center horizontal coordinates, in meters. */
    private double[] centerX;
    /** Center vertical coordinates, in meters. */
    private double[] centerY;
    /** Center horizontal coordinates at the previous position, in meters. */
    private double[] previousX;
    /** Center vertical coordinates at the previous position, in meters. */
    private double[] previousY;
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
    /** Swept flags. */
    private boolean[] swept;
    /** Number of objects. */
    private int count;
    /** Number of swept objects. */
    private int sweptCount;
    /** The box of a test. */
    private final Box box = new Box();
    /** The circle of a test. */
    private final Circle circle = new Circle();
    /** The other box of a sweep. */
    private final Box otherBox = new Box();
    /** The other circle of a sweep. */
    private final Circle otherCircle = new Circle();
    /** The hit of a sweep. */
    private final RayHit hit = new RayHit();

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
        previousX = new double[capacity];
        previousY = new double[capacity];
        widths = new double[capacity];
        heights = new double[capacity];
        radii = new double[capacity];
        circles = new boolean[capacity];
        layers = new int[capacity];
        triggers = new boolean[capacity];
        swept = new boolean[capacity];
    }

    /**
     * Removes every object, keeping the capacity.
     */
    void clear()
    {
        count = 0;
        sweptCount = 0;
    }

    /**
     * Adds the shape of an object at the end.
     *
     * @param id The object ID.
     * @param transformable The position of the object.
     * @param collidable The shape of the object.
     * @throws IllegalArgumentException If the position is not finite.
     */
    void add(long id, Transformable transformable, Collidable collidable)
    {
        if (count == ids.length)
        {
            grow();
        }
        collidable.toBox(transformable, box);
        ids[count] = id;
        centerX[count] = box.getX();
        centerY[count] = box.getY();
        widths[count] = collidable.getWidth();
        heights[count] = collidable.getHeight();
        radii[count] = collidable.getRadius();
        circles[count] = collidable.isCircle();
        layers[count] = collidable.getLayer();
        triggers[count] = collidable.isTrigger();
        swept[count] = collidable.isSwept();
        previousX[count] = transformable.getPreviousX() + collidable.getOffsetX();
        previousY[count] = transformable.getPreviousY() + collidable.getOffsetY();
        if (swept[count])
        {
            sweptCount++;
        }
        count++;
    }

    /**
     * Tells whether a swept object was added since the last {@link #clear()}: the boxes of the broad phase are then the
     * path boxes.
     *
     * @return {@code true} if an object is swept.
     */
    boolean hasSwept()
    {
        return sweptCount > 0;
    }

    /**
     * Writes the box of an object for the broad phase: its bounding box at the end of the step or, with a swept object
     * in the step, its path box, the union of its bounding boxes at the previous and the end positions, grown by a few
     * ulps of their bounds, so that two objects crossing by their relative motion are a candidate pair.
     *
     * @param index The index of the object.
     * @param bounds The box receiving the box of the broad phase.
     * @throws IllegalArgumentException If the previous position of the object is not finite, with a swept object in
     *             the step.
     */
    void getBounds(int index, Box bounds)
    {
        bounds.set(centerX[index], centerY[index], widths[index], heights[index]);
        if (sweptCount > 0)
        {
            setPath(index, bounds);
        }
    }

    /**
     * Writes the path box of an object: the union of its bounding boxes at the previous and the end positions, grown by
     * a few ulps of their bounds.
     *
     * @param index The index of the object.
     * @param bounds The box receiving the path box, holding the bounding box at the end.
     * @throws IllegalArgumentException If the previous position is not finite.
     */
    private void setPath(int index, Box bounds)
    {
        box.set(previousX[index], previousY[index], widths[index], heights[index]);
        final double minX = Math.min(bounds.getMinX(), box.getMinX());
        final double maxX = Math.max(bounds.getMaxX(), box.getMaxX());
        final double minY = Math.min(bounds.getMinY(), box.getMinY());
        final double maxY = Math.max(bounds.getMaxY(), box.getMaxY());
        final double magnitude = Math.max(Math.max(Math.abs(minX), Math.abs(maxX)),
                                          Math.max(Math.abs(minY), Math.abs(maxY)));
        final double margin = Math.ulp(magnitude) * MARGIN_ULPS;
        bounds.set((minX + maxX) * HALF,
                   (minY + maxY) * HALF,
                   maxX - minX + margin * 2.0,
                   maxY - minY + margin * 2.0);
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
     * Tells whether two objects whose boxes of the broad phase overlap are a pair: their shapes overlap exactly at the
     * end of the step or, with a swept object, the swept shape entered the other one during the step.
     *
     * @param a The index of the first object.
     * @param b The index of the second object.
     * @return {@code true} if the objects are a pair.
     */
    boolean overlaps(int a, int b)
    {
        final boolean overlaps;
        if (swept[a] || swept[b])
        {
            final int moving = swept[a] ? a : b;
            final int other = moving == a ? b : a;
            overlaps = overlapsBounds(a, b) && overlapsShapes(a, b) || crosses(moving, other);
        }
        else
        {
            overlaps = (sweptCount == 0 || overlapsBounds(a, b)) && overlapsShapes(a, b);
        }
        return overlaps;
    }

    /**
     * Tells whether the bounding boxes of two objects overlap at the end of the step (touching excluded).
     *
     * @param a The index of the first object.
     * @param b The index of the second object.
     * @return {@code true} if the bounding boxes overlap.
     */
    private boolean overlapsBounds(int a, int b)
    {
        final double halfWidthA = widths[a] * HALF;
        final double halfWidthB = widths[b] * HALF;
        final double halfHeightA = heights[a] * HALF;
        final double halfHeightB = heights[b] * HALF;
        return Box.overlaps(centerX[a] - halfWidthA, centerX[a] + halfWidthA, centerX[b] - halfWidthB,
                            centerX[b] + halfWidthB)
               && Box.overlaps(centerY[a] - halfHeightA, centerY[a] + halfHeightA, centerY[b] - halfHeightB,
                               centerY[b] + halfHeightB);
    }

    /**
     * Tells whether a swept shape entered another one during the step: the sweep of its shape from its previous
     * position along the relative displacement meets the other shape at its previous position, the two not overlapping
     * there.
     *
     * @param moving The index of the swept object.
     * @param other The index of the other object.
     * @return {@code true} if the swept shape entered the other one.
     */
    private boolean crosses(int moving, int other)
    {
        final double dx = centerX[moving] - previousX[moving] - (centerX[other] - previousX[other]);
        final double dy = centerY[moving] - previousY[moving] - (centerY[other] - previousY[other]);
        final boolean met;
        if (circles[moving])
        {
            circle.set(previousX[moving], previousY[moving], radii[moving]);
            met = circles[other] ? Ray.sweepCircle(circle, dx, dy, setOtherCircle(other), hit)
                                 : Ray.sweepCircle(circle, dx, dy, setOtherBox(other), hit);
        }
        else
        {
            box.set(previousX[moving], previousY[moving], widths[moving], heights[moving]);
            met = circles[other] ? Ray.sweepBox(box, dx, dy, setOtherCircle(other), hit)
                                 : Ray.sweepBox(box, dx, dy, setOtherBox(other), hit);
        }
        final double normalX = hit.getNormalX();
        final double normalY = hit.getNormalY();
        return met && normalX * normalX + normalY * normalY > 0.0;
    }

    /**
     * Sets the other circle of a sweep to an object at its previous position.
     *
     * @param index The index of the object, a circle.
     * @return The other circle.
     */
    private Circle setOtherCircle(int index)
    {
        otherCircle.set(previousX[index], previousY[index], radii[index]);
        return otherCircle;
    }

    /**
     * Sets the other box of a sweep to an object at its previous position.
     *
     * @param index The index of the object, a box.
     * @return The other box.
     */
    private Box setOtherBox(int index)
    {
        otherBox.set(previousX[index], previousY[index], widths[index], heights[index]);
        return otherBox;
    }

    /**
     * Tells whether the shapes of two objects overlap exactly at the end of the step, their bounding boxes overlapping:
     * true for two boxes, the circle test otherwise (touching excluded).
     *
     * @param a The index of the first object.
     * @param b The index of the second object.
     * @return {@code true} if the shapes overlap.
     */
    private boolean overlapsShapes(int a, int b)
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
        swept = Arrays.copyOf(swept, capacity);
        previousX = Arrays.copyOf(previousX, capacity);
        previousY = Arrays.copyOf(previousY, capacity);
    }
}
