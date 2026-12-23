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
 * A layer of a level (ADR-0380, level-format.md, "Level and layers"): a tile layer ({@link TileLayer}) or an object
 * layer ({@link ObjectLayer}), named, in the drawing order of the level from the bottom.
 *
 * <p>
 * Immutable, like its two kinds: any thread may read it.
 * </p>
 *
 * @since 11.0.0
 */
public sealed interface LevelLayer permits TileLayer, ObjectLayer
{
    /**
     * Returns the name of the layer, unique in its level: the name a game finds it by, to draw its characters between
     * two layers.
     *
     * @return The name (never {@code null} or empty).
     */
    String name();
}
