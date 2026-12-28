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
package com.b3dgs.lionengine.examples.input;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.Composition;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.TypedText;
import com.b3dgs.lionengine.platform.HardwareKeyboard;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.TextEntry;

/**
 * A name entry field: the player types a name, on the keyboard, with the input method of the system or on the on-screen
 * keyboard, {@code ENTER} confirms it and {@code ESCAPE} clears it, with the typed text of
 * {@link InputState#getTypedText()} (REQ-IN-008, REQ-IN-018, ADR-0205, ADR-0550).
 *
 * <p>
 * The characters come from the keyboard layout of the player, so a capital, an accent or a symbol arrives as typed, and
 * a held key repeats; {@link TypedText#applyTo(StringBuilder)} appends and erases them as code points, so a character
 * outside the Basic Multilingual Plane counts for one. The keys that confirm and clear are actions bound to key codes,
 * as in any game. The field takes at most {@link #MAX_LENGTH} characters and ignores the typed text once confirmed. The
 * update step calls {@link #update()} after {@link InputState#advance()}.
 * </p>
 *
 * <p>
 * The field starts the {@link TextEntry} of the platform while it takes the name, which shows the on-screen keyboard of
 * a phone and lets a Japanese player compose: the game draws the text being composed ({@link #getComposition()}) at the
 * end of the name, and tells where with {@link TextEntry#setCaret(double, double, double)}.
 * </p>
 *
 * <p>
 * The field is offered only while the player can type (REQ-PLATFORM-005, ADR-0293): a platform without a text entry is
 * asked its {@link HardwareKeyboard} at each step ({@link #isOffered()}); while no keyboard is attached, the step
 * ignores the input and keeps the name, and the game shows no field.
 * </p>
 *
 * @since 11.0.0
 */
public final class NameEntryExample
{
    /** Confirm: ends the entry. */
    public static final Action CONFIRM = new Action(0, "confirm", ActionKind.DIGITAL);
    /** Clear: empties the field. */
    public static final Action CLEAR = new Action(1, "clear", ActionKind.DIGITAL);
    /** Most characters of a name. */
    public static final int MAX_LENGTH = 12;

    /** The bindings of the field. */
    private static final Bindings BINDINGS = new BindingsBuilder().bind(CONFIRM, Key.ENTER)
                                                                  .bind(CLEAR, Key.ESCAPE)
                                                                  .build();

    /** The text entry of the platform, {@code null} if it has none. */
    private final TextEntry entry;
    /** The hardware keyboard of the platform, {@code null} where the platform always has a keyboard. */
    private final HardwareKeyboard keyboard;
    /** The input of the player. */
    private final InputState input = new InputState(BINDINGS);
    /** The name typed, UTF-16, sized for {@link #MAX_LENGTH} characters of the supplementary planes. */
    private final StringBuilder text = new StringBuilder(MAX_LENGTH * 2);
    /** {@code true} once the name is confirmed. */
    private boolean confirmed;

    /**
     * Creates an empty field on a platform.
     *
     * @param platform The platform, asked once for its capabilities (never {@code null}).
     * @throws IllegalArgumentException If {@code platform} is {@code null}.
     */
    public NameEntryExample(Platform platform)
    {
        Checks.notNull(platform, "Platform");
        entry = platform.getCapability(TextEntry.class);
        keyboard = platform.getCapability(HardwareKeyboard.class);
    }

    /**
     * Tells whether the field is offered: the platform has a text entry, or a keyboard is attached, or the platform
     * does not tell (it always has one). Asked at each step, so a keyboard plugged in or out is followed at once.
     *
     * @return {@code true} if the player can type the name now.
     */
    public boolean isOffered()
    {
        return entry != null || keyboard == null || keyboard.isAttached();
    }

    /**
     * Applies one update step of the field, after {@link InputState#advance()}: what was typed and erased in the step
     * is applied to the name, then the clear key acts, then the confirmation. Nothing while the field is not offered
     * ({@link #isOffered()}) or once the name is confirmed.
     */
    public void update()
    {
        if (!confirmed && isOffered())
        {
            input.getTypedText().applyTo(text);
            if (input.wasPressed(CLEAR))
            {
                text.setLength(0);
            }
            else if (getLength() > MAX_LENGTH)
            {
                text.setLength(text.offsetByCodePoints(0, MAX_LENGTH));
            }
            confirmed = input.wasPressed(CONFIRM) && !text.isEmpty();
            follow();
        }
    }

    /**
     * Starts the text entry with the field, and stops it once the name is confirmed.
     */
    private void follow()
    {
        if (entry != null && confirmed)
        {
            entry.stop();
        }
        else if (entry != null && !entry.isStarted())
        {
            entry.start();
        }
    }

    /**
     * Returns the text the player composes with the input method, not in the name yet, to draw after it.
     *
     * @return The composition, inactive if there is none.
     */
    public Composition getComposition()
    {
        return input.getComposition();
    }

    /**
     * Returns the input state, to attach the devices to.
     *
     * @return The input of the player.
     */
    public InputState getInput()
    {
        return input;
    }

    /**
     * Returns the name typed so far.
     *
     * @return The name, empty at the start (a new text at each call).
     */
    public String getName()
    {
        return text.toString();
    }

    /**
     * Returns the number of characters of the name, a character outside the Basic Multilingual Plane counting for one.
     *
     * @return The number of characters, from {@code 0} to {@link #MAX_LENGTH}.
     */
    public int getLength()
    {
        return text.codePointCount(0, text.length());
    }

    /**
     * Tells whether the name was confirmed.
     *
     * @return {@code true} once {@code ENTER} was pressed on a name of at least one character.
     */
    public boolean isConfirmed()
    {
        return confirmed;
    }
}
