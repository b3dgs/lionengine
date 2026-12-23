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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;

/**
 * Test {@link ActionSet} (REQ-IN-001, ADR-0472).
 */
final class ActionSetTest
{
    /** Set under test. */
    private final ActionSet set = new ActionSet();

    /**
     * The identifiers follow the calls from 0, and the list holds every action, ready to read a bindings file; two sets
     * share nothing.
     */
    @Test
    void testActions()
    {
        assertTrue(set.getActions().isEmpty());
        final Action jump = set.digital("jump");
        final Action move = set.analog("move");

        assertEquals(new Action(0, "jump", ActionKind.DIGITAL), jump);
        assertEquals(new Action(1, "move", ActionKind.ANALOG), move);
        final List<Action> actions = set.getActions();
        assertEquals(List.of(jump, move), actions);
        assertThrows(UnsupportedOperationException.class, () -> actions.add(jump));
        final String file = "{\"format\": \"lionengine.bindings\", \"version\": 1, \"actions\": "
                            + "{\"jump\": [\"KEY_SPACE\"], \"move\": []}}";
        final JsonValue root = new JsonReader().read(file.getBytes(StandardCharsets.UTF_8), "bindings.json");
        assertEquals(actions, Bindings.read(root, actions).getActions());

        assertEquals(2, set.digital("fire").id());
        assertEquals(2, actions.size());
        assertEquals(0, new ActionSet().analog("move").id());
    }

    /**
     * A name taken, blank or missing is refused and takes no identifier.
     */
    @Test
    void testNames()
    {
        set.digital("jump");

        assertThrows(IllegalArgumentException.class, () -> set.analog("jump"));
        assertThrows(IllegalArgumentException.class, () -> set.digital(" "));
        assertThrows(IllegalArgumentException.class, () -> set.digital(null));
        assertEquals(1, set.digital("fire").id());
    }

    /**
     * A set holds as many actions as there are identifiers.
     */
    @Test
    void testFull()
    {
        for (int id = 0; id <= Action.MAX_ID; id++)
        {
            assertEquals(id, set.digital("action" + id).id());
        }
        assertThrows(IllegalArgumentException.class, () -> set.digital("more"));
    }
}
