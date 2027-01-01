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
package com.b3dgs.lionengine.editor.swing.color;

import com.b3dgs.lionengine.scenery.ThemeColors;

/**
 * The colors written in hexadecimal digits: three when each component has 4 bits, {@code f80}, else six,
 * {@code ff8812}.
 *
 * @since 11.0.0
 */
public final class ColorDigits
{
    /** The bits of a component of a limited color. */
    private static final int LIMITED = 4;
    /** The mask of a digit. */
    private static final int DIGIT = 0xF;
    /** The mask of a color without its alpha. */
    private static final int RGB = 0xFFFFFF;
    /** The radix. */
    private static final int RADIX = 16;
    /** The digits of a limited color. */
    private static final int SHORT = 3;
    /** The digits of a color. */
    private static final int LONG = 6;
    /** A digit repeated. */
    private static final int WIDE = 0x11;
    /** The bits of a component. */
    private static final int BITS = 8;

    /**
     * Private constructor.
     */
    private ColorDigits()
    {
        super();
    }

    /**
     * Writes a color.
     *
     * @param color The color, {@code 0xRRGGBB}, its alpha ignored.
     * @return Three digits when each component has 4 bits, else six, in lower case.
     * @since 11.0.0
     */
    public static String format(int color)
    {
        final int rgb = color & RGB;
        if (limit(rgb) != rgb)
        {
            return String.format("%06x", Integer.valueOf(rgb));
        }
        final int red = rgb >> 2 * BITS & DIGIT;
        final int green = rgb >> BITS & DIGIT;
        return String.format("%x%x%x", Integer.valueOf(red), Integer.valueOf(green), Integer.valueOf(rgb & DIGIT));
    }

    /**
     * Reads a color.
     *
     * @param digits Three or six digits.
     * @return The color, {@code 0xRRGGBB}.
     * @throws IllegalArgumentException If it is not a color.
     * @since 11.0.0
     */
    public static int parse(String digits)
    {
        if (digits.length() != SHORT && digits.length() != LONG || !digits.chars().allMatch(ColorDigits::isDigit))
        {
            throw new IllegalArgumentException("Not a color: " + digits);
        }
        final int value = Integer.parseInt(digits, RADIX);
        if (digits.length() == LONG)
        {
            return value;
        }
        int color = 0;
        for (int i = SHORT - 1; i >= 0; i--)
        {
            color = color << BITS | (value >> i * LIMITED & DIGIT) * WIDE;
        }
        return color;
    }

    /**
     * Tell whether a character is a digit.
     *
     * @param character The character.
     * @return {@code true} if it is.
     */
    private static boolean isDigit(int character)
    {
        return Character.digit(character, RADIX) >= 0;
    }

    /**
     * Get the nearest color whose components have 4 bits.
     *
     * @param color The color, {@code 0xRRGGBB}.
     * @return The color.
     */
    static int limit(int color)
    {
        return ThemeColors.quantize(color, LIMITED);
    }
}
