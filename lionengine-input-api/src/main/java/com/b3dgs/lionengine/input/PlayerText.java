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
 * What the player types, pending and of the current step: the characters, the text an input method composes, and the
 * edits, which hold the characters too (REQ-IN-008, REQ-IN-018, REQ-IN-021). Runtime thread only; allocates nothing.
 */
final class PlayerText
{
    /** The characters typed. */
    private final TypedText typed = new TypedText();
    /** The text an input method composes. */
    private final Composition composition = new Composition();
    /** What the player did to a text. */
    private final TextEdits edits = new TextEdits();

    /**
     * Creates a text, nothing typed.
     */
    PlayerText()
    {
        super();
    }

    /**
     * Adds a character typed.
     *
     * @param codePoint The code point.
     * @throws IllegalArgumentException If the code point cannot be typed.
     */
    void type(int codePoint)
    {
        typed.add(codePoint);
        edits.add(TextEdit.TYPE, codePoint);
    }

    /**
     * Adds characters erased.
     *
     * @param characters Their number, at least {@code 1}.
     */
    void erase(int characters)
    {
        typed.erase(characters);
        edits.add(TextEdit.ERASE, characters);
    }

    /**
     * Adds a text pasted.
     *
     * @param text The text.
     */
    void paste(String text)
    {
        edits.paste(text);
        typed.paste(text);
    }

    /**
     * Makes the pending state the one of the step.
     */
    void advance()
    {
        typed.advance();
        edits.advance();
        composition.advance();
    }

    /**
     * Returns the characters typed.
     *
     * @return The characters.
     */
    TypedText getTyped()
    {
        return typed;
    }

    /**
     * Returns the text an input method composes.
     *
     * @return The composition.
     */
    Composition getComposition()
    {
        return composition;
    }

    /**
     * Returns what the player did to a text.
     *
     * @return The edits.
     */
    TextEdits getEdits()
    {
        return edits;
    }
}
