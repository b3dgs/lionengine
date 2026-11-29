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
 * The curve of an animated zoom: the fraction of the zoom change reached at a fraction of the duration (REQ-CAM-002,
 * ADR-0029, ADR-0034, ADR-0093).
 *
 * <p>
 * Each curve maps {@code 0} to {@code 0} and {@code 1} to {@code 1}, never decreases and stays in [0, 1], so an
 * animation between two zooms of the range never leaves the range. {@link #SMOOTHSTEP} is the default of
 * {@link Camera#zoomTo(double, double)}.
 * </p>
 *
 * @since 11.0.0
 */
public enum ZoomCurve
{
    /** Constant speed: {@code t}. */
    LINEAR
    {
        @Override
        double shape(double t)
        {
            return t;
        }
    },
    /** Slow start and slow end, the default: {@code t * t * (3 - 2 * t)}. */
    SMOOTHSTEP
    {
        @Override
        double shape(double t)
        {
            return t * t * (1.0 + 2.0 * (1.0 - t));
        }
    },
    /** Slow start, quadratic: {@code t * t}. */
    EASE_IN
    {
        @Override
        double shape(double t)
        {
            return t * t;
        }
    },
    /** Slow end, quadratic: {@code t * (2 - t)}, that is {@code 1 - (1 - t) * (1 - t)}. */
    EASE_OUT
    {
        @Override
        double shape(double t)
        {
            return t * (2.0 - t);
        }
    };

    /**
     * Returns the fraction of the zoom change reached at a fraction of the duration. Allocates nothing.
     *
     * @param t The fraction of the duration, in [0, 1].
     * @return The fraction of the zoom change, in [0, 1]: {@code 0} at {@code t = 0}, {@code 1} at {@code t = 1}.
     * @throws IllegalArgumentException If {@code t} is outside [0, 1] or {@code NaN}.
     */
    public double apply(double t)
    {
        if (!(t >= 0.0 && t <= 1.0))
        {
            throw new IllegalArgumentException("Curve fraction outside [0, 1]: " + t);
        }
        return shape(t);
    }

    /**
     * Returns the fraction of the zoom change reached at a fraction of the duration, without check.
     *
     * @param t The fraction of the duration, in [0, 1].
     * @return The fraction of the zoom change, in [0, 1].
     */
    abstract double shape(double t);
}
