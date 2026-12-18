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
package com.b3dgs.lionengine.level;

/**
 * An area of an object layer of a level: a rectangle by its bottom-left corner and its size, for the checkpoints and
 * the exits (REQ-EDIT-014, ADR-0428).
 *
 * <p>
 * Units: meters from the origin of the level, the bottom-left corner of its cell {@code (0, 0)}, Y up, as the shapes
 * ({@link LevelShape}); in a level file {@code [x, y, width, height]}. Immutable: any thread may read it.
 * </p>
 *
 * @param x The left side, in meters.
 * @param y The bottom side, in meters.
 * @param width The width, in meters, positive.
 * @param height The height, in meters, positive.
 * @since 11.0.0
 */
public record LevelArea(double x, double y, double width, double height)
{
    /**
     * Creates an area.
     *
     * @param x The left side, in meters, finite.
     * @param y The bottom side, in meters, finite.
     * @param width The width, in meters, positive and finite.
     * @param height The height, in meters, positive and finite.
     * @throws IllegalArgumentException If a value is not finite, or the size is not positive.
     */
    public LevelArea
    {
        LevelChecks.checkFinite(x, "X");
        LevelChecks.checkFinite(y, "Y");
        LevelChecks.checkFinite(width, "Width");
        LevelChecks.checkFinite(height, "Height");
        if (width <= 0.0 || height <= 0.0)
        {
            throw new IllegalArgumentException("Size of an area not positive: " + width + " x " + height);
        }
    }
}
