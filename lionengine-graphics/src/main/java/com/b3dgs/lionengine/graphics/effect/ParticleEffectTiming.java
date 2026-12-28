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
package com.b3dgs.lionengine.graphics.effect;

import com.b3dgs.lionengine.Checks;

/**
 * When a part of an effect throws its particles, from the start of the effect: a burst once the delay has passed, then
 * the rate of its particle definition for a duration (REQ-PART-015).
 *
 * <p>
 * Immutable: any thread may read it.
 * </p>
 *
 * @param burst The number of particles thrown at once at the end of the delay, at least {@code 0}.
 * @param delay The seconds before the first particles, finite and at least {@code 0}.
 * @param duration The seconds the rate of the definition is emitted for, at least {@code 0}, {@link #ENDLESS} until
 *            the effect is stopped.
 * @since 11.0.0
 */
public record ParticleEffectTiming(int burst, double delay, double duration)
{
    /** Duration of a part that emits until its effect is stopped. */
    public static final double ENDLESS = Double.POSITIVE_INFINITY;

    /**
     * Creates a timing.
     *
     * @param burst The number of particles thrown at once at the end of the delay, at least {@code 0}.
     * @param delay The seconds before the first particles, finite and at least {@code 0}.
     * @param duration The seconds the rate of the definition is emitted for, at least {@code 0}, {@link #ENDLESS} until
     *            the effect is stopped.
     * @throws IllegalArgumentException If a value is out of its range, or both the burst and the duration are
     *             {@code 0}: nothing would ever be thrown.
     */
    public ParticleEffectTiming
    {
        Checks.notNegative(burst, "Burst");
        Checks.notNegative(delay, "Delay");
        if (Double.compare(duration, ENDLESS) != 0)
        {
            Checks.notNegative(duration, "Duration");
        }
        if (burst == 0 && duration <= 0.0)
        {
            throw new IllegalArgumentException("Part without burst nor duration");
        }
    }

    /**
     * Returns the seconds from the start of the effect to the last particles of the part.
     *
     * @return The end, {@link #ENDLESS} for a part that emits until its effect is stopped.
     */
    public double getEnd()
    {
        return delay + duration;
    }
}
