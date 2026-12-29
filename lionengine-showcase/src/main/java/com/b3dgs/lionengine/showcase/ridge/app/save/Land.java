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
package com.b3dgs.lionengine.showcase.ridge.app.save;

import com.b3dgs.lionengine.showcase.ridge.Landscape;

/**
 * The landscape asked for in the menu.
 *
 * @since 11.0.0
 */
public enum Land
{
    /** The fields of the day. */
    FIELDS,
    /** The isles of the evening. */
    ISLES,
    /** The bluffs of the night. */
    BLUFFS,
    /** Another one at each match, from its seed. */
    RANDOM;

    /** The landscapes. */
    private static final Landscape[] LANDSCAPES = Landscape.values();

    /**
     * Returns the landscape of a match.
     *
     * @param seed The seed of the match.
     * @return The landscape.
     */
    public Landscape getLandscape(long seed)
    {
        return this == RANDOM ? LANDSCAPES[(int) Math.floorMod(seed, (long) LANDSCAPES.length)] : LANDSCAPES[ordinal()];
    }
}
