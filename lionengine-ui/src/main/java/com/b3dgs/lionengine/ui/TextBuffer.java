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

import com.b3dgs.lionengine.input.TextEdit;
import com.b3dgs.lionengine.text.TextClusters;

/**
 * The text of a {@link TextField}, its caret and its selection, without anything drawn (REQ-UI-009, ADR-0593). An index
 * is the one of a {@code char}, always at the edge of a code point. The selection goes from the anchor to the caret,
 * empty when they are equal. Editing allocates nothing: the text has its room from the start.
 */
final class TextBuffer
{
    /** Line separator of Unicode, not a control character. */
    private static final int LINE_SEPARATOR = 0x2028;
    /** Character that forbids two letters to join. */
    private static final int NON_JOINER = 0x200C;
    /** Character that makes two letters join. */
    private static final int JOINER = 0x200D;
    /** Paragraph separator of Unicode, not a control character. */
    private static final int PARAGRAPH_SEPARATOR = 0x2029;

    /**
     * Tells whether a line of text may hold a character.
     *
     * @param codePoint The code point.
     * @return {@code false} for a control character, a line break or half a surrogate pair.
     */
    static boolean isPlain(int codePoint)
    {
        final boolean broken = codePoint == LINE_SEPARATOR || codePoint == PARAGRAPH_SEPARATOR;
        return !broken && !Character.isISOControl(codePoint) && Character.getType(codePoint) != Character.SURROGATE;
    }

    /**
     * Tells whether a character belongs to a word.
     *
     * @param codePoint The code point.
     * @return {@code true} for a letter, a digit, a mark on a letter or a joining character.
     */
    private static boolean isWord(int codePoint)
    {
        final int type = Character.getType(codePoint);
        final boolean mark = type == Character.NON_SPACING_MARK || type == Character.COMBINING_SPACING_MARK;
        return Character.isLetterOrDigit(codePoint) || mark || codePoint == NON_JOINER || codePoint == JOINER;
    }

    /** The most code points. */
    private final int maximum;
    /** The text, with its room from the start. */
    private final StringBuilder text;
    /** The caret. */
    private int caret;
    /** The other end of the selection. */
    private int anchor;

    /**
     * Creates an empty text.
     *
     * @param maximum The most code points.
     */
    TextBuffer(int maximum)
    {
        super();

        this.maximum = maximum;
        text = new StringBuilder(maximum * 2);
    }

    /**
     * Returns the characters, live.
     *
     * @return The text itself, to read only.
     */
    CharSequence getChars()
    {
        return text;
    }

    /**
     * Returns the most characters the text holds.
     *
     * @return The most code points.
     */
    int getMaximum()
    {
        return maximum;
    }

    /**
     * Returns the number of characters.
     *
     * @return The number of code points.
     */
    int getCount()
    {
        return text.codePointCount(0, text.length());
    }

    /**
     * Returns the caret.
     *
     * @return The index the caret stands before.
     */
    int getCaret()
    {
        return caret;
    }

    /**
     * Returns the start of the selection.
     *
     * @return The index of its first character, the caret if nothing is selected.
     */
    int getStart()
    {
        return Math.min(caret, anchor);
    }

    /**
     * Returns the end of the selection.
     *
     * @return The index after its last character, the caret if nothing is selected.
     */
    int getEnd()
    {
        return Math.max(caret, anchor);
    }

    /**
     * Returns a part of the text.
     *
     * @param start The index of its first character.
     * @param end The index after its last character.
     * @return A new text.
     */
    String get(int start, int end)
    {
        return text.substring(start, end);
    }

    /**
     * Replaces the text, the caret at its end.
     *
     * @param content The text, already checked.
     */
    void set(String content)
    {
        text.setLength(0);
        text.append(content);
        select(text.length(), text.length());
    }

    /**
     * Tells whether the text is the one given.
     *
     * @param content The text to compare.
     * @return {@code true} if equal.
     */
    boolean isEqual(String content)
    {
        return content.contentEquals(text);
    }

    /**
     * Tells whether an index is at the edge of a code point of the text.
     *
     * @param index The index.
     * @return {@code true} if the caret may stand there.
     */
    boolean isEdge(int index)
    {
        final boolean inside = index >= 0 && index <= text.length();
        final boolean cut = inside
                            && index > 0
                            && index < text.length()
                            && Character.isSurrogatePair(text.charAt(index - 1), text.charAt(index));
        return inside && !cut;
    }

    /**
     * Sets the selection.
     *
     * @param from The end that stays when the selection is extended.
     * @param to The caret.
     */
    void select(int from, int to)
    {
        anchor = from;
        caret = to;
    }

    /**
     * Moves the caret as the player asks.
     *
     * @param move The move, or {@link TextEdit#SELECT_ALL}; another edit does nothing.
     * @param extend {@code true} to extend the selection, {@code false} to leave it.
     */
    void move(TextEdit move, boolean extend)
    {
        switch (move)
        {
            case LEFT -> moveTo(getStep(extend, getStart(), getBefore(caret)), extend);
            case RIGHT -> moveTo(getStep(extend, getEnd(), getAfter(caret)), extend);
            case WORD_LEFT -> moveTo(getWordBefore(), extend);
            case WORD_RIGHT -> moveTo(getWordAfter(), extend);
            case START -> moveTo(0, extend);
            case END -> moveTo(text.length(), extend);
            case SELECT_ALL -> select(0, text.length());
            default ->
            {
                // Not a move
            }
        }
    }

    /**
     * Moves the caret.
     *
     * @param index The index.
     * @param extend {@code true} to extend the selection to it, {@code false} to leave it.
     */
    void moveTo(int index, boolean extend)
    {
        caret = index;
        if (!extend)
        {
            anchor = index;
        }
    }

    /**
     * Puts a character in place of the selection, unless it may not be taken or there is no room.
     *
     * @param codePoint The code point.
     * @param filter The characters taken.
     * @return {@code true} if the text changed.
     */
    boolean type(int codePoint, TextFilter filter)
    {
        final boolean taken = isPlain(codePoint) && filter.accepts(codePoint) && getRoom() > 0;
        if (taken)
        {
            eraseSelection();
            insert(codePoint);
        }
        return taken;
    }

    /**
     * Puts a text in place of the selection: the characters that may be taken, as many as there is room for. Nothing
     * changes when none is.
     *
     * @param pasted The text.
     * @param filter The characters taken.
     * @return {@code true} if the text changed.
     */
    boolean paste(String pasted, TextFilter filter)
    {
        int room = getRoom();
        boolean changed = false;
        int i = 0;
        while (i < pasted.length() && room > 0)
        {
            final int codePoint = pasted.codePointAt(i);
            if (isPlain(codePoint) && filter.accepts(codePoint))
            {
                eraseSelection();
                insert(codePoint);
                room--;
                changed = true;
            }
            i += Character.charCount(codePoint);
        }
        return changed;
    }

    /**
     * Erases the selection, then code points before the caret, so that a mark is erased alone. A
     * selection counts for one.
     *
     * @param count The number of characters.
     * @return {@code true} if the text changed.
     */
    boolean eraseBefore(int count)
    {
        final int length = text.length();
        final int left = eraseSelection() ? count - 1 : count;
        for (int i = 0; i < left && caret > 0; i++)
        {
            anchor = text.offsetByCodePoints(caret, -1);
            eraseSelection();
        }
        return text.length() != length;
    }

    /**
     * Erases the selection, or the character after the caret.
     *
     * @return {@code true} if the text changed.
     */
    boolean eraseAfter()
    {
        if (caret == anchor)
        {
            anchor = getAfter(caret);
        }
        return eraseSelection();
    }

    /**
     * Erases the selection.
     *
     * @return {@code true} if there was one.
     */
    boolean eraseSelection()
    {
        final boolean selected = caret != anchor;
        if (selected)
        {
            final int start = getStart();
            text.delete(start, getEnd());
            select(start, start);
        }
        return selected;
    }

    /**
     * Returns the index of the character before an index, past its marks.
     *
     * @param index The index.
     * @return The index one character before, {@code 0} at the start.
     */
    int getBefore(int index)
    {
        return TextClusters.getPrevious(text, index);
    }

    /**
     * Returns the index of the character after an index, past its marks.
     *
     * @param index The index.
     * @return The index one character after, the length of the text at its end.
     */
    int getAfter(int index)
    {
        return TextClusters.getNext(text, index);
    }

    /**
     * Returns where an arrow moves the caret.
     *
     * @param extend {@code true} to extend the selection.
     * @param edge The end of the selection on the side of the arrow.
     * @param next The next index on that side.
     * @return The edge when the arrow leaves a selection, else the next index.
     */
    private int getStep(boolean extend, int edge, int next)
    {
        return extend || caret == anchor ? next : edge;
    }

    /**
     * Returns the start of the word before the caret.
     *
     * @return The index.
     */
    private int getWordBefore()
    {
        int index = caret;
        while (index > 0 && !isWord(text.codePointBefore(index)))
        {
            index = getBefore(index);
        }
        while (index > 0 && isWord(text.codePointBefore(index)))
        {
            index = getBefore(index);
        }
        return index;
    }

    /**
     * Returns the start of the word after the caret.
     *
     * @return The index, the length of the text after its last word.
     */
    private int getWordAfter()
    {
        final int length = text.length();
        int index = caret;
        while (index < length && isWord(text.codePointAt(index)))
        {
            index = getAfter(index);
        }
        while (index < length && !isWord(text.codePointAt(index)))
        {
            index = getAfter(index);
        }
        return index;
    }

    /**
     * Returns the number of characters that fit once the selection is replaced.
     *
     * @return The number of code points.
     */
    private int getRoom()
    {
        return maximum - getCount() + text.codePointCount(getStart(), getEnd());
    }

    /**
     * Inserts a character at the caret, nothing being selected, and moves the caret after it.
     *
     * @param codePoint The code point.
     */
    private void insert(int codePoint)
    {
        if (Character.isBmpCodePoint(codePoint))
        {
            text.insert(caret, (char) codePoint);
        }
        else
        {
            text.insert(caret, Character.lowSurrogate(codePoint));
            text.insert(caret, Character.highSurrogate(codePoint));
        }
        final int next = caret + Character.charCount(codePoint);
        select(next, next);
    }
}
