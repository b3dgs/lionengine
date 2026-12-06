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
package com.b3dgs.lionengine.graphics;

import com.b3dgs.lionengine.RandomSource;

/**
 * A range of values of a particle definition, from which each new particle draws its own value (REQ-PART-002,
 * ADR-0209).
 *
 * <p>
 * A value is drawn as {@code min + (max - min) * u}, with {@code u} the next {@code double} of the random source of the
 * emitter, in {@code [0, 1)}: one number is drawn even when the range holds one value, so that the sequence of a seed
 * depends on the definition only through the order of its draws. Immutable; drawing allocates nothing.
 * </p>
 *
 * @param min The smallest value, finite.
 * @param max The largest value, finite, at least {@code min}.
 * @since 11.0.0
 */
public record ParticleRange(double min, double max)
{
    /**
     * Creates a range.
     *
     * @param min The smallest value, finite.
     * @param max The largest value, finite, at least {@code min}.
     * @throws IllegalArgumentException If a value is not finite or {@code max} is below {@code min}.
     */
    public ParticleRange
    {
        if (!Double.isFinite(min) || !Double.isFinite(max) || max < min)
        {
            throw new IllegalArgumentException("Range not finite and in order: " + min + ", " + max);
        }
    }

    /**
     * Creates the range of one value.
     *
     * @param value The value, finite.
     * @return The range from {@code value} to {@code value}.
     * @throws IllegalArgumentException If the value is not finite.
     */
    public static ParticleRange of(double value)
    {
        return new ParticleRange(value, value);
    }

    /**
     * Draws a value of the range.
     *
     * @param random The random source (never {@code null}); one {@code double} is drawn from it.
     * @return The value, in {@code [min, max]}.
     * @throws IllegalArgumentException If the random source is {@code null}.
     */
    public double draw(RandomSource random)
    {
        if (random == null)
        {
            throw new IllegalArgumentException("Random source is null");
        }
        return min + (max - min) * random.nextDouble();
    }
}
