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
package com.b3dgs.lionengine.showcase.rally;

import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * Draws text with the bitmap font of the game: one render command per character, scaled by a whole factor so the
 * pixels stay sharp, and tinted.
 *
 * <p>
 * The font has the characters 32 (space) to 95 ({@code _}): digits, upper-case letters and punctuation; a lower-case
 * letter is drawn upper case, any other character as {@code ?}. A character advances {@value #ADVANCE} pixels at scale
 * {@code 1} and is {@value #LINE} pixels high. Numbers and times are written into a reused buffer, so drawing them each
 * frame allocates nothing.
 * </p>
 */
final class Text
{
    /** Horizontal advance of a character at scale {@code 1}, in pixels. */
    static final int ADVANCE = 6;
    /** Height of a line at scale {@code 1}, in pixels. */
    static final int LINE = 8;
    /** Layer of the text, above everything else. */
    static final int LAYER = 10;

    /** First character of the font. */
    private static final char FIRST = ' ';
    /** Last character of the font. */
    private static final char LAST = '_';
    /** Distance from a lower-case letter to its upper-case one. */
    private static final int CASE = 'a' - 'A';
    /** Seconds per minute. */
    private static final int MINUTE = 60;
    /** Seconds from which the second digit is needed. */
    private static final int TEN = 10;
    /** Capacity of the number buffer. */
    private static final int CAPACITY = 16;

    /**
     * Returns the width of a text.
     *
     * @param text The text.
     * @param scale The scale.
     * @return The width in pixels, the trailing spacing excluded.
     */
    static int width(CharSequence text, int scale)
    {
        return Math.max(0, text.length() * ADVANCE - 1) * scale;
    }

    /** Font sheet. */
    private final SpriteSheet font;
    /** Render commands of the frame. */
    private final CommandBuffer commands;
    /** Buffer of the numbers and times. */
    private final StringBuilder buffer = new StringBuilder(CAPACITY);

    /**
     * Creates the text drawer.
     *
     * @param font The font sheet, 16 cells per row from character 32.
     * @param commands The render commands of the frame.
     */
    Text(SpriteSheet font, CommandBuffer commands)
    {
        this.font = font;
        this.commands = commands;
    }

    /**
     * Draws a text from its top-left corner.
     *
     * @param text The text.
     * @param x The left edge, in logical-frame pixels.
     * @param y The top edge, in logical-frame pixels.
     * @param scale The scale, a whole factor.
     * @param color The tint, packed {@code 0xAARRGGBB}.
     */
    void draw(CharSequence text, double x, double y, int scale, int color)
    {
        final int texture = font.getImage().getTexture();
        for (int i = 0; i < text.length(); i++)
        {
            final int cell = cell(text.charAt(i));
            if (cell > 0)
            {
                commands.add(texture, font.getCellX(cell), font.getCellY(cell), LINE, LINE)
                        .position((float) (x + i * ADVANCE * scale), (float) y)
                        .scale((float) scale, (float) scale)
                        .tint(color)
                        .layer(LAYER);
            }
        }
    }

    /**
     * Draws a text centered on a position.
     *
     * @param text The text.
     * @param x The center, in logical-frame pixels.
     * @param y The top edge, in logical-frame pixels.
     * @param scale The scale, a whole factor.
     * @param color The tint, packed {@code 0xAARRGGBB}.
     */
    void drawCentered(CharSequence text, double x, double y, int scale, int color)
    {
        draw(text, x - Math.floorDiv(width(text, scale), 2), y, scale, color);
    }

    /**
     * Draws a text ending at a position.
     *
     * @param text The text.
     * @param x The right edge, in logical-frame pixels.
     * @param y The top edge, in logical-frame pixels.
     * @param scale The scale, a whole factor.
     * @param color The tint, packed {@code 0xAARRGGBB}.
     */
    void drawRight(CharSequence text, double x, double y, int scale, int color)
    {
        draw(text, x - width(text, scale), y, scale, color);
    }

    /**
     * Draws a number centered on a position.
     *
     * @param value The number.
     * @param x The center, in logical-frame pixels.
     * @param y The top edge, in logical-frame pixels.
     * @param scale The scale, a whole factor.
     * @param color The tint, packed {@code 0xAARRGGBB}.
     */
    void drawNumber(int value, double x, double y, int scale, int color)
    {
        buffer.setLength(0);
        buffer.append(value);
        drawCentered(buffer, x, y, scale, color);
    }

    /**
     * Draws a time as minutes and seconds, {@code M:SS}, centered on a position.
     *
     * @param seconds The time, in seconds.
     * @param x The center, in logical-frame pixels.
     * @param y The top edge, in logical-frame pixels.
     * @param scale The scale, a whole factor.
     * @param color The tint, packed {@code 0xAARRGGBB}.
     */
    void drawTime(double seconds, double x, double y, int scale, int color)
    {
        final int whole = (int) seconds;
        final int rest = whole % MINUTE;
        buffer.setLength(0);
        buffer.append(whole / MINUTE).append(':');
        if (rest < TEN)
        {
            buffer.append('0');
        }
        buffer.append(rest);
        drawCentered(buffer, x, y, scale, color);
    }

    /**
     * Returns the font cell of a character.
     *
     * @param character The character.
     * @return The cell index, {@code 0} for a space.
     */
    private static int cell(char character)
    {
        char upper = character;
        if (upper >= 'a' && upper <= 'z')
        {
            upper = (char) (upper - CASE);
        }
        if (upper < FIRST || upper > LAST)
        {
            upper = '?';
        }
        return upper - FIRST;
    }
}
