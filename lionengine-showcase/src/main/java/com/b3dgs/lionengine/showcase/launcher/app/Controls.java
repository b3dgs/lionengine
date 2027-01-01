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
package com.b3dgs.lionengine.showcase.launcher.app;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.showcase.MenuInput;

/**
 * The input of the launcher, the same actions for the keyboard, the mouse, a finger and the gamepads. A direction held
 * goes on from game to game.
 */
final class Controls
{
    /** Stick of a gamepad, horizontal: {@code -1} left, {@code 1} right. */
    static final Action STICK = new Action(0, "stick", ActionKind.ANALOG);
    /** Previous game. */
    static final Action LEFT = new Action(6, "left", ActionKind.DIGITAL);
    /** Next game. */
    static final Action RIGHT = new Action(7, "right", ActionKind.DIGITAL);
    /** Plays the chosen game. */
    static final Action PLAY = new Action(1, "play", ActionKind.DIGITAL);
    /** Next language. */
    static final Action LANGUAGE = new Action(2, "language", ActionKind.DIGITAL);
    /** Next screen mode. */
    static final Action DISPLAY = new Action(3, "display", ActionKind.DIGITAL);
    /** Leaves the launcher. */
    static final Action QUIT = new Action(4, "quit", ActionKind.DIGITAL);
    /** Mouse button or finger. */
    static final Action CLICK = new Action(5, "click", ActionKind.DIGITAL);

    /** Share of the range of a stick from which it gives a direction. */
    private static final double THRESHOLD = 0.5;
    /** Time a direction is held before it repeats, in seconds. */
    private static final double DELAY = 0.45;
    /** Time between two repeats, in seconds. */
    private static final double PERIOD = 0.14;

    /**
     * Creates the bindings.
     *
     * @return The bindings.
     */
    static Bindings createBindings()
    {
        return new BindingsBuilder().bind(STICK, GamepadAxis.LEFT_X)
                                    .bind(LEFT, Key.LEFT)
                                    .bind(LEFT, GamepadButton.DPAD_LEFT)
                                    .bind(LEFT, PointerButton.WHEEL_UP)
                                    .bind(RIGHT, Key.RIGHT)
                                    .bind(RIGHT, GamepadButton.DPAD_RIGHT)
                                    .bind(RIGHT, PointerButton.WHEEL_DOWN)
                                    .bind(PLAY, Key.ENTER, Key.SPACE)
                                    .bind(PLAY, GamepadButton.A, GamepadButton.START)
                                    .bind(LANGUAGE, Key.L)
                                    .bind(LANGUAGE, GamepadButton.X)
                                    .bind(DISPLAY, Key.F)
                                    .bind(DISPLAY, GamepadButton.Y)
                                    .bind(QUIT, Key.ESCAPE, Key.BACK)
                                    .bind(QUIT, GamepadButton.B, GamepadButton.BACK)
                                    .bind(CLICK, PointerButton.LEFT)
                                    .build();
    }

    /**
     * Returns the direction of two opposite actions.
     *
     * @param left {@code true} for the left.
     * @param right {@code true} for the right.
     * @return {@code -1}, {@code 0} or {@code 1}.
     */
    private static int direction(boolean left, boolean right)
    {
        int direction = 0;
        if (left != right)
        {
            direction = right ? 1 : -1;
        }
        return direction;
    }

    /** The input. */
    private final MenuInput input = new MenuInput(createBindings());
    /** Direction held at the last step: {@code -1}, {@code 0} or {@code 1}. */
    private int held;
    /** Time before the direction held repeats, in seconds. */
    private double repeat;

    /**
     * Creates the controls.
     */
    Controls()
    {
        super();
    }

    /**
     * Returns the move to make at this step, once per step: the direction pressed, or the one held long enough.
     *
     * @param seconds The duration of the step, in seconds.
     * @return {@code -1}, {@code 0} or {@code 1}.
     */
    int pollMove(double seconds)
    {
        final InputState state = input.getState();
        final double stick = state.getValue(STICK);
        final int pushed = direction(stick <= -THRESHOLD, stick >= THRESHOLD);
        final int direction = pushed == 0 ? direction(state.isDown(LEFT), state.isDown(RIGHT)) : pushed;
        // A key pressed and released between two steps is down at neither: only its press tells it.
        int move = direction(state.wasPressed(LEFT), state.wasPressed(RIGHT));
        repeat -= seconds;
        if (move != 0)
        {
            repeat = DELAY;
        }
        else if (direction != held)
        {
            move = pushed;
            repeat = DELAY;
        }
        else if (repeat <= 0.0)
        {
            move = direction;
            repeat = PERIOD;
        }
        held = direction;
        return move;
    }

    /**
     * Returns the input.
     *
     * @return The input.
     */
    MenuInput getInput()
    {
        return input;
    }
}
