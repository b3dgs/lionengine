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
import com.b3dgs.lionengine.graphics.ParticleDefinition;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * A part of a particle effect: one emitter, with its particles, its pool, its timing and its place around the place of
 * the effect (REQ-PART-015).
 *
 * <p>
 * Units: meters, Y up. Immutable: any thread may read it.
 * </p>
 *
 * @param particles The definition of the particles.
 * @param sheet The id of the sheet of their images, {@code null} for squares of their color.
 * @param capacity The most particles of this part alive at once, over every play of the effect, positive.
 * @param timing When the particles are thrown.
 * @param x The horizontal place of the emitter from the place of the effect, in meters, finite.
 * @param y The vertical place of the emitter from the place of the effect, in meters, Y up, finite.
 * @param layer The render layer of the particles, added to the layer of the effect.
 * @since 11.0.0
 */
public record ParticleEffectPart(ParticleDefinition particles,
                                 ResourceKey sheet,
                                 int capacity,
                                 ParticleEffectTiming timing,
                                 double x,
                                 double y,
                                 int layer)
{
    /**
     * Creates a part.
     *
     * @param particles The definition of the particles (never {@code null}).
     * @param sheet The id of the sheet of their images, {@code null} for squares of their color.
     * @param capacity The most particles of this part alive at once, over every play of the effect, positive.
     * @param timing When the particles are thrown (never {@code null}).
     * @param x The horizontal place of the emitter from the place of the effect, in meters, finite.
     * @param y The vertical place of the emitter from the place of the effect, in meters, Y up, finite.
     * @param layer The render layer of the particles, added to the layer of the effect.
     * @throws IllegalArgumentException If the particles or the timing is {@code null}, the capacity is not positive, or
     *             a place is not finite.
     */
    public ParticleEffectPart
    {
        Checks.notNull(particles, "Particles");
        Checks.positive(capacity, "Capacity");
        Checks.notNull(timing, "Timing");
        Checks.finite(x, y, "Offset");
    }
}
