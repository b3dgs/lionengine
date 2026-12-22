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
package com.b3dgs.lionengine.showcase.rally.app;

/**
 * The colors shared by the menu, the match and its display, packed {@code 0xAARRGGBB}.
 */
final class Palette
{
    /** Player 1, and the first part of the title. */
    static final int CYAN = 0xFF2DE2E6;
    /** Player 2, and the second part of the title. */
    static final int MAGENTA = 0xFFFF3F9E;
    /** The wall and the hints of a match; the menu has a darker one of its own. */
    static final int LAVENDER = 0xFFC8BEFF;
    /** The time, and the tint of an image drawn as it is. */
    static final int WHITE = 0xFFFFFFFF;

    /**
     * Private constructor.
     */
    private Palette()
    {
        throw new UnsupportedOperationException();
    }
}
