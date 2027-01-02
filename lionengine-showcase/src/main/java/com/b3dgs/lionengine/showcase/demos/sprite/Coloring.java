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
package com.b3dgs.lionengine.showcase.demos.sprite;

import java.util.Locale;

import com.b3dgs.lionengine.graphics.ColorMapping;
import com.b3dgs.lionengine.graphics.ColorMatrix;
import com.b3dgs.lionengine.graphics.ColorTransform;

/**
 * The ways to change the colors of one image.
 *
 * @since 11.0.0
 */
enum Coloring
{
    /** Exact colors replaced by others. */
    SWAP,
    /** A color computed from the one of each pixel. */
    GRADING,
    /** One color over the whole shape. */
    MASK,
    /** A tint that changes at each frame. */
    TINT;

    /** Number of variants of each way. */
    static final int VARIANTS = 8;

    /** The colors of the image to replace: the crest, the coat, its light and the shield. */
    private static final int[] KEYS =
    {
        0xFFFF0000, 0xFF00A000, 0xFF00E000, 0xFF0000C0
    };
    /** The colors of each variant, in the order of the keys. */
    private static final int[][] TEAMS =
    {
        {0xFFFFFFFF, 0xFFB03028, 0xFFE8604C, 0xFF7A1C1C},
        {0xFFFFD040, 0xFF2850B0, 0xFF5C88E8, 0xFF182C6C},
        {0xFF40C060, 0xFFC89018, 0xFFF8D050, 0xFF805010},
        {0xFFFF70B0, 0xFF6C38A0, 0xFFA870E0, 0xFF3C1C60},
        {0xFF40D0FF, 0xFF303440, 0xFF606878, 0xFF14161E},
        {0xFFFF8020, 0xFF1C8078, 0xFF48C8B8, 0xFF0C4840},
        {0xFF803020, 0xFFE8E4D8, 0xFFFFFFFF, 0xFFA8A090},
        {0xFFFF0000, 0xFF00A000, 0xFF00E000, 0xFF0000C0}
    };
    /** Color of the mask. */
    private static final int COVER = 0xFF4020;
    /** The name of its text in the strings files. */
    private final String word = name().toLowerCase(Locale.ROOT);

    /**
     * Returns the name of the text of the way.
     *
     * @return The name.
     */
    String getWord()
    {
        return word;
    }

    /**
     * Returns the colors of a variant, baked once.
     *
     * @param variant The index of the variant.
     * @return The change of colors.
     */
    ColorTransform getTransform(int variant)
    {
        final double part = (double) variant / (VARIANTS - 1);
        return switch (this)
        {
            case SWAP -> ColorTransform.NONE.withMapping(createTeam(TEAMS[variant]));
            case GRADING -> ColorTransform.NONE.withGrading(ColorMatrix.saturation(2.0 - 2.0 * part));
            case MASK -> ColorTransform.NONE.withMask(COVER, part);
            case TINT -> ColorTransform.NONE;
        };
    }

    /**
     * Creates the swaps of a team.
     *
     * @param colors The colors, in the order of the keys.
     * @return The swaps.
     */
    private static ColorMapping createTeam(int... colors)
    {
        ColorMapping team = ColorMapping.NONE;
        for (int i = 0; i < KEYS.length; i++)
        {
            team = team.with(KEYS[i], colors[i]);
        }
        return team;
    }
}
