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
package com.b3dgs.lionengine.camera;

import com.b3dgs.lionengine.Values;

/**
 * Checks, interpolation and smoothing shared by the classes of the camera (REQ-CAM-005, REQ-CAM-008, REQ-CAM-011,
 * ADR-0029, ADR-0091, ADR-0502).
 * Package-private.
 */
final class CameraMath
{
    /** Separator of two values in a message. */
    static final String SEPARATOR = ", ";

    /**
     * Private constructor.
     */
    private CameraMath()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Tells whether a value is positive and finite.
     *
     * @param value The value.
     * @return {@code true} if it is positive and finite.
     */
    static boolean isPositive(double value)
    {
        return value > 0.0 && Double.isFinite(value);
    }

    /**
     * Checks a zoom range.
     *
     * @param lowest The lowest zoom.
     * @param highest The highest zoom.
     * @param name The name of the range in the message, with a capital first letter.
     * @throws IllegalArgumentException If a bound is not positive and finite, or {@code lowest} is above
     *             {@code highest}.
     */
    static void checkRange(double lowest, double highest, String name)
    {
        if (!isPositive(lowest) || !isPositive(highest) || lowest > highest)
        {
            throw new IllegalArgumentException(name
                                               + " not positive, finite and ordered: "
                                               + lowest
                                               + SEPARATOR
                                               + highest);
        }
    }

    /**
     * Moves a value towards the desired one by one step of exponential smoothing: by {@code (desired - current) * (1 -
     * exp(-stepSeconds / timeConstant))}, or onto it when the time constant is {@code 0}.
     *
     * @param current The current value.
     * @param desired The desired value.
     * @param timeConstant The time constant, in seconds, zero or positive and finite.
     * @param stepSeconds The duration of the step, in seconds, positive and finite.
     * @return The value after the step.
     */
    static double approach(double current, double desired, double timeConstant, double stepSeconds)
    {
        final double next;
        if (Double.compare(timeConstant, 0.0) == 0)
        {
            next = desired;
        }
        else
        {
            next = current + (desired - current) * -StrictMath.expm1(-stepSeconds / timeConstant);
        }
        return next;
    }

    /**
     * Interpolates between the step start and the current value.
     *
     * @param previous The value at the step start.
     * @param current The current value.
     * @param alpha The presentation factor, in [0, 1].
     * @return The interpolated value.
     */
    static double interpolate(double previous, double current, double alpha)
    {
        return Values.lerp(previous, current, alpha);
    }

    /**
     * Returns a coordinate of the center of a frame. With the same zoom at the step start and now, it is
     * {@code previous + (current - previous) * alpha}; otherwise the zoom-weighted interpolation
     * {@code lerp(previous * previousZoom, current * zoom) / lerp(previousZoom, zoom)}, which moves every world point
     * linearly on the screen between the two steps, so that a zoom anchor keeps its pixel in every frame (ADR-0093).
     *
     * @param previous The coordinate at the step start, in meters.
     * @param current The current coordinate, in meters.
     * @param previousZoom The zoom at the step start.
     * @param zoom The current zoom.
     * @param alpha The presentation factor, in [0, 1].
     * @return The coordinate of the frame, in meters.
     */
    static double frameCenter(double previous, double current, double previousZoom, double zoom, double alpha)
    {
        final double center;
        if (Double.compare(previousZoom, zoom) == 0)
        {
            center = interpolate(previous, current, alpha);
        }
        else
        {
            center = interpolate(previous * previousZoom, current * zoom, alpha)
                     / interpolate(previousZoom, zoom, alpha);
        }
        return center;
    }
}
