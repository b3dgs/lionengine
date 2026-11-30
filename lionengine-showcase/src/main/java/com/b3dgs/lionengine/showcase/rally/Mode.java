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
package com.b3dgs.lionengine.showcase.rally;

/**
 * Who plays the match.
 */
enum Mode
{
    /** One player against a wall: the score counts the returns of the current run. */
    SOLO("SOLO WALL"),
    /** One player against the computer. */
    CPU("VS CPU"),
    /** Two players on the same screen: player 1 with the mouse, player 2 with the keyboard. */
    DUO("2 PLAYERS");

    /** Label shown in the menu. */
    private final String label;

    /**
     * Creates a mode.
     *
     * @param label The label shown in the menu.
     */
    Mode(String label)
    {
        this.label = label;
    }

    /**
     * Returns the label shown in the menu.
     *
     * @return The label.
     */
    String getLabel()
    {
        return label;
    }
}
