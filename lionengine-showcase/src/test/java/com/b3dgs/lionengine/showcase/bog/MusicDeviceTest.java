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
package com.b3dgs.lionengine.showcase.bog;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.PcmFormat;
import com.b3dgs.lionengine.audio.PcmStream;
import com.b3dgs.lionengine.audio.javasound.JavaSoundBackend;

/**
 * Two long sounds started in the same step start together on Java Sound, within {@value #TOGETHER_MILLIS} ms
 * (ADR-0272, "Music"; ADR-0286): the march and its battle layer, played one after the other in the same step, are
 * first read by the mixer within that time. It needs a sound device: tagged {@code audio-device}, run on a desktop by
 * the profile {@code audio-device-tests}, never in CI (ADR-0070); the Android part is the device test of batch 7.
 */
@Tag("audio-device")
final class MusicDeviceTest
{
    /** Most time between the first reads of the two sounds, in milliseconds. */
    private static final long TOGETHER_MILLIS = 10L;
    /** Sample rate of the sounds, as the music. */
    private static final int RATE = 22_050;
    /** Length of a sound, in frames: two seconds. */
    private static final int FRAMES = RATE * 2;
    /** Most time to wait for the mixer to read both. */
    private static final Duration LISTEN = Duration.ofSeconds(2L);
    /** Nanoseconds in a millisecond. */
    private static final long MILLI = 1_000_000L;

    /**
     * Skips the test without a Java Sound line.
     */
    @BeforeAll
    static void requireLine()
    {
        boolean opened;
        try
        {
            new JavaSoundBackend(new InboxSpy()).close();
            opened = true;
        }
        catch (final IllegalStateException exception)
        {
            opened = false;
        }
        assumeTrue(opened, "No Java Sound line");
    }

    /**
     * A silent stream that keeps the time of its first read by the mixer and counts it down.
     */
    private static final class Probe implements PcmStream
    {
        /** The first reads still awaited. */
        private final CountDownLatch reads;
        /** The format. */
        private final PcmFormat format = new PcmFormat(RATE, PcmFormat.MONO);
        /** The time of the first read, {@code 0} before it. */
        private final AtomicLong first = new AtomicLong();
        /** The frames left. */
        private int left = FRAMES;

        /**
         * Creates a probe.
         *
         * @param reads The first reads still awaited, counted down by the first read of this probe.
         */
        Probe(CountDownLatch reads)
        {
            this.reads = reads;
        }

        @Override
        public PcmFormat getFormat()
        {
            return format;
        }

        @Override
        public int read(short[] target, int offset, int frames)
        {
            if (first.compareAndSet(0L, System.nanoTime()))
            {
                reads.countDown();
            }
            final int count = Math.min(frames, left);
            for (int i = 0; i < count; i++)
            {
                target[offset + i] = 0;
            }
            left -= count;
            return count;
        }

        /**
         * Returns the time of the first read.
         *
         * @return The time, in nanoseconds, {@code 0} before it.
         */
        long getFirst()
        {
            return first.get();
        }
    }

    /**
     * The march and the battle layer, started in the same step, are first read within {@value #TOGETHER_MILLIS} ms.
     *
     * @throws InterruptedException If interrupted while waiting for the reads.
     */
    @Test
    void testStartTogether() throws InterruptedException
    {
        final CountDownLatch reads = new CountDownLatch(2);
        final Probe march = new Probe(reads);
        final Probe battle = new Probe(reads);
        try (AudioBackend backend = new JavaSoundBackend(new InboxSpy()))
        {
            backend.play(march, 1.0);
            backend.play(battle, 0.0);
            assertTrue(reads.await(LISTEN.toMillis(), TimeUnit.MILLISECONDS), "Both read");
        }
        final long apart = Math.abs(march.getFirst() - battle.getFirst()) / MILLI;
        assertTrue(apart <= TOGETHER_MILLIS, apart + " ms");
    }
}
