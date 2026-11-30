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
import com.b3dgs.lionengine.input.InputCodes;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;

/**
 * A settings menu that binds the key a player presses: key capture with {@link InputState#getPressedCode()}
 * (REQ-IN-006, ADR-0109).
 *
 * <p>
 * The menu waits for {@code ENTER} ("change the jump key"), then captures: the next step that reports a pressed code
 * gives the new key, whether or not an action is bound to it, and the bindings are built again with it and swapped in
 * with {@link InputState#setBindings(Bindings)}. The {@code ENTER} press that started the capture belongs to the step
 * that read it, so it is never captured; {@code ESCAPE} cancels. While capturing, the menu ignores its actions. The
 * update step calls {@link #update()} after {@link InputState#advance()}; nothing is allocated except when the
 * bindings are built again.
 * </p>
 *
 * @since 11.0.0
 */
public final class KeyCaptureExample
{
    /** Jump: the action whose key is chosen. */
    public static final Action JUMP = new Action(0, "jump", ActionKind.DIGITAL);
    /** Change: starts the capture of the jump key. */
    public static final Action CHANGE = new Action(1, "change", ActionKind.DIGITAL);

    /**
     * Builds the bindings with a jump key.
     *
     * @param jump The jump key.
     * @return The bindings.
     */
    private static Bindings bindings(int jump)
    {
        return new BindingsBuilder().bind(JUMP, jump).bind(CHANGE, Key.ENTER).build();
    }

    /** The input of the player. */
    private final InputState input = new InputState(bindings(Key.SPACE));
    /** The jump key. */
    private int jumpKey = Key.SPACE;
    /** {@code true} while capturing. */
    private boolean capturing;

    /**
     * Creates the menu, the jump on {@code SPACE}.
     */
    public KeyCaptureExample()
    {
        // The fields are initialized above.
    }

    /**
     * Applies one update step of the menu, after {@link InputState#advance()}.
     */
    public void update()
    {
        final int code = input.getPressedCode();
        if (!capturing)
        {
            capturing = input.wasPressed(CHANGE);
        }
        else if (code != InputState.NO_CODE)
        {
            capture(code);
        }
    }

    /**
     * Binds the jump to a key, unless it is {@code ESCAPE}, and ends the capture.
     *
     * @param code The key pressed.
     */
    private void capture(int code)
    {
        if (code != Key.ESCAPE)
        {
            jumpKey = code;
            input.setBindings(bindings(jumpKey));
        }
        capturing = false;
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
     * Tells whether the menu waits for a key.
     *
     * @return {@code true} while capturing.
     */
    public boolean isCapturing()
    {
        return capturing;
    }

    /**
     * Returns the name of the jump key, as a bindings file writes it.
     *
     * @return The name, such as {@code KEY_SPACE}.
     */
    public String getJumpKeyName()
    {
        return InputCodes.getName(jumpKey);
    }
}
