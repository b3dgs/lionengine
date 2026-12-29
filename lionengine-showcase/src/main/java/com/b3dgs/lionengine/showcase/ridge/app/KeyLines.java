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
import com.b3dgs.lionengine.showcase.ridge.app.input.Device;

/**
 * The lines that tell how to play, shown under the menu and during a pause: those of the keyboard and of the mouse,
 * those of a gamepad for a player who used one last, or the gestures of a touch screen.
 */
final class KeyLines
{
    /** Number of lines. */
    static final int COUNT = 3;

    /** Keys of the lines, by device. */
    private static final String[][] KEYS =
    {
        {
            "help.cart", "help.shot", "help.mouse"
        },
        {
            "help.pad.cart", "help.pad.shot", "help.pad.map"
        },
        {
            "help.touch.cart", "help.touch.shot", "help.touch.map"
        }
    };

    /**
     * Fills the first {@value #COUNT} lines of an array in the language of the player.
     *
     * @param strings The texts.
     * @param device What the player plays with.
     * @param lines The array to fill.
     */
    static void fill(GameStrings strings, Device device, String[] lines)
    {
        for (int i = 0; i < COUNT; i++)
        {
            lines[i] = strings.get(KEYS[device.ordinal()][i]);
        }
    }

    /**
     * Returns the line of a device.
     *
     * @param strings The texts.
     * @param device What the player plays with.
     * @param keys The keys of the line for the keyboard, for a gamepad and for a touch screen.
     * @return The line.
     */
    static String get(GameStrings strings, Device device, String[] keys)
    {
        return strings.get(keys[device.ordinal()]);
    }

    /**
     * Private constructor.
     */
    private KeyLines()
    {
        throw new UnsupportedOperationException();
    }
}
