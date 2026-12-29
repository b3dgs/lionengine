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
 * Runs {@link NestedStatesExample}: a hero runs, jumps, is hit in the air, falls and lands (REQ-DOC-001, REQ-FSM-002).
 */
final class NestedStatesExampleTest
{
    /**
     * The jump, written for the ground, leaves the run; the top of the jump comes after half a second; the hit applies
     * at its own step and lasts half a second; the landing, written for the air, enters the first state of the ground,
     * which runs again at the next step.
     */
    @Test
    void testRun()
    {
        assertEquals("IDLE 0, RUN 10, JUMP 20, FALL 52, HURT 60, FALL 92, IDLE 123, RUN 124; ground 57",
                     NestedStatesExample.run());
    }
}
