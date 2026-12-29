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
package com.b3dgs.lionengine.input;

/**
 * What the player does to a text while typing it, one kind for each entry of {@link TextEdits} (REQ-IN-021, ADR-0593).
 *
 * @since 11.0.0
 */
public enum TextEdit
{
    /** A character typed at the caret, in place of the selection: {@link TextEdits#getValue(int)} is its code point. */
    TYPE,
    /** A text pasted from the clipboard of the system: {@link TextEdits#getText(int)}. */
    PASTE,
    /**
     * Characters erased before the caret, or the selection: {@link TextEdits#getValue(int)} is their number. The
     * backspace key, repeats included, or an input method.
     */
    ERASE,
    /** The character after the caret erased, or the selection. The delete key, repeats included. */
    DELETE,
    /** The caret one character to the left. The left arrow. */
    LEFT,
    /** The caret one character to the right. The right arrow. */
    RIGHT,
    /** The caret to the start of the word before it. The left arrow with control or alt. */
    WORD_LEFT,
    /** The caret to the start of the next word. The right arrow with control or alt. */
    WORD_RIGHT,
    /** The caret to the start of the text. The home key, or the left arrow with a system key (Command on a Mac). */
    START,
    /** The caret to the end of the text. The end key, or the right arrow with a system key (Command on a Mac). */
    END,
    /** The whole text selected. Control or Command with the key that types {@code A}. */
    SELECT_ALL,
    /** The selection copied to the clipboard. Control or Command with the key that types {@code C}. */
    COPY,
    /** The selection copied to the clipboard, then erased. Control or Command with the key that types {@code X}. */
    CUT,
    /** The text accepted. The enter keys, the one of an on-screen keyboard included. */
    ACCEPT,
    /** The text given up. The escape key, or the back key of a phone. */
    CANCEL
}
