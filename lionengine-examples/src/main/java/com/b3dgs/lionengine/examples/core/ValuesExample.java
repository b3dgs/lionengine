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
package com.b3dgs.lionengine.examples.core;

import com.b3dgs.lionengine.Values;
import com.b3dgs.lionengine.graphics.Argb;

/**
 * A life gauge that empties smoothly and turns red, under a cloud that goes round the sky, in the update steps of a
 * game ({@link Values}, {@link Argb#mix(int, int, double)}).
 *
 * <p>
 * Each update step moves the gauge shown toward the life of the hero by a step at most
 * ({@link Values#approach(double, double, double)}): it stops on it exactly, so the game compares the two to know that
 * nothing moves any more. It also moves the cloud, brought back into the width of the sky
 * ({@link Values#wrap(double, double)}). A frame drawn between two steps shows the gauge at its part of the way
 * ({@link Values#lerp(double, double, double)}), in a color mixed from the two of the gauge. Headless.
 * </p>
 *
 * @since 11.0.0
 */
public final class ValuesExample
{
    /** The constant step, in seconds. */
    public static final double STEP_SECONDS = 1.0 / 60.0;
    /** Width of the sky, in pixels. */
    public static final double SKY = 320.0;
    /** Color of the full gauge. */
    public static final int FULL = 0x20C040;
    /** Color of the empty gauge. */
    public static final int EMPTY = 0xE02020;
    /** Speed of the gauge, in gauges per second. */
    private static final double GAUGE_SPEED = 0.6;
    /** Speed of the cloud, in pixels per second, to the left. */
    private static final double CLOUD_SPEED = -30.0;

    /** Life of the hero, in {@code [0, 1]}. */
    private double life = 1.0;
    /** Gauge shown at the last step. */
    private double shown = 1.0;
    /** Gauge shown at the step before. */
    private double previous = 1.0;
    /** Position of the cloud, in pixels. */
    private double cloud;

    /**
     * Creates the example, the gauge full and the cloud at the left of the sky.
     */
    public ValuesExample()
    {
        super();
    }

    /**
     * Sets the life of the hero, which the gauge then follows.
     *
     * @param value The life, in {@code [0, 1]}.
     */
    public void setLife(double value)
    {
        life = value;
    }

    /**
     * Advances the gauge and the cloud by one step.
     */
    public void update()
    {
        previous = shown;
        shown = Values.approach(shown, life, GAUGE_SPEED * STEP_SECONDS);
        cloud = Values.wrap(cloud + CLOUD_SPEED * STEP_SECONDS, SKY);
    }

    /**
     * Returns the gauge to draw between the last two steps.
     *
     * @param alpha The part of a step elapsed since the last one, given by the loop.
     * @return The gauge, in {@code [0, 1]}.
     */
    public double getGauge(double alpha)
    {
        return Values.lerp(previous, shown, alpha);
    }

    /**
     * Returns the color of the gauge to draw between the last two steps.
     *
     * @param alpha The part of a step elapsed since the last one, given by the loop.
     * @return The opaque color, packed {@code 0xAARRGGBB}.
     */
    public int getColor(double alpha)
    {
        return Argb.OPAQUE | Argb.mix(EMPTY, FULL, getGauge(alpha));
    }

    /**
     * Returns the position of the cloud.
     *
     * @return The position, in pixels, from {@code 0} to {@link #SKY} excluded.
     */
    public double getCloud()
    {
        return cloud;
    }
}
