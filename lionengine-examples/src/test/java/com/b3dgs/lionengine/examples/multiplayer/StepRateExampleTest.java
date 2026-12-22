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
package com.b3dgs.lionengine.examples.multiplayer;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;

/**
 * Test {@link StepRateExample}: a guest at the step rate of the server plays, a guest at another one is warned and
 * leaves (ADR-0474).
 */
final class StepRateExampleTest
{
    /** Messages logged. */
    private final List<String> messages = new ArrayList<>();
    /** Log of the guest. */
    private final Log log = new Log((level, message, error) -> messages.add(level + " " + message));

    /**
     * The guest at the rate of the server plays, without a warning.
     */
    @Test
    void testSameRate()
    {
        assertTrue(StepRateExample.run(ReplicationExample.STEPS_PER_SECOND, log));
        assertEquals(List.of(), messages);
    }

    /**
     * The guest at another rate leaves, warned once.
     */
    @Test
    void testOtherRate()
    {
        assertFalse(StepRateExample.run(50, log));
        assertEquals(1, messages.size());
        assertTrue(messages.get(0).startsWith("WARNING"));
        assertTrue(messages.get(0).endsWith(" 60 50"));
    }

    /**
     * The main entry runs.
     */
    @Test
    void testMain()
    {
        assertDoesNotThrow(() -> StepRateExample.main(new String[0]));
    }
}
