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
package com.b3dgs.lionengine.examples.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * Runs {@link StateMachineExample}: a guard patrols, chases, attacks and gives up twice, the second chase started by a
 * request (REQ-DOC-001, REQ-FSM-001).
 */
final class StateMachineExampleTest
{
    /**
     * Creates the test.
     */
    StateMachineExampleTest()
    {
        super();
    }

    /**
     * The states are entered at the steps the story gives: the intruder seen ahead at step 64, reached after 48 steps
     * of 1/32 m, hit after 32 steps, lost at the next one, searched for 64 steps; the alarm request applied at its own
     * step 384, the intruder reached 2.5 m later.
     */
    @Test
    void testRun()
    {
        assertEquals("PATROL 0, CHASE 64, ATTACK 112, CHASE 144, GIVE_UP 145, PATROL 209, "
                     + "CHASE 384, ATTACK 464, CHASE 496, GIVE_UP 497, PATROL 561",
                     StateMachineExample.run());
    }

    /**
     * The same run gives the same states.
     */
    @Test
    void testDeterministic()
    {
        assertEquals(StateMachineExample.run(), StateMachineExample.run());
    }
}
