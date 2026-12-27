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

import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.InputCodes;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;

/**
 * A settings menu that binds the key a player presses, then saves the bindings and loads them again: key capture with
 * {@link InputState#getPressedCode()} and {@link InputState#getPushedAxis()} (REQ-IN-001, REQ-IN-006, ADR-0111,
 * ADR-0465, ADR-0472).
 *
 * <p>
 * The menu waits for {@code ENTER} ("change the jump key"), then captures: the next step that reports a pressed code
 * gives the new key, whether or not an action is bound to it, and the bindings are built again from the current ones
 * with it ({@link BindingsBuilder#BindingsBuilder(Bindings)}) and swapped in with
 * {@link InputState#setBindings(Bindings)}. The {@code ENTER} press that started the capture belongs to the step
 * that read it, so it is never captured; {@code ESCAPE} cancels. While capturing, the menu ignores its actions. The
 * update step calls {@link #update()} after {@link InputState#advance()}; nothing is allocated except when the
 * bindings are built again.
 * </p>
 *
 * <p>
 * A trigger or a stick is captured like a button, a stick with the half the player pushes. The menu shows what the key
 * prints on the keyboard of the player ({@link InputDevice#getKeyCharacter(int)}), the label of the code
 * ({@link InputCodes#getLabel(int)}) where the keyboard does not tell it ({@link #getJumpLabel(InputDevice)}).
 * </p>
 *
 * <p>
 * {@link #save()} gives the content of the file of the player, {@link #load(byte[])} reads it over
 * {@link #DEFAULTS}: an action added to the game after the save keeps its default key.
 * </p>
 *
 * @since 11.0.0
 */
public final class KeyCaptureExample
{
    /** Jump: the action whose key is chosen. */
    public static final Action JUMP = Action.digital(0, "jump");
    /** Change: starts the capture of the jump key. */
    public static final Action CHANGE = Action.digital(1, "change");

    /** Bindings of a new player. */
    public static final Bindings DEFAULTS = new BindingsBuilder().bind(JUMP, Key.SPACE).bind(CHANGE, Key.ENTER).build();

    /** End of the label of the negative half of a stick. */
    private static final String NEGATIVE = " -";

    /** The input of the player. */
    private final InputState input = new InputState(DEFAULTS);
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
            capture(code, 1);
        }
        else if (input.getPushedAxis() != InputState.NO_CODE)
        {
            capture(input.getPushedAxis(), input.getPushedSign());
        }
    }

    /**
     * Binds the jump to a key, a button or the half of an axis, unless it is {@code ESCAPE}, and ends the capture.
     *
     * @param code The code pressed or pushed.
     * @param sign The half of an axis, {@code 1} for a button.
     */
    private void capture(int code, int sign)
    {
        if (code != Key.ESCAPE)
        {
            final BindingsBuilder builder = new BindingsBuilder(input.getBindings()).clear(JUMP);
            if (sign < 0)
            {
                builder.bindNegative(JUMP, code);
            }
            else
            {
                builder.bind(JUMP, code);
            }
            input.setBindings(builder.build());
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
        return InputCodes.getName(input.getBindings().getCodes(JUMP)[0]);
    }

    /**
     * Returns the text of the jump key in the menu. Asked when the menu opens or the key changes, not at each frame.
     *
     * @param keyboard The keyboard of the player.
     * @return What the key prints, such as {@code Z}, its label otherwise, such as {@code SPACE}, {@code RT} or
     *         {@code LEFT Y -}.
     */
    public String getJumpLabel(InputDevice keyboard)
    {
        final int code = input.getBindings().getCodes(JUMP)[0];
        String label = keyboard.getKeyCharacter(code);
        if (label == null)
        {
            final String name = InputCodes.getLabel(code);
            label = input.getBindings().getSign(JUMP, code) < 0 ? name + NEGATIVE : name;
        }
        return label;
    }

    /**
     * Writes the bindings of the player.
     *
     * @return The content of the file to save.
     */
    public byte[] save()
    {
        final JsonWriter writer = new JsonWriter();
        input.getBindings().write(writer);
        return writer.toBytes();
    }

    /**
     * Reads the bindings of the player again, over the default ones.
     *
     * @param saved The content of the file.
     * @throws com.b3dgs.lionengine.DefinitionException If it is not a bindings file of this game.
     */
    public void load(byte[] saved)
    {
        input.setBindings(Bindings.read(new JsonReader().read(saved, "bindings.json"), DEFAULTS));
    }
}
