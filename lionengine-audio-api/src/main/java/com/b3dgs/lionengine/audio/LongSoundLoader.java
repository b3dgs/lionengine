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
import java.util.HashMap;
import java.util.Map;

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
 * stays bounded and it has no length limit; {@link #stream(ResourceKey, int, int)} chooses the buffer.
 * {@link #decode(ResourceKey)} gives a long sound decoded entirely, for a short music loop, within the frame limit of
 * its decoder. Long sounds are not cached nor shared: each handle has its own stream, and reads nothing until it is
 * prepared or played. Long sounds are music by default (ADR-0033).
 * </p>
 *
 * <p>
 * Tracks (ADR-0359): {@link #stream(ResourceKey, int)}, {@link #stream(ResourceKey, int, int, int)} and
 * {@link #decode(ResourceKey, int)} play a track of a file holding several, such as a subsong of a music module,
 * through {@link AudioStreamDecoder#open(InputStream, int)} and {@link AudioStreamDecoder#decode(InputStream, int)};
 * the other methods play track 1. Each long sound closes the sources it opens once it no longer reads them.
 * </p>
 *
 * <p>
 * Decoders are chosen by the extension of the last segment of the key, as for the short sounds. The built-in
 * {@link WavDecoder}, with its default limit, is registered for {@code wav};
 * {@link #setDecoder(String, AudioStreamDecoder)} replaces it, for example to raise the frame limit of fully decoded
 * sounds, or adds other formats, such as {@code audio-codec-ogg}; nothing is discovered (ADR-0020).
 * </p>
 *
 * <p>
 * Threads: runtime thread only (ADR-0018). The thread of the first operation becomes the owner of the loader, and
 * every operation of the loader and of its sounds on another thread throws an {@link IllegalStateException}
 * (ADR-0055). The backend's thread only pulls the streams, which touch nothing else.
 * </p>
 *
 * @since 11.0.0
 */
public final class LongSoundLoader
{
    /** Default number of chunks of the stream buffer (ADR-0033). */
    public static final int DEFAULT_CHUNKS = 4;
    /** Default frames of a chunk of the stream buffer (ADR-0033): about 0.09 s at 44.1 kHz. */
    public static final int DEFAULT_CHUNK_FRAMES = 4_096;

    /** Extension of the WAV sounds. */
    private static final String WAV = "wav";
    /** Separator of an extension. */
    private static final char DOT = '.';
    /** Separator of a key and a detail in messages. */
    private static final String COLON = ": ";
    /** Name of the key argument, for the messages. */
    private static final String NAME_KEY = "Key";

    /** The resources of the sounds. */
    private final Resources resources;
    /** Decoders by extension. */
    private final Map<String, AudioStreamDecoder> decoders = new HashMap<>();
    /** The runtime thread check. */
    private final ThreadConfinement thread = new ThreadConfinement("LongSoundLoader");

    /**
     * Creates a loader with {@link WavDecoder} registered for {@code wav}.
     *
     * @param resources The resources the sounds are read from (never {@code null}).
     * @throws IllegalArgumentException If {@code resources} is {@code null}.
     */
    public LongSoundLoader(Resources resources)
    {
        super();

        ShortSoundCache.checkNotNull(resources, "Resources");
        this.resources = resources;
        decoders.put(WAV, new WavDecoder());
    }

    /**
     * Registers the decoder of an extension, replacing the previous one; sounds already created keep theirs.
     *
     * @param extension The extension, without dot, compared exactly with the end of the keys (not empty).
     * @param decoder The decoder (never {@code null}).
     * @throws IllegalArgumentException If the extension is {@code null}, empty or has a dot, or the decoder is
     *             {@code null}.
     * @throws IllegalStateException If called on another thread than the owner of the loader; before its first use, the
     *             loader has no owner and any thread may register decoders, the thread that wires the game (ADR-0119).
     */
    public void setDecoder(String extension, AudioStreamDecoder decoder)
    {
        thread.checkConfiguration();
        ShortSoundCache.checkNotNull(extension, "Extension");
        ShortSoundCache.checkNotNull(decoder, "Decoder");
        if (extension.isEmpty() || extension.indexOf(DOT) >= 0)
        {
            throw new IllegalArgumentException("Extension empty or with a dot: " + extension);
        }
        decoders.put(extension, decoder);
    }

    /**
     * Gives a long sound streamed through the default buffer: {@link #DEFAULT_CHUNKS} chunks of
     * {@link #DEFAULT_CHUNK_FRAMES} frames.
     *
     * @param key The resource key (never {@code null}).
     * @return A new handle, not prepared, to release once it is no longer needed.
     * @throws IllegalArgumentException If the key is {@code null}.
     * @throws AudioDecodingException If no decoder is registered for the extension of the key.
     * @throws IllegalStateException If called on another thread than the owner of the loader.
     * @see #stream(ResourceKey, int, int)
     */
    public LongSound stream(ResourceKey key)
    {
        return stream(key, AudioChecks.FIRST_TRACK, DEFAULT_CHUNKS, DEFAULT_CHUNK_FRAMES);
    }

    /**
     * Gives a track of a long sound streamed through the default buffer: {@link #DEFAULT_CHUNKS} chunks of
     * {@link #DEFAULT_CHUNK_FRAMES} frames.
     *
     * @param key The resource key (never {@code null}).
     * @param track The track, from 1; a file without it is refused when the sound is prepared.
     * @return A new handle, not prepared, to release once it is no longer needed.
     * @throws IllegalArgumentException If the key is {@code null} or the track below 1.
     * @throws AudioDecodingException If no decoder is registered for the extension of the key.
     * @throws IllegalStateException If called on another thread than the owner of the loader.
     * @see #stream(ResourceKey, int, int, int)
     * @since 11.0.0
     */
    public LongSound stream(ResourceKey key, int track)
    {
        return stream(key, track, DEFAULT_CHUNKS, DEFAULT_CHUNK_FRAMES);
    }

    /**
     * Gives a long sound streamed through a buffer of {@code chunks × chunkFrames} frames: the only samples it holds in
     * memory while it plays.
     *
     * @param key The resource key (never {@code null}).
     * @param chunks The number of chunks of the buffer (positive).
     * @param chunkFrames The frames of a chunk (positive).
     * @return A new handle, not prepared, to release once it is no longer needed.
     * @throws IllegalArgumentException If the key is {@code null}, or a size is not positive or too large for an
     *             array.
     * @throws AudioDecodingException If no decoder is registered for the extension of the key.
     * @throws IllegalStateException If called on another thread than the owner of the loader.
     */
    public LongSound stream(ResourceKey key, int chunks, int chunkFrames)
    {
        return stream(key, AudioChecks.FIRST_TRACK, chunks, chunkFrames);
    }

    /**
     * Gives a track of a long sound streamed through a buffer of {@code chunks × chunkFrames} frames: the only samples
     * it holds in memory while it plays.
     *
     * @param key The resource key (never {@code null}).
     * @param track The track, from 1; a file without it is refused when the sound is prepared.
     * @param chunks The number of chunks of the buffer (positive).
     * @param chunkFrames The frames of a chunk (positive).
     * @return A new handle, not prepared, to release once it is no longer needed.
     * @throws IllegalArgumentException If the key is {@code null}, the track below 1, or a size is not positive or too
     *             large for an array.
     * @throws AudioDecodingException If no decoder is registered for the extension of the key.
     * @throws IllegalStateException If called on another thread than the owner of the loader.
     * @since 11.0.0
     */
    public LongSound stream(ResourceKey key, int track, int chunks, int chunkFrames)
    {
        thread.check();
        ShortSoundCache.checkNotNull(key, NAME_KEY);
        AudioChecks.checkTrack(track);
        if (chunks <= 0 || chunkFrames <= 0 || (long) chunks * chunkFrames * PcmFormat.STEREO > Integer.MAX_VALUE)
        {
            throw new IllegalArgumentException("Invalid stream buffer: " + chunks + " chunks of " + chunkFrames
                                               + " frames");
        }
        return new LongSound(this, key, decoder(key), track, chunks, chunkFrames);
    }

    /**
     * Gives a long sound decoded entirely when it is prepared, on request, for example a short music loop that must
     * not read its file while it plays. The frame limit of its decoder applies: for WAV,
     * {@link WavDecoder#DEFAULT_MAX_FRAMES} unless a {@link WavDecoder} with another limit is registered.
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
        thread.check();
        ShortSoundCache.checkNotNull(key, NAME_KEY);
        AudioChecks.checkTrack(track);
        return new LongSound(this, key, decoder(key), track, LongSound.NOT_STREAMED, LongSound.NOT_STREAMED);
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
     * Opens the stream of a sound and its source; on failure the stream is closed.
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
        catch (final IOException exception)
        {
            throw closing(input, new ResourceException(key, ResourceException.Reason.INACCESSIBLE, exception));
        }
        catch (final AudioDecodingException exception)
        {
            throw closing(input, wrap(key, exception));
        }
        // CHECKSTYLE IGNORE LINE: IllegalCatch
        catch (final RuntimeException exception)
        {
            throw closing(input, report(key, exception));
        }
    }

    /**
     * Opens the stream of a sound and its source again, for a new pass of a loop, on the thread that reads it; on
     * failure the stream is closed. The failures are raw, turned into the reported exception by
     * {@link #report(ResourceKey, Exception)} at the end of the voice.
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
     * Reads and decodes a sound entirely, and closes its stream.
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
        try (InputStream input = resources.open(key))
        {
            return decoder.decode(input, track);
        }
        catch (final IOException exception)
        {
            throw new ResourceException(key, ResourceException.Reason.INACCESSIBLE, exception);
        }
        catch (final AudioDecodingException exception)
        {
            throw wrap(key, exception);
        }
        catch (final ResourceException exception)
        {
            throw exception;
        }
        // CHECKSTYLE IGNORE LINE: IllegalCatch
        catch (final RuntimeException exception)
        {
            throw report(key, exception);
        }
    }

    /**
     * Turns the failure of a stream into the exception reported for its key.
     *
     * @param key The resource key.
     * @param failure The failure: an {@link IOException} or a runtime exception.
     * @return A {@link ResourceException} for a read failure or as raised, an {@link AudioDecodingException} starting
     *         with the key for a decoding failure and for any other unchecked failure of the decoder, kept as its cause
     *         (ADR-0072).
     */
    static RuntimeException report(ResourceKey key, Exception failure)
    {
        RuntimeException exception;
        if (failure instanceof final RuntimeException runtime)
        {
            exception = runtime;
        }
        else
        {
            exception = new ResourceException(key, ResourceException.Reason.INACCESSIBLE, failure);
        }
        if (exception instanceof final AudioDecodingException decoding)
        {
            exception = wrap(key, decoding);
        }
        else if (!(exception instanceof ResourceException))
        {
            exception = new AudioDecodingException(key + COLON + "decoder failure: " + exception, exception);
        }
        return exception;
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
     * Prefixes a decoding failure with its key.
     *
     * @param key The resource key.
     * @param exception The failure.
     * @return The failure whose message starts with the key.
     */
    private static AudioDecodingException wrap(ResourceKey key, AudioDecodingException exception)
    {
        return new AudioDecodingException(key + COLON + exception.getMessage(), exception);
    }

    /**
     * Returns the decoder of a key.
     *
     * @param key The resource key.
     * @return The decoder registered for its extension.
     * @throws AudioDecodingException If no decoder is registered.
     */
    private AudioStreamDecoder decoder(ResourceKey key)
    {
        final AudioStreamDecoder decoder = decoders.get(key.getExtension());
        if (decoder == null)
        {
            throw new AudioDecodingException("No audio decoder for the extension of: " + key);
        }
        return decoder;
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
