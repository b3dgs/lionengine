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
package com.b3dgs.lionengine.showcase.coast.app;

/**
 * The colors shared by the menu, the display of a run and its notices, packed {@code 0xAARRGGBB}.
 */
final class Palette
{
    /** Copper of the roadster: first part of the title, the chosen option, the progress, the turbo and a record. */
    static final int COPPER = 0xFFE8894A;
    /** Teal of the sea: second part of the title and good news. */
    static final int TEAL = 0xFF3FC8C0;
    /** Main text: the headings and the figures. */
    static final int WHITE = 0xFFFFFFFF;
    /** Sand, the secondary text: the options not chosen, the labels, the best score and the help. */
    static final int SAND = 0xFFF2D9A0;
    /** Violet of the dusk: an option that does not apply. */
    static final int DUSK = 0xFF8A6FB8;

    /**
     * Private constructor.
     */
    private Palette()
    {
        throw new UnsupportedOperationException();
    }
}
