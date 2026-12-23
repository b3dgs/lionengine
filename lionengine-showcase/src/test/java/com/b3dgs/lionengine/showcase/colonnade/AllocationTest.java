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
package com.b3dgs.lionengine.showcase.colonnade;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests that the demo allocates nothing per step and per frame: a round is the whole length of the walk at the largest
 * speed, {@value #LAP} steps of the scene each with the drawing of its frame into the command buffer, so that every
 * object comes back ahead of the walker in each round, measured in steady state by {@link AllocationMeasure} of the
 * core tests (REQ-RT-006, ADR-0304).
 */
final class AllocationTest
{
    /** A step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Steps of a round: the length of the walk, 96 m, at the largest speed, 16 m/s. */
    private static final int LAP = 360;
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
     * The steps and the frames of a whole length of the walk allocate nothing in steady state, the walker at its
     * largest speed.
     */
    @Test
    void testStepAndFrame()
    {
        final long[] now = new long[1];
        final HeadlessPlatform platform = new HeadlessPlatform(Game.WIDTH,
                                                               Game.HEIGHT,
                                                               DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                                               new Log().getSink());
        final RecordingBackend renderer = new RecordingBackend();
        final Game game = Game.create(GameContexts.create(platform, renderer, () -> now[0], new Log()));
        try
        {
            game.start();
            game.getInput().press(Key.UP);
            game.getInput().advance();
            final WalkScene scene = game.getScene();
            final CommandBuffer commands = scene.getCommands();
            final Runnable round = () ->
            {
                for (int i = 0; i < LAP; i++)
                {
                    scene.update(STEP);
                    commands.clear();
                    scene.render(1.0, STEP);
                }
            };

            assertEquals(0L, AllocationMeasure.steadyState(round, NOTHING));
        }
        finally
        {
            game.close();
        }
    }
}
