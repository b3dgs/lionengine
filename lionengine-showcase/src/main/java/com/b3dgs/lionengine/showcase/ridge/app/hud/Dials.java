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
 * The clock of the turn and the wind under it, at the top of the frame.
 */
final class Dials
{
    /** The clock shows nothing. */
    static final int NO_CLOCK = -1;

    /** Center of the frame. */
    private static final int CENTER = 320;
    /** Half the side of an icon. */
    private static final int HALF = 12;
    /** Top of the clock. */
    private static final int CLOCK_Y = 4;
    /** Top of the number of the clock. */
    private static final int NUMBER_Y = 11;
    /** Half a pixel, the space after the last digit being drawn too. */
    private static final double PIXEL = 0.5;
    /** Seconds from which the clock hurries. */
    private static final int HURRY = 5;
    /** Left edge of the wind. */
    private static final int WIND_X = 272;
    /** Top of the wind. */
    private static final int WIND_Y = 30;
    /** Largest wind, in levels. */
    private static final int MOST = 10;
    /** Pixels of the fill of the largest wind. */
    private static final int REACH = 43;
    /** Last column of the fill of a wind to the left, excluded. */
    private static final int LEFT = 46;
    /** First column of the fill of a wind to the right. */
    private static final int RIGHT = 50;
    /** Width of the gauge. */
    private static final int WIDTH = 96;
    /** Color of the clock. */
    private static final int LIGHT = 0xFFFFF6E0;
    /** Color of the clock that hurries. */
    private static final int ALARM = 0xFFFF6A48;

    /** The seconds shown. */
    private int clock = NO_CLOCK;
    /** The wind, in levels, positive to the right. */
    private int wind;

    /**
     * Creates the dials.
     */
    Dials()
    {
        super();
    }

    /**
     * Sets the seconds of the clock.
     *
     * @param seconds The seconds, {@link #NO_CLOCK} for none.
     */
    void setClock(int seconds)
    {
        clock = seconds;
    }

    /**
     * Sets the wind.
     *
     * @param level The level, positive to the right.
     */
    void setWind(int level)
    {
        wind = level;
    }

    /**
     * Draws the clock and the wind.
     *
     * @param commands The render commands.
     * @param text The text drawer.
     * @param pictures The pictures.
     * @param layer The layer.
     */
    void render(CommandBuffer commands, GameText text, HudPictures pictures, int layer)
    {
        pictures.drawIcon(commands, HudPictures.CLOCK, CENTER - HALF, CLOCK_Y).layer(layer);
        if (clock >= 0)
        {
            text.drawNumber(clock, CENTER + PIXEL, NUMBER_Y, 1, clock <= HURRY ? ALARM : LIGHT);
        }
        pictures.drawGauge(commands, HudPictures.GAUGE_WIND, WIND_X, WIND_Y, layer);
        final int width = Math.min(REACH, Math.ceilDiv(REACH * Math.abs(wind), MOST));
        final int from = wind < 0 ? LEFT - width : RIGHT;
        pictures.drawFill(commands, HudPictures.GAUGE_WIND, WIND_X, WIND_Y, from, width, layer);
        if (wind > 0)
        {
            pictures.drawIcon(commands, HudPictures.ARROW, WIND_X + WIDTH, WIND_Y - HALF / 2).layer(layer);
        }
        else if (wind < 0)
        {
            pictures.drawIcon(commands, HudPictures.ARROW, WIND_X, WIND_Y - HALF / 2).scale(-1.0F, 1.0F).layer(layer);
        }
    }
}
