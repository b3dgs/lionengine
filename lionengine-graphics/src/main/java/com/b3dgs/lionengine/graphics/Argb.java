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

/**
 * Colors packed in an integer, {@code 0xAARRGGBB}: their channels, their product and their hexadecimal text.
 */
final class Argb
{
    /** Shift of the alpha channel. */
    static final int ALPHA_SHIFT = 24;
    /** Shift of the red channel. */
    static final int RED_SHIFT = 16;
    /** Shift of the green channel; the blue one is not shifted. */
    static final int GREEN_SHIFT = 8;
    /** Largest value of a channel. */
    static final int CHANNEL_MAX = 255;
    /** Alpha of an opaque color, in place. */
    static final int OPAQUE = 0xFF000000;
    /** Digits of a color without alpha. */
    static final int RGB_DIGITS = 6;
    /** Digits of a color with alpha. */
    static final int ARGB_DIGITS = 8;

    /** Start of the text of a color. */
    private static final char PREFIX = '#';
    /** Hexadecimal radix. */
    private static final int HEX = 16;
    /** Bits of a hexadecimal digit. */
    private static final int DIGIT_BITS = 4;
    /** Half of the largest value of a channel, rounded down, to round a product to the nearest. */
    private static final int CHANNEL_HALF = CHANNEL_MAX / 2;

    /**
     * Returns a channel of a color.
     *
     * @param argb The color.
     * @param shift The shift of the channel: {@link #ALPHA_SHIFT}, {@link #RED_SHIFT}, {@link #GREEN_SHIFT} or
     *            {@code 0} for the blue.
     * @return The channel in {@code [0, 255]}.
     */
    static int channel(int argb, int shift)
    {
        return argb >>> shift & CHANNEL_MAX;
    }

    /**
     * Multiplies two colors, channel by channel, the alpha included.
     *
     * @param first The first color.
     * @param second The second color.
     * @return The product, each channel rounded to the nearest; the other color when one is opaque white.
     */
    static int multiply(int first, int second)
    {
        int result = 0;
        for (int shift = 0; shift <= ALPHA_SHIFT; shift += GREEN_SHIFT)
        {
            final int product = channel(first, shift) * channel(second, shift);
            result |= (product + CHANNEL_HALF) / CHANNEL_MAX << shift;
        }
        return result;
    }

    /**
     * Appends the digits of a color to a text, in upper case, without prefix.
     *
     * @param text The text.
     * @param argb The color.
     * @param digits The number of digits, {@link #RGB_DIGITS} or {@link #ARGB_DIGITS}: the lowest ones.
     * @return The text.
     */
    static StringBuilder append(StringBuilder text, int argb, int digits)
    {
        for (int i = digits - 1; i >= 0; i--)
        {
            text.append(Character.toUpperCase(Character.forDigit(argb >>> i * DIGIT_BITS & HEX - 1, HEX)));
        }
        return text;
    }

    /**
     * Returns the text of a color as the definition files write it.
     *
     * @param argb The color.
     * @param digits The number of digits, {@link #RGB_DIGITS} or {@link #ARGB_DIGITS}: the lowest ones.
     * @return The text, {@code #RRGGBB} or {@code #AARRGGBB} in upper case.
     */
    static String toText(int argb, int digits)
    {
        return append(new StringBuilder(digits + 1).append(PREFIX), argb, digits).toString();
    }

    /**
     * Returns the color of a text already checked by the schema of its file.
     *
     * @param text The text, {@code #RRGGBB} or {@code #AARRGGBB}.
     * @return The color; opaque for {@code #RRGGBB}.
     */
    static int parse(String text)
    {
        final int value = (int) Long.parseLong(text.substring(1), HEX);
        return text.length() == RGB_DIGITS + 1 ? OPAQUE | value : value;
    }

    /**
     * Private constructor.
     */
    private Argb()
    {
        throw new UnsupportedOperationException();
    }
}
