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

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.input.TextEdit;
import com.b3dgs.lionengine.input.TextEdits;

/**
 * A line of text the player edits: a name, an address, a word of a chat, with a caret, a selection and the clipboard
 * (REQ-UI-009, ADR-0593).
 *
 * <p>
 * The text holds up to a maximum of characters, a character outside the Basic Multilingual Plane counting for one, and
 * no control character: a line break pasted is left out. A {@link TextFilter} restricts what the player types and
 * pastes; what the game sets is not filtered. An index is the one of a {@code char} of {@link #getText()}, at the edge
 * of a code point.
 * </p>
 *
 * <p>
 * Editing: the field is edited from {@code confirm} on it while it is focused, its shortcut code, a press on it, or
 * {@link UiScreen#edit(TextField)}, until the player accepts or cancels, presses elsewhere, or the field leaves the
 * screen or the focus. Meanwhile the keys edit the text and nothing else in the screen: the directions, {@code
 * confirm}, {@code back} and the shortcut codes are not read. The edits are those of {@link TextEdit}: enter accepts,
 * escape gives the text of the start of the editing back. {@code confirm} and {@code back} of a gamepad do the same.
 * {@link UiScreen} tells the whole of it, and what the game gives: the text of the step
 * ({@link UiInput#setText(TextEdits, com.b3dgs.lionengine.input.Composition)}, which {@link UiActions} gives by itself)
 * and the platform ({@link UiScreen#setPlatform(com.b3dgs.lionengine.platform.Platform)}).
 * </p>
 *
 * <p>
 * A press puts the caret at the nearest edge of a character, a drag from there selects, scrolling by one character per
 * step past the edges of the text; a press on the label puts the caret at the end. A word is a run of letters, with
 * their marks, and digits. The caret never stops between a letter and its accents or its vowel signs, which backspace
 * erases one at a time.
 * </p>
 *
 * <p>
 * The first letter tells the direction of the text: Arabic and Hebrew start at the right edge, and the arrows then move
 * the caret to the side they point at. The part of a text read in the other direction is drawn in its order, a
 * selection that covers a part of both being in several pieces (REQ-TEXT-009).
 * </p>
 *
 * <p>
 * Listener: {@link UiListener#onChanged(Widget)} once per step in which the player changed the text, a text given back
 * by a cancel included; {@link UiListener#onActivated(Widget)} when the player accepts, once the editing has ended.
 * </p>
 *
 * <p>
 * Drawing: the label at the left as every widget, the text from the middle of the widget, or from its left edge when
 * the label is empty, over a line in the track color of the theme. An edited field is drawn
 * focused, with its selection in the selection color of the theme, and a caret one pixel wide at the scale of the
 * theme, in its knob color, shown and hidden every {@value TextEditing#BLINK} s and shown at each edit. The text
 * scrolls by whole characters to keep the caret in sight, and goes back to its start once the editing ends. A text
 * being composed by an input method is shown at the caret, in place of the selection, the line under it in the knob
 * color.
 * </p>
 *
 * @since 11.0.0
 */
public final class TextField extends Widget
{
    /** Most characters a field may hold. */
    public static final int MAX_LENGTH = 1024;

    /** Filter that takes every character. */
    private static final TextFilter ANY = codePoint -> true;

    /** The text. */
    private final TextBuffer buffer;
    /** The line on the screen. */
    private final TextFieldView view;
    /** The characters taken from the player. */
    private TextFilter filter = ANY;
    /** {@code true} if the press that captured the widget was on the text. */
    private boolean grabbed;
    /** The horizontal position of the pointer when it last moved the caret. */
    private double dragged;

    /**
     * Returns the move of the caret in a text read from right to left, whose next character is at the left.
     *
     * @param move The move the player asks.
     * @return The move in the order of the text.
     */
    private static TextEdit turn(TextEdit move)
    {
        return switch (move)
        {
            case LEFT -> TextEdit.RIGHT;
            case RIGHT -> TextEdit.LEFT;
            case WORD_LEFT -> TextEdit.WORD_RIGHT;
            case WORD_RIGHT -> TextEdit.WORD_LEFT;
            default -> move;
        };
    }

    /**
     * Creates an empty field that takes every character.
     *
     * @param id The id, unique in the screen (never {@code null}, not empty).
     * @param label The label, read at each frame (never {@code null}); empty for a text over the whole width.
     * @param maxLength The most characters of the text, in code points (from {@code 1} to {@value #MAX_LENGTH}).
     * @throws IllegalArgumentException If the id is {@code null} or empty, the label is {@code null}, or the length is
     *             out of range.
     */
    public TextField(String id, CharSequence label, int maxLength)
    {
        super(id, label);

        if (maxLength < 1 || maxLength > MAX_LENGTH)
        {
            throw new IllegalArgumentException("Text length out of range: " + maxLength);
        }
        buffer = new TextBuffer(maxLength);
        view = new TextFieldView(this, buffer);
    }

    /**
     * Returns the text.
     *
     * @return The text without what an input method still composes, empty at first (a new text at each call).
     */
    public String getText()
    {
        return buffer.getChars().toString();
    }

    /**
     * Sets the text, the caret at its end and nothing selected. The listener is not told.
     *
     * @param text The text (never {@code null}, may be empty); not filtered.
     * @throws IllegalArgumentException If the text is {@code null}, longer than {@link #getMaxLength()}, or holds a
     *             control character or a line break; nothing changes then.
     */
    public void setText(String text)
    {
        Checks.notNull(text, "Text");
        if (text.codePointCount(0, text.length()) > buffer.getMaximum())
        {
            throw new IllegalArgumentException("Text longer than " + buffer.getMaximum() + ": " + getId());
        }
        int i = 0;
        while (i < text.length())
        {
            final int codePoint = text.codePointAt(i);
            if (!TextBuffer.isPlain(codePoint))
            {
                throw new IllegalArgumentException("Text with a control character at " + i + " of " + getId());
            }
            i += Character.charCount(codePoint);
        }
        buffer.set(text);
        view.rewind();
    }

    /**
     * Returns the most characters of the text.
     *
     * @return The most code points.
     */
    public int getMaxLength()
    {
        return buffer.getMaximum();
    }

    /**
     * Sets the characters the player may type and paste from now on; the text stays as it is.
     *
     * @param filter The filter, {@code null} for every character, the default.
     */
    public void setFilter(TextFilter filter)
    {
        this.filter = filter == null ? ANY : filter;
    }

    /**
     * Returns the place of the caret.
     *
     * @return The index the caret stands before, from {@code 0} to the length of the text.
     */
    public int getCaret()
    {
        return buffer.getCaret();
    }

    /**
     * Returns the start of the selection.
     *
     * @return The index of the first character selected, the caret if nothing is selected.
     */
    public int getSelectionStart()
    {
        return buffer.getStart();
    }

    /**
     * Returns the end of the selection.
     *
     * @return The index after the last character selected, the caret if nothing is selected.
     */
    public int getSelectionEnd()
    {
        return buffer.getEnd();
    }

    /**
     * Sets the selection and the caret: {@code select(0, getText().length())} selects the whole text, equal indexes
     * only move the caret.
     *
     * @param anchor The end that stays when the player extends the selection.
     * @param caret The other end, where the caret stands; before or after the anchor.
     * @throws IllegalArgumentException If an index is out of the text or inside a surrogate pair; nothing changes then.
     */
    public void select(int anchor, int caret)
    {
        checkIndex(anchor);
        checkIndex(caret);
        buffer.select(anchor, caret);
    }

    /**
     * Returns the text and its selection.
     *
     * @return The text.
     */
    TextBuffer getBuffer()
    {
        return buffer;
    }

    /**
     * Returns the line on the screen.
     *
     * @return The view.
     */
    TextFieldView getView()
    {
        return view;
    }

    /**
     * Changes the text as an edit of the player asks.
     *
     * @param edits The edits of the step.
     * @param index The position of the edit, one that changes the text or moves the caret.
     * @return {@code true} if the text changed.
     */
    boolean apply(TextEdits edits, int index)
    {
        final TextEdit kind = edits.getKind(index);
        return switch (kind)
        {
            case TYPE -> buffer.type(edits.getValue(index), filter);
            case PASTE -> buffer.paste(edits.getText(index), filter);
            case ERASE -> buffer.eraseBefore(edits.getValue(index));
            case DELETE -> buffer.eraseAfter();
            default ->
            {
                final boolean turned = view.isRightToLeft(getPage().getScreen().getTheme());
                buffer.move(turned ? turn(kind) : kind, edits.isSelecting(index));
                yield false;
            }
        };
    }

    @Override
    boolean canFocus()
    {
        return true;
    }

    @Override
    void activate(UiScreen screen)
    {
        screen.edit(this);
    }

    @Override
    void pressAt(double px, double py)
    {
        final UiScreen screen = getPage().getScreen();
        final UiTheme theme = screen.getTheme();
        if (screen.getEditedField() != this)
        {
            view.rewind();
        }
        final int index = view.getIndexAt(px, theme);
        grabbed = px >= view.getLeft(theme);
        screen.edit(this);
        dragged = px;
        if (grabbed)
        {
            buffer.moveTo(index, false);
        }
    }

    @Override
    boolean drag(double px, double py, UiTheme theme)
    {
        // A pointer held still leaves the caret to the keys, but past the edges of the text, which it scrolls.
        final boolean moved = Double.compare(px, dragged) != 0
                              || px < view.getLeft(theme)
                              || px >= getX() + getWidth();
        if (grabbed && moved)
        {
            dragged = px;
            buffer.moveTo(view.getIndexAt(px, theme), true);
            view.layout(theme);
        }
        return false;
    }

    @Override
    void releaseAt(UiScreen screen, double px, double py)
    {
        // The press started the editing
    }

    @Override
    void draw(WidgetCanvas canvas, WidgetState state)
    {
        view.draw(canvas, state);
    }

    /**
     * Checks an index of the text.
     *
     * @param index The index.
     * @throws IllegalArgumentException If the caret cannot stand there.
     */
    private void checkIndex(int index)
    {
        if (!buffer.isEdge(index))
        {
            throw new IllegalArgumentException("Text index out of range: " + index);
        }
    }
}
