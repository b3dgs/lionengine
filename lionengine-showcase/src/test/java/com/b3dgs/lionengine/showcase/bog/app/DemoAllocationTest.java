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
package com.b3dgs.lionengine.showcase.bog.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.bog.Fixtures;
import com.b3dgs.lionengine.showcase.bog.MatchProbe;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests that a demo allocates nothing per step and per frame after its first minute (real-time-strategy.md, "Lifecycle
 * and threads", ADR-0287 decision 13): a round is a step of the scene (the rules, the computer players, the camera, the
 * sounds and particles heard, the panel) and the drawing of its frame into the command buffer, measured in steady state
 * by {@link AllocationMeasure} of the core tests as the engine's allocation tests. The only allocation the page allows
 * is an order given, one small record with the array of its units, which the rounds with a decision of a computer
 * player carry; a steady round allocates nothing. The game runs without an audio backend: the fake one of the tests
 * boxes its gains.
 */
final class DemoAllocationTest
{
    /** Steps of the first minute of the demo, not measured. */
    private static final int MINUTE = 60 * Harness.SECOND;
    /** Tolerance of a round: nothing. */
    private static final long NOTHING = 1L;
    /** Display mode of the headless platform. */
    private static final DisplayMode MODE = new DisplayMode(1920, 1080, 60, 32);

    /**
     * After the first minute of a demo, a step and its frame allocate nothing in steady state.
     */
    @Test
    void testDemo()
    {
        final long[] now = new long[1];
        final HeadlessPlatform platform = new HeadlessPlatform(Game.WIDTH,
                                                               Game.HEIGHT,
                                                               DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                                               new Log().getSink());
        platform.setDisplayModes(List.of(MODE));
        final RecordingBackend renderer = new RecordingBackend(OutputFilter.NONE);
        platform.attach(renderer);
        final Game game = Game.create(GameContexts.create(platform, renderer, () -> now[0], new Log()),
                                      Assets.createResources(),
                                      1L);
        try
        {
            game.start();
            final Runnable frame = () ->
            {
                now[0] += Harness.FRAME;
                platform.iterate();
            };
            frame.run();
            final InputState input = game.getInput();
            input.press(Key.DOWN);
            frame.run();
            input.release(Key.DOWN);
            frame.run();
            input.press(Key.ENTER);
            frame.run();
            input.release(Key.ENTER);
            frame.run();
            frame.run();
            final PlayScene scene = (PlayScene) game.getScenes().getActive();
            assertTrue(scene.getDemo().isOn());
            final Runnable round = () ->
            {
                scene.update(Fixtures.STEP);
                game.getCommands().clear();
                scene.render(1.0, Fixtures.STEP);
            };
            for (int i = 0; i < MINUTE; i++)
            {
                round.run();
            }
            assertEquals(0L, AllocationMeasure.steadyState(round, NOTHING));
            assertTrue(MatchProbe.ordersOf(scene.getMatch(), 1) > 0);
        }
        finally
        {
            game.close();
        }
    }
}
