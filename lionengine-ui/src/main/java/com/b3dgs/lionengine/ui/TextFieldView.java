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

import com.b3dgs.lionengine.graphics.GlyphLine;
import com.b3dgs.lionengine.graphics.TextAlign;
import com.b3dgs.lionengine.input.Composition;
import com.b3dgs.lionengine.text.TextDirection;

/**
 * The line of a {@link TextField} on the screen: which characters fit in its area, where the caret stands, which
 * character is under the pointer, and its drawing (REQ-UI-009, ADR-0593).
 *
 * <p>
 * The area is the right half of the widget when it has a label, as the track of a slider, its whole width without one,
 * less the padding of the theme. A text read from left to right starts at the left edge of the area, one read from
 * right to left at its right edge; a distance is measured from that start, at scale {@code 1}. The text scrolls by
 * whole characters, only as far as the caret asks. The text an input method composes is shown at the caret, in place
 * of the selection. Nothing is allocated while the composition fits in the room of the field.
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
    /** The text shown, laid out. */
    private final GlyphLine line = new GlyphLine();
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
    /** The distance of the first character shown. */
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
     * @return The left edge, in pixels of the page.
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
        lay(theme, shown);
        return getX(theme, line.getCaretX(caret));
    }

    /**
     * Returns the place of the caret nearest to a position of the pointer: before a character over its left half, after
     * it over its right half. A position off the area gives the character beside its edge, so that a drag held there
     * scrolls the text.
     *
     * @param px The horizontal position, in pixels of the page.
     * @param theme The theme.
     * @return The index in the text.
     */
    int getIndexAt(double px, UiTheme theme)
    {
        lay(theme, buffer.getChars());
        final double scaled = (field.getPage().getScreen().getMirror().point(px) - getX(theme, 0)) / theme.getScale();
        final double distance = line.isRightToLeft() ? line.getWidth() - scaled : scaled;
        final double at;
        if (distance < first)
        {
            at = findEdge(0, first - 1, false);
        }
        else
        {
            at = Math.min(distance, findEdge(getLastShown(theme) + 1, line.getWidth(), true));
        }
        return line.getIndexAt(line.isRightToLeft() ? line.getWidth() - at : at);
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
        lay(theme, shown);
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
        final int last = getLastShown(theme);
        final int edge = field.getY() + field.getHeight() - theme.getScale();
        final int bottom = Math.min(top + canvas.getTextHeight(), edge);
        canvas.fill(left, bottom, getAreaWidth(theme), theme.getScale(), theme.getTrackColor());
        if (edited)
        {
            drawEdited(canvas, last, top, bottom);
        }
        canvas.drawText(field.getLabel(), field.getX() + theme.getPadding(), top, TextAlign.LEFT, color);
        final boolean turned = line.isRightToLeft();
        final int from = turned ? line.getWidth() - last : first;
        final int to = turned ? line.getWidth() - first : last;
        canvas.drawLine(line, getX(theme, 0), top, from, to, color);
    }

    /**
     * Draws the selection, or the line under the text composed, then the caret.
     *
     * @param canvas The canvas.
     * @param last The distance of the end of the last character shown.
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
            fillParts(canvas, line.select(start, end), last, bottom, theme.getScale(), color);
        }
        else
        {
            final int parts = line.select(buffer.getStart(), buffer.getEnd());
            fillParts(canvas, parts, last, top, height, theme.getSelectionColor());
        }
        if (caretShown)
        {
            canvas.fillFrame(getCaretX(theme), top, theme.getScale(), height, theme.getKnobColor());
        }
    }

    /**
     * Fills the rectangles of the parts of the line that are selected, inside the characters shown.
     *
     * @param canvas The canvas.
     * @param parts The number of parts.
     * @param last The distance of the end of the last character shown.
     * @param y The top edge.
     * @param height The height.
     * @param color The color.
     */
    private void fillParts(WidgetCanvas canvas, int parts, int last, int y, int height, int color)
    {
        final UiTheme theme = canvas.getTheme();
        final boolean turned = line.isRightToLeft();
        final int from = turned ? line.getWidth() - last : first;
        final int to = turned ? line.getWidth() - first : last;
        for (int i = 0; i < parts; i++)
        {
            final int left = getX(theme, Math.clamp(line.getLeft(i), from, to));
            final int right = getX(theme, Math.clamp(line.getRight(i), from, to));
            canvas.fillFrame(left, y, right - left, height, color);
        }
    }

    /**
     * Returns the place on the screen of a position in the line.
     *
     * @param theme The theme.
     * @param x The position, in pixels at scale {@code 1} from the left edge of the line.
     * @return The horizontal position, in pixels of the logical frame.
     */
    private int getX(UiTheme theme, int x)
    {
        final int scale = theme.getScale();
        final int left = field.getPage().getScreen().mirrorX(getLeft(theme), getAreaWidth(theme));
        final int place;
        if (line.isRightToLeft())
        {
            place = left + getAreaWidth(theme) - scale - (line.getWidth() - first - x) * scale;
        }
        else
        {
            place = left + (x - first) * scale;
        }
        return place;
    }

    /**
     * Tells whether the text is read from right to left.
     *
     * @param theme The theme.
     * @return {@code true} if its first letter is.
     */
    boolean isRightToLeft(UiTheme theme)
    {
        lay(theme, buffer.getChars());
        return line.isRightToLeft();
    }

    /**
     * Lays out a text, unless it is the one of the line. An empty text of a mirrored screen is read from right to left:
     * its caret waits at the right.
     *
     * @param theme The theme.
     * @param text The text.
     */
    private void lay(UiTheme theme, CharSequence text)
    {
        TextDirection direction = TextDirection.AUTO;
        if (Widget.isEmpty(text) && field.getPage().getScreen().isMirrored())
        {
            direction = TextDirection.RIGHT_TO_LEFT;
        }
        line.layout(theme.getFont(), text, direction);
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
        final int width = Math.floorDiv(getAreaWidth(theme), theme.getScale()) - 1;
        final int place = line.getCaretX(caret);
        final int distance = line.isRightToLeft() ? line.getWidth() - place : place;
        first = Math.min(first, distance);
        if (distance - first > width)
        {
            first = findEdge(distance - width, distance, true);
        }
        if (first > 0 && line.getWidth() - first < width)
        {
            first = findEdge(Math.max(0, line.getWidth() - width), first, true);
        }
    }

    /**
     * Returns the distance of the end of the characters that fit in the area.
     *
     * @param theme The theme.
     * @return The distance of the end of the last character that fits whole.
     */
    private int getLastShown(UiTheme theme)
    {
        final int width = Math.floorDiv(getAreaWidth(theme), theme.getScale());
        final int room = line.isRightToLeft() ? width - 1 : width;
        return findEdge(first, first + room, false);
    }

    /**
     * Returns the distance of a side of a character.
     *
     * @param from The least distance.
     * @param to The greatest distance.
     * @param least {@code true} for the least one found, {@code false} for the greatest one.
     * @return The distance; without any, the greatest distance to find the least one, else the least distance.
     */
    private int findEdge(int from, int to, boolean least)
    {
        int found = least ? to : from;
        for (int i = 0; i <= line.getLength(); i++)
        {
            final int place = line.getCaretX(i);
            final int distance = line.isRightToLeft() ? line.getWidth() - place : place;
            if (distance >= from && distance <= to)
            {
                found = least ? Math.min(found, distance) : Math.max(found, distance);
            }
        }
        return found;
    }
}
