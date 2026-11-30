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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Test {@link ActionFrame}: layout, accessors, refusals, copy, clear, equality (REQ-MP-001, ADR-0024, ADR-0099).
 */
final class ActionFrameTest
{
    /** Digital action. */
    private static final Action JUMP = new Action(0, "jump", ActionKind.DIGITAL);
    /** Analog action, with a gap at id 1. */
    private static final Action MOVE = new Action(2, "move", ActionKind.ANALOG);
    /** Action of no frame. */
    private static final Action OTHER = new Action(1, "other", ActionKind.DIGITAL);
    /** Layout of the tests. */
    private static final List<Action> ACTIONS = List.of(MOVE, JUMP);

    /**
     * A new frame has every action up and every value at 0; the layout keeps its order.
     */
    @Test
    void testInitial()
    {
        final ActionFrame frame = new ActionFrame(ACTIONS);

        assertEquals(ACTIONS, frame.getActions());
        assertFalse(frame.isDown(JUMP));
        assertFalse(frame.wasPressed(JUMP));
        assertFalse(frame.wasReleased(JUMP));
        assertEquals(0.0, frame.getValue(MOVE));
        assertEquals("ActionFrame" + ACTIONS, frame.toString());
        final List<Action> actions = frame.getActions();
        assertThrows(UnsupportedOperationException.class, () -> actions.add(OTHER));
    }

    /**
     * Each bit and the value are set independently.
     */
    @Test
    void testSet()
    {
        final ActionFrame frame = new ActionFrame(ACTIONS);

        frame.setDigital(JUMP, true, false, false);
        assertTrue(frame.isDown(JUMP));
        assertFalse(frame.wasPressed(JUMP));
        frame.setDigital(JUMP, false, true, true);
        assertFalse(frame.isDown(JUMP));
        assertTrue(frame.wasPressed(JUMP));
        assertTrue(frame.wasReleased(JUMP));
        frame.setValue(MOVE, -1.0);
        assertEquals(-1.0, frame.getValue(MOVE));
        frame.setValue(MOVE, 1.0);
        assertEquals(1.0, frame.getValue(MOVE));

        frame.clear();
        assertFalse(frame.wasPressed(JUMP));
        assertEquals(0.0, frame.getValue(MOVE));
    }

    /**
     * Invalid layouts, actions and values are refused.
     */
    @Test
    void testRefused()
    {
        final ActionFrame frame = new ActionFrame(ACTIONS);
        final List<Action> withNull = new ArrayList<>(ACTIONS);
        withNull.add(null);
        final Action twin = new Action(0, "twin", ActionKind.DIGITAL);
        final Action big = new Action(Byte.MAX_VALUE, "big", ActionKind.DIGITAL);
        final List<Action> twice = Arrays.asList(JUMP, twin);

        assertThrows(IllegalArgumentException.class, () -> new ActionFrame(null));
        assertThrows(IllegalArgumentException.class, () -> new ActionFrame(withNull));
        assertThrows(IllegalArgumentException.class, () -> new ActionFrame(twice));
        assertThrows(IllegalArgumentException.class, () -> frame.isDown(null));
        assertThrows(IllegalArgumentException.class, () -> frame.isDown(OTHER));
        assertThrows(IllegalArgumentException.class, () -> frame.isDown(big));
        assertThrows(IllegalArgumentException.class, () -> frame.isDown(twin));
        assertThrows(IllegalArgumentException.class, () -> frame.wasPressed(MOVE));
        assertThrows(IllegalArgumentException.class, () -> frame.getValue(JUMP));
        assertThrows(IllegalArgumentException.class, () -> frame.setDigital(MOVE, true, true, false));
        assertThrows(IllegalArgumentException.class, () -> frame.setValue(JUMP, 0.0));
        assertThrows(IllegalArgumentException.class, () -> frame.setValue(MOVE, 1.5));
        assertThrows(IllegalArgumentException.class, () -> frame.setValue(MOVE, -1.5));
        assertThrows(IllegalArgumentException.class, () -> frame.setValue(MOVE, Double.NaN));
    }

    /**
     * Copy, equality and hash code follow the actions, states and values.
     */
    @Test
    void testCopyAndEquals()
    {
        final ActionFrame frame = new ActionFrame(ACTIONS);
        final ActionFrame other = new ActionFrame(List.of(JUMP, MOVE));
        final ActionFrame foreign = new ActionFrame(List.of(JUMP));
        frame.setDigital(JUMP, true, true, false);
        frame.setValue(MOVE, 0.25);

        assertNotEquals(frame, other);
        other.copy(frame);
        assertEquals(frame, other);
        assertEquals(frame.hashCode(), other.hashCode());
        assertEquals(frame, frame);
        assertNotEquals(frame, foreign);
        assertNotEquals(frame, (Object) "frame");
        other.setValue(MOVE, 0.5);
        assertNotEquals(frame, other);
        other.copy(frame);
        other.setDigital(JUMP, true, false, false);
        assertNotEquals(frame, other);
        assertThrows(IllegalArgumentException.class, () -> frame.copy(null));
        assertThrows(IllegalArgumentException.class, () -> frame.copy(foreign));
    }

    /**
     * A frame matches bindings declaring the same actions, in any order.
     */
    @Test
    void testMatches()
    {
        final ActionFrame frame = new ActionFrame(ACTIONS);

        assertTrue(frame.matches(new BindingsBuilder().bind(JUMP, Key.SPACE).declare(MOVE).build()));
        assertFalse(frame.matches(new BindingsBuilder().bind(JUMP, Key.SPACE).build()));
        assertFalse(frame.matches(new BindingsBuilder().declare(JUMP).declare(OTHER).declare(MOVE).build()));
        assertFalse(frame.matches(new BindingsBuilder().declare(new Action(0, "jumps", ActionKind.DIGITAL))
                                                       .declare(MOVE)
                                                       .build()));
        assertTrue(new ActionFrame(List.of(JUMP, OTHER)).matches(new BindingsBuilder().declare(OTHER)
                                                                                     .declare(JUMP)
                                                                                     .build()));
    }
}
