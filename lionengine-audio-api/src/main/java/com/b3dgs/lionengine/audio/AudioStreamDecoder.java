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

/**
 * Streaming audio decoder contract: decodes a sound chunk by chunk instead of entirely, for the long sounds
 * (ADR-0027, ADR-0033, ADR-0065, ADR-0068, REQ-AUDIO-006, REQ-AUDIO-009).
 *
 * <p>
 * {@link #open(InputStream)} reads the header of the sound and returns a {@link PcmSource} that decodes the frames on
 * demand, so a long sound never needs its whole samples in memory and has no length limit. A streaming decoder also
 * decodes a sound entirely with {@link #decode(InputStream)}, within the frame limit of the {@link AudioDecoder}
 * contract, for a long sound fully decoded on request. {@link WavDecoder} implements both; {@code OggVorbisDecoder} of
 * {@code audio-codec-ogg} implements both and registers the same way. Decoders are registered explicitly, never
 * discovered (ADR-0020).
 * </p>
 *
 * <p>
 * Tracks (ADR-0359): a file may hold several tracks, numbered from 1, for example the subsongs of a module; the
 * {@code open} and {@code decode} methods without a track play track 1. A decoder of a format with one sound per file
 * keeps the default methods taking a track, which accept track 1 only.
 * </p>
 *
 * <p>
 * Ownership: the caller opens the stream and closes it once the source is no longer read; the decoder and its sources
 * never close it. The caller also closes each source it no longer reads ({@link PcmSource#close()}). Threads: the
 * decoder is thread-safe and holds no engine state; each source is independent and read by one thread at a time, which
 * may be the decoder thread of a {@link LongSoundLoader} (ADR-0473).
 * </p>
 *
 * @since 11.0.0
 */
public interface AudioStreamDecoder extends AudioDecoder
{
    /**
     * Opens a sound for streaming: reads and checks its header, and no sample yet.
     *
     * @param input The stream of the encoded sound, positioned at its first byte; read by the source and never closed
     *            (never {@code null}).
     * @return A new source positioned at the first frame.
     * @throws IOException If reading the stream fails; the caller reports it as an inaccessible resource (ADR-0007).
     * @throws AudioDecodingException If the header is not a valid sound of the decoder's format, is truncated, or uses
     *             a feature the decoder rejects.
     * @throws IllegalArgumentException If {@code input} is {@code null}.
     */
    PcmSource open(InputStream input) throws IOException;

    /**
     * Opens a track of a sound for streaming: reads and checks its header, and no sample yet. The default opens track 1
     * with {@link #open(InputStream)} and refuses any other track.
     *
     * @param input The stream of the encoded sound, positioned at its first byte; read by the source and never closed
     *            (never {@code null}).
     * @param track The track, from 1.
     * @return A new source of the track positioned at its first frame.
     * @throws IOException If reading the stream fails; the caller reports it as an inaccessible resource (ADR-0007).
     * @throws AudioDecodingException If the header is not a valid sound of the decoder's format, is truncated, uses a
     *             feature the decoder rejects, or the sound has no such track.
     * @throws IllegalArgumentException If {@code input} is {@code null} or {@code track} is below 1.
     * @since 11.0.0
     */
    default PcmSource open(InputStream input, int track) throws IOException
    {
        AudioChecks.checkSingleTrack(track);
        return open(input);
    }

    /**
     * Decodes one track of a sound entirely, within the frame limit of the decoder. The default decodes track 1 with
     * {@link #decode(InputStream)} and refuses any other track.
     *
     * @param input The stream of the encoded sound, positioned at its first byte; read but not closed (never
     *            {@code null}).
     * @param track The track, from 1.
     * @return The samples of the track, in a new buffer owned by the caller.
     * @throws IOException If reading the stream fails; the caller reports it as an inaccessible resource (ADR-0007).
     * @throws AudioDecodingException If the bytes are not a valid sound of the decoder's format, are truncated or
     *             corrupted, use a feature the decoder rejects, the sound has no such track, or the track is above the
     *             frame limit.
     * @throws IllegalArgumentException If {@code input} is {@code null} or {@code track} is below 1.
     * @since 11.0.0
     */
    default PcmBuffer decode(InputStream input, int track) throws IOException
    {
        AudioChecks.checkSingleTrack(track);
        return decode(input);
    }
}
