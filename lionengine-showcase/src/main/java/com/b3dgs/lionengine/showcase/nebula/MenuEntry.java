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
package com.b3dgs.lionengine.showcase.nebula;

import java.util.Locale;

/**
 * The options of the menu, from top to bottom. The label of an option is the text of the key {@code option.} and its
 * name in small letters, such as {@code option.play}, in the language of the player (ADR-0204).
 */
enum MenuEntry
{
    /** Starts a flight. */
    PLAY,
    /** The shields of the moth. */
    SHIELDS,
    /** The screen mode. */
    DISPLAY,
    /** The resolution of the window or of the full screen. */
    RESOLUTION,
    /** The CRT filter, where the platform offers it. */
    CRT,
    /** The music volume. */
    MUSIC,
    /** The effects volume. */
    EFFECTS,
    /** The rumble, on or off. */
    RUMBLE,
    /** The language of the texts, shown by its own name. */
    LANGUAGE,
    /** Quits the game. */
    QUIT;

    /** The options with the CRT. */
    private static final MenuEntry[] ALL = values();
    /** The options of a platform without CRT. */
    private static final MenuEntry[] PLAIN =
    {
        PLAY, SHIELDS, DISPLAY, RESOLUTION, MUSIC, EFFECTS, RUMBLE, LANGUAGE, QUIT
    };
    /** Start of the key of the text of a label. */
    private static final String KEY_START = "option.";

    /** Key of the text of the label shown. */
    private final String key = KEY_START + name().toLowerCase(Locale.ROOT);

    /**
     * Returns the options of the menu.
     *
     * @param crt {@code true} if the platform offers the CRT.
     * @return The options, from top to bottom; shared, not to be changed.
     */
    static MenuEntry[] list(boolean crt)
    {
        return crt ? ALL : PLAIN;
    }

    /**
     * Returns the key of the text of the label.
     *
     * @return The key, such as {@code option.play}.
     */
    String getKey()
    {
        return key;
    }
}
