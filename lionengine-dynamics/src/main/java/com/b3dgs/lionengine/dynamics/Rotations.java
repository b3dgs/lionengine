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
package com.b3dgs.lionengine.dynamics;

import java.util.Arrays;

import com.b3dgs.lionengine.Angles;

/**
 * The cosine and the sine of the angle of each body of a step, by {@link Angles}, with the same bits on every platform
 * (REQ-DET-003, ADR-0476).
 *
 * <p>
 * The solver reads them for each point of each iteration while few bodies turn between two reads, so they are kept with
 * the angle they were computed for and computed again only for another one ({@link #turn(int, double)}). The arrays
 * grow with those of {@link Bodies}. Runtime thread only.
 * </p>
 */
final class Rotations
{
    /** The cosines, by body index, valid after {@link #turn(int, double)}. */
    double[] cos;
    /** The sines, by body index, valid after {@link #turn(int, double)}. */
    double[] sin;
    /** The angle of each cosine and sine, in radians, not a number before the first one. */
    private double[] turned;

    /**
     * Creates the arrays.
     *
     * @param capacity The number of bodies.
     */
    Rotations(int capacity)
    {
        super();
        allocate(capacity);
    }

    /**
     * Allocates the arrays, forgetting their values.
     *
     * @param capacity The number of bodies.
     */
    void allocate(int capacity)
    {
        cos = new double[capacity];
        sin = new double[capacity];
        turned = new double[capacity];
        Arrays.fill(turned, Double.NaN);
    }

    /**
     * Computes the cosine and the sine of a body, unless they are already those of its angle.
     *
     * @param body The body index.
     * @param radians The angle, in radians.
     */
    void turn(int body, double radians)
    {
        if (Double.compare(turned[body], radians) != 0)
        {
            final double degrees = Radians.toDegrees(radians);
            cos[body] = Angles.cos(degrees);
            sin[body] = Angles.sin(degrees);
            turned[body] = radians;
        }
    }
}
