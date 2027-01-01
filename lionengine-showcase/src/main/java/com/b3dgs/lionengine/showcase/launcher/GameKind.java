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
package com.b3dgs.lionengine.showcase.launcher;

import java.util.Locale;

/**
 * The kind of a game, which the launcher writes under its title. A new kind needs its text {@code kind.<constant>} in
 * the six strings files of the launcher.
 *
 * @since 11.0.0
 */
public enum GameKind
{
    /** A platform game. */
    PLATFORM,
    /** A fighting game. */
    FIGHTING,
    /** A turn-based artillery game. */
    ARTILLERY,
    /** An action and role-playing game. */
    HACK_AND_SLASH,
    /** A racing game. */
    RACING,
    /** A side-scrolling shooter. */
    SHOOTER,
    /** A real-time strategy game. */
    STRATEGY,
    /** A chase in a maze. */
    MAZE,
    /** An arcade game. */
    ARCADE,
    /** A technical demo, without a goal. */
    DEMO;

    /** The key of the name in the strings files of the launcher. */
    private final String key = "kind." + name().toLowerCase(Locale.ROOT);

    /**
     * Returns the key of the name of the kind in the strings files of the launcher.
     *
     * @return The key.
     */
    public String getKey()
    {
        return key;
    }
}
