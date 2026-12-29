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
package com.b3dgs.lionengine.showcase.ridge.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.ridge.Fixtures;
import com.b3dgs.lionengine.showcase.ridge.Phase;
import com.b3dgs.lionengine.showcase.ridge.app.audio.QuietBackend;
import com.b3dgs.lionengine.showcase.ridge.app.save.Mode;

/**
 * Tests that Windfall Ridge allocates nothing per step and per frame once a match goes on, with its particles, its
 * lights, its numbers, its small map and its sounds, measured in steady state (REQ-RT-006).
 */
final class AllocationTest
{
    /** Steps of a round of measure: ten seconds. */
    private static final int STEPS = 600;
    /**
     * What the renderer of the tests notes of the textures baked again after the blasts of a round, in bytes: less than
     * four for a step.
     */
    private static final double BAKED = 2048.0;
    /** Tolerance of a round of measure: nothing. */
    private static final long NOTHING = 1L;

    /**
     * A match of the computer against itself allocates nothing, each step with the drawing of its frame.
     */
    @Test
    void testDemo()
    {
        final QuietBackend backend = new QuietBackend();
        try (RidgeRig rig = new RidgeRig(null, false, backend))
        {
            rig.getGame().getSettings().cycleMode(-1);
            assertEquals(Mode.DEMO, rig.getGame().getSettings().getMode());
            final PlayScene scene = rig.play();
            final CommandBuffer commands = rig.getGame().getCommands();
            final Runnable round = () ->
            {
                if (scene.getMatch().getPhase() == Phase.OVER)
                {
                    scene.enter();
                }
                for (int i = 0; i < STEPS; i++)
                {
                    rig.getGame().getControls().advance();
                    scene.update(Fixtures.STEP);
                    backend.advance();
                    commands.clear();
                    scene.render(1.0, Fixtures.STEP);
                }
            };

            assertEquals(0.0, (double) AllocationMeasure.steadyState(round, NOTHING), BAKED);
            assertTrue(backend.getStarted() > 0);
        }
    }
}
