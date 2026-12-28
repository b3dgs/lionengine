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

/**
 * What a crop does once shot, the attribute {@code kind} of the catalog.
 *
 * @since 11.0.0
 */
public enum CropKind
{
    /** Bursts where it lands. */
    SHELL("shell"),
    /** Bursts where it lands into berries thrown up and apart. */
    CLUSTER("cluster"),
    /** Bounces on the ground and bursts at the end of its fuse. */
    BOUNCER("bouncer"),
    /** Bores the ground straight on, then bursts. */
    DRILL("drill"),
    /** Raises a heap of soil where it lands. */
    EARTH("earth"),
    /** Throws the cart itself. */
    LEAP("leap");

    /** The kinds, read once. */
    private static final CropKind[] VALUES = values();

    /**
     * Returns the kind of a name of the catalog.
     *
     * @param name The name.
     * @return The kind.
     * @throws IllegalArgumentException If no kind has this name.
     */
    static CropKind of(String name)
    {
        CropKind found = null;
        for (final CropKind kind : VALUES)
        {
            if (kind.id.equals(name))
            {
                found = kind;
            }
        }
        if (found == null)
        {
            throw new IllegalArgumentException("Unknown kind of crop: " + name);
        }
        return found;
    }

    /** The name in the catalog. */
    private final String id;

    /**
     * Creates the kind.
     *
     * @param id The name in the catalog.
     */
    CropKind(String id)
    {
        this.id = id;
    }
}
