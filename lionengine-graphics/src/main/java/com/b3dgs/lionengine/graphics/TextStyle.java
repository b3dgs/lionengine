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
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.text.TextDirection;

/**
 * How a text is drawn by {@link BitmapFont#draw(CommandBuffer, CharSequence, double, double, TextStyle)}: its
 * alignment, its scale, its tint and its layer (REQ-TEXT-001, ADR-0461).
 *
 * <p>
 * A font is shared and never changes; a style belongs to the code that draws, which keeps one in a field and changes it
 * between two texts, or keeps one per kind of text. Each setter returns the style, so that a style is written in one
 * expression:
 * </p>
 *
 * <pre>
 * private final TextStyle title = new TextStyle().align(TextAlign.CENTER).scale(2).layer(TEXT_LAYER);
 * </pre>
 *
 * <p>
 * Drawing reads the style and never changes it. Setting a value allocates nothing. Not thread-safe: runtime thread
 * only, as the font (ADR-0018).
 * </p>
 *
 * @since 11.0.0
 */
public final class TextStyle
{
    /** The alignment. */
    private TextAlign align = TextAlign.LEFT;
    /** The direction. */
    private TextDirection direction = TextDirection.AUTO;
    /** The scale, a whole factor. */
    private int scale = 1;
    /** The tint, packed {@code 0xAARRGGBB}. */
    private int tint = CommandBuffer.NO_TINT;
    /** The layer of the commands. */
    private int layer;

    /**
     * Creates a style with the default values: {@link TextAlign#LEFT}, {@link TextDirection#AUTO}, the scale {@code 1},
     * {@link CommandBuffer#NO_TINT} and the layer {@code 0}.
     */
    public TextStyle()
    {
        super();
    }

    /**
     * Sets the alignment.
     *
     * @param value What the horizontal position of a text is: its left edge, its center or its right edge (never
     *            {@code null}).
     * @return This style.
     * @throws IllegalArgumentException If {@code null}; nothing is changed.
     */
    public TextStyle align(TextAlign value)
    {
        Checks.notNull(value, "Align");
        align = value;
        return this;
    }

    /**
     * Sets the direction of reading, which gives the order of the parts of a text that mixes the two.
     *
     * @param value The direction (never {@code null}); {@link TextDirection#AUTO}, the default, for the one of the
     *            first letter. The alignment does not depend on it.
     * @return This style.
     * @throws IllegalArgumentException If {@code null}; nothing is changed.
     */
    public TextStyle direction(TextDirection value)
    {
        Checks.notNull(value, "Direction");
        direction = value;
        return this;
    }

    /**
     * Sets the scale.
     *
     * @param value The scale, a whole factor so the pixels stay sharp (positive).
     * @return This style.
     * @throws IllegalArgumentException If not positive; nothing is changed.
     */
    public TextStyle scale(int value)
    {
        Checks.positive(value, "Scale");
        scale = value;
        return this;
    }

    /**
     * Sets the tint of the glyphs.
     *
     * @param argb The tint, packed {@code 0xAARRGGBB}, {@link CommandBuffer#NO_TINT} for the colors of the glyphs.
     * @return This style.
     */
    public TextStyle tint(int argb)
    {
        tint = argb;
        return this;
    }

    /**
     * Sets the layer of the commands.
     *
     * @param value The layer; entries are presented by ascending layer, then submission order.
     * @return This style.
     */
    public TextStyle layer(int value)
    {
        layer = value;
        return this;
    }

    /**
     * Returns the alignment.
     *
     * @return The alignment (never {@code null}).
     */
    public TextAlign getAlign()
    {
        return align;
    }

    /**
     * Returns the direction of reading.
     *
     * @return The direction (never {@code null}).
     */
    public TextDirection getDirection()
    {
        return direction;
    }

    /**
     * Returns the scale.
     *
     * @return The scale, at least {@code 1}.
     */
    public int getScale()
    {
        return scale;
    }

    /**
     * Returns the tint of the glyphs.
     *
     * @return The tint, packed {@code 0xAARRGGBB}.
     */
    public int getTint()
    {
        return tint;
    }

    /**
     * Returns the layer of the commands.
     *
     * @return The layer.
     */
    public int getLayer()
    {
        return layer;
    }
}
