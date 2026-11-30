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

/**
 * Argument checks and interpolation shared by the classes of the camera (REQ-CAM-008, ADR-0091). Package-private; it
 * keeps {@link Camera} under the method limit of Sonar (S1448, ADR-0094).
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
     * Checks a frame size.
     *
     * @param width The width, in pixels.
     * @param height The height, in pixels.
     * @throws IllegalArgumentException If a value is below {@code 1}.
     */
    static void checkFrameSize(int width, int height)
    {
        if (width < 1 || height < 1)
        {
            throw new IllegalArgumentException("Frame size not positive: " + width + SEPARATOR + height);
        }
    }

    /**
     * Checks a view width.
     *
     * @param width The width, in meters.
     * @throws IllegalArgumentException If the width is not positive and finite.
     */
    static void checkViewWidth(double width)
    {
        if (!isPositive(width))
        {
            throw new IllegalArgumentException("View width not positive and finite: " + width);
        }
    }

    /**
     * Checks a presentation factor.
     *
     * @param alpha The factor.
     * @throws IllegalArgumentException If the factor is outside [0, 1].
     */
    static void checkAlpha(double alpha)
    {
        if (!(alpha >= 0.0 && alpha <= 1.0))
        {
            throw new IllegalArgumentException("Alpha outside [0, 1]: " + alpha);
        }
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
     * Interpolates between the step start and the current value.
     *
     * @param previous The value at the step start.
     * @param current The current value.
     * @param alpha The presentation factor, in [0, 1].
     * @return The interpolated value.
     */
    static double interpolate(double previous, double current, double alpha)
    {
        return previous + (current - previous) * alpha;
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
