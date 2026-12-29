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
package com.b3dgs.lionengine.showcase.ridge.app.hud;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.GameText;

/**
 * The banner that tells what happens: a turn, a supply, the tide, the result. It drops from the top, stays the time
 * asked and fades.
 */
final class Banner
{
    /** Time of a banner that stays. */
    static final double FOREVER = Double.POSITIVE_INFINITY;

    /** Center of the frame. */
    private static final int CENTER = 320;
    /** Top of the banner. */
    private static final int TOP = 60;
    /** Top of the text in the banner. */
    private static final int TEXT_Y = 3;
    /** Side of a cell of the banner. */
    private static final int CELL = 16;
    /** Cells of the smallest banner. */
    private static final int LEAST = 10;
    /** Room of the text on both sides together. */
    private static final int ROOM = 36;
    /** Time a banner drops, in seconds. */
    private static final double DROP = 0.18;
    /** Pixels a banner drops by. */
    private static final int HEIGHT = 14;
    /** Time a banner fades, in seconds. */
    private static final double FADE = 0.3;
    /** Color of the text, without its opacity. */
    private static final int LIGHT = 0xFFF6E0;
    /** Opacity of a color that hides what is behind it. */
    private static final int OPAQUE = 255;
    /** Place of the opacity in a color. */
    private static final int ALPHA_SHIFT = 24;

    /** The text. */
    private String text = "";
    /** The row of its colors. */
    private int style;
    /** Seconds since it is shown. */
    private double time;
    /** Seconds left. */
    private double left;

    /**
     * Creates the banner, not shown.
     */
    Banner()
    {
        super();
    }

    /**
     * Shows a text.
     *
     * @param newText The text.
     * @param newStyle The row of its colors.
     * @param seconds The time it stays, in seconds, {@link #FOREVER} until the next one.
     */
    void show(String newText, int newStyle, double seconds)
    {
        text = newText;
        style = newStyle;
        time = 0.0;
        left = seconds;
    }

    /**
     * Hides the banner.
     */
    void hide()
    {
        left = 0.0;
    }

    /**
     * Lets the time pass.
     *
     * @param stepSeconds The step, in seconds.
     */
    void update(double stepSeconds)
    {
        time += stepSeconds;
        left = Math.max(0.0, left - stepSeconds);
    }

    /**
     * Draws the banner, while it is shown.
     *
     * @param commands The render commands.
     * @param drawer The text drawer.
     * @param pictures The pictures.
     * @param layer The layer.
     */
    void render(CommandBuffer commands, GameText drawer, HudPictures pictures, int layer)
    {
        if (left > 0.0)
        {
            final int parts = Math.max(LEAST, Math.ceilDiv(drawer.width(text, 1) + ROOM, CELL));
            final double drop = 1.0 - Math.min(1.0, time / DROP);
            final int y = TOP - (int) Math.round(HEIGHT * drop);
            final double opacity = Math.min(1.0, Math.min(left / FADE, 1.0 - drop));
            final int alpha = (int) Math.round(OPAQUE * opacity);
            pictures.drawBanner(commands, style, CENTER - parts * CELL / 2, y, parts, (float) opacity, layer);
            drawer.drawCentered(text, CENTER, (double) y + TEXT_Y, 1, alpha << ALPHA_SHIFT | LIGHT);
        }
    }
}
