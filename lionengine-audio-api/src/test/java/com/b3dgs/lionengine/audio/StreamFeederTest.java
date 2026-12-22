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
package com.b3dgs.lionengine.audio;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.AbstractQueuedSynchronizer;
import java.util.concurrent.locks.LockSupport;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import com.b3dgs.lionengine.AllocationMeasure;

/**
 * Tests of {@link StreamFeeder}, the decoder thread of the streamed sounds: the reading never waits for it, no frame is
 * lost by a late decoding, a source is not closed while it is read, an error costs one sound, and the thread ends with
 * the last buffer (ADR-0473, REQ-AUDIO-006). The test thread reads as the mixing thread does; latches order the
 * threads, and no result depends on their speed.
 */
@Timeout(value = 60L, unit = TimeUnit.SECONDS)
final class StreamFeederTest
{
    /** Chunks of the buffers. */
    private static final int CHUNKS = 2;
    /** Frames of a chunk. */
    private static final int CHUNK_FRAMES = 100;
    /** Frames of a buffer. */
    private static final int RING_FRAMES = CHUNKS * CHUNK_FRAMES;
    /** A frame no test reaches. */
    private static final long FAR = Long.MAX_VALUE / 2L;

    /** The feeder. */
    private final StreamFeeder feeder = new StreamFeeder();

    /**
     * Creates a buffer of the feeder, filled and started, as the play of a long sound does.
     *
     * @param source The source.
     * @return The buffer.
     */
    private StreamBuffer start(PcmSource source)
    {
        final LongSoundLoader.Opened opened = new LongSoundLoader.Opened(null, source);
        final StreamBuffer buffer = new StreamBuffer(feeder, opened, CHUNKS, CHUNK_FRAMES, null);
        buffer.fill();
        buffer.start();
        return buffer;
    }

    /**
     * Returns the samples of frames in order.
     *
     * @param from The first frame.
     * @param frames The number of frames.
     * @return The samples.
     */
    private static short[] samples(long from, int frames)
    {
        final short[] samples = new short[frames];
        for (int i = 0; i < frames; i++)
        {
            samples[i] = GatedSource.sample(from + i);
        }
        return samples;
    }

    /**
     * A decoding that takes for ever holds neither the reading, which gives silence, nor the sound, which goes on from
     * its next frame once decoded.
     */
    @Test
    void testLateDecoding()
    {
        final GatedSource source = new GatedSource(RING_FRAMES, FAR, null);
        final StreamBuffer buffer = start(source);
        final short[] ring = new short[RING_FRAMES];
        final short[] silence = new short[RING_FRAMES];

        assertEquals(RING_FRAMES, buffer.read(ring, 0, RING_FRAMES));
        source.awaitGate();
        for (int i = 0; i < 10; i++)
        {
            assertEquals(RING_FRAMES, buffer.read(silence, 0, RING_FRAMES));
        }

        assertArrayEquals(samples(0L, RING_FRAMES), ring);
        assertArrayEquals(new short[RING_FRAMES], silence);
        source.open();
        buffer.fill();
        assertEquals(RING_FRAMES, buffer.read(ring, 0, RING_FRAMES));
        assertArrayEquals(samples(RING_FRAMES, RING_FRAMES), ring);
        assertNull(buffer.close());
        assertTrue(source.isClosed());
    }

    /**
     * A sound read faster than it is decoded gives every frame once, in order, between silences, then ends.
     */
    @Test
    void testNoFrameLost()
    {
        final int frames = 200 * CHUNK_FRAMES + 7;
        final StreamBuffer buffer = start(new GatedSource(FAR, frames, null));
        final short[] target = new short[33];
        final short[] heard = new short[frames];
        int count = 0;
        int read;
        do
        {
            read = buffer.read(target, 0, target.length);
            for (int i = 0; i < read; i++)
            {
                if (target[i] != 0)
                {
                    heard[count] = target[i];
                    count++;
                }
            }
        }
        while (read == target.length);

        assertEquals(frames, count);
        assertArrayEquals(samples(0L, frames), heard);
        assertNull(buffer.getFailure());
        buffer.close();
    }

    /**
     * A close waits for the chunk being decoded: the source is not closed while it is read.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testCloseWaitsForDecoding() throws InterruptedException
    {
        final GatedSource source = new GatedSource(RING_FRAMES, FAR, null);
        final StreamBuffer buffer = start(source);
        buffer.read(new short[RING_FRAMES], 0, RING_FRAMES);
        source.awaitGate();

        final Thread closing = new Thread(buffer::close, "closing");
        closing.start();
        while (closing.getState() != Thread.State.WAITING)
        {
            Thread.onSpinWait();
        }
        assertFalse(source.isClosed());
        source.open();
        closing.join();

        assertTrue(source.isClosed());
        assertFalse(source.isClosedWhileRead());
    }

    /**
     * One thread, a daemon, serves every buffer; it ends with the last one, and a later buffer has a new one; a buffer
     * decoded to its end needs none.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testThreadLife() throws InterruptedException
    {
        final StreamBuffer ended = start(new GatedSource(FAR, 10L, null));
        assertNull(feeder.getThread());
        ended.close();

        final StreamBuffer first = start(new GatedSource(FAR, FAR, null));
        final Thread thread = feeder.getThread();
        final StreamBuffer second = start(new GatedSource(FAR, FAR, null));
        assertSame(thread, feeder.getThread());
        assertTrue(thread.isDaemon());

        first.close();
        assertSame(thread, feeder.getThread());
        assertTrue(thread.isAlive());
        second.close();
        thread.join();
        assertNull(feeder.getThread());

        final StreamBuffer third = start(new GatedSource(FAR, FAR, null));
        final Thread other = feeder.getThread();
        assertNotSame(thread, other);
        third.close();
        other.join();
        assertNull(feeder.getThread());
    }

    /**
     * A wake-up given while the decoder thread waits for the lock of a buffer is not lost to that wait: the thread sees
     * the removal of its last buffer and ends. The lock is held by a filling stopped at its gate.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testWakeDuringLockWait() throws InterruptedException
    {
        final GatedSource source = new GatedSource(RING_FRAMES, RING_FRAMES, null);
        final LongSoundLoader.Opened opened = new LongSoundLoader.Opened(null, source);
        final StreamBuffer buffer = new StreamBuffer(feeder, opened, CHUNKS, CHUNK_FRAMES, null);
        buffer.fill();
        buffer.read(new short[RING_FRAMES], 0, RING_FRAMES);
        final Thread filling = new Thread(buffer::fill, "filling");
        filling.start();
        source.awaitGate();
        buffer.start();
        final Thread thread = feeder.getThread();
        while (!(LockSupport.getBlocker(thread) instanceof AbstractQueuedSynchronizer))
        {
            Thread.onSpinWait();
        }

        feeder.remove(buffer);
        source.open();
        filling.join();
        thread.join();

        assertNull(feeder.getThread());
    }

    /**
     * An error of a decoder ends its sound, with a failure, and its thread; another thread goes on with the other
     * sounds.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testDecoderError() throws InterruptedException
    {
        final AssertionError error = new AssertionError("Decoder error");
        final GatedSource failing = new GatedSource(RING_FRAMES, FAR, error);
        final StreamBuffer broken = start(failing);
        final StreamBuffer other = start(new GatedSource(FAR, FAR, null));
        final Thread thread = feeder.getThread();
        final CountDownLatch uncaught = new CountDownLatch(1);
        thread.setUncaughtExceptionHandler((ended, thrown) ->
        {
            if (thrown == error)
            {
                uncaught.countDown();
            }
        });
        final short[] target = new short[RING_FRAMES];
        broken.read(target, 0, RING_FRAMES);
        failing.awaitGate();

        failing.open();
        GatedSource.await(uncaught);
        thread.join();

        assertEquals(0, broken.read(target, 0, RING_FRAMES));
        assertInstanceOf(IllegalStateException.class, broken.getFailure());
        final Thread replacing = feeder.getThread();
        assertNotSame(thread, replacing);
        assertTrue(replacing.isAlive());
        broken.close();
        other.close();
        replacing.join();
    }

    /**
     * The reading that wakes the decoder thread allocates nothing.
     */
    @Test
    void testReadAllocatesNothing()
    {
        final StreamBuffer buffer = start(new GatedSource(FAR, FAR, null));
        final short[] target = new short[33];
        final Runnable workload = () ->
        {
            for (int i = 0; i < 2_000; i++)
            {
                buffer.read(target, 0, target.length);
            }
        };

        final long allocated = AllocationMeasure.steadyState(workload, 1_024L);

        assertTrue(allocated < 1_024L, () -> "Allocated bytes: " + allocated);
        buffer.close();
    }
}
