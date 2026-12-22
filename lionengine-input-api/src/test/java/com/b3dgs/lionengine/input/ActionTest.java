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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test {@link Action} (REQ-IN-001, ADR-0096).
 */
final class ActionTest
{
    /**
     * Valid values are kept; equality is by value.
     */
    @Test
    void testValues()
    {
        final Action action = new Action(Action.MAX_ID, "jump", ActionKind.DIGITAL);

        assertEquals(255, action.id());
        assertEquals("jump", action.name());
        assertEquals(ActionKind.DIGITAL, action.kind());
        assertEquals(new Action(Action.MAX_ID, "jump", ActionKind.DIGITAL), action);
        assertNotEquals(new Action(Action.MAX_ID, "jump", ActionKind.ANALOG), action);
    }

    /**
     * The factories give the kind of the action.
     */
    @Test
    void testFactories()
    {
        assertEquals(new Action(1, "jump", ActionKind.DIGITAL), Action.digital(1, "jump"));
        assertEquals(new Action(2, "move", ActionKind.ANALOG), Action.analog(2, "move"));
        assertThrows(IllegalArgumentException.class, () -> Action.digital(-1, "jump"));
        assertThrows(IllegalArgumentException.class, () -> Action.analog(0, " "));
    }

    /**
     * Ids outside {@code [0, MAX_ID]} are refused.
     *
     * @param id The id.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        -1, 256, Integer.MIN_VALUE
    })
    void testInvalidId(int id)
    {
        assertThrows(IllegalArgumentException.class, () -> new Action(id, "jump", ActionKind.DIGITAL));
    }

    /**
     * Null and blank names are refused.
     *
     * @param name The name.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "", " ", "\t"
    })
    void testBlankName(String name)
    {
        assertThrows(IllegalArgumentException.class, () -> new Action(0, name, ActionKind.DIGITAL));
    }

    /**
     * Null arguments are refused.
     */
    @Test
    void testNull()
    {
        assertThrows(IllegalArgumentException.class, () -> new Action(0, null, ActionKind.DIGITAL));
        assertThrows(IllegalArgumentException.class, () -> new Action(0, "jump", null));
    }
}
