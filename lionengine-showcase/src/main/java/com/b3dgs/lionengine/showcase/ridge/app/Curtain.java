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
package com.b3dgs.lionengine.showcase.ridge.app;

import com.b3dgs.lionengine.showcase.Draw;

/**
 * What the scenes of a match show over it: a line on a dark band above the crops, and a panel over the whole frame.
 */
final class Curtain
{
    /** The top of the line, in pixels. */
    private static final int LINE_Y = 306;
    /** The room around the line, in pixels. */
    private static final int MARGIN = 5;
    /** The height of the band, in pixels. */
    private static final int BAND = 20;
    /** How dark the band is. */
    private static final float BAND_ALPHA = 0.7F;
    /** How dark the frame is under a panel. */
    private static final float PANEL_ALPHA = 0.45F;

    /**
     * Draws a line on its band.
     *
     * @param game The game.
     * @param text The line.
     */
    static void drawLine(Game game, CharSequence text)
    {
        drawVeil(game, LINE_Y - MARGIN, BAND, BAND_ALPHA);
        game.getText().drawCentered(text, Game.WIDTH / 2.0, LINE_Y, 1, Palette.CREAM);
    }

    /**
     * Draws a panel in the middle of the darkened frame.
     *
     * @param game The game.
     * @param title The title.
     * @param lines The lines.
     */
    static void drawPanel(Game game, String title, String[] lines)
    {
        drawVeil(game, 0, Game.HEIGHT, PANEL_ALPHA);
        game.getHud().renderPanel(game.getCommands(), game.getText(), title, lines, Layers.PANEL);
    }

    /**
     * Darkens a part of the frame.
     *
     * @param game The game.
     * @param top The top of the part, in pixels.
     * @param height The height of the part, in pixels.
     * @param opacity How dark it is.
     */
    private static void drawVeil(Game game, int top, int height, float opacity)
    {
        Draw.bar(game.getCommands(), game.getAssets().getWhite(), 0.0, top, Game.WIDTH, height)
            .tint(Palette.NIGHT)
            .alpha(opacity)
            .layer(Layers.VEIL);
    }

    /**
     * Private constructor.
     */
    private Curtain()
    {
        throw new UnsupportedOperationException();
    }
}
