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
package com.b3dgs.lionengine.examples.runtime;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.runtime.LoopState;

/**
 * Runs {@link GameLoopExample} (REQ-DOC-001, REQ-LOOP-007, REQ-LOOP-010).
 */
final class GameLoopExampleTest
{
    /**
     * Three seconds at 60 Hz are 180 updates; the start and stop iterations render too.
     */
    @Test
    void testRun()
    {
        assertEquals(new GameLoopExample.Result(180L, 182, LoopState.STOPPED), GameLoopExample.run(new Log()));
    }

    /**
     * Three seconds at 50 Hz capped at 50 frames per second on a 60 Hz display are 150 updates, one per frame; the
     * start and stop iterations render too (ADR-0448). On a 30 Hz display the refresh rate wins: fewer frames than
     * steps.
     */
    @Test
    void testRunPaced()
    {
        assertEquals(new GameLoopExample.Result(150L, 152, LoopState.STOPPED), GameLoopExample.runPaced(new Log(), 60));
        final GameLoopExample.Result slow = GameLoopExample.runPaced(new Log(), 30);
        assertTrue(slow.frames() < slow.updates(), slow::toString);
    }

    /**
     * At 20 times real time, the 180 updates take 9 frames of 60 Hz; the start and stop iterations render too
     * (ADR-0635).
     */
    @Test
    void testRunFastForward()
    {
        assertEquals(new GameLoopExample.Result(180L, 11, LoopState.STOPPED),
                     GameLoopExample.runFastForward(new Log()));
    }

    /**
     * The example runs.
     */
    @Test
    void testMain()
    {
        assertDoesNotThrow(() -> GameLoopExample.main(new String[0]));
    }
}
