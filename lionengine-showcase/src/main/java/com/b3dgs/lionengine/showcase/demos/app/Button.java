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
package com.b3dgs.lionengine.showcase.demos.app;

/**
 * A place of the screen that answers a click or a tap.
 *
 * @param x The left edge, in pixels.
 * @param y The top edge, in pixels.
 * @param width The width, in pixels.
 * @param height The height, in pixels.
 */
record Button(int x, int y, int width, int height)
{
    /** Height of the letters, in pixels. */
    private static final int LETTERS = 7;

    /**
     * Checks if a point is on the button.
     *
     * @param px The horizontal place, in pixels.
     * @param py The vertical place, in pixels.
     * @return {@code true} if it is.
     */
    boolean contains(double px, double py)
    {
        return px >= x && px < x + width && py >= y && py < y + height;
    }

    /**
     * Returns the top of a line of text in the middle of the button.
     *
     * @return The top, in pixels.
     */
    int getTextY()
    {
        return y + (height - LETTERS) / 2;
    }
}
