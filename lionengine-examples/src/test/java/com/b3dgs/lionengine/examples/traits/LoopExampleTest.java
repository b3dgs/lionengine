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
package com.b3dgs.lionengine.examples.traits;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests of {@link LoopExample} (REQ-STD-022, ADR-0312).
 */
final class LoopExampleTest
{
    /**
     * At running speed the runner goes round once, upside down at the top, and leaves forward at its speed.
     *
     * @param updatesPerSecond The updates per second: steps of 1/30, 1/60 and 1/120 s.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        30, 60, 120
    })
    void testRunThrough(int updatesPerSecond)
    {
        final LoopExample.Result result = LoopExample.run(1.0 / updatesPerSecond, LoopExample.RUN_SPEED);

        assertEquals(0, result.falls());
        assertTrue(result.upsideDown());
        assertTrue(result.exitX() > LoopExample.RUN_UP, () -> "Exit: " + result.exitX());
        assertEquals(LoopExample.RUN_SPEED, result.exitVelocityX(), 0.05);
    }

    /**
     * Slower, the runner falls off the wall once, lands back and leaves the track backward, never upside down.
     *
     * @param updatesPerSecond The updates per second: steps of 1/30, 1/60 and 1/120 s.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        30, 60, 120
    })
    void testFallOff(int updatesPerSecond)
    {
        final LoopExample.Result result = LoopExample.run(1.0 / updatesPerSecond, LoopExample.SLOW_SPEED);

        assertEquals(1, result.falls());
        assertFalse(result.upsideDown());
        assertTrue(result.exitX() < -LoopExample.RUN_UP, () -> "Exit: " + result.exitX());
        assertTrue(result.exitVelocityX() < 0.0);
        assertTrue(result.steps() * (1.0 / updatesPerSecond) < 10.0);
    }
}
