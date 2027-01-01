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
package com.b3dgs.lionengine.showcase.colonnade;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;

/**
 * The actions of the demo and what they are bound to: the walk goes on by itself, and they change it (ADR-0304,
 * ADR-0637).
 *
 * <p>
 * {@link #LEFT} and {@link #RIGHT} move the walker across the walk (the arrows of the same name, {@code A} and
 * {@code D}, or the directional pad), {@link #FASTER} and {@link #SLOWER} change its speed (the up and down arrows,
 * {@code W} and {@code S}, or the directional pad), {@link #STICK_X} and {@link #STICK_Y} are the left stick, which
 * does both, {@link #HOLD} the button of the mouse or the finger that does both ({@link Steering}), and {@link #QUIT}
 * ends the demo (the escape key, the back key of a device or the button {@code B}).
 * </p>
 */
final class Keys
{
    /** Moves the walker to the left. */
    static final Action LEFT = new Action(0, "left", ActionKind.DIGITAL);
    /** Moves the walker to the right. */
    static final Action RIGHT = new Action(1, "right", ActionKind.DIGITAL);
    /** Makes the walk faster. */
    static final Action FASTER = new Action(2, "faster", ActionKind.DIGITAL);
    /** Makes the walk slower. */
    static final Action SLOWER = new Action(3, "slower", ActionKind.DIGITAL);
    /** The stick across the walk, positive to the right. */
    static final Action STICK_X = new Action(SLOWER.id() + 1, "stickX", ActionKind.ANALOG);
    /** The stick along the walk, positive when pushed away. */
    static final Action STICK_Y = new Action(STICK_X.id() + 1, "stickY", ActionKind.ANALOG);
    /** Holds the walk with the mouse or a finger. */
    static final Action HOLD = new Action(STICK_Y.id() + 1, "hold", ActionKind.DIGITAL);
    /** Ends the demo. */
    static final Action QUIT = new Action(HOLD.id() + 1, "quit", ActionKind.DIGITAL);

    /**
     * Creates the bindings of the keyboard, the gamepad and the pointer.
     *
     * @return The bindings of the actions.
     */
    static Bindings createBindings()
    {
        return new BindingsBuilder().bind(LEFT, Key.LEFT, Key.A, GamepadButton.DPAD_LEFT)
                                    .bind(RIGHT, Key.RIGHT, Key.D, GamepadButton.DPAD_RIGHT)
                                    .bind(FASTER, Key.UP, Key.W, GamepadButton.DPAD_UP)
                                    .bind(SLOWER, Key.DOWN, Key.S, GamepadButton.DPAD_DOWN)
                                    .bind(STICK_X, GamepadAxis.LEFT_X)
                                    .bindNegative(STICK_Y, GamepadAxis.LEFT_Y)
                                    .bind(HOLD, PointerButton.LEFT)
                                    .bind(QUIT, Key.ESCAPE, Key.BACK, GamepadButton.B)
                                    .build();
    }

    /**
     * Reads two opposite actions as a direction.
     *
     * @param input The input state.
     * @param less The action of the negative direction.
     * @param more The action of the positive direction.
     * @return {@code -1}, {@code 0} or {@code 1}; {@code 0} when both are held.
     */
    static double axis(InputState input, Action less, Action more)
    {
        double direction = 0.0;
        if (input.isDown(less))
        {
            direction -= 1.0;
        }
        if (input.isDown(more))
        {
            direction += 1.0;
        }
        return direction;
    }

    /**
     * Private constructor.
     */
    private Keys()
    {
        throw new UnsupportedOperationException();
    }
}
