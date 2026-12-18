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

import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * What a {@link LevelPreload} reads: the level file and the rules to read it with, as
 * {@link LevelReader#load(Resources, ResourceKey, Schema, ValuesCheck)} takes them (REQ-SCENE-009).
 *
 * @param resources The resources of the level file, its tileset files and their images (never {@code null}).
 * @param key The resource key of the level file (never {@code null}).
 * @param properties The schema of the level properties of the game, {@code null} for none.
 * @param check The check of the values of the objects, {@code null} to keep the values as they are; it is called on a
 *            loading worker.
 * @since 11.0.0
 */
public record LevelRequest(Resources resources, ResourceKey key, Schema properties, ValuesCheck check)
{
    /**
     * Creates a request.
     *
     * @param resources The resources of the level file, its tileset files and their images.
     * @param key The resource key of the level file.
     * @param properties The schema of the level properties of the game, {@code null} for none.
     * @param check The check of the values of the objects, {@code null} for none.
     * @throws IllegalArgumentException If {@code resources} or {@code key} is {@code null}.
     */
    public LevelRequest
    {
        LevelChecks.checkNotNull(resources, "Resources");
        LevelChecks.checkNotNull(key, "Key");
    }
}
