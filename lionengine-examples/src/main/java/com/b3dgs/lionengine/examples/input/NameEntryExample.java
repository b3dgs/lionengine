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

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.TypedText;
import com.b3dgs.lionengine.platform.HardwareKeyboard;
import com.b3dgs.lionengine.platform.Platform;

/**
 * A name entry field: the player types a name, {@code BACKSPACE} erases the last character, {@code ENTER} confirms and
 * {@code ESCAPE} clears it, with the typed text of {@link InputState#getTypedText()} (REQ-IN-008, ADR-0205).
 *
 * <p>
 * The characters come from the keyboard layout of the player, so a capital, an accent or a symbol arrives as typed, and
 * a held key repeats; they are read as code points, so a character outside the Basic Multilingual Plane counts for one
 * and is erased at once. The keys that edit the field are actions bound to key codes, as in any game: the typed text
 * never carries backspace or enter. The field takes at most {@link #MAX_LENGTH} characters and ignores the typed text
 * once confirmed. The update step calls {@link #update()} after {@link InputState#advance()}; the text lives in a
 * preallocated builder, so a step allocates nothing.
 * </p>
 *
 * <p>
 * The field is offered only while the player can type (REQ-PLATFORM-005, ADR-0293): on Android the typed text comes
 * from a hardware keyboard only, so the field asks the {@link HardwareKeyboard} capability of the platform at each step
 * ({@link #isOffered()}); while it says no keyboard is attached, the step ignores the input and keeps the name, and the
 * game shows no field. A platform without the capability, a desktop, always has a keyboard: the field is always
 * offered there.
 * </p>
 *
 * @since 11.0.0
 */
public final class NameEntryExample
{
    /** Erase: removes the last character. */
    public static final Action ERASE = new Action(0, "erase", ActionKind.DIGITAL);
    /** Confirm: ends the entry. */
    public static final Action CONFIRM = new Action(1, "confirm", ActionKind.DIGITAL);
    /** Clear: empties the field. */
    public static final Action CLEAR = new Action(2, "clear", ActionKind.DIGITAL);
    /** Most characters of a name. */
    public static final int MAX_LENGTH = 12;

    /** The bindings of the field. */
    private static final Bindings BINDINGS = new BindingsBuilder().bind(ERASE, Key.BACKSPACE)
                                                                  .bind(CONFIRM, Key.ENTER)
                                                                  .bind(CLEAR, Key.ESCAPE)
                                                                  .build();

    /** The hardware keyboard of the platform, {@code null} where the platform always has a keyboard. */
    private final HardwareKeyboard keyboard;
    /** The input of the player. */
    private final InputState input = new InputState(BINDINGS);
    /** The name typed, UTF-16, sized for {@link #MAX_LENGTH} characters of the supplementary planes. */
    private final StringBuilder text = new StringBuilder(MAX_LENGTH * 2);
    /** Number of characters (code points) of the name. */
    private int length;
    /** {@code true} once the name is confirmed. */
    private boolean confirmed;

    /**
     * Creates an empty field on a platform.
     *
     * @param platform The platform, asked once for its {@link HardwareKeyboard} capability (never {@code null}).
     * @throws IllegalArgumentException If {@code platform} is {@code null}.
     */
    public NameEntryExample(Platform platform)
    {
        if (platform == null)
        {
            throw new IllegalArgumentException("Missing platform");
        }
        keyboard = platform.getCapability(HardwareKeyboard.class);
    }

    /**
     * Tells whether the field is offered: a keyboard is attached, or the platform does not tell (it always has one).
     * Asked at each step, so a keyboard plugged in or out is followed at once.
     *
     * @return {@code true} if the player can type the name now.
     */
    public boolean isOffered()
    {
        return keyboard == null || keyboard.isAttached();
    }

    /**
     * Applies one update step of the field, after {@link InputState#advance()}: the characters typed in the step are
     * appended in order, then the erase and clear keys act, then the confirmation. Nothing while the field is not
     * offered ({@link #isOffered()}) or once the name is confirmed.
     */
    public void update()
    {
        if (!confirmed && isOffered())
        {
            final TypedText typed = input.getTypedText();
            final int taken = Math.min(typed.getCount(), MAX_LENGTH - length);
            for (int i = 0; i < taken; i++)
            {
                text.appendCodePoint(typed.get(i));
            }
            length += taken;
            if (input.wasPressed(CLEAR))
            {
                text.setLength(0);
                length = 0;
            }
            else if (input.wasPressed(ERASE) && length > 0)
            {
                text.setLength(text.offsetByCodePoints(text.length(), -1));
                length--;
            }
            confirmed = input.wasPressed(CONFIRM) && length > 0;
        }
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
        return length;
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
