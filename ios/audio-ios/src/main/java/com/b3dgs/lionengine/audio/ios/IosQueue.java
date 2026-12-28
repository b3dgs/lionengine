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
package com.b3dgs.lionengine.audio.ios;

import java.util.concurrent.TimeUnit;

import org.robovm.apple.audiotoolbox.AudioQueue;
import org.robovm.apple.audiotoolbox.AudioQueueBuffer;
import org.robovm.apple.avfoundation.AVAudioSession;
import org.robovm.apple.coreaudio.AudioFormat;
import org.robovm.apple.coreaudio.AudioFormatFlags;
import org.robovm.apple.coreaudio.AudioStreamBasicDescription;
import org.robovm.apple.corefoundation.OSStatusException;
import org.robovm.apple.foundation.NSErrorException;

/**
 * Output over an audio queue of the system, 16-bit stereo (ADR-0543).
 *
 * <p>
 * The mixing thread copies each mixed buffer into a free buffer of the queue and waits for one when they all wait to be
 * played, which paces it. The queue gives a played buffer back on a thread of its own.
 * </p>
 */
final class IosQueue implements IosAudioDevice
{
    /** Channels. */
    private static final int CHANNELS = 2;
    /** Bytes per frame. */
    private static final int FRAME_BYTES = CHANNELS * Short.BYTES;
    /** Rate used when the system gives none. */
    private static final double FALLBACK_RATE = 48_000.0;

    /**
     * Opens and starts a queue at the rate of the system.
     *
     * @param buffers The number of buffers.
     * @param frames The number of frames of a buffer.
     * @return The queue, playing.
     * @throws IllegalStateException If the system has no output.
     */
    static IosQueue open(int buffers, int frames)
    {
        try
        {
            final AVAudioSession session = AVAudioSession.getSharedInstance();
            session.setActive(true);
            final double rate = session.getSampleRate() > 0.0 ? session.getSampleRate() : FALLBACK_RATE;
            final IosQueue queue = new IosQueue((int) Math.round(rate), buffers, frames);
            queue.queue.start();
            return queue;
        }
        catch (final NSErrorException | OSStatusException exception)
        {
            throw new IllegalStateException("No iOS audio queue: " + exception.getMessage(), exception);
        }
    }

    /** Sample rate in hertz. */
    private final int rate;
    /** Queue. */
    private final AudioQueue queue;
    /** Free buffers, the first {@link #free} ones. */
    private final AudioQueueBuffer[] buffers;
    /** Every buffer, found again by its address. */
    private final AudioQueueBuffer[] all;
    /** Number of free buffers. */
    private int free;
    /** Frames played. */
    private long played;
    /** Whether the output is closed. */
    private boolean closed;

    /**
     * Creates a queue, not started.
     *
     * @param rate The sample rate in hertz.
     * @param count The number of buffers.
     * @param frames The number of frames of a buffer.
     * @throws OSStatusException If the system refuses it.
     */
    private IosQueue(int rate, int count, int frames) throws OSStatusException
    {
        super();
        this.rate = rate;
        final AudioFormatFlags flags = AudioFormatFlags.with(AudioFormatFlags.LinearPCMFormatFlagIsSignedInteger,
                                                             AudioFormatFlags.LinearPCMFormatFlagIsPacked);
        final AudioStreamBasicDescription format = new AudioStreamBasicDescription(rate,
                                                                                   AudioFormat.LinearPCM,
                                                                                   flags,
                                                                                   FRAME_BYTES,
                                                                                   1,
                                                                                   FRAME_BYTES,
                                                                                   CHANNELS,
                                                                                   Short.SIZE);
        queue = AudioQueue.createOutput(format, (source, buffer) -> onPlayed(buffer));
        buffers = new AudioQueueBuffer[count];
        all = new AudioQueueBuffer[count];
        for (int i = 0; i < count; i++)
        {
            all[i] = queue.allocateBuffer(frames * FRAME_BYTES);
            buffers[i] = all[i];
        }
        free = count;
    }

    /**
     * Returns the sample rate.
     *
     * @return The rate in hertz.
     */
    int getSampleRate()
    {
        return rate;
    }

    /**
     * Takes a played buffer back, on the thread of the queue.
     *
     * @param address The address of the buffer.
     */
    private synchronized void onPlayed(long address)
    {
        for (final AudioQueueBuffer buffer : all)
        {
            if (buffer.getHandle() == address)
            {
                played += buffer.getAudioDataBytesCapacity() / FRAME_BYTES;
                buffers[free] = buffer;
                free++;
            }
        }
        notifyAll();
    }

    /**
     * Takes a free buffer, waiting for one.
     *
     * @return The buffer, {@code null} once closed or interrupted.
     */
    private synchronized AudioQueueBuffer take()
    {
        AudioQueueBuffer taken = null;
        try
        {
            while (!closed && free == 0)
            {
                wait();
            }
            if (!closed)
            {
                free--;
                taken = buffers[free];
            }
        }
        catch (final InterruptedException exception)
        {
            Thread.currentThread().interrupt();
        }
        return taken;
    }

    @Override
    public boolean write(byte[] data, int length)
    {
        final AudioQueueBuffer buffer = take();
        boolean open = buffer != null;
        if (open)
        {
            buffer.setAudioData(data);
            try
            {
                queue.enqueueBuffer(buffer, null);
            }
            catch (final OSStatusException exception)
            {
                open = refuse(buffer, length);
            }
        }
        return open;
    }

    /**
     * Gives back a buffer the queue refused, once the time of its frames passed, so that the mixing keeps its pace.
     *
     * @param buffer The buffer.
     * @param length The number of bytes refused.
     * @return {@code true} to go on mixing.
     */
    private boolean refuse(AudioQueueBuffer buffer, int length)
    {
        boolean open = true;
        try
        {
            TimeUnit.NANOSECONDS.sleep(TimeUnit.SECONDS.toNanos(1L) * (length / FRAME_BYTES) / rate);
        }
        catch (final InterruptedException exception)
        {
            Thread.currentThread().interrupt();
            open = false;
        }
        synchronized (this)
        {
            buffers[free] = buffer;
            free++;
        }
        return open;
    }

    @Override
    public synchronized long getPlayedFrames()
    {
        return played;
    }

    @Override
    public void pause()
    {
        try
        {
            queue.pause();
        }
        catch (final OSStatusException exception)
        {
            // Already stopped by the interruption of the system: the hold is what is asked for.
            return;
        }
    }

    @Override
    public boolean play()
    {
        boolean playing = true;
        try
        {
            AVAudioSession.getSharedInstance().setActive(true);
            queue.start();
        }
        catch (final NSErrorException | OSStatusException exception)
        {
            playing = false;
        }
        return playing;
    }

    @Override
    public void close()
    {
        synchronized (this)
        {
            closed = true;
            notifyAll();
        }
    }

    @Override
    public void release()
    {
        try
        {
            queue.dispose(true);
        }
        catch (final OSStatusException exception)
        {
            throw new IllegalStateException("Audio queue not released", exception);
        }
    }
}
