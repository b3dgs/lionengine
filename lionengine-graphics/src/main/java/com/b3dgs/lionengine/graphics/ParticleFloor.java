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

/**
 * A floor of any shape under the particles of a {@link ParticleEmitter}, such as the tiles and the slopes of a level
 * ({@link ParticleEmitter#setFloor(ParticleFloor)}).
 *
 * <p>
 * The floor is met from above only: the emitter asks it once by update for each particle that goes down. It is called
 * on the thread that updates the emitter, and allocates nothing if no update is to allocate. A height outside the way
 * asked is no floor.
 * </p>
 *
 * <pre>
 * emitter.setFloor((x, fromY, toY) -&gt;
 * {
 *     final double height = terrain.getHeight(x);
 *     return height &lt;= fromY &amp;&amp; height &gt;= toY ? height : ParticleEmitter.NO_GROUND;
 * });
 * </pre>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface ParticleFloor
{
    /**
     * Returns the height of the first floor a particle meets when it goes down.
     *
     * @param x The horizontal position of the particle at the end of the step, in meters.
     * @param fromY The height it leaves, in meters, Y up.
     * @param toY The height it goes to, in meters, under {@code fromY}.
     * @return The height of the highest floor in {@code [toY, fromY]}, in meters; {@link ParticleEmitter#NO_GROUND} for
     *         none.
     */
    double cross(double x, double fromY, double toY);
}
