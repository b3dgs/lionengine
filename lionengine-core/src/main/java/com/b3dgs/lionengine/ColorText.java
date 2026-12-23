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
package com.b3dgs.lionengine;

import java.util.Locale;

/**
 * The colors of definition files written as text: {@code #RRGGBB} (opaque) or {@code #AARRGGBB}, read packed
 * {@code 0xAARRGGBB} (ADR-0032, ADR-0331, ADR-0339).
 */
final class ColorText
{
    /** Length of a color without alpha, {@code #RRGGBB}. */
    private static final int RGB_LENGTH = 7;
    /** Length of a color with alpha, {@code #AARRGGBB}. */
    private static final int ARGB_LENGTH = 9;
    /** Radix of the digits of a color. */
    private static final int HEXADECIMAL = 16;
    /** Alpha of a color written without alpha: opaque. */
    private static final int OPAQUE = 0xFF000000;
    /** First character of a color. */
    private static final char HASH = '#';
    /** Format of a color with alpha, and of a color key read: {@code #AARRGGBB} in upper case. */
    private static final String KEY = "#%08X";
    /** Format of an opaque color: {@code #RRGGBB} in upper case. */
    private static final String OPAQUE_TEXT = "#%06X";

    /**
     * Reads a color.
     *
     * @param configuration The configuration of the object.
     * @param value The value.
     * @param name The parameter name.
     * @return The color, packed {@code 0xAARRGGBB}.
     * @throws DefinitionException If the value is not a string, or not {@code #RRGGBB} or {@code #AARRGGBB}.
     */
    static int toColor(Configuration configuration, JsonValue value, String name)
    {
        final String text = configuration.toText(value, name);
        if (!isColor(text))
        {
            throw configuration.createError(value, name, ValueChecks.ERROR_COLOR + text);
        }
        return parse(text);
    }

    /**
     * Tells whether a text is a color, {@code #RRGGBB} or {@code #AARRGGBB}, in ASCII hexadecimal digits of either
     * case.
     *
     * @param text The text.
     * @return {@code true} if it is a color.
     */
    static boolean isColor(String text)
    {
        final int length = text.length();
        boolean color = (length == RGB_LENGTH || length == ARGB_LENGTH) && text.charAt(0) == HASH;
        for (int i = 1; color && i < length; i++)
        {
            color = JsonPath.hexValue(text.charAt(i)) >= 0;
        }
        return color;
    }

    /**
     * Tells whether a color is written without alpha, {@code #RRGGBB}.
     *
     * @param text The color, already checked by {@link #isColor(String)}.
     * @return {@code true} if written without alpha.
     */
    static boolean isOpaque(String text)
    {
        return text.length() == RGB_LENGTH;
    }

    /**
     * Returns the key of a map keyed by colors: the color written {@code #AARRGGBB} in upper case, the same for every
     * form of the same color.
     *
     * @param text The color, already checked by {@link #isColor(String)}.
     * @return The key.
     */
    static String toKey(String text)
    {
        return String.format(Locale.ROOT, KEY, Integer.valueOf(parse(text)));
    }

    /**
     * Writes a color: {@code #RRGGBB} when opaque, else {@code #AARRGGBB}, in upper case.
     *
     * @param color The color, packed {@code 0xAARRGGBB}.
     * @return The text, which reads back as the color.
     */
    static String toText(int color)
    {
        final String text;
        if ((color & OPAQUE) == OPAQUE)
        {
            text = String.format(Locale.ROOT, OPAQUE_TEXT, Integer.valueOf(color & ~OPAQUE));
        }
        else
        {
            text = String.format(Locale.ROOT, KEY, Integer.valueOf(color));
        }
        return text;
    }

    /**
     * Parses a color already checked by {@link #isColor(String)}.
     *
     * @param text The color, {@code #RRGGBB} or {@code #AARRGGBB}.
     * @return The color, packed {@code 0xAARRGGBB}, opaque for {@code #RRGGBB}.
     */
    private static int parse(String text)
    {
        final int digits = (int) Long.parseLong(text.substring(1), HEXADECIMAL);
        final int color;
        if (text.length() == RGB_LENGTH)
        {
            color = OPAQUE | digits;
        }
        else
        {
            color = digits;
        }
        return color;
    }

    /**
     * Private constructor.
     */
    private ColorText()
    {
        throw new UnsupportedOperationException();
    }
}
