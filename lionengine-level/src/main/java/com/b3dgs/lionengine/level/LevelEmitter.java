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

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * A particle emitter of a level (ADR-0380, level-format.md, "Shapes, places, properties and references"): the key of a
 * particle file ({@code lionengine.particles}) and the position of the emitter; the game loads the file with the loader
 * it uses.
 *
 * <p>
 * Units: meters from the origin of the level, the bottom-left corner of its cell {@code (0, 0)}, Y up. Immutable: any
 * thread may read it.
 * </p>
 *
 * @param file The key of the particle file.
 * @param x The horizontal position, in meters from the left of the level.
 * @param y The vertical position, in meters from the bottom of the level, Y up.
 * @since 11.0.0
 */
public record LevelEmitter(ResourceKey file, double x, double y)
{
    /**
     * Creates an emitter.
     *
     * @param file The key of the particle file (never {@code null}).
     * @param x The horizontal position, in meters from the left of the level.
     * @param y The vertical position, in meters from the bottom of the level, Y up.
     * @throws IllegalArgumentException If the file is {@code null}, or a position is not finite.
     */
    public LevelEmitter
    {
        Checks.notNull(file, "File");
        Checks.finite(x, "X");
        Checks.finite(y, "Y");
    }
}
