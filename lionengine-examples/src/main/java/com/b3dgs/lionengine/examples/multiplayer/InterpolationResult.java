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
package com.b3dgs.lionengine.examples.multiplayer;

/**
 * Outcome of an {@link InterpolationExample} run.
 *
 * @param delay The interpolation delay of the first guest, in seconds: the default.
 * @param lag The ticks between the newest snapshot the first guest applied and its presentation tick, while the ball
 *            moved.
 * @param smoothLargest The largest move of the interpolated proxy between two steps, in meters.
 * @param smoothSteady The steps, of 240, at which the interpolated proxy moved by the distance of one tick.
 * @param rawLargest The largest move of the proxy shown without delay between two steps, in meters.
 * @param rawSteady The steps, of 240, at which the proxy shown without delay moved by the distance of one tick.
 * @param held {@code true} if, once the ball stopped, both proxies held exactly its position.
 * @since 11.0.0
 */
public record InterpolationResult(double delay,
                                  double lag,
                                  double smoothLargest,
                                  int smoothSteady,
                                  double rawLargest,
                                  int rawSteady,
                                  boolean held)
{
    // Plain value.
}
