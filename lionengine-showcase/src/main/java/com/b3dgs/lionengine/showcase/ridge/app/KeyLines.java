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
package com.b3dgs.lionengine.showcase.ridge.app;

import com.b3dgs.lionengine.showcase.GameStrings;

/**
 * The lines that tell how to play, shown under the menu and during a pause: those of the keyboard and of the mouse, or
 * those of a gamepad for a player who used one last.
 */
final class KeyLines
{
    /** Number of lines. */
    static final int COUNT = 3;

    /** Keys of the lines of the keyboard and of the mouse. */
    private static final String[] KEYS =
    {
        "help.cart", "help.shot", "help.mouse"
    };
    /** Keys of the lines of a gamepad. */
    private static final String[] PAD_KEYS =
    {
        "help.pad.cart", "help.pad.shot", "help.pad.map"
    };

    /**
     * Fills the first {@value #COUNT} lines of an array in the language of the player.
     *
     * @param strings The texts.
     * @param pad {@code true} for a gamepad.
     * @param lines The array to fill.
     */
    static void fill(GameStrings strings, boolean pad, String[] lines)
    {
        for (int i = 0; i < COUNT; i++)
        {
            lines[i] = strings.get(pad ? PAD_KEYS[i] : KEYS[i]);
        }
    }

    /**
     * Private constructor.
     */
    private KeyLines()
    {
        throw new UnsupportedOperationException();
    }
}
