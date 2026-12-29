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
package com.b3dgs.lionengine.ui;

import com.b3dgs.lionengine.graphics.TextAlign;
import com.b3dgs.lionengine.input.Composition;

/**
 * The line of a {@link TextField} on the screen: which characters fit in its area, where the caret stands, which
 * character is under the pointer, and its drawing (REQ-UI-009, ADR-0593).
 *
 * <p>
 * The area is the right half of the widget when it has a label, as the track of a slider, its whole width without one,
 * less the padding of the theme. The text scrolls by whole characters, only as far as the caret asks. The text an
 * input method composes is shown at the caret, in place of the selection. Nothing is allocated while the composition
 * fits in the room of the field.
 * </p>
 */
final class TextFieldView
{
    /** The widget. */
    private final TextField field;
    /** The text and its selection. */
    private final TextBuffer buffer;
    /** The text shown while an input method composes. */
    private final StringBuilder composed;
    /** A part of the text shown, to measure and draw it. */
    private final TextLine line = new TextLine();
    /** The composition of the player, {@code null} if not known. */
    private Composition composition;
    /** {@code true} while the field is edited. */
    private boolean edited;
    /** {@code true} if the caret is drawn. */
    private boolean caretShown;
    /** The text shown. */
    private CharSequence shown;
    /** The caret in the text shown. */
    private int caret;
    /** The index of the first character shown. */
    private int first;

    /**
     * Creates the view of a field.
     *
     * @param field The field.
     * @param buffer Its text.
     */
    TextFieldView(TextField field, TextBuffer buffer)
    {
        super();

        this.field = field;
        this.buffer = buffer;
        composed = new StringBuilder(buffer.getMaximum() * 2);
        shown = buffer.getChars();
    }

    /**
     * Starts or ends the drawing of what only an edited field shows: its caret, its selection and the composition.
     *
     * @param start {@code true} if the field is edited from now, {@code false} if it is no longer.
     */
    void setEdited(boolean start)
    {
        edited = start;
        composition = null;
    }

    /**
     * Sets the text the player composes.
     *
     * @param text The composition, live, {@code null} if not known.
     */
    void setComposition(Composition text)
    {
        composition = text;
    }

    /**
     * Scrolls back to the start of the text, until the next layout.
     */
    void rewind()
    {
        first = 0;
    }

    /**
     * Shows or hides the caret, which blinks.
     *
     * @param visible {@code true} to show it.
     */
    void setCaretShown(boolean visible)
    {
        caretShown = visible;
    }

    /**
     * Returns the left edge of the area of the text.
     *
     * @param theme The theme.
     * @return The left edge, in pixels of the logical frame.
     */
    int getLeft(UiTheme theme)
    {
        final int left;
        if (Widget.isEmpty(field.getLabel()))
        {
            left = field.getX() + theme.getPadding();
        }
        else
        {
            left = field.getX() + Math.floorDiv(field.getWidth(), 2);
        }
        return left;
    }

    /**
     * Returns the left edge of the caret.
     *
     * @param theme The theme.
     * @return The left edge, in pixels of the logical frame, as last laid out.
     */
    int getCaretX(UiTheme theme)
    {
        return getLeft(theme) + measure(theme, first, caret);
    }

    /**
     * Returns the place of the caret nearest to a position of the pointer: before a character over its left half, after
     * it over its right half. A position off the area gives the character beside its edge, so that a drag held there
     * scrolls the text.
     *
     * @param px The horizontal position, in pixels of the logical frame.
     * @param theme The theme.
     * @return The index in the text.
     */
    int getIndexAt(double px, UiTheme theme)
    {
        final double at = px - getLeft(theme);
        final int length = buffer.getChars().length();
        int index = Math.min(first, length);
        if (at < 0)
        {
            index = buffer.getBefore(index);
        }
        else
        {
            final int last = getLastShown(theme, buffer.getChars());
            int next = buffer.getAfter(index);
            while (index < length && index <= last && at >= getMiddle(theme, index, next))
            {
                index = next;
                next = buffer.getAfter(index);
            }
        }
        return index;
    }

    /**
     * Lays the text out: builds the text shown and scrolls it so that the caret is in the area.
     *
     * @param theme The theme.
     */
    void layout(UiTheme theme)
    {
        shown = buffer.getChars();
        caret = buffer.getCaret();
        if (isComposing())
        {
            final int start = buffer.getStart();
            composed.setLength(0);
            composed.append(buffer.getChars(), 0, start);
            composed.append(composition.getText());
            composed.append(buffer.getChars(), buffer.getEnd(), buffer.getChars().length());
            shown = composed;
            caret = start + composition.getCaret();
        }
        if (edited)
        {
            scroll(theme);
        }
        else
        {
            first = 0;
        }
    }

    /**
     * Draws the field over its fill: its label, the line under the text, the selection, the text and the caret.
     *
     * @param canvas The canvas.
     * @param state The state of the widget.
     */
    void draw(WidgetCanvas canvas, WidgetState state)
    {
        final UiTheme theme = canvas.getTheme();
        final int left = getLeft(theme);
        final int top = canvas.getTextTop(field.getY(), field.getHeight());
        final int color = theme.getTextColor(state);
        layout(theme);
        final int last = getLastShown(theme, shown);
        final int edge = field.getY() + field.getHeight() - theme.getScale();
        final int bottom = Math.min(top + canvas.getTextHeight(), edge);
        canvas.fill(left, bottom, getAreaWidth(theme), theme.getScale(), theme.getTrackColor());
        if (edited)
        {
            drawEdited(canvas, last, top, bottom);
        }
        canvas.drawText(field.getLabel(), field.getX() + theme.getPadding(), top, TextAlign.LEFT, color);
        line.set(shown, first, last);
        canvas.drawText(line, left, top, TextAlign.LEFT, color);
    }

    /**
     * Draws the selection, or the line under the text composed, then the caret.
     *
     * @param canvas The canvas.
     * @param last The index after the last character shown.
     * @param top The top edge of the text.
     * @param bottom The top edge of the line under the text.
     */
    private void drawEdited(WidgetCanvas canvas, int last, int top, int bottom)
    {
        final UiTheme theme = canvas.getTheme();
        final int height = canvas.getTextHeight();
        if (isComposing())
        {
            final int start = buffer.getStart();
            final int end = start + composition.getText().length();
            final int color = theme.getKnobColor();
            fillRange(canvas, Math.min(start, last), Math.min(end, last), bottom, theme.getScale(), color);
        }
        else
        {
            final int start = Math.min(buffer.getStart(), last);
            final int end = Math.min(buffer.getEnd(), last);
            fillRange(canvas, start, end, top, height, theme.getSelectionColor());
        }
        if (caretShown)
        {
            canvas.fill(getCaretX(theme), top, theme.getScale(), height, theme.getKnobColor());
        }
    }

    /**
     * Fills the rectangle of a range of the characters shown.
     *
     * @param canvas The canvas.
     * @param start The index of the first character.
     * @param end The index after the last one.
     * @param y The top edge.
     * @param height The height.
     * @param color The color.
     */
    private void fillRange(WidgetCanvas canvas, int start, int end, int y, int height, int color)
    {
        final UiTheme theme = canvas.getTheme();
        final int before = measure(theme, first, Math.max(first, start));
        final int after = measure(theme, first, Math.max(first, end));
        canvas.fill(getLeft(theme) + before, y, after - before, height, color);
    }

    /**
     * Tells whether an input method composes a text in the field.
     *
     * @return {@code true} if so.
     */
    private boolean isComposing()
    {
        return composition != null && composition.isActive();
    }

    /**
     * Returns the width of the area of the text.
     *
     * @param theme The theme.
     * @return The width, in pixels.
     */
    private int getAreaWidth(UiTheme theme)
    {
        return field.getX() + field.getWidth() - theme.getPadding() - getLeft(theme);
    }

    /**
     * Scrolls the text so that the caret is in the area, and back when the end of the text leaves room.
     *
     * @param theme The theme.
     */
    private void scroll(UiTheme theme)
    {
        final int width = getAreaWidth(theme) - theme.getScale();
        first = Math.min(first, caret);
        if (first > 0 && first < shown.length() && Character.isLowSurrogate(shown.charAt(first)))
        {
            first--;
        }
        while (first < caret && measure(theme, first, caret) > width)
        {
            first = Character.offsetByCodePoints(shown, first, 1);
        }
        boolean room = true;
        while (first > 0 && room)
        {
            final int before = Character.offsetByCodePoints(shown, first, -1);
            room = measure(theme, before, shown.length()) <= width;
            if (room)
            {
                first = before;
            }
        }
    }

    /**
     * Returns the end of the characters that fit in the area.
     *
     * @param theme The theme.
     * @param text The text shown.
     * @return The index after the last character that fits whole.
     */
    private int getLastShown(UiTheme theme, CharSequence text)
    {
        final int width = getAreaWidth(theme);
        int last = first;
        boolean room = true;
        while (last < text.length() && room)
        {
            final int next = Character.offsetByCodePoints(text, last, 1);
            line.set(text, first, next);
            room = theme.getFont().getWidth(line, theme.getScale()) <= width;
            if (room)
            {
                last = next;
            }
        }
        return last;
    }

    /**
     * Returns the middle of a character of the text.
     *
     * @param theme The theme.
     * @param index The index of the character.
     * @param next The index after it.
     * @return The middle, in pixels from the left edge of the area.
     */
    private double getMiddle(UiTheme theme, int index, int next)
    {
        final CharSequence text = buffer.getChars();
        line.set(text, first, index);
        final int before = theme.getFont().getWidth(line, theme.getScale());
        line.set(text, first, next);
        return (before + theme.getFont().getWidth(line, theme.getScale())) / 2.0;
    }

    /**
     * Measures a part of the text shown.
     *
     * @param theme The theme.
     * @param start The index of its first character.
     * @param end The index after its last character.
     * @return The width, in pixels.
     */
    private int measure(UiTheme theme, int start, int end)
    {
        line.set(shown, start, end);
        return theme.getFont().getWidth(line, theme.getScale());
    }
}
