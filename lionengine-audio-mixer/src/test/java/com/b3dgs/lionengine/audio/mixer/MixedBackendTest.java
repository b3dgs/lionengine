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
package com.b3dgs.lionengine.audio.mixer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.PcmFormat;

/**
 * Tests of the {@link MixedBackend} on a {@link ManualOutput}, headless (ADR-0070, ADR-0126, ADR-0464): its thread, its
 * preparation of a voice, its default output pause, and its close, which releases the output once, after the end of the
 * thread.
 */
final class MixedBackendTest
{
    /** Sample rate of the output. */
    private static final int RATE = 44_100;
    /** Frames of a buffer. */
    private static final int FRAMES = 64;

    /** The output. */
    private final ManualOutput output = new ManualOutput(FRAMES);

    /**
     * The mixing runs on a daemon thread of the given name, set up before the first buffer.
     */
    @Test
    void testThread()
    {
        final TestBackend backend = new TestBackend(output);
        assertFalse(backend.isThreadAlive());

        backend.start();
        output.advance(1);

        final Thread thread = backend.entered.get();
        assertNotEquals(Thread.currentThread(), thread);
        assertEquals(TestBackend.NAME, thread.getName());
        assertTrue(thread.isDaemon());
        assertTrue(backend.isThreadAlive());
        assertTrue(backend.getMixer().getMixedFrames() >= FRAMES);
        backend.close();
    }

    /**
     * The controls reach the mixer, and the output pause holds the voices by default.
     */
    @Test
    void testControls()
    {
        final TestBackend backend = new TestBackend(output);
        final int voice = backend.play(new PcmBuffer(new PcmFormat(RATE, PcmFormat.STEREO), new short[2]), 1.0, true);
        backend.setGain(voice, 0.5);
        backend.setPan(voice, -1.0);
        backend.setPitch(voice, 2.0);
        backend.setLowPass(voice, 1_000.0);
        backend.fade(voice, 0.25, 0.0);
        backend.pauseOutput();

        final byte[] bytes = new byte[backend.getMixer().getBufferBytes()];
        backend.getMixer().mix(bytes);
        final MixVoice state = backend.getMixer().find(voice);
        assertEquals(0.5, state.getGain());
        assertEquals(-1.0, state.getPan());
        assertEquals(2.0, state.getPitch());
        backend.resumeOutput();
        backend.getMixer().mix(bytes);

        assertEquals(0.25, state.getGain());
        backend.pause(voice);
        assertTrue(state.isPaused());
        backend.resume(voice);
        assertFalse(state.isPaused());
        assertEquals(2, backend.getMaxVoices());
        backend.stop(voice);
        assertFalse(backend.isPlaying(voice));
    }

    /**
     * The output is prepared once for each sound and stream played, on the calling thread, before the voice reaches the
     * mixer; the controls do not prepare it.
     */
    @Test
    void testPrepareVoice()
    {
        final TestBackend backend = new TestBackend(output);
        final PcmFormat format = new PcmFormat(RATE, PcmFormat.STEREO);
        assertEquals(0, backend.prepares);

        final int first = backend.play(new PcmBuffer(format, new short[2]), 1.0, true);
        assertEquals(1, backend.prepares);
        assertFalse(backend.playingAtPrepare);
        final int second = backend.play(new RampStream(format, -1L), 1.0);

        assertEquals(2, backend.prepares);
        assertFalse(backend.playingAtPrepare);
        assertTrue(backend.isPlaying(first));
        assertTrue(backend.isPlaying(second));
        backend.pause(first);
        backend.resume(first);
        backend.stop(first);
        assertEquals(2, backend.prepares);
        backend.close();
    }

    /**
     * A play refused for its arguments or after the close does not prepare the output.
     */
    @Test
    void testPrepareVoiceRefused()
    {
        final TestBackend backend = new TestBackend(output);
        final PcmFormat format = new PcmFormat(RATE, PcmFormat.STEREO);
        final PcmBuffer sound = new PcmBuffer(format, new short[2]);
        final RampStream stream = new RampStream(format, -1L);

        assertThrows(IllegalArgumentException.class, () -> backend.play((PcmBuffer) null, 1.0, false));
        assertThrows(IllegalArgumentException.class, () -> backend.play(sound, 2.0, false));
        assertThrows(IllegalArgumentException.class, () -> backend.play(stream, -1.0));
        backend.close();
        assertThrows(IllegalStateException.class, () -> backend.play(sound, 1.0, false));
        assertThrows(IllegalStateException.class, () -> backend.play(stream, 1.0));

        assertEquals(0, backend.prepares);
    }

    /**
     * The close stops the thread, then releases the output, once.
     */
    @Test
    void testClose()
    {
        final TestBackend backend = new TestBackend(output);
        backend.start();
        output.awaitFirstWrite();

        backend.close();
        backend.close();

        assertTrue(output.isClosed());
        assertFalse(backend.isThreadAlive());
        assertEquals(1, backend.releases);
        assertFalse(backend.aliveAtRelease);
    }

    /**
     * The mixer, the output and the name are required.
     */
    @Test
    void testArguments()
    {
        final SoftwareMixer mixer = new SoftwareMixer(new InboxSpy(), 1, RATE, FRAMES);

        assertThrows(IllegalArgumentException.class, () -> new TestBackend(null, output, TestBackend.NAME));
        assertThrows(IllegalArgumentException.class, () -> new TestBackend(mixer, null, TestBackend.NAME));
        assertThrows(IllegalArgumentException.class, () -> new TestBackend(mixer, output, null));
        final AudioBackend backend = new TestBackend(mixer, output, TestBackend.NAME);
        assertSame(mixer, ((MixedBackend) backend).getMixer());
    }

    /**
     * Backend of the tests, recording the calls of its hooks.
     */
    private static final class TestBackend extends MixedBackend
    {
        /** Name of the mixing thread. */
        private static final String NAME = "test-backend";

        /** The thread set up. */
        private final AtomicReference<Thread> entered = new AtomicReference<>();
        /** The preparations of a voice. */
        private int prepares;
        /** {@code true} if the voice about to play was already in the mixer at the last preparation. */
        private boolean playingAtPrepare;
        /** The releases of the output. */
        private int releases;
        /** {@code true} if the thread ran at the release. */
        private boolean aliveAtRelease;

        /**
         * Creates the backend with its own mixer of two voices.
         *
         * @param output The output.
         */
        TestBackend(MixOutput output)
        {
            this(new SoftwareMixer(new InboxSpy(), 2, RATE, FRAMES), output, NAME);
        }

        /**
         * Creates the backend.
         *
         * @param mixer The mixer.
         * @param output The output.
         * @param name The name of the thread.
         */
        TestBackend(SoftwareMixer mixer, MixOutput output, String name)
        {
            super(mixer, output, name);
        }

        @Override
        protected void enterThread()
        {
            entered.set(Thread.currentThread());
        }

        @Override
        protected void prepareVoice()
        {
            prepares++;
            // The mixer numbers its voices from 1: the voice prepared is the one of this rank.
            playingAtPrepare = isPlaying(prepares);
        }

        @Override
        protected void releaseOutput()
        {
            releases++;
            aliveAtRelease = isThreadAlive();
        }
    }
}
