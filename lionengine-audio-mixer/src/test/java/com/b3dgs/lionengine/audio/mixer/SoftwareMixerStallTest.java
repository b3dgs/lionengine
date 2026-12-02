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
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.PcmFormat;
import com.b3dgs.lionengine.audio.PcmStream;

/**
 * Tests of {@link SoftwareMixer} while its mixing thread is held inside a slow stream: the controls of the runtime
 * thread do not wait for the stream, except the stop and the pause of that very voice, the pause of the output and
 * the close, which return only once the stream is no longer read (REQ-AUDIO-006, REQ-AUDIO-009, ADR-0070, ADR-0126).
 */
final class SoftwareMixerStallTest
{
    /** Sample rate of the output. */
    private static final int RATE = 44_100;
    /** Frames of a mixed buffer. */
    private static final int FRAMES = 64;
    /** Format of the sounds. */
    private static final PcmFormat STEREO = new PcmFormat(RATE, PcmFormat.STEREO);
    /** Bound of a control that must not wait, and of the waits of the test. */
    private static final Duration BOUND = Duration.ofSeconds(5L);
    /** Time during which a call that must wait is watched, in milliseconds. */
    private static final long WATCH_MILLIS = 150L;

    /** The mixer. */
    private final SoftwareMixer mixer = new SoftwareMixer(new InboxSpy(), 4, RATE, FRAMES);
    /** The stream that holds the mixing thread. */
    private final StalledStream stream = new StalledStream();
    /** The mixing thread: one buffer. */
    private final Thread mixing = new Thread(() -> mixer.mix(new byte[mixer.getBufferBytes()]), "test-mixing");

    /**
     * Creates the test.
     */
    SoftwareMixerStallTest()
    {
        super();
    }

    /**
     * Lets the mixing thread go and waits for it.
     *
     * @throws InterruptedException If interrupted.
     */
    @AfterEach
    void finish() throws InterruptedException
    {
        stream.release();
        mixing.join(BOUND.toMillis());
        assertFalse(mixing.isAlive());
    }

    /**
     * Starts the mixing of one buffer and waits until it is held inside the stream.
     *
     * @throws InterruptedException If interrupted.
     */
    private void stall() throws InterruptedException
    {
        mixing.start();
        assertTrue(stream.awaitEntered());
    }

    /**
     * Runs a call on another thread and tells whether it is still waiting after a while.
     *
     * @param call The call.
     * @return The thread of the call, still alive if it waits.
     * @throws InterruptedException If interrupted.
     */
    private static Thread watch(Runnable call) throws InterruptedException
    {
        final Thread thread = new Thread(call, "test-control");
        thread.start();
        thread.join(WATCH_MILLIS);
        return thread;
    }

    /**
     * While a stream is being read, every control of another voice returns at once, and so do the play of a new voice
     * and the gain, fade, resume and state of the voice being read.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testControlsDoNotWaitForTheStream() throws InterruptedException
    {
        final PcmBuffer sound = new PcmBuffer(STEREO, new short[FRAMES * 8 * PcmFormat.STEREO]);
        final int slow = mixer.play(stream, 1.0);
        final int other = mixer.play(sound, 1.0, true);
        stall();

        assertTimeoutPreemptively(BOUND, () ->
        {
            final int played = mixer.play(sound, 0.5, false);
            assertNotEquals(AudioBackend.NO_VOICE, played);
            mixer.setGain(other, 0.25);
            mixer.fade(other, 0.0, 1.0);
            mixer.pause(other);
            mixer.resume(other);
            assertTrue(mixer.isPlaying(other));
            mixer.stop(other);
            assertFalse(mixer.isPlaying(other));
            mixer.stop(played);

            mixer.setGain(slow, 0.5);
            mixer.fade(slow, 1.0, 0.5);
            mixer.resume(slow);
            assertTrue(mixer.isPlaying(slow));
            mixer.resumeOutput();
            assertEquals(0L, mixer.getMixedFrames());
        });
        assertTrue(stream.isHeld());
    }

    /**
     * The stop of the voice being read waits for the end of that read, then the stream is never read again.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testStopWaitsForItsOwnStream() throws InterruptedException
    {
        final int slow = mixer.play(stream, 1.0);
        stall();

        final Thread stop = watch(() -> mixer.stop(slow));
        assertTrue(stop.isAlive());
        assertTrue(mixer.isPlaying(slow));

        stream.release();
        stop.join(BOUND.toMillis());
        assertFalse(stop.isAlive());
        assertFalse(mixer.isPlaying(slow));
        mixing.join(BOUND.toMillis());
        final int reads = stream.getReads();
        mixer.mix(new byte[mixer.getBufferBytes()]);
        assertEquals(reads, stream.getReads());
    }

    /**
     * The pause of the voice being read and the pause of the output wait for the end of that read, then the stream
     * is not read while paused.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testPausesWaitForTheStream() throws InterruptedException
    {
        final int slow = mixer.play(stream, 1.0);
        stall();

        final Thread pause = watch(() -> mixer.pause(slow));
        final Thread output = watch(mixer::pauseOutput);
        assertTrue(pause.isAlive());
        assertTrue(output.isAlive());

        stream.release();
        pause.join(BOUND.toMillis());
        output.join(BOUND.toMillis());
        assertFalse(pause.isAlive());
        assertFalse(output.isAlive());
        mixing.join(BOUND.toMillis());
        final int reads = stream.getReads();
        final byte[] buffer = new byte[mixer.getBufferBytes()];
        for (int i = 0; i < 64; i++)
        {
            assertTrue(mixer.mix(buffer));
        }
        assertEquals(reads, stream.getReads());
        mixer.resumeOutput();
        for (int i = 0; i < 64; i++)
        {
            mixer.mix(buffer);
        }
        assertEquals(reads, stream.getReads());
        mixer.resume(slow);
        for (int i = 0; i < 64; i++)
        {
            mixer.mix(buffer);
        }
        assertTrue(stream.getReads() > reads);
    }

    /**
     * The close waits for the end of the read in progress, then nothing is read or mixed.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testCloseWaitsForTheStream() throws InterruptedException
    {
        final int slow = mixer.play(stream, 1.0);
        stall();

        final Thread close = watch(mixer::close);
        assertTrue(close.isAlive());

        stream.release();
        close.join(BOUND.toMillis());
        assertFalse(close.isAlive());
        assertFalse(mixer.isPlaying(slow));
        mixing.join(BOUND.toMillis());
        final int reads = stream.getReads();
        assertFalse(mixer.mix(new byte[mixer.getBufferBytes()]));
        assertEquals(reads, stream.getReads());
    }

    /**
     * A stream whose first read waits until released.
     */
    private static final class StalledStream implements PcmStream
    {
        /** Counted down when the first read starts. */
        private final CountDownLatch entered = new CountDownLatch(1);
        /** Counted down to let the reads go. */
        private final CountDownLatch released = new CountDownLatch(1);
        /** The reads so far. */
        private final AtomicInteger reads = new AtomicInteger();
        /** {@code true} while a read waits. */
        private final AtomicBoolean held = new AtomicBoolean();

        /**
         * Creates the stream.
         */
        StalledStream()
        {
            super();
        }

        /**
         * Waits for the first read.
         *
         * @return {@code true} if a read started in time.
         * @throws InterruptedException If interrupted.
         */
        boolean awaitEntered() throws InterruptedException
        {
            return entered.await(BOUND.toMillis(), TimeUnit.MILLISECONDS);
        }

        /**
         * Lets the reads go.
         */
        void release()
        {
            released.countDown();
        }

        /**
         * Returns the reads so far.
         *
         * @return The number of reads.
         */
        int getReads()
        {
            return reads.get();
        }

        /**
         * Tells whether a read is waiting.
         *
         * @return {@code true} while held.
         */
        boolean isHeld()
        {
            return held.get();
        }

        @Override
        public PcmFormat getFormat()
        {
            return STEREO;
        }

        @Override
        public int read(short[] target, int offset, int frames)
        {
            reads.incrementAndGet();
            held.set(true);
            entered.countDown();
            try
            {
                released.await();
            }
            catch (final InterruptedException exception)
            {
                Thread.currentThread().interrupt();
            }
            held.set(false);
            return frames;
        }
    }
}
