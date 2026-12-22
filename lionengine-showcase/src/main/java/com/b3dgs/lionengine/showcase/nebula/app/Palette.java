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
package com.b3dgs.lionengine.showcase.nebula.app;

/**
 * The colors shared by the menu and the display of a flight, packed {@code 0xAARRGGBB}.
 */
final class Palette
{
    /** Gold of the sparks: first part of the title, best score, progress and good news. */
    static final int GOLD = 0xFFFFC854;
    /** Pink of the orbs: second part of the title, markers and bad news. */
    static final int PINK = 0xFFFF54C4;
    /** Main text. */
    static final int WHITE = 0xFFFFFFFF;
    /** Secondary text: the options not chosen, the help. */
    static final int LILAC = 0xFFD8C8FF;

    /**
     * Private constructor.
     */
    private Palette()
    {
        throw new UnsupportedOperationException();
    }
}
