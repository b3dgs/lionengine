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
package com.b3dgs.lionengine.editor;

import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Where the editor asks a game to start a play (ADR-0446): a level, the resources it is read with, and a point of it.
 *
 * <p>
 * The point is the middle of the bottom edge of the cell under the pointer, where a character standing on the cell
 * below would have its feet: {@code x = (column + 0.5) * tileSize}, {@code y = row * tileSize}, in meters from the
 * bottom-left corner of the level, Y up. Immutable.
 * </p>
 *
 * @param level The key of the level file in the resources (never {@code null}).
 * @param resources The resources of the project, the level and the files it names read through them in their state in
 *            the editor (never {@code null}).
 * @param x The horizontal position, in meters from the left of the level, finite.
 * @param y The vertical position, in meters from the bottom of the level, Y up, finite.
 * @since 11.0.0
 */
public record PlayStart(ResourceKey level, Resources resources, double x, double y)
{
    /**
     * Creates a start.
     *
     * @param level The key of the level file (never {@code null}).
     * @param resources The resources of the project (never {@code null}).
     * @param x The horizontal position, in meters, finite.
     * @param y The vertical position, in meters, Y up, finite.
     * @throws IllegalArgumentException If the level or the resources are {@code null}, or a position is not finite.
     */
    public PlayStart
    {
        if (level == null || resources == null)
        {
            throw new IllegalArgumentException("Level and resources must not be null");
        }
        if (!Double.isFinite(x) || !Double.isFinite(y))
        {
            throw new IllegalArgumentException("Position not finite: " + x + ", " + y);
        }
    }
}
