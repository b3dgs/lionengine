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
package com.b3dgs.lionengine.testsupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.PlatformEvent;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.runtime.LoopState;

/**
 * Test {@link HeadlessGame}: the wiring and the frames (ADR-0045, ADR-0459, REQ-TEST-001).
 */
final class HeadlessGameLoopTest
{
    /** Number of updates. */
    private int updates;
    /** Duration of the last step, in seconds. */
    private double step;

    /**
     * Counts an update.
     *
     * @param stepSeconds The duration of the step, in seconds.
     */
    private void update(double stepSeconds)
    {
        updates++;
        step = stepSeconds;
    }

    /**
     * Each frame runs one update and one render, presented to the attached backend; the first one, run by the start,
     * renders only.
     */
    @Test
    void testRun()
    {
        final CommandBuffer commands = new CommandBuffer(320, 240, 1);
        final RecordingBackend[] backend = new RecordingBackend[1];
        final HeadlessGame game = new HeadlessGame(320,
                                                   240,
                                                   this::update,
                                                   (alpha, delta) -> backend[0].present(commands));
        backend[0] = game.getBackend();
        assertThrows(IllegalStateException.class, () -> game.run(1));

        game.start();
        assertEquals(0, updates);
        assertEquals(1, backend[0].getFrameCount());
        game.run(30);

        assertEquals(30, updates);
        assertEquals(31, backend[0].getFrameCount());
        assertEquals(LoopConfig.DEFAULT.stepSeconds(), step);
        assertEquals(DisplayRequest.of(ScreenMode.WINDOWED), game.getPlatform().getDisplayRequest());
        assertEquals(320, game.getPlatform().getSurfaceWidth());
        assertEquals(240, game.getPlatform().getLogicalHeight());
        assertThrows(IllegalStateException.class, game::start);
    }

    /**
     * The step is the one of the given configuration, the clock can be moved further, and the loop is reachable.
     */
    @Test
    void testConfiguration()
    {
        final LoopConfig config = new LoopConfig(50,
                                                 LoopConfig.DEFAULT_LAG_CAP_SECONDS,
                                                 LoopConfig.DEFAULT_TIME_SCALE,
                                                 LoopConfig.DEFAULT_SNAP_TOLERANCE_SECONDS,
                                                 LoopConfig.DEFAULT_INBOX_CAPACITY,
                                                 0);
        final HeadlessGame game = new HeadlessGame(16, 16, config, this::update, (alpha, delta) ->
        {
            // No rendering in this test.
        });
        game.start();
        game.run(10);
        assertEquals(10, updates);
        assertEquals(0.02, step);

        game.getClock().advance(config.stepNanos());
        game.run(1);
        assertEquals(12, updates);

        game.getPlatform().post(PlatformEvent.Kind.CLOSE_REQUESTED);
        game.run(1);
        assertEquals(LoopState.STOPPED, game.getLoop().getState());
    }
}
