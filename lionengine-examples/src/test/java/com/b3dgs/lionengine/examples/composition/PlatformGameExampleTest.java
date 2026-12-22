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
package com.b3dgs.lionengine.examples.composition;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LoopDriver;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.input.DeviceEvents;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests {@link PlatformGameExample} headless at 30, 60 and 120 steps per second: the same run, jump, landing on the
 * crate, fall, stop against the wall and camera at every rate, the music and the jump sound (ADR-0151, REQ-SCENE-001,
 * REQ-MAP-005, REQ-MAP-008).
 */
final class PlatformGameExampleTest
{
    /** Time the run key is pressed, in seconds. */
    private static final double RUN = 0.5;
    /** Time the jump key is pressed, in seconds. */
    private static final double JUMP = 1.8;
    /** Time the jump key is released, in seconds. */
    private static final double JUMP_RELEASE = 2.0;
    /** Duration of the run, in seconds. */
    private static final double DURATION = 9.0;
    /** Top of the ground, in meters. */
    private static final double GROUND = 2.0;
    /** Center of the hero against the wall: the wall at 46 m, minus half the hero. */
    private static final double WALL_STOP = 46.0 - HillsHero.WIDTH / 2.0;
    /** Camera center against the right bound: the map width minus half the view. */
    private static final double CAMERA_STOP = 48.0 - PlatformGameExample.VIEW_WIDTH / 2.0;
    /** Tolerance on positions, in meters. */
    private static final double TOLERANCE = 1.0E-9;

    /**
     * Creates the test.
     */
    PlatformGameExampleTest()
    {
        super();
    }

    /**
     * Runs the game with its key script and returns it, stopped and closed.
     *
     * @param rate The steps per second.
     * @param backend The render backend.
     * @param audio The audio backend, given the inbox of the game.
     * @return The game.
     */
    private static PlatformGameExample run(int rate, RecordingBackend backend, FakeAudioBackend[] audio)
    {
        final LoopConfig config = new LoopConfig(rate,
                                                 LoopConfig.DEFAULT_LAG_CAP_SECONDS,
                                                 LoopConfig.DEFAULT_TIME_SCALE,
                                                 LoopConfig.DEFAULT_SNAP_TOLERANCE_SECONDS,
                                                 LoopConfig.DEFAULT_INBOX_CAPACITY, LoopDriver.UNCAPPED);
        final HeadlessPlatform platform = new HeadlessPlatform(PlatformGameExample.WIDTH,
                                                               PlatformGameExample.HEIGHT,
                                                               new DisplayRequest(ScreenMode.WINDOWED,
                                                                                  null,
                                                                                  null,
                                                                                  ScalingPolicy.FIT,
                                                                                  Collections.emptyList()),
                                                               new Log().getSink());
        final long[] time = new long[1];
        final PlatformGameExample game = PlatformGameExample.create(platform,
                                                                    backend,
                                                                    PlatformGameExample.createResources(),
                                                                    config,
                                                                    () -> time[0],
                                                                    new Log());
        audio[0] = new FakeAudioBackend(game.getInbox());
        game.attachAudio(audio[0]);
        final DeviceEvents keys = new DeviceEvents(game.getInbox());
        keys.attach(game.getInput());
        game.start();
        final int steps = steps(rate);
        // The first iteration starts the clock; each following one runs one step.
        platform.iterate();
        for (int step = 0; step < steps; step++)
        {
            post(keys, step, rate);
            time[0] += config.stepNanos();
            platform.iterate();
        }
        return game;
    }

    /**
     * Returns the steps of the run.
     *
     * @param rate The steps per second.
     * @return The steps.
     */
    private static int steps(int rate)
    {
        return (int) Math.round(DURATION * rate);
    }

    /**
     * Posts the key events of a step.
     *
     * @param keys The keyboard.
     * @param step The step.
     * @param rate The steps per second.
     */
    private static void post(DeviceEvents keys, int step, int rate)
    {
        if (step == Math.round(RUN * rate))
        {
            keys.press(Key.RIGHT);
        }
        else if (step == Math.round(JUMP * rate))
        {
            keys.press(Key.SPACE);
        }
        else if (step == Math.round(JUMP_RELEASE * rate))
        {
            keys.release(Key.SPACE);
        }
    }

    /**
     * The hero runs, jumps onto the crate, falls from it and stops against the wall, followed by the camera up to the
     * bound of the map, the same at every rate; one jump sound, the music playing until the close.
     *
     * @param rate The steps per second.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        30, 60, 120
    })
    void testRun(int rate)
    {
        final RecordingBackend backend = new RecordingBackend();
        final FakeAudioBackend[] audio = new FakeAudioBackend[1];

        final PlatformGameExample game = run(rate, backend, audio);

        final PlatformGameExample.State state = game.getState();
        assertEquals(WALL_STOP, state.x(), TOLERANCE);
        assertEquals(GROUND, state.bottom(), TOLERANCE);
        assertTrue(state.grounded());
        assertEquals(1, state.jumps());
        assertEquals(3, state.landings());
        assertEquals(CAMERA_STOP, game.getCamera().getX(), TOLERANCE);
        // One jump sound, one music stream.
        assertEquals(1, audio[0].getPlayed().size());
        assertEquals(1, audio[0].getStreams().size());
        assertEquals(steps(rate) + 1, backend.getFrameCount());
        final List<RecordedCommand> frame = backend.getLastFrame();
        assertFalse(frame.isEmpty());

        final int playing = audio[0].getPlayingCount();
        game.stop();
        game.close();

        // The scene exit stopped the music.
        assertEquals(playing - 1, audio[0].getPlayingCount());
    }

    /**
     * Escape stops the loop at the end of the step that reads it, after the scene updated.
     */
    @Test
    void testQuit()
    {
        final HeadlessPlatform platform = new HeadlessPlatform(PlatformGameExample.WIDTH, PlatformGameExample.HEIGHT);
        final long[] time = new long[1];
        final PlatformGameExample game = PlatformGameExample.create(platform,
                                                                    new RecordingBackend(),
                                                                    PlatformGameExample.createResources(),
                                                                    LoopConfig.DEFAULT,
                                                                    () -> time[0],
                                                                    new Log());
        final DeviceEvents keys = new DeviceEvents(game.getInbox());
        keys.attach(game.getInput());
        game.start();
        platform.iterate();
        time[0] += LoopConfig.DEFAULT.stepNanos();
        platform.iterate();

        keys.press(Key.ESCAPE);
        time[0] += LoopConfig.DEFAULT.stepNanos();
        platform.iterate();

        assertThrows(IllegalStateException.class, platform::iterate);
        game.close();
    }
}
