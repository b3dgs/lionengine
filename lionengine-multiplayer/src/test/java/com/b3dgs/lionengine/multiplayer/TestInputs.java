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
package com.b3dgs.lionengine.multiplayer;

import java.util.List;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;

/**
 * The input actions of the tests and a scripted device: three digital actions (a tap, a long hold, a toggle) and two
 * analog actions (a stick and a trigger), driven step by step without devices and without allocation (REQ-MP-009,
 * ADR-0118).
 */
final class TestInputs
{
    /** Jump, tapped. */
    static final Action JUMP = new Action(0, "jump", ActionKind.DIGITAL);
    /** Fire, held. */
    static final Action FIRE = new Action(1, "fire", ActionKind.DIGITAL);
    /** Right, toggled. */
    static final Action RIGHT = new Action(2, "right", ActionKind.DIGITAL);
    /** Steering stick. */
    static final Action STEER = new Action(3, "steer", ActionKind.ANALOG);
    /** Throttle trigger. */
    static final Action THROTTLE = new Action(4, "throttle", ActionKind.ANALOG);
    /** The layout of the schema of the tests. */
    static final List<Action> ACTIONS = List.of(JUMP, FIRE, RIGHT, STEER, THROTTLE);
    /** A device action not in the schema, a menu key. */
    static final Action MENU = new Action(7, "menu", ActionKind.DIGITAL);

    /**
     * Creates the bindings of a device state: the actions of the schema bound to keys and axes without dead zone, and
     * a menu action the schema does not replicate.
     *
     * @return The bindings.
     */
    static Bindings bindings()
    {
        return new BindingsBuilder().bind(JUMP, Key.SPACE)
                                    .bind(FIRE, Key.F)
                                    .bind(RIGHT, Key.RIGHT)
                                    .bindAxis(STEER, GamepadAxis.LEFT_X, 1, 0.0)
                                    .bindAxis(THROTTLE, GamepadAxis.RIGHT_TRIGGER, 1, 0.0)
                                    .bind(MENU, Key.ESCAPE)
                                    .build();
    }

    /**
     * A scripted player: at each step, presses and releases keys and moves axes of a device state, then advances it,
     * as the loop of a game does before the scene update.
     */
    static final class Script
    {
        /** Ticks between two taps of jump. */
        private final int tapPeriod;
        /** Ticks of a cycle of fire. */
        private final int firePeriod;
        /** Ticks fire is held in its cycle. */
        private final int fireHeld;
        /** Ticks between two toggles of right. */
        private final int togglePeriod;
        /** The device state. */
        private final InputState state = new InputState(bindings());
        /** The step. */
        private int step;
        /** {@code true} to stop the script, releasing everything. */
        private boolean resting;

        /**
         * Creates a script.
         *
         * @param tapPeriod Ticks between two taps of jump.
         * @param firePeriod Ticks of a cycle of fire.
         * @param fireHeld Ticks fire is held in its cycle.
         * @param togglePeriod Ticks between two toggles of right.
         */
        Script(int tapPeriod, int firePeriod, int fireHeld, int togglePeriod)
        {
            this.tapPeriod = tapPeriod;
            this.firePeriod = firePeriod;
            this.fireHeld = fireHeld;
            this.togglePeriod = togglePeriod;
        }

        /**
         * Returns the device state.
         *
         * @return The state.
         */
        InputState getState()
        {
            return state;
        }

        /**
         * Stops the script: everything is released at the next step and stays at rest.
         */
        void rest()
        {
            resting = true;
        }

        /**
         * Runs one step of the script and advances the device state.
         */
        void step()
        {
            if (resting)
            {
                state.release(Key.F);
                state.release(Key.RIGHT);
                state.setAxis(GamepadAxis.LEFT_X, 0.0);
                state.setAxis(GamepadAxis.RIGHT_TRIGGER, 0.0);
            }
            else
            {
                play();
            }
            state.advance();
            step++;
        }

        /**
         * Plays the script for the current step.
         */
        private void play()
        {
            if (step % tapPeriod == 0)
            {
                state.press(Key.SPACE);
                state.release(Key.SPACE);
            }
            final int phase = step % firePeriod;
            if (phase == 0)
            {
                state.press(Key.F);
            }
            else if (phase == fireHeld)
            {
                state.release(Key.F);
            }
            if (step % togglePeriod == 0)
            {
                if (step / togglePeriod % 2 == 0)
                {
                    state.press(Key.RIGHT);
                }
                else
                {
                    state.release(Key.RIGHT);
                }
            }
            state.setAxis(GamepadAxis.LEFT_X, Math.sin(step * 0.05));
            state.setAxis(GamepadAxis.RIGHT_TRIGGER, step % 60 / 59.0);
        }
    }

    /**
     * Private constructor.
     */
    private TestInputs()
    {
        throw new UnsupportedOperationException();
    }
}
