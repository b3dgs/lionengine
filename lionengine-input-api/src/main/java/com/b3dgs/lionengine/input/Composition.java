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
 * The text an input method of the system composes for the player and has not typed yet: the syllables of a Japanese
 * word before the choice of its characters, a Korean block being built, an accent waiting for its letter, or the word
 * an on-screen keyboard still corrects (REQ-IN-018, ADR-0550).
 *
 * <p>
 * An {@link InputState} owns one, reached with {@link InputState#getComposition()}. The game draws it at the end of the
 * text already typed, told apart by an underline or a color, and adds it to nothing: once the player accepts it, the
 * characters arrive as {@link TypedText} and the composition is empty again; a cancelled one is emptied alone. It is a
 * level, not an edge: the step sees the last text composed, until it changes. When the device loses the focus,
 * disconnects or leaves the state, the composition is emptied.
 * </p>
 *
 * <p>
 * The input method composes only while the game asks for a text, with the capability {@code TextEntry} of the platform;
 * where the system draws the composition itself, this one stays empty.
 * </p>
 *
 * <p>
 * Runtime thread only; reading allocates nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class Composition
{
    /** No text composed. */
    static final String NONE = "";

    /** Last text composed (pending state). */
    private String pendingText = NONE;
    /** Last caret (pending state). */
    private int pendingCaret;
    /** Text of the current step. */
    private String text = NONE;
    /** Caret of the current step. */
    private int caret;

    /**
     * Creates an empty composition. An {@link InputState} creates its own.
     */
    Composition()
    {
        super();
    }

    /**
     * Sets the pending text.
     *
     * @param composed The text, empty if none.
     * @param position The caret, clamped to the text.
     */
    void set(String composed, int position)
    {
        pendingText = composed;
        pendingCaret = Math.clamp(position, 0, composed.length());
    }

    /**
     * Makes the pending text the one of the step.
     */
    void advance()
    {
        text = pendingText;
        caret = pendingCaret;
    }

    /**
     * Tells whether a text is being composed now, whatever the step sees.
     *
     * @return {@code true} if the pending text is not empty.
     */
    boolean isPending()
    {
        return !pendingText.isEmpty();
    }

    /**
     * Tells whether a text is being composed in the current step.
     *
     * @return {@code true} if the text is not empty.
     */
    public boolean isActive()
    {
        return !text.isEmpty();
    }

    /**
     * Returns the text composed in the current step.
     *
     * @return The text, empty if none.
     */
    public String getText()
    {
        return text;
    }

    /**
     * Returns the place of the caret in the text composed.
     *
     * @return The index of the {@code char} the caret stands before, from {@code 0} to the length of the text.
     */
    public int getCaret()
    {
        return caret;
    }
}
