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
package com.b3dgs.lionengine.showcase.coast;

import java.util.Locale;

/**
 * The options of the menu, from top to bottom. The label of an option is the text of the key {@code option.} and its
 * name in small letters, such as {@code option.play}, in the language of the player (ADR-0204).
 */
enum MenuEntry
{
    /** How hard a run is, a gameplay setting of the main page (ADR-0305). */
    DIFFICULTY(true),
    /** Starts a run, one empty row under the difficulty. */
    PLAY(true),
    /** Opens the options page. */
    OPTIONS(true),
    /** Quits the game. */
    QUIT(true),
    /** The screen mode. */
    DISPLAY(false),
    /** The resolution of the window or of the full screen. */
    RESOLUTION(false),
    /** The CRT filter, where the platform offers it. */
    CRT(false),
    /** The music volume. */
    MUSIC(false),
    /** The effects volume. */
    EFFECTS(false),
    /** The rumble of the gamepad. */
    RUMBLE(false),
    /** The language. */
    LANGUAGE(false),
    /** Goes back to the main page. */
    BACK(false);

    /** Start of the key of the label. */
    private static final String KEY_START = "option.";

    /** Key of the text of the label shown. */
    private final String key = KEY_START + name().toLowerCase(Locale.ROOT);
    /** Whether the option is on the main page. */
    private final boolean main;

    /**
     * Creates an option.
     *
     * @param main {@code true} for the main page, {@code false} for the options page.
     */
    MenuEntry(boolean main)
    {
        this.main = main;
    }

    /**
     * Tells whether the option is on the main page.
     *
     * @return {@code true} for the main page, {@code false} for the options page.
     */
    boolean isMain()
    {
        return main;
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
