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

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Mono source of the tests of the decoder thread, whose decoding stops at a frame until the test opens its gate, as a
 * slow disk or a slow emulator does (ADR-0473). No sample is silent: frame {@code f} is {@code f % 30,000 + 1}.
 */
final class GatedSource implements PcmSource
{
    /** Values of the samples, before they start again. */
    private static final int VALUES = 30_000;
    /** Longest wait of the tests, in seconds: never reached unless a test fails. */
    private static final long TIMEOUT_SECONDS = 30L;

    /**
     * Returns the sample of a frame.
     *
     * @param frame The frame.
     * @return The sample, never {@code 0}.
     */
    static short sample(long frame)
    {
        return (short) (frame % VALUES + 1L);
    }

    /**
     * Waits for a latch, failing the test if it is never opened.
     *
     * @param latch The latch.
     */
    static void await(CountDownLatch latch)
    {
        try
        {
            assertTrue(latch.await(TIMEOUT_SECONDS, TimeUnit.SECONDS), "Not reached in time");
        }
        catch (final InterruptedException exception)
        {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(exception);
        }
    }

    /** The frame the decoding stops at. */
    private final long gateFrame;
    /** The frames of the sound. */
    private final long frames;
    /** The error thrown behind the gate, {@code null} for none. */
    private final AssertionError error;
    /** Opened once the decoding waits at the gate. */
    private final CountDownLatch waiting = new CountDownLatch(1);
    /** Opened by the test to let the decoding go on. */
    private final CountDownLatch gate = new CountDownLatch(1);
    /** The frames decoded. */
    private long decoded;
    /** {@code true} while a read is in progress. */
    private volatile boolean reading;
    /** {@code true} if closed while a read was in progress. */
    private volatile boolean closedWhileRead;
    /** {@code true} once closed. */
    private volatile boolean closed;

    /**
     * Creates a source.
     *
     * @param gateFrame The frame whose decoding waits for {@link #open()}.
     * @param frames The frames of the sound.
     * @param error The error thrown behind the gate, {@code null} for none.
     */
    GatedSource(long gateFrame, long frames, AssertionError error)
    {
        this.gateFrame = gateFrame;
        this.frames = frames;
        this.error = error;
    }

    /**
     * Lets the decoding go on.
     */
    void open()
    {
        gate.countDown();
    }

    /**
     * Waits until the decoding is stopped at the gate.
     */
    void awaitGate()
    {
        await(waiting);
    }

    /**
     * Tells whether the source was closed.
     *
     * @return {@code true} once closed.
     */
    boolean isClosed()
    {
        return closed;
    }

    /**
     * Tells whether the source was closed during a read, which a native decoder does not survive.
     *
     * @return {@code true} if so.
     */
    boolean isClosedWhileRead()
    {
        return closedWhileRead;
    }

    @Override
    public PcmFormat getFormat()
    {
        return new PcmFormat(8_000, PcmFormat.MONO);
    }

    @Override
    public int read(short[] target, int offset, int asked)
    {
        reading = true;
        if (decoded + asked > gateFrame)
        {
            waiting.countDown();
            await(gate);
            if (error != null)
            {
                throw error;
            }
        }
        final int count = (int) Math.min(asked, frames - decoded);
        for (int i = 0; i < count; i++)
        {
            target[offset + i] = sample(decoded + i);
        }
        decoded += count;
        reading = false;
        return count;
    }

    @Override
    public void close()
    {
        if (reading)
        {
            closedWhileRead = true;
        }
        closed = true;
    }
}
