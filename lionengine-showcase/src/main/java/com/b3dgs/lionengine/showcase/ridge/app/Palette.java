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

/**
 * The colors of the menu and of the lines over a match.
 */
final class Palette
{
    /** The veils and the shadows. */
    static final int NIGHT = 0xFF221630;
    /** The title, first part, and what is chosen. */
    static final int GOLD = 0xFFFFD35A;
    /** The title, second part. */
    static final int RUSSET = 0xFFF0714A;
    /** The texts. */
    static final int CREAM = 0xFFFFF2D6;
    /** The options of the menu, but the chosen one, which is white. */
    static final int WHEAT = 0xFFDCC49A;
    /** What cannot be chosen. */
    static final int DIM = 0xFF9A8CA0;

    /**
     * Private constructor.
     */
    private Palette()
    {
        throw new UnsupportedOperationException();
    }
}
