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
package com.b3dgs.lionengine.showcase.reef.app;

/**
 * The colors shared by the menu, its background and the display of a round, packed {@code 0xAARRGGBB}.
 */
final class Palette
{
    /** Gold of the pearls: first part of the title and good news. */
    static final int GOLD = 0xFFFFD34D;
    /** Second part of the title, markers of the menu and bad news. */
    static final int CORAL = 0xFFFF7AB8;
    /** Main text. */
    static final int WHITE = 0xFFFFFFFF;
    /** Secondary text: the options not chosen, the help. */
    static final int FOAM = 0xFFB8E8FF;
    /** Player 1. */
    static final int PLAYER1 = GOLD;
    /** Player 2. */
    static final int PLAYER2 = 0xFF8CFF96;
    /** The jellies, by index. */
    static final int[] JELLIES =
    {
        0xFFFF5A6E, 0xFFC882FF, 0xFF3CDCD2, 0xFFFFAA3C, 0xFFFF78C8, 0xFF8CFF96
    };

    /**
     * Private constructor.
     */
    private Palette()
    {
        throw new UnsupportedOperationException();
    }
}
