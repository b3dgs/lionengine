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
package com.b3dgs.lionengine.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/**
 * Test the values a run writes for the probes of its game (ADR-0469).
 */
final class PlaytestValuesTest
{
    /** The number probe. */
    private static final String X = "x";
    /** The text probe. */
    private static final String STATE = "state";
    /** The event. */
    private static final String JUMP = "jump";
    /** The boolean probe. */
    private static final String GROUNDED = "grounded";

    /** The values. */
    private final PlaytestValues values = new PlaytestValues(List.of(PlaytestProbe.number(X, "m", "The position."),
                                                                     PlaytestProbe.text(STATE, "The state."),
                                                                     PlaytestProbe.bool(GROUNDED, "On the ground."),
                                                                     PlaytestProbe.event(JUMP, "Jumped.")));

    /**
     * Writes every value.
     */
    private void write()
    {
        values.number(X, 2);
        values.text(STATE, "PLAYING");
        values.flag(GROUNDED, true);
        values.flag(JUMP, true);
    }

    /**
     * Test the values written, read back and copied in the order of the probes; in the next state a value is kept and
     * an event is over.
     */
    @Test
    void testValues()
    {
        write();
        values.checkWritten();

        assertEquals(2.0, values.getNumber(X));
        assertEquals("PLAYING", values.getText(STATE));
        assertTrue(values.getFlag(JUMP));
        final Map<String, Object> copy = values.copy();
        assertEquals(List.of(X, STATE, GROUNDED, JUMP), List.copyOf(copy.keySet()));

        values.begin();
        values.number(X, 3.5);

        assertEquals(3.5, values.getNumber(X));
        assertTrue(values.getFlag(GROUNDED));
        assertFalse(values.getFlag(JUMP));
        assertEquals(Double.valueOf(2.0), copy.get(X));
    }

    /**
     * Test an event the run never writes in its first state: it did not happen, and the first state is complete
     * without it.
     */
    @Test
    void testEventNotWrittenInFirstState()
    {
        values.number(X, 2);
        values.text(STATE, "PLAYING");
        values.flag(GROUNDED, true);

        values.checkWritten();

        assertFalse(values.getFlag(JUMP));
        assertEquals(Boolean.FALSE, values.copy().get(JUMP));
    }

    /**
     * Test the errors that name a probe: not written, not declared, of another type, {@code null}.
     */
    @Test
    void testRefused()
    {
        assertEquals("Probe x not given yet",
                     assertThrows(IllegalStateException.class, () -> values.getNumber(X)).getMessage());
        values.number(X, 1.0);
        assertEquals("Probe state declared by the game and not given by its run",
                     assertThrows(IllegalStateException.class, values::checkWritten).getMessage());
        assertEquals("Probe y not declared by the game",
                     assertThrows(IllegalStateException.class, () -> values.number("y", 1.0)).getMessage());
        assertEquals("Probe state declared as a TEXT, given as a BOOLEAN",
                     assertThrows(IllegalStateException.class, () -> values.flag(STATE, true)).getMessage());
        assertThrows(IllegalStateException.class, () -> values.text(X, "1"));
        assertThrows(IllegalStateException.class, () -> values.text(STATE, null));
    }

    /**
     * Test the probes refused: none, {@code null}, twice the same name.
     */
    @Test
    void testProbesRefused()
    {
        final List<PlaytestProbe> twice = List.of(PlaytestProbe.bool(X, ""), PlaytestProbe.bool(X, ""));
        final List<PlaytestProbe> missing = Collections.singletonList(null);

        assertThrows(IllegalArgumentException.class, () -> new PlaytestValues(null));
        assertThrows(IllegalArgumentException.class, () -> new PlaytestValues(twice));
        assertThrows(IllegalArgumentException.class, () -> new PlaytestValues(missing));
    }
}
