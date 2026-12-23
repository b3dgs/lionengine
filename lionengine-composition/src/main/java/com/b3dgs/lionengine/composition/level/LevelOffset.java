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
package com.b3dgs.lionengine.composition.level;

/**
 * Where a level is placed in the world: the offset of its origin, in meters (REQ-SCENE-009, ADR-0443).
 *
 * @param x The horizontal offset, in meters, finite.
 * @param y The vertical offset, in meters, finite, Y up.
 * @since 11.0.0
 */
public record LevelOffset(double x, double y)
{
    /** The level at the origin of the world. */
    public static final LevelOffset ZERO = new LevelOffset(0.0, 0.0);

    /**
     * Creates an offset.
     *
     * @param x The horizontal offset, in meters, finite.
     * @param y The vertical offset, in meters, finite.
     * @throws IllegalArgumentException If a coordinate is not finite.
     */
    public LevelOffset
    {
        if (!Double.isFinite(x) || !Double.isFinite(y))
        {
            throw new IllegalArgumentException("Offset not finite: " + x + ", " + y);
        }
    }
}
