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

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.ReentrantLock;

import com.b3dgs.lionengine.resources.ResourceException;

/**
 * Bounded buffer of a streamed long sound: a ring of chunks decoded ahead from a {@link PcmSource} by the decoder
 * thread of its loader ({@link StreamFeeder}), pulled by the backend, looping on request (ADR-0027, ADR-0033, ADR-0068,
 * ADR-0069, ADR-0473, REQ-AUDIO-006, REQ-AUDIO-011).
 *
 * <p>
 * {@link #fill()} decodes chunks until the ring is full, on the thread that prepares the sound. From {@link #start()}
 * the decoder thread decodes each chunk read to its end again, so the ring stays full of frames ahead of the voice
 * until the source ends. The ring is the only sample memory of the stream: {@code chunks × chunkFrames} frames,
 * whatever the length of the sound. A failure of the source (an {@link IOException}, an {@link AudioDecodingException},
 * a {@link ResourceException}, or any other unchecked exception of the decoder or of the resource, and a source
 * returning a frame count outside what was asked) ends the stream after the frames already decoded, and is kept for the
 * runtime thread: the backend's thread never receives it (ADR-0072).
 * </p>
 *
 * <p>
 * Late ring: {@link #read(short[], int, int)} never waits. When the frames asked are not decoded yet, it gives silence
 * for the missing ones, and the sound goes on from its next frame once decoded: a late ring delays the sound, it never
 * ends it nor skips a frame of it. Only the end of the source, or its failure, ends the stream.
 * </p>
 *
 * <p>
 * Looping: when the source of a looping buffer ends, it goes on at the loop start of its sound if it has one
 * ({@link PcmSource#continueLoop()}, ADR-0453); else the resource is opened again and decoding goes on from its first
 * frame, the previous source and resource stream being closed then (a failure to close the stream is dropped, since
 * nothing reads it any more). Either way decoding goes on in the same chunk, so the loop has no gap and the stream
 * never ends. A pass of no frame ends the stream, so an empty sound never spins. Each pass opened again opens a new
 * resource stream and source: one allocation per pass, never per chunk. The first end of the source tells whether it
 * loops by itself: when it does not, each next pass is opened ahead, as soon as the ring is full, and the stream holds
 * two open resources. A failure to open again, or a new pass of another format, ends the stream as a failure of the
 * source, at the end of the current pass.
 * </p>
 *
 * <p>
 * Threads: one lock guards the source and all that decodes ({@link #decodeAhead()}, on the runtime thread, a loading
 * worker or the decoder thread) and {@link #close()}, which so waits for the chunk being decoded: a source is never
 * closed while it is read (ADR-0359). {@link #read(short[], int, int)} runs on the backend's thread until the voice
 * ends or is stopped: it takes no lock and allocates nothing, and shares with the decoding the count of the chunks
 * ready and the end of the stream only, both atomic.
 * </p>
 */
final class StreamBuffer implements PcmStream
{
    /** The decoder thread keeping the ring full once started. */
    private final StreamFeeder feeder;
    /** Opens the resource again for a new pass of a loop, {@code null} if it cannot loop. */
    private final Opener opener;
    /** The format of the frames. */
    private final PcmFormat format;
    /** The channel count. */
    private final int channels;
    /** The number of chunks of the ring. */
    private final int chunks;
    /** The frames of a chunk. */
    private final int chunkFrames;
    /** The samples of the chunks, interleaved by frame; a chunk is written before it is counted in {@link #ready}. */
    private final short[] ring;
    /** The frames decoded in each chunk, written as the samples. */
    private final int[] filled;
    /** The number of chunks decoded and not read to their end: raised by the decoding, lowered by the reading. */
    private final AtomicInteger ready = new AtomicInteger();
    /** The failure of the source, {@code null} if none; set by the decoding, read on the runtime thread. */
    private final AtomicReference<Exception> failure = new AtomicReference<>();
    /** The lock of the fields of the decoding below, never taken by the reading. */
    private final ReentrantLock lock = new ReentrantLock();
    /** The source decoded, {@code null} once closed; guarded by the lock. */
    private PcmSource source;
    /** The resource stream the source reads, {@code null} if not owned or closed; guarded by the lock. */
    private InputStream input;
    /** {@code true} to decode a new pass once the source ends; guarded by the lock. */
    private boolean looping;
    /** {@code true} once the current source returned fewer frames than asked; guarded by the lock. */
    private boolean exhausted;
    /** The frames decoded from the current source; guarded by the lock. */
    private long passFrames;
    /** The chunk decoded next; guarded by the lock. */
    private int tail;
    /** {@code true} once a source ended without a loop of its own: its passes are opened again; guarded by the lock. */
    private boolean reopening;
    /** The next pass opened ahead, {@code null} if none; guarded by the lock. */
    private LongSoundLoader.Opened next;
    /** The failure to open the next pass ahead, {@code null} if none; guarded by the lock. */
    private Exception nextFailure;
    /**
     * {@code true} once the source ended or failed, or the buffer is closed: nothing more is decoded; written under the
     * lock after the last chunk was counted, read by the backend's thread.
     */
    private volatile boolean ended;
    /** The chunk read next; thread of the reading only. */
    private int head;
    /** The frames already read from the head chunk; thread of the reading only. */
    private int position;

    /**
     * Creates an empty buffer that cannot loop and owns no resource stream.
     *
     * @param source The source, opened.
     * @param chunks The number of chunks (positive).
     * @param chunkFrames The frames of a chunk (positive).
     */
    StreamBuffer(PcmSource source, int chunks, int chunkFrames)
    {
        this(new StreamFeeder(), new LongSoundLoader.Opened(null, source), chunks, chunkFrames, null);
    }

    /**
     * Creates an empty buffer.
     *
     * @param feeder The decoder thread of the buffer, once started.
     * @param opened The source, opened, and the resource stream it reads, closed by {@link #close()}, its stream {@code
     *            null} if not owned.
     * @param chunks The number of chunks (positive).
     * @param chunkFrames The frames of a chunk (positive).
     * @param opener Opens the resource again for a new pass of a loop, {@code null} if it cannot loop.
     */
    StreamBuffer(StreamFeeder feeder, LongSoundLoader.Opened opened, int chunks, int chunkFrames, Opener opener)
    {
        super();

        this.feeder = feeder;
        this.opener = opener;
        this.chunks = chunks;
        this.chunkFrames = chunkFrames;
        input = opened.input();
        source = opened.source();
        format = source.getFormat();
        channels = format.channels();
        ring = new short[chunks * chunkFrames * channels];
        filled = new int[chunks];
    }

    /**
     * Decodes chunks until the ring is full or the source ends.
     */
    void fill()
    {
        boolean decoded = true;
        while (decoded)
        {
            decoded = decodeAhead();
        }
    }

    /**
     * Decodes the next chunk if the ring has room for it; opens the next pass of a loop ahead if it is full.
     *
     * @return {@code true} if a chunk was decoded, {@code false} if the ring is full or the source ended.
     */
    boolean decodeAhead()
    {
        lock.lock();
        try
        {
            final boolean room = !ended && ready.get() < chunks;
            if (room)
            {
                decode();
            }
            else if (!ended && reopening && next == null && nextFailure == null)
            {
                openAhead();
            }
            return room;
        }
        finally
        {
            lock.unlock();
        }
    }

    /**
     * Has the ring kept full by the decoder thread from now on, until {@link #close()}: called once, when the buffer is
     * played. No effect if the source is decoded to its end.
     */
    void start()
    {
        if (!ended)
        {
            feeder.add(this);
        }
    }

    /**
     * Sets whether the stream loops, before it is played. A buffer whose source already ended without failure decodes
     * a new pass at once when it starts looping.
     *
     * @param loop {@code true} to loop.
     * @throws IllegalStateException If looping a buffer that cannot loop.
     */
    void setLooping(boolean loop)
    {
        if (loop && opener == null)
        {
            throw new IllegalStateException("Stream buffer without opener");
        }
        lock.lock();
        try
        {
            looping = loop;
            if (loop && ended && failure.get() == null && passFrames > 0)
            {
                ended = false;
                fill();
            }
        }
        finally
        {
            lock.unlock();
        }
    }

    /**
     * Closes the sources and the resource streams, once the buffer is no longer read; waits for the chunk being decoded
     * by the decoder thread, if any.
     *
     * @return The failure to close the stream, {@code null} if it closed or there was none.
     */
    IOException close()
    {
        feeder.remove(this);
        lock.lock();
        try
        {
            ended = true;
            if (next != null)
            {
                // Never read: a failure to close it is dropped.
                next.source().close();
                LongSoundLoader.close(next.input());
                next = null;
            }
            return closePass();
        }
        finally
        {
            lock.unlock();
        }
    }

    /**
     * Returns the failure of the source.
     *
     * @return The exception the source raised, {@code null} if none.
     */
    Exception getFailure()
    {
        return failure.get();
    }

    /**
     * Returns the capacity of the ring.
     *
     * @return The number of frames the ring holds at most.
     */
    int getCapacity()
    {
        return chunks * chunkFrames;
    }

    /**
     * Returns the frames decoded ahead, on the thread that reads.
     *
     * @return The frames decoded and not read yet.
     */
    int getBufferedFrames()
    {
        final int count = ready.get();
        int frames = -position;
        for (int i = 0; i < count; i++)
        {
            frames += filled[(head + i) % chunks];
        }
        return frames;
    }

    @Override
    public PcmFormat getFormat()
    {
        return format;
    }

    @Override
    public int read(short[] target, int offset, int frames)
    {
        final boolean negative = offset < 0 || frames < 0;
        if (target == null || negative || offset > target.length - frames * channels)
        {
            throw new IllegalArgumentException("Invalid frame range: " + offset + '+' + frames);
        }
        // Read before the chunks: once ended, every chunk is counted, so a short read is the end, not a late ring.
        final boolean last = ended;
        int copied = 0;
        while (copied < frames && ready.get() > 0)
        {
            copied += readHead(target, offset + copied * channels, frames - copied);
        }
        if (copied < frames && !last)
        {
            Arrays.fill(target, offset + copied * channels, offset + frames * channels, (short) 0);
            copied = frames;
        }
        return copied;
    }

    /**
     * Copies frames of the chunk read next, and gives the chunk back to the decoding once read to its end.
     *
     * @param target The array receiving the samples.
     * @param offset The index of the first sample written.
     * @param frames The most frames to copy (positive).
     * @return The frames copied (positive).
     */
    private int readHead(short[] target, int offset, int frames)
    {
        final int count = Math.min(filled[head] - position, frames);
        System.arraycopy(ring, (head * chunkFrames + position) * channels, target, offset, count * channels);
        position += count;
        if (position == filled[head])
        {
            position = 0;
            head = (head + 1) % chunks;
            ready.decrementAndGet();
            feeder.wake();
        }
        return count;
    }

    /**
     * Decodes one chunk from the source; the end of the source ends the stream, or starts a new pass when looping; a
     * failure is kept and ends the stream after the frames decoded.
     */
    private void decode()
    {
        final int base = tail * chunkFrames * channels;
        int frames = 0;
        boolean goesOn = true;
        boolean failed = true;
        try
        {
            while (frames < chunkFrames && goesOn)
            {
                if (exhausted)
                {
                    goesOn = startPass();
                }
                else
                {
                    final int asked = chunkFrames - frames;
                    final int read = readSource(base + frames * channels, asked);
                    frames += read;
                    passFrames += read;
                    exhausted = read < asked;
                }
            }
            failed = false;
        }
        // CHECKSTYLE IGNORE LINE: IllegalCatch
        catch (final IOException | RuntimeException exception)
        {
            // Every failure of the source stops here and is reported on the runtime thread (ADR-0072).
            failure.set(exception);
        }
        finally
        {
            if (failed)
            {
                // Without exception kept, an error of the decoder is ending the thread: the stream ends too.
                failure.compareAndSet(null, new IllegalStateException("Decoding ended by an error"));
            }
            publish(frames, goesOn && !failed);
        }
    }

    /**
     * Gives the chunk decoded to the reading, then ends the stream if nothing follows it: in this order, so that the
     * reading that sees the end sees the last chunk.
     *
     * @param frames The frames decoded in the chunk, {@code 0} for none.
     * @param goesOn {@code true} if the stream goes on after it.
     */
    private void publish(int frames, boolean goesOn)
    {
        if (frames > 0)
        {
            filled[tail] = frames;
            tail = (tail + 1) % chunks;
            ready.incrementAndGet();
        }
        if (!goesOn)
        {
            ended = true;
        }
    }

    /**
     * Reads frames of the source into the ring, checking the count it returns.
     *
     * @param offset The index of the first sample written in the ring.
     * @param asked The frames asked (positive).
     * @return The frames read, from {@code 0} to {@code asked}.
     * @throws IOException If the source cannot be read.
     * @throws AudioDecodingException If the source returned a negative count or more frames than asked (ADR-0072).
     */
    private int readSource(int offset, int asked) throws IOException
    {
        final int read = source.read(ring, offset, asked);
        if (read < 0 || read > asked)
        {
            throw new AudioDecodingException("Source read " + read + " frames of " + asked + " asked");
        }
        return read;
    }

    /**
     * Handles the end of the source: when looping and the pass had frames, lets the source go on at its loop start
     * (ADR-0453), or goes on with a new pass.
     *
     * @return {@code true} if the stream goes on, {@code false} if it ends.
     * @throws IOException If the resource cannot be read.
     * @throws AudioDecodingException If the new pass is invalid, or of another format.
     * @throws ResourceException If the resource is missing.
     */
    private boolean startPass() throws IOException
    {
        final boolean goesOn = looping && passFrames > 0 && (source.continueLoop() || openPass());
        if (goesOn)
        {
            exhausted = false;
            passFrames = 0L;
        }
        return goesOn;
    }

    /**
     * Replaces the source by the next pass, opened ahead or now; the previous one is closed.
     *
     * @return {@code true} if it is open, {@code false} if it failed to open ahead: the failure ends the stream.
     * @throws IOException If the resource cannot be read.
     * @throws AudioDecodingException If the new pass is invalid, or of another format.
     * @throws ResourceException If the resource is missing.
     */
    private boolean openPass() throws IOException
    {
        reopening = true;
        if (nextFailure == null)
        {
            final LongSoundLoader.Opened opened = next == null ? open() : next;
            next = null;
            // The previous stream is no longer read: a failure to close it is dropped, as after a stop.
            closePass();
            source = opened.source();
            input = opened.input();
        }
        else
        {
            failure.set(nextFailure);
        }
        return nextFailure == null;
    }

    /**
     * Opens the next pass before the source ends; a failure is kept until then.
     */
    private void openAhead()
    {
        try
        {
            next = open();
        }
        // CHECKSTYLE IGNORE LINE: IllegalCatch
        catch (final IOException | RuntimeException exception)
        {
            nextFailure = exception;
        }
    }

    /**
     * Opens a new pass and checks its format.
     *
     * @return The new pass, to close once no longer read.
     * @throws IOException If the resource cannot be read.
     * @throws AudioDecodingException If the new pass is invalid, or of another format.
     * @throws ResourceException If the resource is missing.
     */
    private LongSoundLoader.Opened open() throws IOException
    {
        final LongSoundLoader.Opened opened = opener.open();
        final PcmFormat passFormat = opened.source().getFormat();
        if (!format.equals(passFormat))
        {
            opened.source().close();
            LongSoundLoader.close(opened.input());
            throw new AudioDecodingException("Format changed at the loop: " + format + " then " + passFormat);
        }
        return opened;
    }

    /**
     * Closes the source and its resource stream.
     *
     * @return The failure to close the stream, {@code null} if it closed or there was none.
     */
    private IOException closePass()
    {
        if (source != null)
        {
            source.close();
            source = null;
        }
        IOException closeFailure = null;
        if (input != null)
        {
            closeFailure = LongSoundLoader.close(input);
            input = null;
        }
        return closeFailure;
    }

    /**
     * Opens the resource of a looping buffer again, on the thread that decodes.
     */
    @FunctionalInterface
    interface Opener
    {
        /**
         * Opens the resource and its source from the first frame.
         *
         * @return The resource stream, to close once no longer read, and its source.
         * @throws IOException If the resource cannot be read; the stream is closed then.
         * @throws AudioDecodingException If the header is invalid; the stream is closed then.
         * @throws ResourceException If the resource is missing.
         */
        LongSoundLoader.Opened open() throws IOException;
    }
}
