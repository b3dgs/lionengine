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

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.GameText;

/**
 * The notice in the middle of the frame: a round, the signal to fight, a winner. A dark band opens behind it, the
 * letters land larger and white for an instant, then take their size and their color; both fade at the end (ADR-0504).
 */
final class Notice
{
    /** Middle of the band, in pixels from the top. */
    static final int BAND_Y = 120;
    /** Height of the open band, in pixels. */
    static final int BAND_HEIGHT = 46;
    /** Time the letters are larger, in seconds. */
    static final double PUNCH = 0.07;
    /** Time the letters are white, in seconds. */
    static final double FLASH = 0.12;

    /** Time the band takes to open, in seconds. */
    private static final double OPEN = 0.1;
    /** Time the notice takes to leave, in seconds. */
    private static final double LEAVE = 0.25;
    /** Largest scale of the letters. */
    private static final int SCALE = 5;
    /** Free on each side of the letters, in pixels. */
    private static final int MARGIN = 4;
    /** Rows of a glyph, at scale {@code 1}. */
    private static final double GLYPH = 7.0;
    /** Opacity of the band. */
    private static final float BAND_ALPHA = 0.5F;
    /** Opacity of the edges of the band. */
    private static final float EDGE_ALPHA = 0.8F;
    /** The white of the letters as they land. */
    private static final int WHITE = 0xFFFFFF;

    /** Text. */
    private CharSequence text = "";
    /** Color. */
    private int color;
    /** Time it stays, {@code 0} without a notice. */
    private double duration;
    /** Time since it arrived. */
    private double elapsed;

    /**
     * Creates the display, without a notice.
     */
    Notice()
    {
        super();
    }

    /**
     * Forgets the notice.
     */
    void clear()
    {
        duration = 0.0;
        elapsed = 0.0;
    }

    /**
     * Shows a notice.
     *
     * @param line The text, read at each frame.
     * @param seconds The time it stays, in seconds.
     * @param rgb The color, {@code 0xRRGGBB}.
     */
    void show(CharSequence line, double seconds, int rgb)
    {
        text = line;
        color = rgb;
        duration = seconds;
        elapsed = 0.0;
    }

    /**
     * Advances the notice.
     *
     * @param step The step, in seconds.
     */
    void update(double step)
    {
        elapsed = Math.min(duration, elapsed + step);
    }

    /**
     * Draws the notice, if there is one.
     *
     * @param commands The render commands.
     * @param drawer The text drawer.
     * @param art The pictures.
     * @param layer The layer of the band.
     */
    void render(CommandBuffer commands, GameText drawer, HudArt art, int layer)
    {
        final double left = duration - elapsed;
        if (left > 0.0)
        {
            final double shown = Math.min(1.0, left / LEAVE);
            final int height = (int) Math.round(BAND_HEIGHT * Math.min(1.0, (elapsed + OPEN / 2.0) / OPEN) * shown);
            final int top = BAND_Y - height / 2;
            art.drawPlain(commands, 0, top, Hud.WIDTH, height)
                .tint(Lettering.fade(Lettering.OUTLINE, 1.0))
                .alpha(BAND_ALPHA)
                .layer(layer);
            renderEdge(commands, art, top, layer);
            renderEdge(commands, art, top + height, layer);
            renderText(drawer, shown);
        }
    }

    /**
     * Draws an edge of the band, in the color of the letters.
     *
     * @param commands The render commands.
     * @param art The pictures.
     * @param y The row, in pixels.
     * @param layer The layer.
     */
    private void renderEdge(CommandBuffer commands, HudArt art, int y, int layer)
    {
        art.drawPlain(commands, 0, y, Hud.WIDTH, 1)
            .tint(Lettering.fade(color, 1.0))
            .alpha(EDGE_ALPHA)
            .layer(layer);
    }

    /**
     * Draws the letters.
     *
     * @param drawer The text drawer.
     * @param shown The opacity.
     */
    private void renderText(GameText drawer, double shown)
    {
        // The scale the letters land at fits the frame too, so that no letter is lost in the punch.
        final int large = Lettering.fit(drawer, text, Hud.WIDTH - 2 * MARGIN, SCALE + 1);
        final int scale = elapsed < PUNCH ? large : Math.max(1, large - 1);
        final double y = Math.rint(BAND_Y - GLYPH * scale / 2.0) - scale;
        final int tint = Lettering.fade(elapsed < FLASH ? WHITE : color, shown);
        Lettering.drawCentered(drawer, text, Hud.WIDTH / 2, y, scale, tint);
    }
}
