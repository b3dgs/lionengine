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
package com.b3dgs.lionengine.showcase.fell.app.hud;

import com.b3dgs.lionengine.showcase.GameText;

/**
 * Draws a text over its own dark outline and shadow, so that it reads over a bright day, a white cloud, a mountain and
 * a night sky alike (ADR-0504). A text can fade: its opacity is that of the color.
 */
final class Lettering
{
    /** Color of the outline, {@code 0xRRGGBB}. */
    static final int OUTLINE = 0x18121E;

    /** Bits of the opacity in a color. */
    private static final int ALPHA_SHIFT = 24;
    /** Highest opacity in a color. */
    private static final int OPAQUE = 255;
    /** The bits of a color without its opacity. */
    private static final int RGB = 0xFFFFFF;

    /**
     * Returns the largest scale a text fits a width at.
     *
     * @param text The text drawer.
     * @param line The text.
     * @param width The width, in pixels.
     * @param max The largest scale wanted.
     * @return The scale, {@code 1} at least.
     */
    static int fit(GameText text, CharSequence line, int width, int max)
    {
        int scale = max;
        while (scale > 1 && text.width(line, scale) > width)
        {
            scale--;
        }
        return scale;
    }

    /**
     * Returns a color with an opacity.
     *
     * @param color The color, {@code 0xRRGGBB}.
     * @param alpha The opacity, brought into {@code [0, 1]}.
     * @return The color, packed {@code 0xAARRGGBB}.
     */
    static int fade(int color, double alpha)
    {
        return (int) Math.round(OPAQUE * Math.clamp(alpha, 0.0, 1.0)) << ALPHA_SHIFT | color & RGB;
    }

    /**
     * Draws a text.
     *
     * @param text The text drawer.
     * @param line The text.
     * @param x The left edge, in pixels.
     * @param y The top edge, in pixels.
     * @param scale The scale.
     * @param color The color, packed {@code 0xAARRGGBB}; the outline has its opacity.
     */
    static void draw(GameText text, CharSequence line, double x, double y, int scale, int color)
    {
        final int dark = color & ~RGB | OUTLINE;
        final double edge = Math.max(1, scale / 2);
        text.draw(line, x - edge, y, scale, dark);
        text.draw(line, x + edge, y, scale, dark);
        text.draw(line, x, y - edge, scale, dark);
        text.draw(line, x + scale, y + scale, scale, dark);
        text.draw(line, x, y, scale, color);
    }

    /**
     * Draws a text around its middle.
     *
     * @param text The text drawer.
     * @param line The text.
     * @param x The middle, in pixels.
     * @param y The top edge, in pixels.
     * @param scale The scale.
     * @param color The color, packed {@code 0xAARRGGBB}; the outline has its opacity.
     */
    static void drawCentered(GameText text, CharSequence line, int x, double y, int scale, int color)
    {
        // The width counts the blank after the last glyph: without it the text would stand left of the middle.
        final int left = x - (text.width(line, scale) - scale) / 2;
        draw(text, line, left, y, scale, color);
    }

    /**
     * Not to be created.
     */
    private Lettering()
    {
        throw new UnsupportedOperationException();
    }
}
