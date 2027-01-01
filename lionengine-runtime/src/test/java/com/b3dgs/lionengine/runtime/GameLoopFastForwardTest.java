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
package com.b3dgs.lionengine.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.function.LongConsumer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.Log;

/**
 * Test the fast forward of {@link GameLoop} with a controllable clock (REQ-LOOP-013, ADR-0635).
 */
final class GameLoopFastForwardTest
{
    /** Step of the test configuration, 10 ms. */
    private static final long STEP = GameLoopTest.STEP;
    /** Real time the steps of one iteration may take. */
    private static final long SLICE = 100_000_000L;

    /** Clock of the loop. */
    private final ControllableClock clock = new ControllableClock();
    /** Recorder of the calls. */
    private final GameLoopTest.Recorder recorder = new GameLoopTest.Recorder();
    /** What an update does after it was recorded, given the number of updates run. */
    private LongConsumer work = count ->
    {
        // Nothing by default.
    };

    /**
     * Creates a started loop whose updates do the work of the test.
     *
     * @return The loop.
     */
    private GameLoop start()
    {
        final GameLoop loop = new GameLoop(GameLoopTest.CONFIG, clock, new Log(recorder), step ->
        {
            recorder.update(step);
            work.accept(recorder.updates);
        }, recorder);
        loop.iterate();
        return loop;
    }

    /**
     * A machine that holds the speed runs that many times more steps, of the same duration, and draws every frame.
     */
    @Test
    void testSpeedHeld()
    {
        final GameLoop loop = start();
        loop.setFastForward(20.0);
        assertEquals(LoopConfig.NO_FAST_FORWARD, loop.getFastForward());

        for (int i = 0; i < 50; i++)
        {
            GameLoopTest.frame(loop, clock, STEP);
        }

        assertEquals(20.0, loop.getFastForward());
        assertEquals(1.0, loop.getTimeScale());
        assertEquals(1000L, recorder.updates);
        assertEquals(51, recorder.renders);
        assertEquals(0.01, recorder.stepSeconds);
        assertEquals(0.01, recorder.delta, 1e-12);
    }

    /**
     * The speed multiplies the time scale.
     */
    @Test
    void testTimeScale()
    {
        final GameLoop loop = start();
        loop.setTimeScale(0.5);
        loop.setFastForward(20.0);

        GameLoopTest.frame(loop, clock, STEP);

        assertEquals(10L, recorder.updates);
    }

    /**
     * A machine that cannot hold the speed runs steps back to back for a tenth of a second, then draws one frame: the
     * renders are left out, the steps left are given up and no lag is reported.
     */
    @Test
    void testAsFastAsPossible()
    {
        final long cost = 1_000_000L;
        work = count -> clock.advance(cost);
        final GameLoop loop = start();
        loop.setFastForward(LoopConfig.MAX_FAST_FORWARD);

        for (int i = 0; i < 5; i++)
        {
            GameLoopTest.frame(loop, clock, STEP);
            assertEquals((i + 1) * SLICE / cost, recorder.updates);
            assertEquals(0.0, recorder.alpha);
        }

        assertEquals(6, recorder.renders);
        assertEquals(0L, loop.getDroppedLagCount());
    }

    /**
     * An elapsed time beyond the lag cap is cut, without being reported.
     */
    @Test
    void testLagNotReported()
    {
        final GameLoop loop = start();
        loop.setFastForward(2.0);

        GameLoopTest.frame(loop, clock, 100L * STEP);

        assertEquals(50L, recorder.updates);
        assertEquals(0L, loop.getDroppedLagCount());
    }

    /**
     * An update that ends the fast forward is the last one of its iteration, and real time follows without a catch-up.
     */
    @Test
    void testEndedByUpdate()
    {
        final GameLoop loop = start();
        work = count ->
        {
            if (count == 7L)
            {
                loop.setFastForward(LoopConfig.NO_FAST_FORWARD);
            }
        };
        loop.setFastForward(LoopConfig.MAX_FAST_FORWARD);

        GameLoopTest.frame(loop, clock, STEP);
        assertEquals(7L, recorder.updates);

        GameLoopTest.frame(loop, clock, STEP);
        assertEquals(8L, recorder.updates);
        assertEquals(LoopConfig.NO_FAST_FORWARD, loop.getFastForward());
    }

    /**
     * A pause asked by an update ends its iteration, and no step runs until the resume, which catches nothing up.
     */
    @Test
    void testPause()
    {
        final GameLoop loop = start();
        work = count ->
        {
            if (count == 7L)
            {
                loop.pause();
            }
        };
        loop.setFastForward(20.0);

        GameLoopTest.frame(loop, clock, STEP);
        GameLoopTest.frame(loop, clock, STEP);
        assertSame(LoopState.PAUSED, loop.getState());
        loop.resume();
        GameLoopTest.frame(loop, clock, STEP);
        assertEquals(7L, recorder.updates);

        GameLoopTest.frame(loop, clock, STEP);
        assertEquals(27L, recorder.updates);
    }

    /**
     * A stop asked by an update ends its iteration, after one render.
     */
    @Test
    void testStop()
    {
        final GameLoop loop = start();
        work = count -> loop.stop();
        loop.setFastForward(20.0);

        GameLoopTest.frame(loop, clock, STEP);

        assertEquals("RUR", recorder.calls.toString());
        assertSame(LoopState.STOPPED, loop.getState());
    }

    /**
     * A speed out of its range is refused at the call.
     *
     * @param speed The speed.
     */
    @ParameterizedTest
    @ValueSource(doubles = {0.0, 0.999, 1000.1, -1.0, Double.NaN, Double.POSITIVE_INFINITY})
    void testInvalidSpeed(double speed)
    {
        final GameLoop loop = start();

        assertThrows(IllegalArgumentException.class, () -> loop.setFastForward(speed));
        assertEquals(LoopConfig.NO_FAST_FORWARD, loop.getFastForward());
    }
}
