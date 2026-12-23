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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Test {@link BindingsBuilder} and the bindings built in code (REQ-IN-001, ADR-0096).
 */
final class BindingsBuilderTest
{
    /** Digital action. */
    private static final Action JUMP = new Action(0, "jump", ActionKind.DIGITAL);
    /** Digital action with a sparse id. */
    private static final Action FIRE = new Action(7, "fire", ActionKind.DIGITAL);
    /** Analog action. */
    private static final Action MOVE = new Action(2, "move", ActionKind.ANALOG);

    /**
     * Several codes per action and several actions per code, in binding order.
     */
    @Test
    void testBind()
    {
        final Bindings bindings = new BindingsBuilder().bind(JUMP, Key.SPACE)
                                                       .bind(JUMP, Key.W)
                                                       .bind(JUMP, GamepadButton.A)
                                                       .bind(FIRE, Key.SPACE)
                                                       .bind(FIRE, PointerButton.LEFT)
                                                       .build();

        assertEquals(List.of(JUMP, FIRE), bindings.getActions());
        assertArrayEquals(new int[]
        {
            Key.SPACE, Key.W, GamepadButton.A
        }, bindings.getCodes(JUMP));
        assertArrayEquals(new int[]
        {
            Key.SPACE, PointerButton.LEFT
        }, bindings.getCodes(FIRE));
        assertArrayEquals(new int[]
        {
            JUMP.id(), FIRE.id()
        }, bindings.getActionIds(Key.SPACE));
        assertEquals(0, bindings.getActionIds(Key.A).length);
        assertEquals(8, bindings.getIdLimit());
        assertSame(FIRE, bindings.getAction(7));
        assertNull(bindings.getAction(1));
    }

    /**
     * More codes than the initial capacity of an action.
     */
    @Test
    void testManyCodes()
    {
        final BindingsBuilder builder = new BindingsBuilder();
        for (int i = 0; i < Key.NAMES.length; i++)
        {
            builder.bind(JUMP, Key.FIRST + i);
        }

        assertEquals(Key.NAMES.length, builder.build().getCodes(JUMP).length);
    }

    /**
     * A declared action without code, an analog action declared without code, and no action at all.
     */
    @Test
    void testDeclare()
    {
        final Bindings bindings = new BindingsBuilder().declare(JUMP).declare(MOVE).declare(JUMP).build();

        assertEquals(List.of(JUMP, MOVE), bindings.getActions());
        assertEquals(0, bindings.getCodes(JUMP).length);
        assertEquals(0, bindings.getCodes(MOVE).length);
        assertTrue(bindings.contains(MOVE));
        assertFalse(bindings.contains(FIRE));
        assertFalse(bindings.contains(null));
        assertFalse(bindings.contains(new Action(0, "other", ActionKind.DIGITAL)));
        assertEquals(0, new BindingsBuilder().build().getIdLimit());
    }

    /**
     * The built bindings and their codes are copies.
     */
    @Test
    void testCopies()
    {
        final BindingsBuilder builder = new BindingsBuilder().bind(JUMP, Key.SPACE);
        final Bindings first = builder.build();
        builder.bind(JUMP, Key.W);
        first.getCodes(JUMP)[0] = Key.A;

        assertArrayEquals(new int[]
        {
            Key.SPACE
        }, first.getCodes(JUMP));
        assertEquals(2, builder.build().getCodes(JUMP).length);
        final List<Action> actions = first.getActions();
        assertThrows(UnsupportedOperationException.class, () -> actions.add(FIRE));
    }

    /**
     * Conflicting declarations are refused.
     */
    @Test
    void testConflicts()
    {
        final BindingsBuilder builder = new BindingsBuilder().declare(JUMP);
        final Action sameId = new Action(0, "other", ActionKind.DIGITAL);
        final Action sameName = new Action(1, "jump", ActionKind.DIGITAL);

        assertThrows(IllegalArgumentException.class, () -> builder.declare(sameId));
        assertThrows(IllegalArgumentException.class, () -> builder.declare(sameName));
        assertThrows(IllegalArgumentException.class, () -> builder.declare(null));
    }

    /**
     * Invalid bindings are refused: unknown code, repeated code, a sign -1 of a button on a digital action, a sign
     * other than -1 or 1, a dead zone on a button or outside [0, 1).
     */
    @Test
    void testInvalidBind()
    {
        final BindingsBuilder builder = new BindingsBuilder().bind(JUMP, Key.SPACE);

        final IllegalArgumentException repeated = assertThrows(IllegalArgumentException.class,
                                                               () -> builder.bind(JUMP, Key.SPACE));
        assertEquals(Bindings.ERROR_DUPLICATE + "KEY_SPACE", repeated.getMessage());
        assertThrows(IllegalArgumentException.class, () -> builder.bind(JUMP, 0));
        final IllegalArgumentException negative = assertThrows(IllegalArgumentException.class,
                                                               () -> builder.bindNegative(JUMP, Key.A));
        assertEquals(Bindings.ERROR_SIGN_DIGITAL + "jump", negative.getMessage());
        final IllegalArgumentException sign = assertThrows(IllegalArgumentException.class,
                                                           () -> builder.bindAxis(MOVE, GamepadAxis.LEFT_X, 0, 0.1));
        assertEquals(Bindings.ERROR_SIGN + 0, sign.getMessage());
        final IllegalArgumentException button = assertThrows(IllegalArgumentException.class,
                                                             () -> builder.bindAxis(MOVE, Key.A, 1, 0.2));
        assertEquals(Bindings.ERROR_DEAD_ZONE_BUTTON + "KEY_A", button.getMessage());
        final IllegalArgumentException zone = assertThrows(IllegalArgumentException.class,
                                                           () -> builder.bindAxis(MOVE, GamepadAxis.LEFT_X, 1, 1.0));
        assertEquals(Bindings.ERROR_DEAD_ZONE + 1.0, zone.getMessage());
        assertThrows(IllegalArgumentException.class, () -> builder.bindAxis(MOVE, GamepadAxis.LEFT_X, 1, -0.1));
        assertThrows(IllegalArgumentException.class, () -> builder.bindAxis(MOVE, GamepadAxis.LEFT_X, 1, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> builder.bindAxis(MOVE, GamepadAxis.LEFT_X, 2, 0.1));
        assertThrows(IllegalArgumentException.class, () -> builder.bindAxis(MOVE, 0, 1, 0.1));
        builder.bindAxis(MOVE, GamepadAxis.LEFT_X, -1, 0.0);
        final IllegalArgumentException twice = assertThrows(IllegalArgumentException.class,
                                                            () -> builder.bind(MOVE, GamepadAxis.LEFT_X));
        assertEquals(Bindings.ERROR_DUPLICATE + "GAMEPAD_AXIS_LEFT_X", twice.getMessage());
        assertThrows(IllegalArgumentException.class, () -> builder.bind(null, Key.A));
    }

    /**
     * An axis on a digital action takes the half of its sign and a threshold, the default one or its own.
     */
    @Test
    void testBindThreshold()
    {
        final Bindings bindings = new BindingsBuilder().bind(JUMP, GamepadAxis.RIGHT_TRIGGER)
                                                       .bindNegative(JUMP, GamepadAxis.LEFT_Y)
                                                       .bindThreshold(JUMP, GamepadAxis.RIGHT_X, -1, 1.0)
                                                       .build();

        assertArrayEquals(new int[]
        {
            1, -1, -1
        }, bindings.signsOf(JUMP.id()));
        assertArrayEquals(new double[]
        {
            Bindings.DEFAULT_THRESHOLD, Bindings.DEFAULT_THRESHOLD, 1.0
        }, bindings.limitsOf(JUMP.id()));
    }

    /**
     * Invalid axes of a digital action are refused: a dead zone, the negative half of a trigger, a threshold on a
     * button, on an analog action or outside (0, 1], both halves of one axis.
     */
    @Test
    void testInvalidThreshold()
    {
        final BindingsBuilder builder = new BindingsBuilder().bind(JUMP, GamepadAxis.LEFT_X);

        final IllegalArgumentException zone = assertThrows(IllegalArgumentException.class,
                                                           () -> builder.bindAxis(JUMP, GamepadAxis.LEFT_Y, 1, 0.1));
        assertEquals(Bindings.ERROR_DEAD_ZONE_DIGITAL + "jump", zone.getMessage());
        final IllegalArgumentException half = assertThrows(IllegalArgumentException.class,
                                                           () -> builder.bindNegative(JUMP, GamepadAxis.LEFT_TRIGGER));
        assertEquals(Bindings.ERROR_SIGN_TRIGGER + "GAMEPAD_AXIS_LEFT_TRIGGER", half.getMessage());
        final IllegalArgumentException button = assertThrows(IllegalArgumentException.class,
                                                             () -> builder.bindThreshold(JUMP, Key.A, 1, 0.5));
        assertEquals(Bindings.ERROR_THRESHOLD_BUTTON + "KEY_A", button.getMessage());
        final IllegalArgumentException analog = assertThrows(IllegalArgumentException.class,
                                                             () -> builder.bindThreshold(MOVE,
                                                                                         GamepadAxis.LEFT_Y,
                                                                                         1,
                                                                                         0.5));
        assertEquals(Bindings.ERROR_THRESHOLD_ANALOG + "move", analog.getMessage());
        for (final double threshold : new double[]
        {
            0.0, -0.1, 1.1, Double.NaN
        })
        {
            final IllegalArgumentException range = assertThrows(IllegalArgumentException.class,
                                                                () -> builder.bindThreshold(JUMP,
                                                                                            GamepadAxis.LEFT_Y,
                                                                                            1,
                                                                                            threshold));
            assertEquals(Bindings.ERROR_THRESHOLD + threshold, range.getMessage());
        }
        final IllegalArgumentException twice = assertThrows(IllegalArgumentException.class,
                                                            () -> builder.bindNegative(JUMP, GamepadAxis.LEFT_X));
        assertEquals(Bindings.ERROR_DUPLICATE + "GAMEPAD_AXIS_LEFT_X", twice.getMessage());
    }

    /**
     * Several codes in one call are bound in their order with one sign; no code only declares the action; the codes
     * before a refused one stay bound.
     */
    @Test
    void testBindSeveral()
    {
        final BindingsBuilder builder = new BindingsBuilder().bind(JUMP, Key.SPACE, Key.W)
                                                             .bindNegative(MOVE, Key.LEFT, GamepadAxis.LEFT_X)
                                                             .bind(MOVE, Key.RIGHT)
                                                             .bind(FIRE);
        final Bindings bindings = builder.build();

        assertArrayEquals(new int[]
        {
            Key.SPACE, Key.W
        }, bindings.getCodes(JUMP));
        assertArrayEquals(new int[]
        {
            -1, -1, 1
        }, bindings.signsOf(MOVE.id()));
        assertEquals(0, bindings.getCodes(FIRE).length);

        final int sign = -1;
        assertThrows(IllegalArgumentException.class, () -> builder.bind(FIRE, Key.F, sign));
        assertTrue(builder.isBound(FIRE, Key.F));
        assertThrows(IllegalArgumentException.class, () -> builder.bind(FIRE, (int[]) null));
        assertThrows(IllegalArgumentException.class, () -> builder.bindNegative(null, Key.A));
    }

    /**
     * The codes of an undeclared action are refused.
     */
    @Test
    void testUndeclaredCodes()
    {
        final Bindings bindings = new BindingsBuilder().bind(JUMP, Key.SPACE).build();

        assertThrows(IllegalArgumentException.class, () -> bindings.getCodes(FIRE));
        assertThrows(IllegalArgumentException.class, () -> bindings.getCodes(null));
    }
}
