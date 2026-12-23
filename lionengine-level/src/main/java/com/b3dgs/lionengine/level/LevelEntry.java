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

/**
 * An entry of a level: where a character starts, or arrives from an exit of another level or of the same one
 * (REQ-EDIT-014, ADR-0428).
 *
 * <p>
 * Its name is unique among the entries of its level, of {@code 1} to {@value #MAX_NAME_LENGTH} characters: an exit
 * names it with the key of its level. Units: meters from the origin of the level, Y up. Immutable: any thread may read
 * it.
 * </p>
 *
 * @param name The name of the entry, unique in its level.
 * @param x The horizontal position of the point, in meters.
 * @param y The vertical position of the point, in meters, Y up.
 * @since 11.0.0
 */
public record LevelEntry(String name, double x, double y)
{
    /** The longest name of an entry, in characters. */
    public static final int MAX_NAME_LENGTH = 64;

    /**
     * Creates an entry.
     *
     * @param name The name of the entry, of {@code 1} to {@value #MAX_NAME_LENGTH} characters.
     * @param x The horizontal position of the point, in meters, finite.
     * @param y The vertical position of the point, in meters, finite.
     * @throws IllegalArgumentException If the name is {@code null}, empty or too long, or a coordinate is not finite.
     */
    public LevelEntry
    {
        checkEntryName(name, "Name");
        Checks.finite(x, "X");
        Checks.finite(y, "Y");
    }

    /**
     * Checks the name of an entry.
     *
     * @param name The name.
     * @param what What the name names, for the error.
     * @return The name.
     * @throws IllegalArgumentException If the name is {@code null}, empty or longer than {@value #MAX_NAME_LENGTH}
     *             characters.
     */
    static String checkEntryName(String name, String what)
    {
        LevelChecks.checkName(name, what);
        if (name.length() > MAX_NAME_LENGTH)
        {
            throw new IllegalArgumentException(what + " longer than " + MAX_NAME_LENGTH + " characters: " + name);
        }
        return name;
    }
}
