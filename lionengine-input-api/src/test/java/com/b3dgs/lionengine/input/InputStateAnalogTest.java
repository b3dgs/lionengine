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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Test the analog actions of {@link InputState}: key signs, the largest-magnitude rule, the radial dead zone and its
 * rescale, triggers, clamping and the value per step (REQ-IN-001, REQ-IN-004, ADR-0035, ADR-0098).
 */
final class InputStateAnalogTest
{
    /** Tolerance of the computed values. */
    private static final double EPSILON = 1E-12;
    /** Horizontal move, analog. */
    private static final Action MOVE_X = new Action(0, "move_x", ActionKind.ANALOG);
    /** Vertical move, analog. */
    private static final Action MOVE_Y = new Action(1, "move_y", ActionKind.ANALOG);
    /** Throttle, analog. */
    private static final Action THROTTLE = new Action(2, "throttle", ActionKind.ANALOG);
    /** Jump, digital. */
    private static final Action JUMP = new Action(3, "jump", ActionKind.DIGITAL);
    /** Dead zone of the stick and the trigger of the tests. */
    private static final double DEAD_ZONE = 0.2;

    /**
     * Creates the bindings of the tests: keys with signs, the left stick and the right trigger with {@link #DEAD_ZONE}.
     *
     * @return The bindings.
     */
    private static Bindings bindings()
    {
        return new BindingsBuilder().bindNegative(MOVE_X, Key.LEFT)
                                    .bind(MOVE_X, Key.RIGHT)
                                    .bindAxis(MOVE_X, GamepadAxis.LEFT_X, 1, DEAD_ZONE)
                                    .bindNegative(MOVE_Y, Key.UP)
                                    .bind(MOVE_Y, Key.DOWN)
                                    .bindAxis(MOVE_Y, GamepadAxis.LEFT_Y, -1, DEAD_ZONE)
                                    .bindAxis(THROTTLE, GamepadAxis.RIGHT_TRIGGER, 1, DEAD_ZONE)
                                    .bind(JUMP, Key.SPACE)
                                    .build();
    }

    /**
     * Sets the left stick and runs one step.
     *
     * @param state The state.
     * @param x The raw horizontal value.
     * @param y The raw vertical value.
     */
    private static void stick(InputState state, double x, double y)
    {
        state.setAxis(GamepadAxis.LEFT_X, x);
        state.setAxis(GamepadAxis.LEFT_Y, y);
        state.advance();
    }

    /**
     * A key gives its sign while held; two keys of opposite signs give the first in binding order.
     */
    @Test
    void testKeySigns()
    {
        final InputState state = new InputState(bindings());

        state.advance();
        assertEquals(0.0, state.getValue(MOVE_X));

        state.press(Key.LEFT);
        state.advance();
        assertEquals(-1.0, state.getValue(MOVE_X));

        state.press(Key.RIGHT);
        state.advance();
        assertEquals(-1.0, state.getValue(MOVE_X));

        state.release(Key.LEFT);
        state.advance();
        assertEquals(1.0, state.getValue(MOVE_X));

        state.release(Key.RIGHT);
        state.press(Key.DOWN);
        state.advance();
        assertEquals(0.0, state.getValue(MOVE_X));
        assertEquals(1.0, state.getValue(MOVE_Y));
    }

    /**
     * The radial dead zone of a stick: at or below it both axes give 0, above it the magnitude is rescaled in the
     * direction of the stick and capped at 1; the sign of a binding inverts its axis.
     *
     * @param x The raw horizontal value.
     * @param y The raw vertical value.
     * @param expectedX The expected horizontal value.
     * @param expectedY The expected vertical value (the axis is bound inverted).
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0.0, 0.0, 0.0, 0.0", "0.12, 0.16, 0.0, 0.0", "0.19, 0.0, 0.0, 0.0", "0.3, 0.4, 0.225, -0.3",
        "0.6, 0.8, 0.6, -0.8", "-0.6, -0.8, -0.6, 0.8", "1.0, 0.0, 1.0, 0.0", "0.6, 0.0, 0.5, 0.0",
        "0.0, -0.6, 0.0, 0.5", "1.0, 1.0, 0.7071067811865475, -0.7071067811865475"
    })
    void testRadialDeadZone(double x, double y, double expectedX, double expectedY)
    {
        final InputState state = new InputState(bindings());

        stick(state, x, y);

        assertEquals(expectedX, state.getValue(MOVE_X), EPSILON);
        assertEquals(expectedY, state.getValue(MOVE_Y), EPSILON);
    }

    /**
     * The default dead zone, 0.15, applies to an axis bound without one, radially: the other axis of the stick lifts
     * the magnitude above it.
     */
    @Test
    void testDefaultDeadZone()
    {
        final Bindings bindings = new BindingsBuilder().bind(MOVE_X, GamepadAxis.RIGHT_X).build();
        final InputState state = new InputState(bindings);

        state.setAxis(GamepadAxis.RIGHT_X, 0.15);
        state.advance();
        assertEquals(0.0, state.getValue(MOVE_X));

        state.setAxis(GamepadAxis.RIGHT_Y, 0.1);
        state.advance();
        final double magnitude = Math.hypot(0.15, 0.1);
        final double rescaled = (magnitude - Bindings.DEFAULT_DEAD_ZONE) / (1.0 - Bindings.DEFAULT_DEAD_ZONE);
        assertEquals(0.15 * rescaled / magnitude, state.getValue(MOVE_X), EPSILON);

        state.setAxis(GamepadAxis.RIGHT_X, 0.575);
        state.setAxis(GamepadAxis.RIGHT_Y, 0.0);
        state.advance();
        assertEquals(0.5, state.getValue(MOVE_X), EPSILON);
    }

    /**
     * A trigger takes its dead zone on its own value and gives [0, 1].
     *
     * @param raw The raw value.
     * @param expected The expected value.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0.0, 0.0", "0.2, 0.0", "0.6, 0.5", "1.0, 1.0", "-0.5, 0.0", "3.0, 1.0"
    })
    void testTrigger(double raw, double expected)
    {
        final InputState state = new InputState(bindings());

        state.setAxis(GamepadAxis.RIGHT_TRIGGER, raw);
        state.advance();

        assertEquals(expected, state.getValue(THROTTLE), EPSILON);
    }

    /**
     * The binding of largest magnitude wins: a held key over a partly pushed stick, a stick pushed the other way over
     * no key.
     */
    @Test
    void testLargestMagnitude()
    {
        final InputState state = new InputState(bindings());

        state.press(Key.RIGHT);
        stick(state, -0.6, 0.0);
        assertEquals(1.0, state.getValue(MOVE_X));

        state.release(Key.RIGHT);
        state.advance();
        assertEquals(-0.5, state.getValue(MOVE_X), EPSILON);

        state.press(Key.LEFT);
        stick(state, 1.0, 0.0);
        assertEquals(-1.0, state.getValue(MOVE_X));
    }

    /**
     * Raw values are clamped: a stick axis to [-1, 1].
     */
    @Test
    void testClamp()
    {
        final InputState state = new InputState(bindings());

        stick(state, 5.0, 0.0);
        assertEquals(1.0, state.getValue(MOVE_X));

        stick(state, Double.NEGATIVE_INFINITY, 0.0);
        assertEquals(-1.0, state.getValue(MOVE_X));
    }

    /**
     * A value belongs to the step: it changes at the next advance, and a press and release before one step leave it at
     * 0.
     */
    @Test
    void testValuePerStep()
    {
        final InputState state = new InputState(bindings());

        state.setAxis(GamepadAxis.LEFT_X, 0.6);
        assertEquals(0.0, state.getValue(MOVE_X));
        state.advance();
        assertEquals(0.5, state.getValue(MOVE_X), EPSILON);

        state.setAxis(GamepadAxis.LEFT_X, 0.0);
        state.press(Key.RIGHT);
        state.release(Key.RIGHT);
        assertEquals(0.5, state.getValue(MOVE_X), EPSILON);
        state.advance();
        assertEquals(0.0, state.getValue(MOVE_X));
    }

    /**
     * Rebinding keeps the value of an analog action declared by both bindings until the next step, starts a new one
     * at 0, and takes the new codes at the next step.
     */
    @Test
    void testRebinding()
    {
        final InputState state = new InputState(bindings());
        state.press(Key.LEFT);
        state.advance();

        final Bindings swapped = new BindingsBuilder().bind(MOVE_X, Key.LEFT)
                                                      .bindNegative(new Action(4, "turn", ActionKind.ANALOG), Key.LEFT)
                                                      .build();
        state.setBindings(swapped);
        assertEquals(-1.0, state.getValue(MOVE_X));
        final Action turn = swapped.getActions().get(1);
        assertEquals(0.0, state.getValue(turn));

        state.advance();
        assertEquals(1.0, state.getValue(MOVE_X));
        assertEquals(-1.0, state.getValue(turn));
    }

    /**
     * Digital, undeclared and missing actions are not read as analog; axes are not pressed; invalid values are
     * refused.
     */
    @Test
    void testInvalid()
    {
        final InputState state = new InputState(bindings());
        final Action undeclared = new Action(9, "undeclared", ActionKind.ANALOG);

        final IllegalArgumentException digital = assertThrows(IllegalArgumentException.class,
                                                              () -> state.getValue(JUMP));
        assertEquals(InputState.ERROR_NOT_ANALOG + JUMP, digital.getMessage());
        final IllegalArgumentException missing = assertThrows(IllegalArgumentException.class,
                                                              () -> state.getValue(undeclared));
        assertEquals(InputState.ERROR_UNDECLARED + undeclared, missing.getMessage());
        assertThrows(IllegalArgumentException.class, () -> state.getValue(null));
        assertThrows(IllegalArgumentException.class, () -> state.isDown(MOVE_X));
        final IllegalArgumentException axis = assertThrows(IllegalArgumentException.class,
                                                           () -> state.press(GamepadAxis.LEFT_X));
        assertEquals(InputCodes.ERROR_NOT_BUTTON + "GAMEPAD_AXIS_LEFT_X", axis.getMessage());
        assertThrows(IllegalArgumentException.class, () -> state.release(GamepadAxis.LEFT_TRIGGER));
        final IllegalArgumentException button = assertThrows(IllegalArgumentException.class,
                                                             () -> state.setAxis(Key.A, 0.5));
        assertEquals(InputCodes.ERROR_NOT_AXIS + Key.A, button.getMessage());
        assertThrows(IllegalArgumentException.class, () -> state.setAxis(GamepadAxis.LEFT_X, Double.NaN));
    }
}
