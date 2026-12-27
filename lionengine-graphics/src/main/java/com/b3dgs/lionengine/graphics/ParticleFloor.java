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
 * The floor is met from above only. In an update, the emitter asks it for each particle that goes down, in this order:
 * </p>
 *
 * <ol>
 * <li>where the step of the particle ends, between the height it leaves and the one it goes to: a floor there is
 * met;</li>
 * <li>if there is none and the particle moved sideways, where the step starts, between the same heights;</li>
 * <li>if there is one, where the step ends again, from the height the particle leaves up to its sideways move above it:
 * with a floor there, the floor rose over the particle, which meets the one of the second call.</li>
 * </ol>
 *
 * <p>
 * So a floor answers for any place and any two heights, without a memory of its last call. It is called on the thread
 * that updates the emitter, and allocates nothing if no update is to allocate. A height outside those asked is no
 * floor.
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
     * Returns the height of the first floor met from above between two heights of a place.
     *
     * @param x The horizontal place, in meters: where the particle ends its step, or where it starts it.
     * @param fromY The highest height, in meters, Y up: the one the particle leaves, or its sideways move above it in
     *            the third call.
     * @param toY The lowest height, in meters, under {@code fromY}: the one the particle goes to, or the one it leaves
     *            in the third call.
     * @return The height of the highest floor in {@code [toY, fromY]}, in meters; {@link ParticleEmitter#NO_GROUND} for
     *         none.
     */
    double cross(double x, double fromY, double toY);
}
