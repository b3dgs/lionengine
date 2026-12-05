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
package com.b3dgs.lionengine.showcase.hollow;

/**
 * The options of the menu.
 */
enum MenuEntry
{
    /** Starts a hunt. */
    PLAY("PLAY"),
    /** The monsters to slay. */
    FOES("FOES"),
    /** The screen mode. */
    DISPLAY("DISPLAY"),
    /** The resolution of the window or of the full screen. */
    RESOLUTION("RESOLUTION"),
    /** The CRT filter, where the platform offers it. */
    CRT("CRT"),
    /** The music volume. */
    MUSIC("MUSIC"),
    /** The effects volume. */
    EFFECTS("EFFECTS"),
    /** Quits the game. */
    QUIT("QUIT");

    /** The options with the CRT. */
    private static final MenuEntry[] ALL = values();
    /** The options of a platform without CRT. */
    private static final MenuEntry[] PLAIN =
    {
        PLAY, FOES, DISPLAY, RESOLUTION, MUSIC, EFFECTS, QUIT
    };

    /**
     * Returns the options listed.
     *
     * @param crt {@code true} if the platform offers the CRT filter.
     * @return The options, in their order; the array is shared and must not be changed.
     */
    static MenuEntry[] list(boolean crt)
    {
        return crt ? ALL : PLAIN;
    }

    /** Label shown. */
    private final String label;

    /**
     * Creates an option.
     *
     * @param label Its label.
     */
    MenuEntry(String label)
    {
        this.label = label;
    }

    /**
     * Returns the label.
     *
     * @return The label shown.
     */
    String getLabel()
    {
        return label;
    }
}
