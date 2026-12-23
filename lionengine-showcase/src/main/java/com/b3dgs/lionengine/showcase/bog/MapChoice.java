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
package com.b3dgs.lionengine.showcase.bog;

/**
 * The maps a match is played on (real-time-strategy.md, "Maps"): the two drawn by the asset script, or a random one
 * made from a seed.
 *
 * @since 11.0.0
 */
public enum MapChoice
{
    /** Mire Crossing. */
    CROSSING("map.crossing"),
    /** Twin Barrows. */
    BARROWS("map.barrows"),
    /** A random map. */
    RANDOM("map.random");

    /** The choices, in order. */
    private static final MapChoice[] VALUES = values();

    /** Key of the text of its name. */
    private final String key;

    /**
     * Creates a choice.
     *
     * @param key The key of the text of its name.
     */
    MapChoice(String key)
    {
        this.key = key;
    }

    /**
     * Returns the key of the text of its name.
     *
     * @return The key, such as {@code map.crossing}.
     */
    public String getKey()
    {
        return key;
    }

    /**
     * Returns the next choice, cyclically.
     *
     * @param step The direction, {@code -1} or {@code 1}.
     * @return The choice.
     */
    public MapChoice next(int step)
    {
        return VALUES[Math.floorMod(ordinal() + step, VALUES.length)];
    }
}
