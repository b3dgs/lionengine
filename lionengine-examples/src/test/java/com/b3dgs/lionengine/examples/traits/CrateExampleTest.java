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
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;

/**
 * Tests of {@link CrateExample}.
 */
final class CrateExampleTest
{
    /** Tolerance of the positions, in meters. */
    private static final double TOLERANCE = 1.0E-9;

    /**
     * The pusher keeps its speed while it pushes its crate, touching it, until the wall stops the crate and the crate
     * stops it; the second crate stops against the still one, which does not move; the climber stands on the still
     * crate; the crate on the plank moves with it.
     */
    @Test
    void testLevel()
    {
        final CrateExample level = new CrateExample();
        final long crate = level.getCrate();
        final long pusher = level.getPusher();
        final double half = CrateExample.CRATE_SIZE / 2.0;
        final double offset = level.getX(level.getCarried()) - level.getX(level.getPlank());

        for (int i = 0; i < CrateExample.STEPS; i++)
        {
            level.step();

            final double gap = level.getX(crate) - half - (level.getX(pusher) + CrateExample.SIZE / 2.0);
            assertTrue(gap >= 0.0, "Step " + i);
            assertEquals(offset, level.getX(level.getCarried()) - level.getX(level.getPlank()), TOLERANCE, "Step " + i);
            assertTrue(level.isGrounded(level.getCarried()), "Step " + i);
            if (i == CrateExample.STEPS / 2)
            {
                assertEquals(CrateExample.WALK_SPEED, level.getVelocityX(pusher));
                assertEquals(0.0, gap, TOLERANCE);
            }
        }

        assertEquals(CrateExample.WALL_LEFT - half, level.getX(crate), TOLERANCE);
        assertEquals(CrateExample.WALL_LEFT - 2.0 * half - CrateExample.SIZE / 2.0, level.getX(pusher), TOLERANCE);
        assertEquals(0.0, level.getVelocityX(pusher));
        assertTrue(level.getPushContacts() > CrateExample.STEPS / 2);
        assertEquals(CrateExample.STILL_X - 2.0 * half, level.getX(level.getPushed()), TOLERANCE);
        assertEquals(CrateExample.STILL_X, level.getX(level.getStill()));
        assertEquals(CrateExample.STILL_X - 2.0 * half - half - CrateExample.SIZE / 2.0,
                     level.getX(level.getSecond()),
                     TOLERANCE);
        assertTrue(level.isGrounded(level.getClimber()));
        assertEquals(2.0 * half + CrateExample.SIZE / 2.0, level.getY(level.getClimber()), 0.0);
        assertTrue(level.getStandContacts() > 0);
        assertEquals(CrateExample.PLANK_X + CrateExample.PLANK_SPEED * CrateExample.STEPS * CrateExample.STEP_SECONDS,
                     level.getX(level.getCarried()),
                     TOLERANCE);
    }

    /**
     * The run logs the objects and ends with the crate at the wall.
     */
    @Test
    void testRun()
    {
        final CrateExample level = CrateExample.run(new Log());

        assertEquals(CrateExample.WALL_LEFT - CrateExample.CRATE_SIZE / 2.0, level.getX(level.getCrate()), TOLERANCE);
    }
}
