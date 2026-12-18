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

/**
 * The tints of a theme file (ADR-0439): a color and an amount per group of drawn objects the game names.
 *
 * <p>
 * Immutable. The colors are quantized to the color depth of the theme when read.
 * </p>
 */
final class ThemeTints
{
    /** Error start: a group given twice. */
    static final String ERROR_GROUP = "Group given twice: ";

    /** The groups, unique. */
    private final String[] groups;
    /** The color of each group, {@code 0xRRGGBB}. */
    private final int[] colors;
    /** The amount of each group, in {@code [0, 1]}. */
    private final double[] amounts;

    /**
     * Reads the tints.
     *
     * @param elements The configurations of the elements of the {@code tints} list (never {@code null}).
     * @param depth The color depth of the theme.
     * @throws DefinitionException If a member is missing, of the wrong kind or refused, or a group is given twice.
     */
    ThemeTints(List<Configuration> elements, int depth)
    {
        final int count = elements.size();
        groups = new String[count];
        colors = new int[count];
        amounts = new double[count];
        for (int i = 0; i < count; i++)
        {
            final Configuration element = elements.get(i);
            final String group = ThemeSchema.GROUP.read(element);
            if (indexOf(group) >= 0)
            {
                throw element.createError(ThemeSchema.GROUP.getName(), ERROR_GROUP + group);
            }
            groups[i] = group;
            colors[i] = ThemeColors.quantize(ThemeSchema.TINT_COLOR.readInt(element), depth);
            amounts[i] = ThemeSchema.AMOUNT.readDouble(element);
        }
    }

    /**
     * Returns the number of groups.
     *
     * @return The number of groups, at least {@code 0}.
     */
    int getCount()
    {
        return groups.length;
    }

    /**
     * Finds a group. Allocates nothing.
     *
     * @param group The group, maybe {@code null}.
     * @return The index of the group, {@code -1} if it has no tint.
     */
    int indexOf(String group)
    {
        int index = -1;
        for (int i = 0; index < 0 && i < groups.length; i++)
        {
            if (groups[i] != null && groups[i].equals(group))
            {
                index = i;
            }
        }
        return index;
    }

    /**
     * Returns a group.
     *
     * @param index The index, in {@code [0, getCount())}.
     * @return The group.
     */
    String getGroup(int index)
    {
        return groups[index];
    }

    /**
     * Returns the color of a group.
     *
     * @param index The index, in {@code [0, getCount())}.
     * @return The color, {@code 0xRRGGBB}.
     */
    int getColor(int index)
    {
        return colors[index];
    }

    /**
     * Returns the amount of a group.
     *
     * @param index The index, in {@code [0, getCount())}.
     * @return The amount, in {@code [0, 1]}.
     */
    double getAmount(int index)
    {
        return amounts[index];
    }
}
