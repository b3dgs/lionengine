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
package com.b3dgs.lionengine.composition;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.PlatformEvent;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;

/**
 * Tests {@link BackgroundAudioPause} on the headless platform: the master pause set in the background and ended on
 * return, the pause of the game kept, the listener detached, no allocation per event (ADR-0117 decision 3, ADR-0146
 * decision 2, REQ-AUDIO-011, REQ-PLATFORM-002).
 */
final class BackgroundAudioPauseTest
{
    /** Logical frame size of the test. */
    private static final int SIZE = 64;
    /** Changes of a round of the allocation test. */
    private static final int CHANGES = 1_000;
    /** Tolerance of the allocation test, in bytes. */
    private static final long ALLOCATION_TOLERANCE = 64L;

    /** Game loop of the platform. */
    private final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, new Log(), step ->
    {
        // Nothing updates.
    }, (alpha, delta) ->
    {
        // Nothing renders.
    });
    /** Audio backend, telling whether its output is paused. */
    private final FakeAudioBackend backend = new FakeAudioBackend(loop.getInbox());
    /** Audio system of the game. */
    private final Audio audio = new Audio(backend);
    /** Platform of the game, started. */
    private final HeadlessPlatform platform = new HeadlessPlatform(SIZE,
                                                                   SIZE,
                                                                   new DisplayRequest(ScreenMode.WINDOWED,
                                                                                      null,
                                                                                      null,
                                                                                      ScalingPolicy.FIT,
                                                                                      Collections.emptyList()),
                                                                   new Log().getSink());

    /**
     * Creates the test.
     */
    BackgroundAudioPauseTest()
    {
        platform.start(loop, loop.getInbox());
    }

    /**
     * Posts a lifecycle event and runs the frame that delivers it.
     *
     * @param kind The background or the foreground.
     */
    private void deliver(PlatformEvent.Kind kind)
    {
        platform.post(kind);
        platform.iterate();
    }

    /**
     * The master pause is set when the application goes to the background, on the runtime thread at the delivery of
     * the event, and ended when it comes back.
     */
    @Test
    void testPauseAndResume()
    {
        BackgroundAudioPause.attach(platform, audio);
        platform.iterate();
        assertFalse(audio.isMasterPaused());

        platform.post(PlatformEvent.Kind.BACKGROUND);
        assertFalse(audio.isMasterPaused());
        platform.iterate();
        assertTrue(audio.isMasterPaused());
        assertTrue(backend.isOutputPaused());

        deliver(PlatformEvent.Kind.FOREGROUND);
        assertFalse(audio.isMasterPaused());
        assertFalse(backend.isOutputPaused());

        deliver(PlatformEvent.Kind.BACKGROUND);
        assertTrue(audio.isMasterPaused());
        deliver(PlatformEvent.Kind.FOREGROUND);
        assertFalse(audio.isMasterPaused());
    }

    /**
     * Audio the game paused itself before the background stays paused on return; once the game ends its pause, the
     * next background and return pause and resume the audio again.
     */
    @Test
    void testPauseOfTheGameKept()
    {
        BackgroundAudioPause.attach(platform, audio);
        audio.setMasterPaused(true);

        deliver(PlatformEvent.Kind.BACKGROUND);
        assertTrue(audio.isMasterPaused());
        deliver(PlatformEvent.Kind.FOREGROUND);
        assertTrue(audio.isMasterPaused());
        assertTrue(backend.isOutputPaused());

        audio.setMasterPaused(false);
        deliver(PlatformEvent.Kind.BACKGROUND);
        assertTrue(audio.isMasterPaused());
        deliver(PlatformEvent.Kind.FOREGROUND);
        assertFalse(audio.isMasterPaused());
    }

    /**
     * A foreground without a background before changes nothing, and a second background before the return keeps what
     * the first one recorded.
     */
    @Test
    void testUnpairedEvents()
    {
        final BackgroundAudioPause pause = BackgroundAudioPause.attach(platform, audio);
        audio.setMasterPaused(true);
        pause.onForegroundChanged(true);
        assertTrue(audio.isMasterPaused());
        audio.setMasterPaused(false);
        pause.onForegroundChanged(true);
        assertFalse(audio.isMasterPaused());

        pause.onForegroundChanged(false);
        pause.onForegroundChanged(false);
        assertTrue(audio.isMasterPaused());
        pause.onForegroundChanged(true);
        assertFalse(audio.isMasterPaused());
    }

    /**
     * Once detached, the listener is no longer told: the audio plays on in the background; detaching again has no
     * effect.
     */
    @Test
    void testDetach()
    {
        final BackgroundAudioPause pause = BackgroundAudioPause.attach(platform, audio);
        pause.detach();
        pause.detach();

        deliver(PlatformEvent.Kind.BACKGROUND);
        assertFalse(audio.isMasterPaused());
        deliver(PlatformEvent.Kind.FOREGROUND);
        assertFalse(audio.isMasterPaused());
    }

    /**
     * {@code null} arguments are refused.
     */
    @Test
    void testArguments()
    {
        assertThrows(IllegalArgumentException.class, () -> BackgroundAudioPause.attach(null, audio));
        assertThrows(IllegalArgumentException.class, () -> BackgroundAudioPause.attach(platform, null));
    }

    /**
     * Going to the background and coming back allocates nothing in steady state (REQ-RT-006).
     */
    @Test
    void testNoAllocation()
    {
        final BackgroundAudioPause pause = BackgroundAudioPause.attach(platform, audio);
        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < CHANGES; i++)
            {
                pause.onForegroundChanged(false);
                pause.onForegroundChanged(true);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertFalse(audio.isMasterPaused());
    }
}
