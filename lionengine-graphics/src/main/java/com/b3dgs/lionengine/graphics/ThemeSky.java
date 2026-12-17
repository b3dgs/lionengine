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
package com.b3dgs.lionengine.graphics;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;

/**
 * The sky of a theme file (ADR-0439): bands of colors over the frame, interpolated between stops whose lines count
 * from the top of the frame or from the horizon of the background.
 *
 * <p>
 * Immutable.
 * </p>
 */
final class ThemeSky
{
    /** {@code true} if the lines of the stops count from the horizon, {@code false} from the top of the frame. */
    private final boolean fromHorizon;
    /** Height of a band, in lines. */
    private final int band;
    /** The stops. */
    private final ThemeStops stops;

    /**
     * Reads the sky.
     *
     * @param group The configuration of the {@code sky} group (never {@code null}).
     * @param depth The color depth of the theme.
     * @throws DefinitionException If a member is missing, of the wrong kind or refused, or the stops do not increase.
     */
    ThemeSky(Configuration group, int depth)
    {
        fromHorizon = ThemeSchema.HORIZON.equals(ThemeSchema.SKY_ANCHOR.read(group));
        band = ThemeSchema.SKY_BAND.readInt(group);
        stops = new ThemeStops(ThemeSchema.SKY_STOPS.read(group),
                               ThemeSchema.SKY_STOP_LINE,
                               ThemeSchema.SKY_STOP_COLOR,
                               depth);
    }

    /**
     * Returns the height of a band.
     *
     * @return The height, in lines, at least {@code 1}.
     */
    int getBand()
    {
        return band;
    }

    /**
     * Returns the number of bands that cover a frame.
     *
     * @param lines The number of lines of the frame.
     * @return The number of bands, at least {@code 1}.
     */
    int getBandCount(int lines)
    {
        return Math.max(1, (lines + band - 1) / band);
    }

    /**
     * Returns the color of a frame line.
     *
     * @param frameLine The frame line, from the top of the frame.
     * @param horizon The horizon of the background, in lines from the top of the frame.
     * @param depth The color depth.
     * @return The color, {@code 0xRRGGBB}.
     */
    int getColor(int frameLine, int horizon, int depth)
    {
        final long line = fromHorizon ? (long) frameLine - horizon : frameLine;
        return stops.getColor(line, depth);
    }
}
