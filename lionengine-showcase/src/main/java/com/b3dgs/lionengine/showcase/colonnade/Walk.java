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
package com.b3dgs.lionengine.showcase.colonnade;

/**
 * The walker of the demo, the camera of its projection: it goes forward by itself, sways gently from side to side
 * and bobs at each stride, so that the picture shows its depth with no key held (ADR-0304).
 *
 * <p>
 * Units: meters and seconds. X grows to the right, Y up from the floor, Z away from the viewer; the walker only goes
 * toward larger depths. Each step keeps the place at its start, and a frame is drawn between the two
 * ({@link #getX(double)}, {@link #getY(double)}, {@link #getZ(double)}).
 * </p>
 */
final class Walk
{
    /** Speed at the start, in meters per second. */
    static final double START_SPEED = 5.0;
    /** Largest speed, in meters per second; the smallest is {@code 0}, the walker standing still. */
    static final double MAX_SPEED = 16.0;
    /** Height of the eyes above the floor, in meters. */
    static final double HEIGHT = 1.7;
    /** Farthest the keys move the walker from the axis of the walk, in meters. */
    static final double MAX_STEER = 2.0;
    /** Reach of the sway on each side, in meters. */
    static final double SWAY = 0.48;
    /** Reach of the bob above and below the height of the eyes, in meters. */
    static final double BOB = 0.04;

    /** Change of the speed while a key is held, in meters per second squared. */
    private static final double ACCELERATION = 6.0;
    /** Speed across the walk while a key is held, in meters per second. */
    private static final double STEER_SPEED = 3.0;
    /** Duration of a sway from one side to the other and back, in seconds. */
    private static final double SWAY_SECONDS = 14.0;
    /** Length of a stride, in meters: one bob. */
    private static final double STRIDE = 1.6;

    /** Speed, in meters per second. */
    private double speed = START_SPEED;
    /** Place the keys gave across the walk, in meters from the axis. */
    private double steer;
    /** Time walked, in seconds. */
    private double time;
    /** Horizontal position, in meters. */
    private double x;
    /** Height, in meters. */
    private double y = HEIGHT;
    /** Depth, in meters. */
    private double z;
    /** Horizontal position at the start of the last step. */
    private double previousX;
    /** Height at the start of the last step. */
    private double previousY = HEIGHT;
    /** Depth at the start of the last step. */
    private double previousZ;

    /**
     * Creates the walker at the start of the walk, on its axis.
     */
    Walk()
    {
        super();
    }

    /**
     * Returns a value inside its range.
     *
     * @param value The value.
     * @param min The smallest value.
     * @param max The largest value.
     * @return The value, or the limit it passed.
     */
    private static double within(double value, double min, double max)
    {
        // Not Math.clamp: it is above the Android minimum, where this source is compiled too.
        double result = value;
        if (value < min)
        {
            result = min;
        }
        else if (value > max)
        {
            result = max;
        }
        return result;
    }

    /**
     * Advances the walk by one step.
     *
     * @param steering The direction across the walk: {@code -1} to the left, {@code 1} to the right, {@code 0} to stay.
     * @param throttle The change of speed: {@code -1} slower, {@code 1} faster, {@code 0} to keep it.
     * @param stepSeconds The step, in seconds.
     */
    void update(double steering, double throttle, double stepSeconds)
    {
        previousX = x;
        previousY = y;
        previousZ = z;
        speed = within(speed + throttle * ACCELERATION * stepSeconds, 0.0, MAX_SPEED);
        steer = within(steer + steering * STEER_SPEED * stepSeconds, -MAX_STEER, MAX_STEER);
        time += stepSeconds;
        z += speed * stepSeconds;
        x = steer + SWAY * Wave.at(time / SWAY_SECONDS);
        y = HEIGHT + BOB * Wave.at(z / STRIDE);
    }

    /**
     * Returns the speed.
     *
     * @return The speed, in meters per second, from {@code 0} to {@link #MAX_SPEED}.
     */
    double getSpeed()
    {
        return speed;
    }

    /**
     * Returns the depth at the end of the last step.
     *
     * @return The depth, in meters.
     */
    double getZ()
    {
        return z;
    }

    /**
     * Returns the horizontal position for a frame.
     *
     * @param alpha The interpolation factor.
     * @return The position between the start and the end of the last step, in meters.
     */
    double getX(double alpha)
    {
        return previousX + (x - previousX) * alpha;
    }

    /**
     * Returns the height for a frame.
     *
     * @param alpha The interpolation factor.
     * @return The height between the start and the end of the last step, in meters.
     */
    double getY(double alpha)
    {
        return previousY + (y - previousY) * alpha;
    }

    /**
     * Returns the depth for a frame.
     *
     * @param alpha The interpolation factor.
     * @return The depth between the start and the end of the last step, in meters.
     */
    double getZ(double alpha)
    {
        return previousZ + (z - previousZ) * alpha;
    }
}
