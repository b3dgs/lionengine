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

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;

/**
 * Decoder thread of a {@link LongSoundLoader}: keeps the {@link StreamBuffer} of each of its streamed sounds full while
 * the sound plays, so that a slow read or decoding never holds the thread that mixes (ADR-0473, REQ-AUDIO-006).
 *
 * <p>
 * Lifecycle: the thread is a daemon started when a first buffer is added, on the runtime thread; it serves every buffer
 * added, one chunk each in turn, and ends as soon as none is left. A buffer is removed when its sound ends, is stopped
 * or is released, so a game that stopped its sounds has no decoder thread. An {@link Error} of a decoder ends the
 * thread, as any thread, and the sound it decoded; another thread then takes the other buffers over.
 * </p>
 *
 * <p>
 * Threads: {@link #add(StreamBuffer)} and {@link #remove(StreamBuffer)} on the runtime thread, {@link #wake()} on the
 * mixing thread, which takes no lock and allocates nothing.
 * </p>
 */
final class StreamFeeder
{
    /** Name of the thread. */
    private static final String THREAD_NAME = "lionengine-audio-decoder";

    /** The buffers to keep full; runtime thread and decoder thread, guarded by this object. */
    private final List<StreamBuffer> buffers = new ArrayList<>();
    /** The decoder thread, {@code null} if none; set under the guard, read by the mixing thread without it. */
    private final AtomicReference<Thread> thread = new AtomicReference<>();
    /**
     * {@code true} once something changed since the decoder thread last looked: set by any thread, cleared by the
     * decoder thread before it looks. The permit of its park alone would be lost when the thread waits for the lock of
     * a buffer at that moment, since that wait takes it.
     */
    private final AtomicBoolean woken = new AtomicBoolean();

    /**
     * Creates a feeder without thread.
     */
    StreamFeeder()
    {
        super();
    }

    /**
     * Keeps a buffer full from now on, on the decoder thread, started if none runs.
     *
     * @param buffer The buffer, not added yet.
     */
    synchronized void add(StreamBuffer buffer)
    {
        buffers.add(buffer);
        if (thread.get() == null)
        {
            start();
        }
        wake();
    }

    /**
     * Forgets a buffer; no effect if it was not added. The decoder thread may still be decoding one chunk of it at the
     * return; it ends if no buffer is left.
     *
     * @param buffer The buffer.
     */
    void remove(StreamBuffer buffer)
    {
        synchronized (this)
        {
            for (int i = buffers.size() - 1; i >= 0; i--)
            {
                if (buffers.get(i) == buffer)
                {
                    buffers.remove(i);
                }
            }
        }
        wake();
    }

    /**
     * Tells the decoder thread that a buffer has room for a chunk; no effect without thread. Takes no lock and
     * allocates nothing.
     */
    void wake()
    {
        woken.set(true);
        LockSupport.unpark(thread.get());
    }

    /**
     * Returns the decoder thread, for the tests.
     *
     * @return The thread, {@code null} if none.
     */
    Thread getThread()
    {
        return thread.get();
    }

    /**
     * Starts a thread, under the guard.
     */
    private void start()
    {
        final Thread started = new Thread(this::run, THREAD_NAME);
        started.setDaemon(true);
        thread.set(started);
        started.start();
    }

    /**
     * Decodes on the decoder thread while there is a buffer, waiting while every buffer is full.
     */
    private void run()
    {
        try
        {
            while (isNeeded())
            {
                if (!decode())
                {
                    await();
                }
            }
        }
        finally
        {
            replace();
        }
    }

    /**
     * Waits until {@link #wake()}, which may have been called since the last look.
     */
    private void await()
    {
        while (!woken.get())
        {
            LockSupport.park(this);
            // An interruption left by a decoder would make the next waits return at once.
            Thread.interrupted();
        }
    }

    /**
     * Starts a look: tells whether there is a buffer; without one, the thread is no longer the decoder thread and ends.
     *
     * @return {@code true} to go on.
     */
    private synchronized boolean isNeeded()
    {
        woken.set(false);
        final boolean needed = !buffers.isEmpty();
        if (!needed)
        {
            thread.set(null);
        }
        return needed;
    }

    /**
     * Starts another thread for the buffers left when an error of a decoder ends this one.
     */
    private synchronized void replace()
    {
        if (thread.get() == Thread.currentThread())
        {
            thread.set(null);
            if (!buffers.isEmpty())
            {
                start();
            }
        }
    }

    /**
     * Decodes one chunk of each buffer that has room.
     *
     * @return {@code true} if a chunk was decoded, {@code false} if every buffer is full or ended.
     */
    private boolean decode()
    {
        boolean decoded = false;
        int index = 0;
        StreamBuffer buffer = get(index);
        while (buffer != null)
        {
            decoded |= buffer.decodeAhead();
            index++;
            buffer = get(index);
        }
        return decoded;
    }

    /**
     * Returns a buffer to keep full.
     *
     * @param index The index of the buffer.
     * @return The buffer, {@code null} past the last one.
     */
    private synchronized StreamBuffer get(int index)
    {
        StreamBuffer buffer = null;
        if (index < buffers.size())
        {
            buffer = buffers.get(index);
        }
        return buffer;
    }
}
