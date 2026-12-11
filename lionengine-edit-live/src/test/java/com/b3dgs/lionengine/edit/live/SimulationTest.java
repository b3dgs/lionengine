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
package com.b3dgs.lionengine.edit.live;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.runtime.ControllableClock;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.runtime.UpdateCallback;

/**
 * Tests of {@link LiveEditor#stepsWorld()}: running, paused, one step, slowed by 2 and by 4; no allocation per step of
 * a loop while nothing is posted.
 */
final class SimulationTest
{
    /** Steps asked by the tests. */
    private static final int STEPS = 8;

    /**
     * Creates an editor on a loop.
     *
     * @param loop The loop.
     * @return The editor.
     */
    private static LiveEditor create(GameLoop loop)
    {
        return new LiveEditor(EditProfile.DEVELOPMENT,
                              loop.getInbox(),
                              new Resources(LiveTesting.files()),
                              List.of(LiveTesting.PARTICLES),
                              new SaveStore(new FakeResourceProvider(true)),
                              new Log());
    }

    /**
     * Asks the editor {@value #STEPS} times.
     *
     * @param editor The editor.
     * @return The answers, {@code 1} for a world step, {@code 0} otherwise.
     */
    private static String ask(LiveEditor editor)
    {
        final StringBuilder answers = new StringBuilder();
        for (int i = 0; i < STEPS; i++)
        {
            answers.append(editor.stepsWorld() ? '1' : '0');
        }
        return answers.toString();
    }

    /** The game: counts the steps of the loop and of its world. */
    private final Game game = new Game();
    /** The clock. */
    private final ControllableClock clock = new ControllableClock();
    /** The loop. */
    private final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, clock, new Log(), game, (alpha, elapsed) ->
    {
        // Nothing drawn.
    });
    /** The editor. */
    private final LiveEditor editor = create(loop);

    /**
     * A new editor runs: the world steps at every step.
     */
    @Test
    void testRunning()
    {
        assertFalse(editor.isPaused());
        assertEquals(LiveEditor.NORMAL, editor.getSlowdown());
        assertEquals("11111111", ask(editor));
    }

    /**
     * Paused, the world never steps; one step lets it step once, then it is paused again; resumed, it runs.
     */
    @Test
    void testPauseAndStep()
    {
        editor.pause();
        assertTrue(editor.isPaused());
        assertEquals("00000000", ask(editor));

        editor.step();
        editor.step();
        assertEquals("10000000", ask(editor));
        assertTrue(editor.isPaused());

        editor.step();
        editor.pause();
        assertEquals("00000000", ask(editor));

        editor.resume();
        assertFalse(editor.isPaused());
        assertEquals("11111111", ask(editor));
    }

    /**
     * A step while running pauses the world after the one step.
     */
    @Test
    void testStepWhileRunning()
    {
        editor.step();

        assertEquals("10000000", ask(editor));
    }

    /**
     * Slowed by 2 or by 4, the world steps every second or fourth step, counting from the change.
     */
    @Test
    void testSlowdown()
    {
        editor.setSlowdown(LiveEditor.HALF);
        assertEquals("01010101", ask(editor));
        assertEquals(LiveEditor.HALF, editor.getSlowdown());

        editor.stepsWorld();
        editor.setSlowdown(LiveEditor.QUARTER);
        assertEquals("00010001", ask(editor));

        editor.pause();
        editor.step();
        assertEquals("10000000", ask(editor));
        editor.resume();
        assertEquals("00010001", ask(editor));

        editor.setSlowdown(LiveEditor.NORMAL);
        assertEquals("11111111", ask(editor));
        assertThrows(IllegalArgumentException.class, () -> editor.setSlowdown(3));
    }

    /**
     * In a loop, the game steps its world only when the editor says so.
     */
    @Test
    void testInLoop()
    {
        loop.iterate();
        editor.setSlowdown(LiveEditor.HALF);
        clock.advance(LoopConfig.DEFAULT.stepNanos() * STEPS);
        loop.iterate();

        assertEquals(STEPS, game.steps);
        assertEquals(STEPS / 2, game.worldSteps);
    }

    /**
     * An iteration of the loop asking the editor at each step allocates nothing while nothing is posted.
     */
    @Test
    void testNoAllocation()
    {
        loop.iterate();
        editor.setSlowdown(LiveEditor.HALF);
        final long step = LoopConfig.DEFAULT.stepNanos();

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            clock.advance(step);
            loop.iterate();
        }, 1L);

        assertEquals(0L, allocated);
    }

    /**
     * The game: asks the editor at each step.
     */
    private final class Game implements UpdateCallback
    {
        /** The steps of the loop. */
        private int steps;
        /** The steps of the world. */
        private int worldSteps;

        /**
         * Creates the game.
         */
        Game()
        {
            super();
        }

        @Override
        public void update(double seconds)
        {
            steps++;
            if (editor.stepsWorld())
            {
                worldSteps++;
            }
        }
    }
}
