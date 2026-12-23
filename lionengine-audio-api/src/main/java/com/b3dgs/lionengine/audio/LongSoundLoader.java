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

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.ThreadConfinement;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Creates the long sounds of the game, music and ambient sounds, streamed by default or fully decoded on request
 * (ADR-0004, ADR-0005, ADR-0007, ADR-0018, ADR-0027, ADR-0033, ADR-0055, ADR-0068, REQ-AUDIO-006, REQ-RES-004,
 * REQ-RES-005).
 *
 * <p>
 * The game creates one loader with its {@link Resources}. {@link #stream(ResourceKey)} gives a long sound streamed
 * through a bounded buffer of {@link #DEFAULT_CHUNKS} chunks of {@link #DEFAULT_CHUNK_FRAMES} frames, so its memory
 * stays bounded and it has no length limit; {@link #setStreamBuffer(int, int)} chooses the buffer of the next sounds.
 * {@link #decode(ResourceKey)} gives a long sound decoded entirely, for a short music loop, within the frame limit of
 * its decoder. Long sounds are not cached nor shared: each handle has its own stream, and reads nothing until it is
 * prepared or played. Long sounds are music by default (ADR-0033).
 * </p>
 *
 * <p>
 * Tracks (ADR-0359): {@link #stream(ResourceKey, int)} and {@link #decode(ResourceKey, int)} play a track of a file
 * holding several, such as a subsong of a music module, through {@link AudioStreamDecoder#open(InputStream, int)} and
 * {@link AudioStreamDecoder#decode(InputStream, int)}; the other methods play track 1. Each long sound closes the
 * sources it opens once it no longer reads them.
 * </p>
 *
 * <p>
 * Decoder thread (ADR-0473): one thread of the loader decodes every streamed sound that plays, so that a slow read or
 * decoding never holds the mixing of the other sounds: the buffer is the delay it absorbs, and a sound whose buffer
 * runs out is silent until its next chunk is decoded, then goes on from where it was. The thread, a daemon, is started
 * by the play of a streamed sound and ends once none plays: a game stops or releases its sounds before it closes its
 * backend, and no thread is left.
 * </p>
 *
 * <p>
 * Decoders are chosen by the extension of the key among the {@link AudioDecoders} given at the creation, the same as
 * those of the {@link ShortSoundCache} of the game (ADR-0464).
 * </p>
 *
 * <p>
 * Threads: runtime thread only (ADR-0018). The thread of the first operation becomes the owner of the loader, and
 * every operation of the loader and of its sounds on another thread throws an {@link IllegalStateException}
 * (ADR-0055). The backend's thread only pulls the frames decoded; the decoder thread reads the resources and the
 * decoders, which are thread-safe, and touches nothing else.
 * </p>
 *
 * @since 11.0.0
 */
public final class LongSoundLoader
{
    /**
     * Fewest chunks of a stream buffer: one is decoded while the other is heard (ADR-0473).
     */
    public static final int MIN_CHUNKS = 2;
    /** Default number of chunks of the stream buffer (ADR-0033). */
    public static final int DEFAULT_CHUNKS = 4;
    /** Default frames of a chunk of the stream buffer (ADR-0033): about 0.09 s at 44.1 kHz. */
    public static final int DEFAULT_CHUNK_FRAMES = 4_096;

    /** The resources of the sounds. */
    private final Resources resources;
    /** Decoders by extension. */
    private final AudioDecoders decoders;
    /** The decoder thread of the streamed sounds playing. */
    private final StreamFeeder feeder = new StreamFeeder();
    /** The runtime thread check. */
    private final ThreadConfinement thread = new ThreadConfinement("LongSoundLoader");
    /** The number of chunks of the stream buffers. */
    private int chunks = DEFAULT_CHUNKS;
    /** The frames of a chunk of the stream buffers. */
    private int chunkFrames = DEFAULT_CHUNK_FRAMES;

    /**
     * Creates a loader of WAV sounds only.
     *
     * @param resources The resources the sounds are read from (never {@code null}).
     * @throws IllegalArgumentException If {@code resources} is {@code null}.
     * @see #LongSoundLoader(Resources, AudioDecoders)
     */
    public LongSoundLoader(Resources resources)
    {
        this(resources, new AudioDecoders());
    }

    /**
     * Creates a loader.
     *
     * @param resources The resources the sounds are read from (never {@code null}).
     * @param decoders The decoders of the sounds, shared with the {@link ShortSoundCache} of the game (never {@code
     *            null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public LongSoundLoader(Resources resources, AudioDecoders decoders)
    {
        super();

        Checks.notNull(resources, "Resources");
        Checks.notNull(decoders, "Decoders");
        this.resources = resources;
        this.decoders = decoders;
    }

    /**
     * Sets the buffer of the sounds streamed from now on, {@code chunks × chunkFrames} frames: the only samples each
     * holds in memory while it plays; the sounds already created keep theirs.
     *
     * <p>
     * The buffer is the longest delay of a read or of a decoding that is not heard (ADR-0473). A chunk is decoded again
     * once it is read to its end, so the frames always ahead are those of {@code chunks - 1} chunks: they must exceed
     * what the backend reads at a time, some 1,024 frames, or the sound has holes. A single chunk would always have
     * some, so it is refused.
     * </p>
     *
     * @param chunks The number of chunks of the buffer (at least {@link #MIN_CHUNKS}, {@link #DEFAULT_CHUNKS} by
     *            default).
     * @param chunkFrames The frames of a chunk (positive, {@link #DEFAULT_CHUNK_FRAMES} by default).
     * @throws IllegalArgumentException If there are fewer than {@link #MIN_CHUNKS} chunks, the frames of a chunk are
     *             not positive or the buffer is too large for an array; nothing changes then.
     * @throws IllegalStateException If called on another thread than the owner of the loader; before its first use, the
     *             loader has no owner and any thread may configure it (ADR-0119).
     */
    public void setStreamBuffer(int chunks, int chunkFrames)
    {
        thread.checkConfiguration();
        if (chunks < MIN_CHUNKS
            || chunkFrames <= 0
            || (long) chunks * chunkFrames * PcmFormat.STEREO > Integer.MAX_VALUE)
        {
            throw new IllegalArgumentException("Invalid stream buffer: " + chunks + " chunks of " + chunkFrames
                                               + " frames");
        }
        this.chunks = chunks;
        this.chunkFrames = chunkFrames;
    }

    /**
     * Gives a long sound streamed through the buffer of the loader ({@link #setStreamBuffer(int, int)}).
     *
     * @param key The resource key (never {@code null}).
     * @return A new handle, not prepared, to release once it is no longer needed.
     * @throws IllegalArgumentException If the key is {@code null}.
     * @throws AudioDecodingException If no decoder is registered for the extension of the key.
     * @throws IllegalStateException If called on another thread than the owner of the loader.
     * @see #stream(ResourceKey, int)
     */
    public LongSound stream(ResourceKey key)
    {
        return stream(key, AudioChecks.FIRST_TRACK);
    }

    /**
     * Gives a track of a long sound streamed through the buffer of the loader ({@link #setStreamBuffer(int, int)}).
     *
     * @param key The resource key (never {@code null}).
     * @param track The track, from 1; a file without it is refused when the sound is prepared.
     * @return A new handle, not prepared, to release once it is no longer needed.
     * @throws IllegalArgumentException If the key is {@code null} or the track below 1.
     * @throws AudioDecodingException If no decoder is registered for the extension of the key.
     * @throws IllegalStateException If called on another thread than the owner of the loader.
     * @since 11.0.0
     */
    public LongSound stream(ResourceKey key, int track)
    {
        return create(key, track, chunks, chunkFrames);
    }

    /**
     * Gives a long sound decoded entirely when it is prepared, on request, for example a short music loop that must not
     * read its file while it plays. The frame limit of its decoder applies: for WAV, {@link
     * WavDecoder#DEFAULT_MAX_FRAMES} unless a {@link WavDecoder} with another limit is registered in its {@link
     * AudioDecoders}.
     *
     * @param key The resource key (never {@code null}).
     * @return A new handle, not prepared, to release once it is no longer needed.
     * @throws IllegalArgumentException If the key is {@code null}.
     * @throws AudioDecodingException If no decoder is registered for the extension of the key.
     * @throws IllegalStateException If called on another thread than the owner of the loader.
     */
    public LongSound decode(ResourceKey key)
    {
        return decode(key, AudioChecks.FIRST_TRACK);
    }

    /**
     * Gives a track of a long sound decoded entirely when it is prepared, on request, for example a jingle of a music
     * module that must not read its file while it plays. The frame limit of its decoder applies.
     *
     * @param key The resource key (never {@code null}).
     * @param track The track, from 1; a file without it is refused when the sound is prepared.
     * @return A new handle, not prepared, to release once it is no longer needed.
     * @throws IllegalArgumentException If the key is {@code null} or the track below 1.
     * @throws AudioDecodingException If no decoder is registered for the extension of the key.
     * @throws IllegalStateException If called on another thread than the owner of the loader.
     * @since 11.0.0
     */
    public LongSound decode(ResourceKey key, int track)
    {
        return create(key, track, LongSound.NOT_STREAMED, LongSound.NOT_STREAMED);
    }

    /**
     * Checks that the calling thread owns the loader, for the sounds.
     *
     * @throws IllegalStateException If called on another thread than the owner of the loader.
     */
    void checkThread()
    {
        thread.check();
    }

    /**
     * Returns the decoder thread of the sounds playing.
     *
     * @return The feeder of the streams of the loader.
     */
    StreamFeeder getFeeder()
    {
        return feeder;
    }

    /**
     * Opens the stream of a sound and its source, on the runtime thread or on a loading worker; on failure the stream
     * is closed.
     *
     * @param key The resource key.
     * @param decoder The decoder of the key.
     * @param track The track, from 1.
     * @return The stream, to close once the source is no longer read, and its source, to close then too.
     * @throws ResourceException If the resource is missing or cannot be read.
     * @throws AudioDecodingException If the header is invalid, or the decoder failed with another unchecked exception
     *             (its cause, ADR-0072); the message starts with the key.
     */
    Opened open(ResourceKey key, AudioStreamDecoder decoder, int track)
    {
        final InputStream input = resources.open(key);
        try
        {
            return new Opened(input, decoder.open(input, track));
        }
        // CHECKSTYLE IGNORE LINE: IllegalCatch
        catch (final IOException | RuntimeException exception)
        {
            throw closing(input, AudioDecoders.report(key, exception));
        }
    }

    /**
     * Opens the stream of a sound and its source again, for a new pass of a loop, on the thread that decodes it; on
     * failure the stream is closed. The failures are raw, turned into the reported exception by {@link
     * AudioDecoders#report(ResourceKey, Exception)} at the end of the voice.
     *
     * @param key The resource key.
     * @param decoder The decoder of the key.
     * @param track The track, from 1.
     * @return The stream, to close once the source is no longer read, and its source, to close then too.
     * @throws IOException If the resource cannot be read.
     * @throws AudioDecodingException If the header is invalid.
     * @throws ResourceException If the resource is missing.
     * @throws RuntimeException For another unchecked failure of the decoder, the stream closed first.
     */
    Opened reopen(ResourceKey key, AudioStreamDecoder decoder, int track) throws IOException
    {
        final InputStream input = resources.open(key);
        try
        {
            return new Opened(input, decoder.open(input, track));
        }
        // CHECKSTYLE IGNORE LINE: IllegalCatch
        catch (final IOException | RuntimeException exception)
        {
            final IOException closeFailure = close(input);
            if (closeFailure != null)
            {
                exception.addSuppressed(closeFailure);
            }
            throw exception;
        }
    }

    /**
     * Reads and decodes a sound entirely, and closes its stream, on the runtime thread or on a loading worker.
     *
     * @param key The resource key.
     * @param decoder The decoder of the key.
     * @param track The track, from 1.
     * @return The samples, owned by the caller.
     * @throws ResourceException If the resource is missing or cannot be read.
     * @throws AudioDecodingException If the content is invalid or above the frame limit of the decoder, or the decoder
     *             failed with another unchecked exception (its cause, ADR-0072); the message starts with the key.
     */
    PcmBuffer read(ResourceKey key, AudioStreamDecoder decoder, int track)
    {
        return AudioDecoders.decode(resources, key, decoder, track);
    }

    /**
     * Closes a stream no longer read.
     *
     * @param input The stream.
     * @return The failure to close it, {@code null} if it closed.
     */
    static IOException close(InputStream input)
    {
        IOException failure = null;
        try
        {
            input.close();
        }
        catch (final IOException exception)
        {
            failure = exception;
        }
        return failure;
    }

    /**
     * Closes a stream after a failure, adding a failure to close it to the first one.
     *
     * @param input The stream.
     * @param exception The failure that ends the use of the stream.
     * @return The failure, with the failure to close suppressed in it, if any.
     */
    static RuntimeException closing(InputStream input, RuntimeException exception)
    {
        final IOException failure = close(input);
        if (failure != null)
        {
            exception.addSuppressed(failure);
        }
        return exception;
    }

    /**
     * Creates a long sound.
     *
     * @param key The resource key.
     * @param track The track.
     * @param count The number of chunks of its buffer, {@link LongSound#NOT_STREAMED} to decode it entirely.
     * @param size The frames of a chunk, {@link LongSound#NOT_STREAMED} to decode it entirely.
     * @return A new handle, not prepared.
     * @throws IllegalArgumentException If the key is {@code null} or the track below 1.
     * @throws AudioDecodingException If no decoder is registered for the extension of the key.
     * @throws IllegalStateException If called on another thread than the owner of the loader.
     */
    private LongSound create(ResourceKey key, int track, int count, int size)
    {
        thread.check();
        Checks.notNull(key, "Key");
        AudioChecks.checkTrack(track);
        return new LongSound(this, key, decoders.get(key), track, count, size);
    }

    /**
     * An opened stream and its source.
     *
     * @param input The stream, to close once the source is no longer read.
     * @param source The source reading it.
     */
    record Opened(InputStream input, PcmSource source)
    {
        // Value type.
    }
}
