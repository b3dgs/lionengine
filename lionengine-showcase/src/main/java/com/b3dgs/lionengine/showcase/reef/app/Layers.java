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
 * The layers of the render commands, in drawing order.
 */
final class Layers
{
    /** The deep water. */
    static final int BACKGROUND = 0;
    /** The bubbles. */
    static final int BUBBLES = 1;
    /** The floor of the maze. */
    static final int FLOOR = 2;
    /** The walls of the maze. */
    static final int WALLS = 3;
    /** The pearls and the sea stars. */
    static final int ITEMS = 4;
    /** The jellies. */
    static final int HUNTERS = 5;
    /** The puffers, and the parade of the menu. */
    static final int EATERS = 6;
    /** The eyes of the jellies. */
    static final int EYES = 7;
    /** The light beams, over the maze and its actors, and the frame of the menu, drawn after them. */
    static final int BEAMS = 8;
    /** What is under the text: the bands and the lives of the display, the pause button, the menu options. */
    static final int PANEL = 9;
    /** The text. */
    static final int TEXT = 10;
    /** The flash of the screen, above everything. */
    static final int FLASH = 11;

    /**
     * Private constructor.
     */
    private Layers()
    {
        throw new UnsupportedOperationException();
    }
}
