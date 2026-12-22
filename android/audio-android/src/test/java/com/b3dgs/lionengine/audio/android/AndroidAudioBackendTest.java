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
package com.b3dgs.lionengine.audio.android;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.PcmFormat;
import com.b3dgs.lionengine.audio.mixer.RampStream;

/**
 * Tests of the {@link AndroidAudioBackend} with its mixing thread on a {@link FakeDevice}, on the JVM (ADR-0069,
 * ADR-0117, ADR-0126, REQ-AUDIO-002, REQ-AUDIO-003): the thread at the priority of audio threads, the audio focus
 * requested at the creation and at each resume, given up at each pause and at the close, a loss holding the output, the
 * close stopping the thread before the release of the device, the defaults and the positions.
 */
final class AndroidAudioBackendTest
{
    /** Sample rate of the device. */
    private static final int RATE = 48_000;
    /** Frames of the sound of the tests: 1,000 output frames. */
    private static final int FRAMES = 1_000;
    /** Frames let play by a step of the tests: past the end of the sound. */
    private static final int STEP = 4 * AndroidAudioBackend.BUFFER_FRAMES;
    /** Format of the sounds of the tests, at the rate of the device. */
    private static final PcmFormat FORMAT = new PcmFormat(RATE, PcmFormat.STEREO);

    /**
     * Creates a sound of the tests.
     *
     * @return The sound, silent.
     */
    private static PcmBuffer sound()
    {
        return new PcmBuffer(FORMAT, new short[FRAMES * PcmFormat.STEREO]);
    }

    /** The inbox. */
    private final InboxSpy inbox = new InboxSpy();
    /** The ended voices. */
    private final List<Integer> ended = new ArrayList<>();
    /** The device. */
    private final FakeDevice device = new FakeDevice(RATE, AndroidAudioBackend.BUFFER_FRAMES);
    /** The backend of the test, closed after it. */
    private AndroidAudioBackend backend;

    /**
     * Creates the backend on the device, listening to the ends.
     *
     * @return The backend.
     */
    private AndroidAudioBackend create()
    {
        backend = new AndroidAudioBackend(inbox, AndroidAudioBackend.DEFAULT_MAX_VOICES, device);
        backend.setVoiceListener(ended::add);
        return backend;
    }

    /**
     * Lets frames play and delivers the ends.
     */
    private void step()
    {
        device.getOutput().advanceFrames(STEP);
        inbox.deliverAll();
    }

    /**
     * Closes the backend of the test.
     */
    @AfterEach
    void close()
    {
        if (backend != null)
        {
            backend.close();
        }
    }

    /**
     * The defaults match the latency target: 4 buffers between a play and the platform mixer with the smallest track,
     * within 100 ms at 44,100 Hz and above; the voices are twice the short voices of {@link Audio}, as on the desktop.
     */
    @Test
    void testDefaults()
    {
        final double latency = (double) AndroidAudioBackend.BUFFER_FRAMES * (AndroidAudioBackend.TRACK_BUFFERS + 1)
                               / 44_100.0;
        assertTrue(latency <= 0.1, "Latency " + latency);
        assertEquals(2 * Audio.DEFAULT_MAX_VOICES, AndroidAudioBackend.DEFAULT_MAX_VOICES);
        assertEquals(AndroidAudioBackend.DEFAULT_MAX_VOICES, create().getMaxVoices());
        assertEquals(RATE, backend.getSampleRate());
    }

    /**
     * The mixing thread raises its priority once, before mixing, mixes into the device and posts the ends from itself;
     * the positions are the frames mixed and the frames the device played.
     */
    @Test
    void testMixingThread()
    {
        create();
        device.getOutput().advance(0);
        final int voice = backend.play(sound(), 1.0, false);

        step();

        final Thread mixing = device.getRaised();
        assertNotNull(mixing);
        assertNotEquals(Thread.currentThread(), mixing);
        assertTrue(mixing.isDaemon());
        assertEquals(1, device.getRaises());
        assertEquals(List.of(Integer.valueOf(voice)), ended);
        assertTrue(backend.getMixedFrames() >= STEP);
        assertEquals(device.getOutput().getPlayedFrames(), backend.getPlayedFrames());
        assertTrue(backend.getMixedFrames() > backend.getPlayedFrames());
    }

    /**
     * The focus is requested at the creation; granted, the output plays and the device is never paused.
     */
    @Test
    void testFocusGranted()
    {
        create();

        assertEquals(1, device.getRequests());
        assertTrue(backend.isFocused());
        assertFalse(backend.isHeld());
        assertEquals(0, device.getPauses());
    }

    /**
     * A focus refused at the creation holds the output: the device is paused and a voice played meanwhile waits; the
     * next resume of the output requests the focus again and the voice plays.
     */
    @Test
    void testFocusRefused()
    {
        device.setGrant(false);
        create();
        assertTrue(backend.isHeld());
        assertTrue(device.isPaused());
        final int voice = backend.play(sound(), 1.0, false);

        step();
        assertTrue(ended.isEmpty());
        assertTrue(backend.isPlaying(voice));
        device.setGrant(true);
        backend.resumeOutput();

        assertEquals(2, device.getRequests());
        assertFalse(backend.isHeld());
        assertFalse(device.isPaused());
        step();
        assertEquals(List.of(Integer.valueOf(voice)), ended);
    }

    /**
     * A loss of the focus holds the output and keeps the voices; its return plays them on.
     */
    @Test
    void testFocusLossAndGain()
    {
        create();
        final int voice = backend.play(sound(), 1.0, false);
        device.changeFocus(false);

        step();

        assertTrue(backend.isHeld());
        assertTrue(device.isPaused());
        assertTrue(ended.isEmpty());
        device.changeFocus(false);
        assertEquals(1, device.getPauses());
        device.changeFocus(true);
        assertFalse(backend.isHeld());
        assertEquals(1, device.getPlays());
        step();
        assertEquals(List.of(Integer.valueOf(voice)), ended);
    }

    /**
     * Pausing the output gives the focus up and pauses the device, once; a focus change meanwhile is ignored; resuming
     * requests the focus again and plays the device, once.
     */
    @Test
    void testOutputPauseAndFocus()
    {
        create();

        backend.pauseOutput();
        backend.pauseOutput();
        device.changeFocus(true);

        assertEquals(1, device.getAbandons());
        assertEquals(1, device.getPauses());
        assertFalse(backend.isFocused());
        assertTrue(backend.isHeld());
        backend.resumeOutput();
        backend.resumeOutput();
        assertEquals(2, device.getRequests());
        assertEquals(1, device.getPlays());
        assertTrue(backend.isFocused());
        assertFalse(backend.isHeld());
    }

    /**
     * A request refused or lost is given up all the same at the pause of the output and at the close, since the
     * platform keeps it until then; given up once only.
     */
    @Test
    void testAbandonAfterRefusalAndLoss()
    {
        device.setGrant(false);
        create();

        backend.pauseOutput();
        backend.pauseOutput();

        assertEquals(1, device.getAbandons());
        device.setGrant(true);
        backend.resumeOutput();
        device.changeFocus(false);
        backend.close();
        assertEquals(2, device.getAbandons());
        assertEquals(2, device.getRequests());
    }

    /**
     * A resume while the focus is lost for good requests it again; refused, the output stays held.
     */
    @Test
    void testResumeAfterLoss()
    {
        create();
        device.changeFocus(false);
        device.setGrant(false);

        backend.resumeOutput();

        assertEquals(2, device.getRequests());
        assertTrue(backend.isHeld());
        device.setGrant(true);
        backend.resumeOutput();
        assertFalse(backend.isHeld());
    }

    /**
     * Closing gives the focus up, stops the mixing thread, then releases the device; a stream is no longer read; the
     * later calls and focus changes have no effect, and closing again does nothing.
     */
    @Test
    void testClose()
    {
        create();
        device.getOutput().setFreeRunning(true);
        final RampStream stream = new RampStream(FORMAT, -1L);
        backend.play(stream, 1.0);
        while (stream.getCalls() == 0)
        {
            Thread.onSpinWait();
        }

        backend.close();
        stream.forbid();
        final long played = backend.getPlayedFrames();
        backend.close();
        backend.pauseOutput();
        backend.resumeOutput();
        device.changeFocus(true);

        assertFalse(backend.isMixing());
        assertTrue(device.isReleased());
        assertFalse(device.isAliveAtRelease());
        assertTrue(device.getOutput().isClosed());
        assertEquals(1, device.getAbandons());
        assertEquals(1, device.getRequests());
        assertFalse(stream.isViolated());
        assertEquals(played, backend.getPlayedFrames());
        assertThrows(IllegalStateException.class, () -> backend.play(sound(), 1.0, false));
    }

    /**
     * Invalid arguments are refused before any track is opened, so that this test needs no device.
     */
    @Test
    void testArguments()
    {
        assertThrows(IllegalArgumentException.class, () -> new AndroidAudioBackend(null, inbox));
        assertThrows(IllegalArgumentException.class, () -> new AndroidAudioBackend(null, inbox, 1));
        assertThrows(IllegalArgumentException.class, () -> new AndroidAudioBackend(null, inbox, 0));
        assertThrows(IllegalArgumentException.class, () -> new AndroidAudioBackend(null, 1, device));
        final Log log = new Log();
        assertThrows(IllegalArgumentException.class, () -> AndroidAudioBackend.openOrSilent(null, inbox, log));
        assertThrows(IllegalArgumentException.class, () -> AndroidAudioBackend.openOrSilent(null, inbox, null));
        assertThrows(IllegalArgumentException.class, () -> new AndroidAudioBackend(inbox, 0, device));
    }
}
