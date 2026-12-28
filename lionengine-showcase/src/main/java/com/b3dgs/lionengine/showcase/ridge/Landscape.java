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
package com.b3dgs.lionengine.showcase.ridge;

import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The landscapes, each with its tileset and its way of drawing a ground from a seed ({@link Relief}).
 *
 * @since 11.0.0
 */
public enum Landscape
{
    /** Rolling hills, at midday. */
    FIELDS("tiles/fields.json"),
    /** Three islands, the valleys between them under the water, in the evening. */
    ISLES("tiles/isles.json"),
    /** Two plateaus over a deep valley with spires of rock, by night. */
    BLUFFS("tiles/bluffs.json");

    /** Number of landscapes. */
    public static final int COUNT = 3;

    /** The key of the tileset file. */
    private final ResourceKey tileset;

    /**
     * Creates the landscape.
     *
     * @param tileset The key of its tileset file.
     */
    Landscape(String tileset)
    {
        this.tileset = new ResourceKey(tileset);
    }

    /**
     * Returns the key of the tileset file.
     *
     * @return The key.
     */
    public ResourceKey getTileset()
    {
        return tileset;
    }
}
