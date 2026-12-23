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
 * The option of the fog (real-time-strategy.md, "Fog"; ADR-0272 point 4): the whole map seen, the unexplored cells
 * black, or also a veil over the explored cells no unit sees now, under which no unit of another side is shown;
 * {@link #FULL} by default.
 *
 * @since 11.0.0
 */
public enum Fog
{
    /** The whole map is seen. */
    OFF("fog.off"),
    /** The cells no unit of the side has seen are black; once seen, everything there is shown. */
    EXPLORED("fog.explored"),
    /** As {@link #EXPLORED}, with a veil over the explored cells no unit sees now. */
    FULL("fog.full");

    /** The values, in order. */
    private static final Fog[] VALUES = values();

    /** The key of the text of the value. */
    private final String key;

    /**
     * Creates a value.
     *
     * @param key The key of its text.
     */
    Fog(String key)
    {
        this.key = key;
    }

    /**
     * Returns the key of the text of the value.
     *
     * @return The key.
     */
    public String getKey()
    {
        return key;
    }

    /**
     * Returns the value a step away, round.
     *
     * @param step The step, {@code -1} or {@code 1}.
     * @return The value.
     */
    public Fog next(int step)
    {
        return VALUES[Math.floorMod(ordinal() + step, VALUES.length)];
    }
}
