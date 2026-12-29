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
package com.b3dgs.lionengine.render;

import java.util.Arrays;

/**
 * Occluders of the lighting stages of a {@link CommandBuffer}, in the order added, one array per value (ADR-0603,
 * REQ-SPRITE-023).
 *
 * <p>
 * The occluders of a stage follow each other, as its lights do. The arrays grow when full and are kept by a clear,
 * which lets go of the shapes. Thread: the thread of its buffer.
 * </p>
 */
final class CommandOccluders
{
    /** Initial number of occluders. */
    private static final int CAPACITY = 8;
    /** Capacity growth factor. */
    private static final int GROWTH = 2;

    /** Shapes. */
    private Occluder[] shapes = new Occluder[CAPACITY];
    /** Horizontal positions, relative to the viewport of the stage. */
    private float[] positionX = new float[CAPACITY];
    /** Vertical positions, relative to the viewport of the stage. */
    private float[] positionY = new float[CAPACITY];
    /** Rotations in degrees, counter-clockwise. */
    private float[] rotations = new float[CAPACITY];
    /** Number of occluders. */
    private int size;

    /**
     * Creates an empty storage.
     */
    CommandOccluders()
    {
        super();
    }

    /**
     * Removes every occluder; the capacity is kept.
     */
    void clear()
    {
        Arrays.fill(shapes, 0, size, null);
        size = 0;
    }

    /**
     * Adds an occluder.
     *
     * @param shape The shape.
     * @param x The horizontal position.
     * @param y The vertical position.
     * @param rotation The rotation in degrees, counter-clockwise.
     */
    void add(Occluder shape, float x, float y, float rotation)
    {
        if (size == shapes.length)
        {
            final int capacity = size * GROWTH;
            shapes = Arrays.copyOf(shapes, capacity);
            positionX = Arrays.copyOf(positionX, capacity);
            positionY = Arrays.copyOf(positionY, capacity);
            rotations = Arrays.copyOf(rotations, capacity);
        }
        shapes[size] = shape;
        positionX[size] = x;
        positionY[size] = y;
        rotations[size] = rotation;
        size++;
    }

    /**
     * Returns the number of occluders.
     *
     * @return The number of occluders since the last clear.
     */
    int size()
    {
        return size;
    }

    /**
     * Returns the shape of an occluder.
     *
     * @param occluder The occluder index.
     * @return The shape.
     */
    Occluder getShape(int occluder)
    {
        return shapes[occluder];
    }

    /**
     * Returns the horizontal position of an occluder.
     *
     * @param occluder The occluder index.
     * @return The position in logical-frame pixels, relative to the viewport of its stage.
     */
    float getX(int occluder)
    {
        return positionX[occluder];
    }

    /**
     * Returns the vertical position of an occluder.
     *
     * @param occluder The occluder index.
     * @return The position in logical-frame pixels, relative to the viewport of its stage.
     */
    float getY(int occluder)
    {
        return positionY[occluder];
    }

    /**
     * Returns the rotation of an occluder.
     *
     * @param occluder The occluder index.
     * @return The rotation in degrees, counter-clockwise.
     */
    float getRotation(int occluder)
    {
        return rotations[occluder];
    }
}
