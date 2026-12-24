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
package com.b3dgs.lionengine.showcase.fell.app;

import com.b3dgs.lionengine.showcase.fell.Side;

/**
 * The colors of the texts and of the plain fills of the game, packed {@code 0xAARRGGBB}.
 */
final class Palette
{
    /** The crimson army. */
    static final int CRIMSON = 0xFFE8415A;
    /** The azure army. */
    static final int AZURE = 0xFF5AA8F0;
    /** Parchment: the texts of the menu. */
    static final int PARCHMENT = 0xFFE6D8B4;
    /** Texts of what does not apply. */
    static final int DIM = 0xFF7C7468;
    /** Gold: the markers of the menu and the notices of a round. */
    static final int GOLD = 0xFFF4B942;
    /** White. */
    static final int WHITE = 0xFFFFFFFF;
    /** Bars of what the weight makes worse. */
    static final int RUST = 0xFFC8683C;
    /** Bars of what a loadout is good at. */
    static final int MOSS = 0xFF8CB450;
    /** The veils under the texts, and their shadows. */
    static final int NIGHT = 0xFF120E16;

    /** The channels of a color without its opacity. */
    private static final int RGB = 0xFFFFFF;

    /**
     * Returns the color of an army.
     *
     * @param side The side.
     * @return The color.
     */
    static int getArmy(Side side)
    {
        return side == Side.LEFT ? CRIMSON : AZURE;
    }

    /**
     * Returns a color without its opacity.
     *
     * @param color The color, {@code 0xAARRGGBB}.
     * @return The color, {@code 0xRRGGBB}.
     */
    static int getRgb(int color)
    {
        return color & RGB;
    }

    /**
     * Private constructor.
     */
    private Palette()
    {
        throw new UnsupportedOperationException();
    }
}
