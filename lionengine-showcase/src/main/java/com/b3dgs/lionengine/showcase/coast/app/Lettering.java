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

import com.b3dgs.lionengine.showcase.GameText;

/**
 * The text of the display of a run: each line is drawn over its own dark outline and shadow, so that it reads over
 * the sky, a white cloud and the road alike (ADR-0455).
 */
final class Lettering
{
    /** Color of the shadow. */
    static final int SHADOW = 0xFF1A1430;

    /** The text drawer. */
    private final GameText text;

    /**
     * Creates the lettering.
     *
     * @param text The text drawer of the game.
     */
    Lettering(GameText text)
    {
        this.text = text;
    }

    /**
     * Draws a line from its left edge.
     *
     * @param line The line.
     * @param x The left edge, in pixels.
     * @param y The top edge, in pixels.
     * @param scale The scale of the glyphs, which is also the offset of the shadow and twice that of the outline.
     * @param color The color.
     */
    void left(CharSequence line, double x, double y, int scale, int color)
    {
        final double edge = getEdge(scale);
        text.draw(line, x - edge, y, scale, SHADOW);
        text.draw(line, x + edge, y, scale, SHADOW);
        text.draw(line, x, y - edge, scale, SHADOW);
        text.draw(line, x, y + edge, scale, SHADOW);
        text.draw(line, x + scale, y + scale, scale, SHADOW);
        text.draw(line, x, y, scale, color);
    }

    /**
     * Draws a line around its middle.
     *
     * @param line The line.
     * @param x The middle, in pixels.
     * @param y The top edge, in pixels.
     * @param scale The scale of the glyphs, which is also the offset of the shadow and twice that of the outline.
     * @param color The color.
     */
    void centered(CharSequence line, double x, double y, int scale, int color)
    {
        left(line, x - text.width(line, scale) / 2.0, y, scale, color);
    }

    /**
     * Draws a line up to its right edge.
     *
     * @param line The line.
     * @param x The right edge, in pixels.
     * @param y The top edge, in pixels.
     * @param scale The scale of the glyphs, which is also the offset of the shadow and twice that of the outline.
     * @param color The color.
     */
    void right(CharSequence line, double x, double y, int scale, int color)
    {
        left(line, x - text.width(line, scale), y, scale, color);
    }

    /**
     * Returns the width of the outline of a line.
     *
     * @param scale The scale of the glyphs.
     * @return The width, in pixels: half the scale, one pixel at least.
     */
    private static double getEdge(int scale)
    {
        return Math.max(1, scale / 2);
    }
}
