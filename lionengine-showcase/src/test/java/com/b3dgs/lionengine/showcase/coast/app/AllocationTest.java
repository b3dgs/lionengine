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
package com.b3dgs.lionengine.showcase.coast.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.coast.Drives;

/**
 * Tests that Copper Coast allocates nothing per step and per frame: the road behind the menu and a run of the race
 * scene, each step with the drawing of its frame into the command buffer, measured in steady state by
 * {@link AllocationMeasure} of the core tests (REQ-RT-006, ADR-0455).
 */
final class AllocationTest
{
    /** Steps of a round. */
    private static final int STEPS = 600;
    /** Tolerance of a round: nothing. */
    private static final long NOTHING = 1L;

    /**
     * Creates the test.
     */
    AllocationTest()
    {
        super();
    }

    /**
     * The road behind the menu allocates nothing.
     */
    @Test
    void testAttract()
    {
        try (CoastRig rig = new CoastRig(false))
        {
            final Attract attract = rig.getGame().getAttract();
            final CommandBuffer commands = rig.getGame().getCommands();
            final Runnable round = () ->
            {
                for (int i = 0; i < STEPS; i++)
                {
                    attract.update(Drives.STEP);
                    commands.clear();
                    attract.render(1.0);
                }
            };

            assertEquals(0L, AllocationMeasure.steadyState(round, NOTHING));
        }
    }

    /**
     * A run allocates nothing from its count, the throttle and the steering held: the road, the verge, the contacts, the
     * particles, the display and its messages.
     */
    @Test
    void testRace()
    {
        try (CoastRig rig = new CoastRig(false))
        {
            final PlayScene scene = rig.play();
            rig.getGame().getInput().press(Key.UP);
            rig.getGame().getInput().press(Key.RIGHT);
            rig.getGame().getControls().advance();
            final CommandBuffer commands = rig.getGame().getCommands();
            final Runnable round = () ->
            {
                scene.enter();
                for (int i = 0; i < STEPS; i++)
                {
                    scene.update(Drives.STEP);
                    commands.clear();
                    scene.render(1.0, Drives.STEP);
                }
            };

            assertEquals(0L, AllocationMeasure.steadyState(round, NOTHING));
            assertTrue(scene.getRace().isOffRoad());
        }
    }
}
