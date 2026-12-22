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
package com.b3dgs.lionengine.showcase.hollow.app;

/**
 * The colors of the texts of the menu and of the display, packed {@code 0xAARRGGBB}.
 */
final class Palette
{
    /** Bone white, the color of the texts. */
    static final int BONE = 0xFFE4DCC4;
    /** Ember, the color of what is chosen and of the gold. */
    static final int EMBER = 0xFFE8A040;
    /** Blood red. */
    static final int BLOOD = 0xFFC83030;
    /** Ash, the color of what is dimmed. */
    static final int ASH = 0xFF8A8474;

    /**
     * Not to be created.
     */
    private Palette()
    {
        throw new UnsupportedOperationException();
    }
}
