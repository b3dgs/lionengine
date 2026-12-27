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

import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * Draws the particles of a {@link ParticleEmitter} in the way of a game, instead of their image: whole pixels, streaks
 * chosen by velocity, entries of an index map
 * ({@link ParticleEmitter#render(CommandBuffer, double, double, double, double, ParticlePainter)}).
 *
 * <p>
 * Called on the thread that renders the emitter; it changes nothing in the emitter, and allocates nothing if no frame
 * is to allocate.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface ParticlePainter
{
    /**
     * Draws one particle, which is not hidden.
     *
     * @param commands The command buffer of the frame.
     * @param emitter The emitter, whose values by index ({@link ParticleEmitter#getParticles()}) give the velocity, the
     *            size, the share of the life and the way of the particle.
     * @param index The index of the particle, the oldest first, in {@code [0, emitter.getCount())}.
     * @param screenX The horizontal position of its center in the logical frame, in pixels, interpolated.
     * @param screenY The vertical position of its center in the logical frame, in pixels from the top, interpolated.
     */
    void paint(CommandBuffer commands, ParticleEmitter emitter, int index, double screenX, double screenY);
}
