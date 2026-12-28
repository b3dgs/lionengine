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
package com.b3dgs.lionengine.examples.multiplayer.lockstep;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.replay.ReplayPlayback;
import com.b3dgs.lionengine.multiplayer.lockstep.LockstepClient;

/**
 * Test {@link LockstepExample} (REQ-MP-016, REQ-MP-017, ADR-0562).
 */
final class LockstepExampleTest
{
    /**
     * Both players have the same world, and the recording runs again.
     */
    @Test
    void testRun()
    {
        final LockstepResult result = LockstepExample.run(LockstepExample.INTERNET);

        assertTrue(result.steps() > 300, result::toString);
        assertTrue(Math.abs(result.steps() - result.otherSteps()) < 5, result::toString);
        assertEquals(LockstepClient.NO_STEP, result.divergence());
        assertEquals(result.x(), result.otherX(), 4 * Skirmish.SPEED * LockstepExample.STEP);
        assertEquals(ReplayPlayback.NO_STEP, SkirmishReplay.run(result.replay()));
    }

    /**
     * An order moves an army; one that is invalid does nothing.
     */
    @Test
    void testOrders()
    {
        final Skirmish world = new Skirmish(1L, 1);
        world.apply(0, Skirmish.order(10.0, 10.0));
        world.apply(0, Skirmish.order(-1.0, 1.0));
        world.apply(0, Skirmish.order(1.0, Double.NaN));
        world.apply(0, new byte[1]);
        final long before = world.hash();
        for (int i = 0; i < 1000; i++)
        {
            world.update(LockstepExample.STEP);
        }
        assertEquals(10.0, world.getX(0, 5), 1.0e-9);
        assertNotEquals(before, world.hash());
    }

    /**
     * The main method runs.
     */
    @Test
    void testMain()
    {
        assertDoesNotThrow(() -> LockstepExample.main(new String[0]));
    }
}
