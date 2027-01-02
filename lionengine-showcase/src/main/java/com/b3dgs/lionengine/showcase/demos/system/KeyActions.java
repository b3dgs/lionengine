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
package com.b3dgs.lionengine.showcase.demos.system;

import java.util.HashMap;
import java.util.Map;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputCodes;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.showcase.demos.DemoControls;

/**
 * One action for each key shown, so that the bindings of the game tell which ones are down.
 *
 * @since 11.0.0
 */
final class KeyActions
{
    /** The buttons and the axes of the mouse and of a gamepad. */
    private static final int[] BUTTONS =
    {
        PointerButton.LEFT, PointerButton.RIGHT, PointerButton.MIDDLE, PointerButton.WHEEL_UP, PointerButton.WHEEL_DOWN,
        GamepadButton.A, GamepadButton.B, GamepadButton.X, GamepadButton.Y, GamepadButton.LEFT_SHOULDER,
        GamepadButton.RIGHT_SHOULDER, GamepadButton.LEFT_STICK, GamepadButton.RIGHT_STICK, GamepadButton.DPAD_UP,
        GamepadButton.DPAD_DOWN, GamepadButton.DPAD_LEFT, GamepadButton.DPAD_RIGHT, GamepadButton.START,
        GamepadButton.BACK, GamepadAxis.LEFT_X, GamepadAxis.LEFT_Y, GamepadAxis.RIGHT_X, GamepadAxis.RIGHT_Y,
        GamepadAxis.LEFT_TRIGGER, GamepadAxis.RIGHT_TRIGGER
    };

    /** The actions, by code. */
    private final Map<Integer, Action> actions = new HashMap<>();

    /**
     * Creates the actions.
     */
    KeyActions()
    {
        super();
    }

    /**
     * Returns bindings with the actions added.
     *
     * @param source The bindings of the game.
     * @return The bindings of the game and those of the actions.
     */
    Bindings extend(Bindings source)
    {
        final BindingsBuilder builder = new BindingsBuilder(source);
        int id = DemoControls.CLICK.id() + 1;
        for (final int[] row : KeyboardView.CODES)
        {
            for (final int code : row)
            {
                bind(builder, id, code);
                id++;
            }
        }
        for (final int code : BUTTONS)
        {
            bind(builder, id, code);
            id++;
        }
        return builder.build();
    }

    /**
     * Adds an action.
     *
     * @param builder The bindings.
     * @param id The number of the action.
     * @param code The code of the key, the button or the axis.
     */
    private void bind(BindingsBuilder builder, int id, int code)
    {
        final String name = InputCodes.getName(code);
        final Action action = InputCodes.isAxis(code) ? Action.analog(id, name) : Action.digital(id, name);
        actions.put(Integer.valueOf(code), action);
        builder.bind(action, code);
    }

    /**
     * Returns the action of a code.
     *
     * @param code The code.
     * @return The action.
     */
    Action get(int code)
    {
        return actions.get(Integer.valueOf(code));
    }

    /**
     * Returns the actions of codes.
     *
     * @param codes The codes.
     * @return The actions, in the same order.
     */
    Action[] getAll(int... codes)
    {
        final Action[] found = new Action[codes.length];
        for (int i = 0; i < codes.length; i++)
        {
            found[i] = get(codes[i]);
        }
        return found;
    }
}
