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
package com.b3dgs.lionengine.scenery;

import com.b3dgs.lionengine.graphics.ColorTransform;

/**
 * The tints of a fade between two themes, computed once (ADR-0439): the groups of both themes, each with its color
 * transform on every step, the color and the amount interpolated linearly, the color quantized to the color depth of
 * the fade. A group one theme does not list takes the color of the other with the amount {@code 0}.
 *
 * <p>
 * Immutable. Reading allocates nothing.
 * </p>
 */
final class ThemeFadeTints
{
    /** The groups: those of the first theme, then those of the second only. */
    private final String[] groups;
    /** The transforms, step by step, in the order of the groups. */
    private final ColorTransform[] transforms;

    /**
     * Computes the tints of a fade.
     *
     * @param first The tints of the first theme.
     * @param second The tints of the second theme.
     * @param steps The number of steps of the fade.
     * @param depth The color depth of the fade.
     */
    ThemeFadeTints(ThemeTints first, ThemeTints second, int steps, int depth)
    {
        int count = first.getCount();
        for (int i = 0; i < second.getCount(); i++)
        {
            if (first.indexOf(second.getGroup(i)) < 0)
            {
                count++;
            }
        }
        groups = new String[count];
        int next = 0;
        for (int i = 0; i < first.getCount(); i++)
        {
            groups[next] = first.getGroup(i);
            next++;
        }
        for (int i = 0; i < second.getCount(); i++)
        {
            if (first.indexOf(second.getGroup(i)) < 0)
            {
                groups[next] = second.getGroup(i);
                next++;
            }
        }
        transforms = new ColorTransform[(steps + 1) * count];
        for (int group = 0; group < count; group++)
        {
            writeSteps(first, second, group, steps, depth);
        }
    }

    /**
     * Returns the color of a group of a theme.
     *
     * @param tints The tints of the theme.
     * @param index The index of the group, {@code -1} for none (a group is always in one of the two themes).
     * @return The color, {@code 0} for none.
     */
    private static int colorOf(ThemeTints tints, int index)
    {
        final int color;
        if (index >= 0)
        {
            color = tints.getColor(index);
        }
        else
        {
            color = 0;
        }
        return color;
    }

    /**
     * Computes the transforms of a group on every step.
     *
     * @param first The tints of the first theme.
     * @param second The tints of the second theme.
     * @param group The index of the group.
     * @param steps The number of steps.
     * @param depth The color depth of the fade.
     */
    private void writeSteps(ThemeTints first, ThemeTints second, int group, int steps, int depth)
    {
        final int from = first.indexOf(groups[group]);
        final int to = second.indexOf(groups[group]);
        final int fromColor = from >= 0 ? first.getColor(from) : colorOf(second, to);
        final int toColor = to < 0 ? fromColor : second.getColor(to);
        final double fromAmount = from < 0 ? 0.0 : first.getAmount(from);
        final double toAmount = to < 0 ? 0.0 : second.getAmount(to);
        for (int step = 0; step <= steps; step++)
        {
            final int color = ThemeColors.quantize(ThemeColors.mix(fromColor, toColor, step, steps), depth);
            final double amount;
            if (step == steps)
            {
                amount = toAmount;
            }
            else
            {
                amount = fromAmount + (toAmount - fromAmount) * step / steps;
            }
            transforms[step * groups.length + group] = ColorTransform.NONE.withMask(color, amount);
        }
    }

    /**
     * Returns the transform of a group on a step.
     *
     * @param group The group, maybe {@code null}.
     * @param step The step.
     * @return The transform, {@link ColorTransform#NONE} for a group neither theme lists.
     */
    ColorTransform get(String group, int step)
    {
        int index = -1;
        for (int i = 0; index < 0 && i < groups.length; i++)
        {
            if (groups[i].equals(group))
            {
                index = i;
            }
        }
        return index < 0 ? ColorTransform.NONE : transforms[step * groups.length + index];
    }
}
