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

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Values;

/**
 * Colors packed in an integer, {@code 0xAARRGGBB}: their channels, their product and their hexadecimal text.
 *
 * <p>
 * The text is the one of the definition files (ADR-0032): {@code #RRGGBB} for an opaque color, {@code #AARRGGBB} for a
 * color with its alpha. It is written in upper case and read in either case. A game reads the colors of its files
 * through their schema; these methods are for a tool that shows or asks a color, and for a drawing that multiplies
 * two of them. Every method gives the same result on every platform and may be called from any thread.
 * </p>
 *
 * @since 11.0.0
 */
public final class Argb
{
    /** Shift of the alpha channel: {@code argb >>> ALPHA_SHIFT} is the alpha, in {@code [0, 255]}. */
    public static final int ALPHA_SHIFT = 24;
    /** Shift of the red channel. */
    static final int RED_SHIFT = 16;
    /** Shift of the green channel; the blue one is not shifted. */
    static final int GREEN_SHIFT = 8;
    /** Largest value of a channel. */
    static final int CHANNEL_MAX = 255;
    /** Alpha of an opaque color, in place: {@code OPAQUE | rgb} is the opaque color of an {@code 0xRRGGBB}. */
    public static final int OPAQUE = 0xFF000000;
    /** Digits of a color without alpha. */
    static final int RGB_DIGITS = 6;
    /** Digits of a color with alpha. */
    static final int ARGB_DIGITS = 8;

    /** Start of the text of a color. */
    private static final char PREFIX = '#';
    /** Last character that may be a digit of a color: a lower case one. */
    private static final char LAST_DIGIT = 'f';
    /** Name of a text, for an error. */
    private static final String NAME_TEXT = "Text";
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
     * Multiplies two colors, channel by channel, the alpha included: a tint applied to another one. Allocates nothing.
     *
     * @param first The first color, packed {@code 0xAARRGGBB}.
     * @param second The second color, packed {@code 0xAARRGGBB}.
     * @return The product, each channel rounded to the nearest; the other color when one is opaque white.
     */
    public static int multiply(int first, int second)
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
     * Mixes two colors by a weight, component by component, each rounded to the nearest, a half up. The alpha is not
     * mixed: the result has none, {@code OPAQUE | Argb.mix(from, to, weight)} is the opaque color. Allocates nothing.
     *
     * @param from The color at {@code 0}, {@code 0xRRGGBB}; the bits above, such as an alpha, are ignored.
     * @param to The color at {@code 1}, {@code 0xRRGGBB}; the bits above are ignored.
     * @param weight The part of the second color, brought back into {@code [0, 1]}; one that is not a number gives
     *            black.
     * @return The color between both, {@code 0xRRGGBB}.
     */
    public static int mix(int from, int to, double weight)
    {
        final double part = Math.clamp(weight, 0.0, 1.0);
        int mixed = 0;
        for (int shift = 0; shift < ALPHA_SHIFT; shift += GREEN_SHIFT)
        {
            mixed |= (int) Math.round(Values.lerp(channel(from, shift), channel(to, shift), part)) << shift;
        }
        return mixed;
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
     * Returns the text of a color as short as the definition files read it back: without its alpha when it is opaque.
     *
     * @param argb The color, packed {@code 0xAARRGGBB}.
     * @return The text, {@code #RRGGBB} for an opaque color and {@code #AARRGGBB} for another one, in upper case.
     */
    public static String toText(int argb)
    {
        return argb >>> ALPHA_SHIFT == CHANNEL_MAX ? toRgbText(argb) : toArgbText(argb);
    }

    /**
     * Returns the text of a color without its alpha, for a value that has none.
     *
     * @param rgb The color, {@code 0xRRGGBB}; the bits above, such as an alpha, are ignored.
     * @return The text, {@code #RRGGBB} in upper case.
     */
    public static String toRgbText(int rgb)
    {
        return toText(rgb, RGB_DIGITS);
    }

    /**
     * Returns the text of a color with its alpha, even when it is opaque, so that every color has as many characters.
     *
     * @param argb The color, packed {@code 0xAARRGGBB}.
     * @return The text, {@code #AARRGGBB} in upper case.
     */
    public static String toArgbText(int argb)
    {
        return toText(argb, ARGB_DIGITS);
    }

    /**
     * Tells whether a text is a color that {@link #parse(String)} reads.
     *
     * @param text The text (never {@code null}).
     * @return {@code true} for {@code #} followed by six or eight hexadecimal digits, {@code 0} to {@code 9} and
     *         {@code A} to {@code F} in either case.
     * @throws IllegalArgumentException If the text is {@code null}.
     */
    public static boolean isColor(String text)
    {
        Checks.notNull(text, NAME_TEXT);
        final int digits = text.length() - 1;
        boolean color = (digits == RGB_DIGITS || digits == ARGB_DIGITS) && text.charAt(0) == PREFIX;
        for (int i = 1; i <= digits && color; i++)
        {
            // Digits of other alphabets are refused, as by the files.
            color = text.charAt(i) <= LAST_DIGIT && Character.digit(text.charAt(i), HEX) >= 0;
        }
        return color;
    }

    /**
     * Returns the color of a text.
     *
     * @param text The text, {@code #RRGGBB} or {@code #AARRGGBB}, in either case (never {@code null}).
     * @return The color, packed {@code 0xAARRGGBB}; opaque for {@code #RRGGBB}.
     * @throws IllegalArgumentException If the text is {@code null} or not a color ({@link #isColor(String)}).
     */
    public static int parse(String text)
    {
        if (!isColor(text))
        {
            throw new IllegalArgumentException("Not a color #RRGGBB or #AARRGGBB: " + text);
        }
        final int value = (int) Long.parseLong(text.substring(1), HEX);
        return text.length() == RGB_DIGITS + 1 ? OPAQUE | value : value;
    }

    /**
     * Returns the text of the lowest digits of a color.
     *
     * @param argb The color.
     * @param digits The number of digits, {@link #RGB_DIGITS} or {@link #ARGB_DIGITS}: the lowest ones.
     * @return The text, {@code #RRGGBB} or {@code #AARRGGBB} in upper case.
     */
    private static String toText(int argb, int digits)
    {
        return append(new StringBuilder(digits + 1).append(PREFIX), argb, digits).toString();
    }

    /**
     * Private constructor.
     */
    private Argb()
    {
        throw new UnsupportedOperationException();
    }
}
