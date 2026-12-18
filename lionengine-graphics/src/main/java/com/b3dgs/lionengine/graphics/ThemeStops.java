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

import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.Parameter;

/**
 * The stops of a gradient of a theme (ADR-0439): colors at lines strictly increasing, the color of a line interpolated
 * linearly between the two stops around it, the first color above the first stop and the last below the last.
 *
 * <p>
 * Immutable. The colors are quantized to the color depth of the theme when read.
 * </p>
 */
final class ThemeStops
{
    /** Error start: a stop whose line is not after the one of the stop before. */
    static final String ERROR_ORDER = "Line not after the line of the stop before: ";

    /** The lines of the stops, strictly increasing. */
    private final int[] lines;
    /** The colors of the stops, {@code 0xRRGGBB}. */
    private final int[] colors;

    /**
     * Reads stops.
     *
     * @param elements The configurations of the stops, at least one (never {@code null}).
     * @param line The parameter of the line of a stop.
     * @param color The parameter of the color of a stop.
     * @param depth The color depth of the theme.
     * @throws DefinitionException If a member of a stop is missing, of the wrong kind or refused by its parameter, or
     *             a line is not after the line before.
     */
    ThemeStops(List<Configuration> elements, Parameter<Integer> line, Parameter<Integer> color, int depth)
    {
        final int count = elements.size();
        lines = new int[count];
        colors = new int[count];
        for (int i = 0; i < count; i++)
        {
            final Configuration element = elements.get(i);
            lines[i] = line.readInt(element);
            if (i > 0 && lines[i] <= lines[i - 1])
            {
                throw element.createError(line.getName(), ERROR_ORDER + lines[i]);
            }
            colors[i] = ThemeColors.quantize(color.readInt(element), depth);
        }
    }

    /**
     * Returns the color of a line: interpolated between the two stops around it, then quantized.
     *
     * @param line The line.
     * @param depth The color depth.
     * @return The color, {@code 0xRRGGBB}.
     */
    int getColor(long line, int depth)
    {
        final int last = lines.length - 1;
        final int color;
        if (line <= lines[0])
        {
            color = colors[0];
        }
        else if (line >= lines[last])
        {
            color = colors[last];
        }
        else
        {
            int index = 0;
            while (lines[index + 1] <= line)
            {
                index++;
            }
            color = ThemeColors.mix(colors[index],
                                    colors[index + 1],
                                    line - lines[index],
                                    (long) lines[index + 1] - lines[index]);
        }
        return ThemeColors.quantize(color, depth);
    }

    /**
     * Returns the line of the last stop.
     *
     * @return The line.
     */
    int getLastLine()
    {
        return lines[lines.length - 1];
    }
}
