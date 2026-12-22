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
package com.b3dgs.lionengine.showcase;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.TextAlign;
import com.b3dgs.lionengine.graphics.TextStyle;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * Draws the text of a game with its bitmap font ({@link BitmapFont} of the engine) into the render commands of the
 * frame, scaled by a whole factor so the pixels stay sharp, and tinted (ADR-0104, ADR-0111, ADR-0112).
 *
 * <p>
 * The layer of the text is the one of the font. Numbers and times are written into a reused buffer, so drawing them
 * each frame allocates nothing. Shared by the games of the showcase; runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class GameText
{
    /**
     * The characters of the fonts of the showcase games, in the order of their sheets: the characters 32 to 95 (the
     * capitals of ASCII, the digits and the signs), then the accented capitals and the inverted marks of French,
     * Spanish, German, Portuguese and Italian ({@code generate-assets.py} draws them). The fonts have no small letters:
     * every text is in capitals.
     */
    public static final String CHARACTERS = " !\"#$%&'()*+,-./0123456789:;<=>?@ABCDEFGHIJKLMNOPQRSTUVWXYZ[\\]^_"
                                            + "ÀÁÂÃÄÇÈÉÊËÌÍÎÏÑÒÓÔÕÖÙÚÛÜ¡¿";

    /** Seconds per minute. */
    private static final int MINUTE = 60;
    /** Seconds from which the second digit is needed. */
    private static final int TEN = 10;
    /** Capacity of the number buffer. */
    private static final int CAPACITY = 16;

    /** The font. */
    private final BitmapFont font;
    /** The style of the text, set at each drawing. */
    private final TextStyle style = new TextStyle();
    /** Render commands of the frame. */
    private final CommandBuffer commands;
    /** Buffer of the numbers and times. */
    private final StringBuilder buffer = new StringBuilder(CAPACITY);

    /**
     * Creates the text drawer.
     *
     * @param font The font.
     * @param layer The layer of the text.
     * @param commands The render commands of the frame.
     */
    public GameText(BitmapFont font, int layer, CommandBuffer commands)
    {
        this.font = font;
        style.layer(layer);
        this.commands = commands;
    }

    /**
     * Returns the width of a text.
     *
     * @param text The text.
     * @param scale The scale.
     * @return The width in pixels.
     */
    public int width(CharSequence text, int scale)
    {
        return font.getWidth(text, scale);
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
    public void draw(CharSequence text, double x, double y, int scale, int color)
    {
        font.draw(commands, text, x, y, style.align(TextAlign.LEFT).scale(scale).tint(color));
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
    public void drawCentered(CharSequence text, double x, double y, int scale, int color)
    {
        font.draw(commands, text, x, y, style.align(TextAlign.CENTER).scale(scale).tint(color));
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
    public void drawRight(CharSequence text, double x, double y, int scale, int color)
    {
        font.draw(commands, text, x, y, style.align(TextAlign.RIGHT).scale(scale).tint(color));
    }

    /**
     * Draws a title in two colors, centered on a position.
     *
     * @param first The first part.
     * @param second The second part, drawn after the first.
     * @param x The center, in logical-frame pixels.
     * @param y The top edge, in logical-frame pixels.
     * @param scale The scale, a whole factor.
     * @param firstColor The tint of the first part, packed {@code 0xAARRGGBB}.
     * @param secondColor The tint of the second part, packed {@code 0xAARRGGBB}.
     */
    public void drawTitle(String first, String second, double x, double y, int scale, int firstColor, int secondColor)
    {
        final double left = x - (width(first, scale) + width(second, scale)) / 2.0;
        draw(first, left, y, scale, firstColor);
        draw(second, left + width(first, scale), y, scale, secondColor);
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
    public void drawNumber(int value, double x, double y, int scale, int color)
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
    public void drawTime(double seconds, double x, double y, int scale, int color)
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
}
