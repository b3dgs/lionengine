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
 * Point lights of the lighting stages of a {@link CommandBuffer}, in preallocated parallel arrays grown like its
 * entries (ADR-0209, REQ-SPRITE-016, REQ-SPRITE-017).
 *
 * <p>
 * The lights of one stage are consecutive: a light is always added to the last lighting stage. The values are checked
 * by the buffer. Thread: the thread of its buffer.
 * </p>
 */
final class CommandLights
{
    /** Initial number of lights. */
    private static final int CAPACITY = 8;
    /** Capacity growth factor. */
    private static final int GROWTH = 2;
    /** Default height of a light, in radiuses. */
    private static final double HALF = 0.5;

    /** Horizontal positions, relative to the viewport of the stage. */
    private float[] positionX = new float[CAPACITY];
    /** Vertical positions, relative to the viewport of the stage. */
    private float[] positionY = new float[CAPACITY];
    /** Radiuses in pixels. */
    private float[] radiuses = new float[CAPACITY];
    /** Colors, {@code 0xRRGGBB}. */
    private int[] colors = new int[CAPACITY];
    /** Intensities. */
    private float[] intensities = new float[CAPACITY];
    /** Heights in pixels above the frame plane (REQ-SPRITE-017). */
    private float[] heights = new float[CAPACITY];
    /** Half lengths of the sources in pixels (REQ-SPRITE-023). */
    private float[] sizes = new float[CAPACITY];
    /** Whether the occluders stop each light (REQ-SPRITE-023). */
    private boolean[] shadowed = new boolean[CAPACITY];
    /** Number of lights. */
    private int size;

    /**
     * Creates an empty storage.
     */
    CommandLights()
    {
        super();
    }

    /**
     * Removes every light; the capacity is kept.
     */
    void clear()
    {
        size = 0;
    }

    /**
     * Adds a light.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     * @param radius The radius.
     * @param color The color, {@code 0xRRGGBB}.
     * @param intensity The intensity.
     */
    void add(float x, float y, float radius, int color, float intensity)
    {
        if (size == colors.length)
        {
            final int capacity = size * GROWTH;
            positionX = ArrayGrowth.grow(positionX, capacity);
            positionY = ArrayGrowth.grow(positionY, capacity);
            radiuses = ArrayGrowth.grow(radiuses, capacity);
            colors = ArrayGrowth.grow(colors, capacity);
            intensities = ArrayGrowth.grow(intensities, capacity);
            sizes = ArrayGrowth.grow(sizes, capacity);
            shadowed = Arrays.copyOf(shadowed, capacity);
            heights = ArrayGrowth.grow(heights, capacity);
        }
        positionX[size] = x;
        positionY[size] = y;
        radiuses[size] = radius;
        colors[size] = color;
        intensities[size] = intensity;
        heights[size] = (float) (radius * HALF);
        sizes[size] = 0.0F;
        shadowed[size] = true;
        size++;
    }

    /**
     * Sets the height of the last light added.
     *
     * @param height The height in pixels above the frame plane.
     * @throws IllegalStateException If no light was added since the last clear.
     */
    void setHeight(float height)
    {
        heights[last()] = height;
    }

    /**
     * Sets the size of the source of the last light.
     *
     * @param lightSize The half length in pixels, not negative.
     * @throws IllegalArgumentException If the size is larger than the radius of the light; nothing is changed.
     * @throws IllegalStateException If there is no light.
     */
    void setSize(float lightSize)
    {
        final int light = last();
        if (lightSize > radiuses[light])
        {
            throw new IllegalArgumentException("Light size larger than its radius: " + lightSize);
        }
        sizes[light] = lightSize;
    }

    /**
     * Sets whether the occluders stop the last light.
     *
     * @param enabled {@code true} if they do.
     * @throws IllegalStateException If there is no light.
     */
    void setShadowed(boolean enabled)
    {
        shadowed[last()] = enabled;
    }

    /**
     * Returns the last light.
     *
     * @return The light index.
     * @throws IllegalStateException If there is no light.
     */
    private int last()
    {
        if (size == 0)
        {
            throw new IllegalStateException("No light added since the last clear");
        }
        return size - 1;
    }

    /**
     * Returns the number of lights.
     *
     * @return The number of lights since the last clear.
     */
    int size()
    {
        return size;
    }

    /**
     * Returns the horizontal position of a light.
     *
     * @param light The light index.
     * @return The position in logical-frame pixels, relative to the viewport of its stage.
     */
    float getX(int light)
    {
        return positionX[light];
    }

    /**
     * Returns the vertical position of a light.
     *
     * @param light The light index.
     * @return The position in logical-frame pixels, relative to the viewport of its stage.
     */
    float getY(int light)
    {
        return positionY[light];
    }

    /**
     * Returns the radius of a light.
     *
     * @param light The light index.
     * @return The radius in pixels.
     */
    float getRadius(int light)
    {
        return radiuses[light];
    }

    /**
     * Returns the color of a light.
     *
     * @param light The light index.
     * @return The color, {@code 0xRRGGBB}.
     */
    int getColor(int light)
    {
        return colors[light];
    }

    /**
     * Returns the intensity of a light.
     *
     * @param light The light index.
     * @return The intensity.
     */
    float getIntensity(int light)
    {
        return intensities[light];
    }

    /**
     * Returns the height of a light.
     *
     * @param light The light index.
     * @return The height in pixels above the frame plane, half its radius unless set.
     */
    float getHeight(int light)
    {
        return heights[light];
    }

    /**
     * Returns the size of the source of a light.
     *
     * @param light The light index.
     * @return The half length in pixels, {@code 0} unless set.
     */
    float getSize(int light)
    {
        return sizes[light];
    }

    /**
     * Tells whether the occluders stop a light.
     *
     * @param light The light index.
     * @return {@code true} unless set otherwise.
     */
    boolean isShadowed(int light)
    {
        return shadowed[light];
    }
}
