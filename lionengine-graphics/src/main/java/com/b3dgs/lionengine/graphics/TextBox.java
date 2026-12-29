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
 * A box of text drawn with a {@link BitmapFont}: the text is wrapped at spaces to the width of the box, aligned
 * horizontally and vertically, and cut at the height of the box, so that a dialogue box pages through a long text
 * (REQ-TEXT-003, ADR-0195).
 *
 * <p>
 * Units: pixels of the logical frame, Y down, whole numbers. The settings are the size of the box, the horizontal
 * alignment of each line ({@link TextAlign#LEFT} by default), the vertical alignment of the lines together
 * ({@link VerticalAlign#TOP} by default), the line spacing (extra pixels between two lines at scale {@code 1},
 * {@code 0} by default), the scale (a whole factor, {@code 1} by default) and the tint ({@link CommandBuffer#NO_TINT}
 * by default) and the layer of the commands ({@code 0} by default). The line capacity is fixed at construction: the box
 * allocates its line arrays then, and nothing afterwards.
 * </p>
 *
 * <p>
 * {@link #measure(CharSequence, int)} lays out a text from an index without drawing it;
 * {@link #draw(CommandBuffer, CharSequence, int, double, double)} lays it out the same way and adds one render command
 * per drawn glyph, the position being the top-left corner of the box. Each call lays the text out again, reading the
 * {@link CharSequence} in place, so a reused {@link StringBuilder} may change between frames. After either call the box
 * answers for that layout: {@link #getLineCount()}, {@link #getTextWidth()}, {@link #getTextHeight()} and
 * {@link #getEnd()}; a setting changed afterwards applies from the next call.
 * </p>
 *
 * <p>
 * Line breaks: a {@code \n} ends a line (with a {@code \r} right before it) and is neither drawn nor measured; inside a
 * line, the only break opportunity is after a space (U+0020). A line takes words while its width, times the scale,
 * stays at most the width of the box; when the next word does not fit and the line holds a word, the line ends before
 * the spaces that precede the word, those spaces are skipped and the word starts the next line. A word wider than the
 * box on a line of its own is broken after its last character that fits; a line always holds at least one character,
 * so a glyph wider than the box is drawn alone on its line, overflowing it. The width of a line is the one of
 * {@link BitmapFont#getWidth(CharSequence, int)} without its trailing spaces; spaces at the start of the text or right
 * after a {@code \n} are kept and measured, spaces at the end of the text are consumed. Kerning applies between the
 * characters of one line only.
 * </p>
 *
 * <p>
 * A paragraph with letters read from right to left, characters of the {@link TextShaper} of the font or pictures
 * breaks at the same places, never between a letter and its marks, and each of its lines is put in the order it is read
 * (REQ-TEXT-007, ADR-0607). A text with such a paragraph is laid out again only when it changes.
 * </p>
 *
 * <p>
 * Lines kept: a {@code \n} at the end of the text adds no empty line, two in a row make an empty line. The pitch of a
 * line is {@code (lineHeight + spacing) * scale}; the box lays out the smaller of its line capacity and the number of
 * whole lines that fit its height, {@code floor((height + spacing * scale) / pitch)}, but at least one while text
 * remains. {@link #getEnd()} is the index where the next line would start: a dialogue box draws a page from
 * {@code start}, then the next page from {@link #getEnd()}.
 * </p>
 *
 * <p>
 * Placement: each line is placed on its own, at {@code x}, {@code x + floorDiv(width - lineWidth, 2)} or
 * {@code x + width - lineWidth} by its {@link TextAlign}; the lines are placed together, from {@code y},
 * {@code y + floorDiv(height - textHeight, 2)} or {@code y + height - textHeight} by the {@link VerticalAlign}, line
 * {@code i} (from {@code 0}) starting {@code i * pitch} below. Each offset is a whole number computed before it is
 * added to the position, so the layout is the same on every platform. Nothing is clipped: a glyph passing the edge of
 * the box is drawn whole.
 * </p>
 *
 * <p>
 * The box is owned by the game, holds no resource and has nothing to close. Runtime thread only (ADR-0018).
 * </p>
 *
 * @since 11.0.0
 */
public final class TextBox
{
    /** Name of the argument in the message of a check. */
    private static final String SIZE_NAME = "Size";

    /**
     * Checks a text and the index the layout starts at.
     *
     * @param text The text.
     * @param start The index.
     * @throws IllegalArgumentException If the text is {@code null} or the index outside {@code 0} to its length.
     */
    private static void checkText(CharSequence text, int start)
    {
        Checks.notNull(text, "Text");
        if (start < 0 || start > text.length())
        {
            throw new IllegalArgumentException("Start outside 0 to " + text.length() + ": " + start);
        }
    }

    /** The font. */
    private final BitmapFont font;
    /** The lines of the last layout. */
    private final TextLayout lines;
    /** The window drawing a line, reused. */
    private final TextRange range = new TextRange();
    /** The width of the box, in pixels. */
    private int width;
    /** The height of the box, in pixels. */
    private int height;
    /** The horizontal alignment of each line. */
    private TextAlign align = TextAlign.LEFT;
    /** The vertical alignment of the lines. */
    private VerticalAlign verticalAlign = VerticalAlign.TOP;
    /** The extra pixels between two lines, at scale {@code 1}. */
    private int spacing;
    /** The scale, the tint and the layer of the lines, each drawn from its left edge. */
    private final TextStyle style = new TextStyle();
    /** The width of the widest line of the last layout, times its scale. */
    private int textWidth;
    /** The height of the lines of the last layout. */
    private int textHeight;
    /** The pitch of the lines of the last layout. */
    private int pitch;

    /**
     * Creates a text box.
     *
     * @param font The font (never {@code null}).
     * @param width The width of the box, in pixels (positive).
     * @param height The height of the box, in pixels (positive).
     * @param lineCapacity The most lines laid out by one call (positive).
     * @throws IllegalArgumentException If an argument is invalid.
     */
    public TextBox(BitmapFont font, int width, int height, int lineCapacity)
    {
        Checks.notNull(font, "Font");
        Checks.positive(width, height, SIZE_NAME);
        Checks.positive(lineCapacity, "Line capacity");
        this.font = font;
        this.width = width;
        this.height = height;
        lines = new TextLayout(font, lineCapacity);
    }

    /**
     * Sets the size of the box.
     *
     * @param width The width, in pixels (positive).
     * @param height The height, in pixels (positive).
     * @throws IllegalArgumentException If a size is not positive; nothing is changed.
     */
    public void setSize(int width, int height)
    {
        Checks.positive(width, height, SIZE_NAME);
        this.width = width;
        this.height = height;
    }

    /**
     * Sets the horizontal alignment of each line.
     *
     * @param align The alignment (never {@code null}).
     * @throws IllegalArgumentException If {@code null}; nothing is changed.
     */
    public void setAlign(TextAlign align)
    {
        Checks.notNull(align, "Align");
        this.align = align;
    }

    /**
     * Sets the direction of reading of each paragraph (REQ-TEXT-007, ADR-0607). The alignment does not depend on it.
     *
     * @param direction The direction (never {@code null}); {@link TextDirection#AUTO}, the default, for the one of the
     *            first letter of the paragraph.
     * @throws IllegalArgumentException If {@code null}; nothing is changed.
     */
    public void setDirection(TextDirection direction)
    {
        style.direction(direction);
    }

    /**
     * Sets the vertical alignment of the lines.
     *
     * @param verticalAlign The alignment (never {@code null}).
     * @throws IllegalArgumentException If {@code null}; nothing is changed.
     */
    public void setVerticalAlign(VerticalAlign verticalAlign)
    {
        Checks.notNull(verticalAlign, "Vertical align");
        this.verticalAlign = verticalAlign;
    }

    /**
     * Sets the line spacing.
     *
     * @param spacing The extra pixels between two lines at scale {@code 1} (zero or positive).
     * @throws IllegalArgumentException If negative; nothing is changed.
     */
    public void setSpacing(int spacing)
    {
        Checks.notNegative(spacing, "Spacing");
        this.spacing = spacing;
    }

    /**
     * Sets the scale of the text.
     *
     * @param scale The scale, a whole factor so the pixels stay sharp (positive).
     * @throws IllegalArgumentException If not positive; nothing is changed.
     */
    public void setScale(int scale)
    {
        style.scale(scale);
    }

    /**
     * Sets the tint of the glyphs.
     *
     * @param tint The tint, packed {@code 0xAARRGGBB}, {@link CommandBuffer#NO_TINT} for the colors of the glyphs.
     */
    public void setTint(int tint)
    {
        style.tint(tint);
    }

    /**
     * Sets the layer of the commands.
     *
     * @param layer The layer; entries are presented by ascending layer, then submission order.
     */
    public void setLayer(int layer)
    {
        style.layer(layer);
    }

    /**
     * Lays out a text from an index, without drawing it.
     *
     * @param text The text (never {@code null}); read, not copied.
     * @param start The index of the first character laid out, from {@code 0} to the length of the text.
     * @throws IllegalArgumentException If an argument is invalid; the last layout is kept then.
     */
    public void measure(CharSequence text, int start)
    {
        checkText(text, start);
        layout(text, start);
    }

    /**
     * Lays out a text from an index and draws it: one render command per drawn glyph, on the layer of the box.
     *
     * @param commands The command buffer of the frame (never {@code null}).
     * @param text The text (never {@code null}); read, not copied.
     * @param start The index of the first character laid out, from {@code 0} to the length of the text.
     * @param x The left edge of the box, in logical-frame pixels relative to the viewport (finite).
     * @param y The top edge of the box, in logical-frame pixels relative to the viewport, Y down (finite).
     * @throws IllegalArgumentException If an argument is invalid; nothing is added and the last layout is kept then.
     * @throws IllegalStateException If the image of the font is released; nothing is added and the last layout is kept
     *             then.
     */
    public void draw(CommandBuffer commands, CharSequence text, int start, double x, double y)
    {
        Checks.notNull(commands, "Commands");
        checkText(text, start);
        Checks.finite(x, y, "Position");
        if (font.getSheet().getImage().isReleased())
        {
            throw new IllegalStateException("Image of the font released");
        }
        layout(text, start);
        final int top = switch (verticalAlign)
        {
            case TOP -> 0;
            case MIDDLE -> Math.floorDiv(height - textHeight, 2);
            case BOTTOM -> height - textHeight;
        };
        for (int i = 0; i < lines.getCount(); i++)
        {
            final int left = getLeft(getLineWidth(i));
            final int lineTop = top + i * pitch;
            final GlyphLine line = lines.getLine(i);
            if (line == null)
            {
                range.set(text, lines.getStart(i), lines.getStop(i));
                font.draw(commands, range, x + left, y + lineTop, style);
            }
            else
            {
                line.draw(commands, x + left, y + lineTop, style);
            }
        }
        range.clear();
    }

    /**
     * Returns the number of lines of the last layout.
     *
     * @return The number of lines, {@code 0} before the first layout or when no text remained.
     */
    public int getLineCount()
    {
        return lines.getCount();
    }

    /**
     * Returns the width of the widest line of the last layout, without its trailing spaces, times the scale.
     *
     * @return The width in pixels, {@code 0} without line.
     */
    public int getTextWidth()
    {
        return textWidth;
    }

    /**
     * Returns the height of the lines of the last layout: {@code n * lineHeight * scale + (n - 1) * spacing * scale}
     * for {@code n} lines.
     *
     * @return The height in pixels, {@code 0} without line.
     */
    public int getTextHeight()
    {
        return textHeight;
    }

    /**
     * Returns the index where the line after the last layout would start: after the {@code \n} that ended its last
     * line, after the spaces skipped at a wrap, or the length of the text when everything was laid out.
     *
     * @return The index to start the next page from, {@code 0} before the first layout.
     */
    public int getEnd()
    {
        return lines.getEnd();
    }

    /**
     * Returns the first index of a line of the last layout.
     *
     * @param line The line, from {@code 0} to {@link #getLineCount()} excluded.
     * @return The index of its first character.
     */
    int getLineStart(int line)
    {
        return lines.getStart(line);
    }

    /**
     * Returns the index after the last character drawn of a line of the last layout: its trailing spaces and its line
     * end are not included.
     *
     * @param line The line, from {@code 0} to {@link #getLineCount()} excluded.
     * @return The index.
     */
    int getLineEnd(int line)
    {
        return lines.getStop(line);
    }

    /**
     * Returns the width of a line of the last layout, times the scale.
     *
     * @param line The line, from {@code 0} to {@link #getLineCount()} excluded.
     * @return The width, in pixels.
     */
    int getLineWidth(int line)
    {
        return lines.getWidth(line) * style.getScale();
    }

    /**
     * Returns the offset of a line from the left edge of the box, by the horizontal alignment.
     *
     * @param lineWidth The width of the line, times the scale.
     * @return The offset, in pixels.
     */
    private int getLeft(int lineWidth)
    {
        return switch (align)
        {
            case LEFT -> 0;
            case CENTER -> Math.floorDiv(width - lineWidth, 2);
            case RIGHT -> width - lineWidth;
        };
    }

    /**
     * Lays out a text from an index with the settings of the box.
     *
     * @param text The text, checked.
     * @param start The first index, checked.
     */
    private void layout(CharSequence text, int start)
    {
        final int scale = style.getScale();
        final int spaced = spacing * scale;
        pitch = (font.getLineHeight() + spacing) * scale;
        final int fit = (height + spaced) / pitch;
        lines.layout(text,
                     start,
                     Math.floorDiv(width, scale),
                     Math.clamp(fit, 1, lines.getCapacity()),
                     style.getDirection());
        textWidth = lines.getWidest() * scale;
        final int count = lines.getCount();
        if (count > 0)
        {
            textHeight = count * pitch - spaced;
        }
        else
        {
            textHeight = 0;
        }
    }
}
