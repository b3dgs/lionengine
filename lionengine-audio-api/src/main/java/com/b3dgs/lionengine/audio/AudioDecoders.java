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

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.ThreadConfinement;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Decoders of the sounds of a game by the extension of their files, shared by its {@link ShortSoundCache} and its
 * {@link LongSoundLoader}, so that a format is registered once for both (ADR-0020, ADR-0072, ADR-0119, ADR-0464,
 * REQ-AUDIO-003, REQ-AUDIO-006).
 *
 * <pre>
 * final AudioDecoders decoders = new AudioDecoders();
 * decoders.set("ogg", new OggVorbisDecoder());
 * final ShortSoundCache effects = new ShortSoundCache(resources, decoders);
 * final LongSoundLoader musics = new LongSoundLoader(resources, decoders);
 * </pre>
 *
 * <p>
 * A decoder is chosen by the extension of the last segment of the key, after its last dot, compared exactly (asset
 * names are lower case, ADR-0023). The built-in {@link WavDecoder}, with its default limit, is registered for {@code
 * wav}; {@link #set(String, AudioStreamDecoder)} replaces it, for example to raise the frame limit of the fully decoded
 * sounds, or adds another format. Nothing is discovered.
 * </p>
 *
 * <p>
 * Threads: runtime thread only (ADR-0018), as the cache and the loader. Until a sound is first asked, any thread may
 * register decoders, the thread that wires the game; afterwards the thread that asked it is the owner, and another one
 * gets an {@link IllegalStateException} (ADR-0119).
 * </p>
 *
 * @since 11.0.0
 */
public final class AudioDecoders
{
    /** Extension of the WAV sounds. */
    private static final String WAV = "wav";
    /** Separator of an extension. */
    private static final char DOT = '.';
    /** Separator of a key and a detail in messages. */
    private static final String COLON = ": ";

    /**
     * Reads and decodes a sound entirely, and closes its stream. Any thread: it touches no registry.
     *
     * @param resources The resources.
     * @param key The resource key.
     * @param decoder The decoder of the key.
     * @param track The track, from 1.
     * @return The samples, owned by the caller.
     * @throws ResourceException If the resource is missing or cannot be read.
     * @throws AudioDecodingException As {@link #report(ResourceKey, Exception)} gives it for any failure of the
     *             decoder; the message starts with the key.
     */
    static PcmBuffer decode(Resources resources, ResourceKey key, AudioStreamDecoder decoder, int track)
    {
        try (InputStream input = resources.open(key))
        {
            return decoder.decode(input, track);
        }
        // CHECKSTYLE IGNORE LINE: IllegalCatch
        catch (final IOException | RuntimeException exception)
        {
            throw report(key, exception);
        }
    }

    /**
     * Turns the failure of a decoder or of a stream into the exception reported for its key.
     *
     * @param key The resource key.
     * @param failure The failure: an {@link IOException} or a runtime exception.
     * @return A {@link ResourceException} for a read failure or as raised, an {@link AudioDecodingException} starting
     *         with the key for a decoding failure and for any other unchecked failure of the decoder, kept as its cause
     *         (ADR-0072).
     */
    static RuntimeException report(ResourceKey key, Exception failure)
    {
        final RuntimeException reported;
        if (failure instanceof final ResourceException raised)
        {
            reported = raised;
        }
        else if (failure instanceof IOException)
        {
            reported = new ResourceException(key, ResourceException.Reason.INACCESSIBLE, failure);
        }
        else if (failure instanceof AudioDecodingException)
        {
            reported = new AudioDecodingException(key + COLON + failure.getMessage(), failure);
        }
        else
        {
            reported = new AudioDecodingException(key + COLON + "decoder failure: " + failure, failure);
        }
        return reported;
    }

    /** The decoders by extension. */
    private final Map<String, AudioStreamDecoder> decoders = new HashMap<>();
    /** The runtime thread check. */
    private final ThreadConfinement thread = new ThreadConfinement("AudioDecoders");

    /**
     * Creates the decoders, with {@link WavDecoder} registered for {@code wav}.
     */
    public AudioDecoders()
    {
        super();

        decoders.put(WAV, new WavDecoder());
    }

    /**
     * Registers the decoder of an extension, replacing the previous one; the long sounds already created and the short
     * sounds already decoded keep theirs.
     *
     * @param extension The extension, without dot, compared exactly with the end of the keys (not empty).
     * @param decoder The decoder (never {@code null}).
     * @throws IllegalArgumentException If the extension is {@code null}, empty or has a dot, or the decoder is {@code
     *             null}.
     * @throws IllegalStateException If a sound was already asked on another thread, still alive.
     */
    public void set(String extension, AudioStreamDecoder decoder)
    {
        thread.checkConfiguration();
        Checks.notNull(extension, "Extension");
        Checks.notNull(decoder, "Decoder");
        if (extension.isEmpty() || extension.indexOf(DOT) >= 0)
        {
            throw new IllegalArgumentException("Extension empty or with a dot: " + extension);
        }
        decoders.put(extension, decoder);
    }

    /**
     * Returns the decoder of a key.
     *
     * @param key The resource key.
     * @return The decoder registered for its extension.
     * @throws AudioDecodingException If no decoder is registered.
     * @throws IllegalStateException If called on another thread than the owner.
     */
    AudioStreamDecoder get(ResourceKey key)
    {
        thread.check();
        final AudioStreamDecoder decoder = decoders.get(key.getExtension());
        if (decoder == null)
        {
            throw new AudioDecodingException("No audio decoder for the extension of: " + key);
        }
        return decoder;
    }
}
