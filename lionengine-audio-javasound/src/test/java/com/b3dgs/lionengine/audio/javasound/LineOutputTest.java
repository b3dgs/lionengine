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
package com.b3dgs.lionengine.audio.javasound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.time.Duration;

import javax.sound.sampled.SourceDataLine;

import org.junit.jupiter.api.Test;

/**
 * Tests of the {@link LineOutput} on a line of the test, headless (ADR-0464): the bytes a lost device refused last
 * their duration, so that the mixing thread keeps the pace of the sound instead of spinning.
 */
final class LineOutputTest
{
    /** Bytes of a mixed buffer. */
    private static final int BUFFER_BYTES = JavaSoundBackend.BUFFER_FRAMES * 2 * Short.BYTES;
    /** Buffers written to the lost device. */
    private static final int BUFFERS = 10;
    /** Buffers held by the line at first. */
    private static final int HELD = 3;
    /** Most buffers of the line. */
    private static final int LINE = 5;
    /** Duration of a mixed buffer, in nanoseconds, rounded down. */
    private static final long BUFFER_NANOS = 1_000_000_000L
                                             * JavaSoundBackend.BUFFER_FRAMES
                                             / JavaSoundBackend.SAMPLE_RATE;

    /** The bytes the line accepts at each write. */
    private int accepted;
    /** {@code true} while the line is open. */
    private boolean open = true;
    /** The writes received. */
    private int writes;
    /** The bytes not played yet. */
    private int queued;
    /** Buffers played at each look at a line that holds all it has to. */
    private int played;
    /** The looks at the line since the last write. */
    private int looks;

    /**
     * Creates the test.
     */
    LineOutputTest()
    {
        super();
    }

    /**
     * Creates an output on a line that accepts {@link #accepted} bytes at each write, at once.
     *
     * @return The output.
     */
    private LineOutput create()
    {
        final Class<?>[] types =
        {
            SourceDataLine.class
        };
        return new LineOutput((SourceDataLine) Proxy.newProxyInstance(getClass().getClassLoader(),
                                                                      types,
                                                                      (proxy, method, args) -> answer(method.getName())),
                              JavaSoundBackend.FORMAT,
                              new LineFill(BUFFER_BYTES, HELD * BUFFER_BYTES, LINE * BUFFER_BYTES));
    }

    /**
     * Answers a call of the line.
     *
     * @param method The method called.
     * @return The result, {@code null} for a method without one.
     */
    private Object answer(String method)
    {
        Object result = null;
        if ("write".equals(method))
        {
            writes++;
            looks = 0;
            queued += accepted;
            result = Integer.valueOf(accepted);
        }
        else if ("available".equals(method))
        {
            result = Integer.valueOf(LINE * BUFFER_BYTES - queued);
            looks++;
            if (queued >= HELD * BUFFER_BYTES)
            {
                queued = queued - played * BUFFER_BYTES;
            }
        }
        else if ("getBufferSize".equals(method))
        {
            result = Integer.valueOf(LINE * BUFFER_BYTES);
        }
        else if ("isOpen".equals(method))
        {
            result = Boolean.valueOf(open);
        }
        return result;
    }

    /**
     * Writes buffers and measures them.
     *
     * @param output The output.
     * @return The duration, in nanoseconds.
     */
    private static long measure(LineOutput output)
    {
        final byte[] data = new byte[BUFFER_BYTES];
        final long start = System.nanoTime();
        for (int i = 0; i < BUFFERS; i++)
        {
            assertTrue(output.write(data, data.length));
        }
        return System.nanoTime() - start;
    }

    /**
     * A line that accepts nothing, its device lost, takes the duration of each buffer and keeps the mixing going.
     */
    @Test
    void testLostDevicePaces()
    {
        final long elapsed = measure(create());

        assertEquals(BUFFERS, writes);
        assertTrue(elapsed >= BUFFERS * BUFFER_NANOS, "Elapsed " + elapsed);
    }

    /**
     * Only the refused part of a buffer is waited for.
     */
    @Test
    void testShortWritePacesTheMissingFrames()
    {
        accepted = BUFFER_BYTES / 2;

        final long elapsed = measure(create());

        assertTrue(elapsed >= BUFFERS * (BUFFER_NANOS / 2), "Elapsed " + elapsed);
    }

    /**
     * An interrupted mixing thread ends its loop instead of spinning, its interruption kept.
     */
    @Test
    void testInterruptedEndsTheLoop()
    {
        final LineOutput output = create();
        Thread.currentThread().interrupt();

        final boolean mixing = output.write(new byte[BUFFER_BYTES], BUFFER_BYTES);

        assertTrue(Thread.interrupted());
        assertFalse(mixing);
    }

    /**
     * Fills the line of a device that plays nothing, then tells how many buffers it holds.
     *
     * @param output The output.
     */
    private void fill(LineOutput output)
    {
        for (int i = 0; i < HELD - 1; i++)
        {
            assertTrue(output.write(new byte[BUFFER_BYTES], BUFFER_BYTES));
            assertEquals(1, looks, "No wait while the line has room");
        }
    }

    /**
     * A write returns once the line has room for the next buffer, so that it is mixed as late as possible.
     */
    @Test
    void testWaitsForRoom()
    {
        accepted = BUFFER_BYTES;
        final LineOutput output = create();
        fill(output);
        played = 1;

        assertTrue(output.write(new byte[BUFFER_BYTES], BUFFER_BYTES));

        assertEquals(2, looks);
        assertTrue(queued <= (HELD - 1) * BUFFER_BYTES, "Queued " + queued);
    }

    /**
     * A device that plays nothing is waited for the duration of what the line holds only.
     */
    @Test
    void testStuckDevice()
    {
        accepted = BUFFER_BYTES;
        final LineOutput output = create();
        fill(output);

        final long start = System.nanoTime();
        assertTimeoutPreemptively(Duration.ofSeconds(5L),
                                  () -> assertTrue(output.write(new byte[BUFFER_BYTES], BUFFER_BYTES)));

        assertTrue(System.nanoTime() - start >= HELD * BUFFER_NANOS);
    }

    /**
     * A closed line, which refuses the rest of a buffer too, is not waited for.
     */
    @Test
    void testClosedDoesNotWait()
    {
        open = false;
        final LineOutput output = create();
        // One hour of sound: a wait would not end within the bound.
        final int hour = JavaSoundBackend.SAMPLE_RATE * 2 * Short.BYTES * 3_600;

        assertTimeoutPreemptively(Duration.ofSeconds(5L), () -> assertTrue(output.write(new byte[0], hour)));
    }
}
