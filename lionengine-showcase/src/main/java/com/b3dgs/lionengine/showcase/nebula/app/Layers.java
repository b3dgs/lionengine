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
 * The layers of the render commands, in drawing order; the layers {@code 0} to {@code 2} are the {@link Backdrop}.
 */
final class Layers
{
    /** The sparks to take, the pickups, the orbs and the bullets. */
    static final int SHOTS = 4;
    /** The foes, and the glow of the engine of the moth, under it. */
    static final int FOES = 5;
    /** The moth, in a flight and in the menu. */
    static final int MOTH = 6;
    /** The explosions and their shards. */
    static final int BURSTS = 7;
    /** The sparks of the hits. */
    static final int HITS = 8;
    /** What is under the text: the icons and the bar of the display, the frame of the menu. */
    static final int PANEL = 10;
    /** The fills of the menu options, between their frame and their text. */
    static final int MENU = 11;
    /** The text. */
    static final int TEXT = 12;
    /** The flash of the screen, above everything. */
    static final int FLASH = 13;

    /**
     * Private constructor.
     */
    private Layers()
    {
        throw new UnsupportedOperationException();
    }
}
