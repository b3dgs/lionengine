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
package com.b3dgs.lionengine.audio.codec.sc68;

import java.io.IOException;

import com.b3dgs.lionengine.audio.AudioDecodingException;
import com.b3dgs.lionengine.audio.PcmFormat;
import com.b3dgs.lionengine.audio.PcmSource;
import com.b3dgs.sc68.Sc68;

/**
 * Frames of one track decoded by the sc68 emulator (ADR-0358).
 *
 * <p>
 * Holds a native decoder, released as soon as the track ends or fails, or by {@link #close()}, which the owner of the
 * source calls once it no longer reads it, for example when the music is stopped before its end (ADR-0359). Reading
 * copies the frames decoded by the native library into the target and allocates nothing.
 * </p>
 *
 * <p>
 * Threads: not thread-safe; one thread reads it at a time (ADR-0068).
 * </p>
 */
final class Sc68Source implements PcmSource
{
    /** Start of the messages about a track. */
    private static final String TRACK = "Track ";

    /**
     * Opens a track of a music: one play of it, the engine looping the sound itself (ADR-0069).
     *
     * @param data The bytes of the music, an SC68 or SNDH file.
     * @param track The track, from 1.
     * @param sampleRate The output rate in Hz.
     * @return The source, positioned at the first frame.
     * @throws AudioDecodingException If sc68 cannot load the music or start the track, or the track does not exist.
     */
    static Sc68Source open(byte[] data, int track, int sampleRate)
    {
        final Sc68 music;
        try
        {
            music = Sc68.open(data, sampleRate);
        }
        catch (final IOException exception)
        {
            throw new AudioDecodingException("Music refused by sc68: " + exception.getMessage(), exception);
        }
        try
        {
            final int tracks = music.getTracks();
            if (track > tracks)
            {
                throw new AudioDecodingException(TRACK + track + " not in the music, which has " + tracks);
            }
            music.play(track, 1);
            return new Sc68Source(music, new PcmFormat(music.getRate(), PcmFormat.STEREO));
        }
        catch (final IOException exception)
        {
            music.close();
            throw new AudioDecodingException(TRACK + track + " refused by sc68: " + exception.getMessage(),
                                             exception);
        }
        catch (final AudioDecodingException exception)
        {
            music.close();
            throw exception;
        }
    }

    /** The native decoder, closed at the end. */
    private final Sc68 music;
    /** The format: stereo at the output rate. */
    private final PcmFormat format;
    /** {@code true} once the track has ended or failed: the native decoder is released. */
    private boolean ended;
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates a source.
     *
     * @param music The native decoder, playing the track.
     * @param format The format of the frames.
     */
    private Sc68Source(Sc68 music, PcmFormat format)
    {
        super();

        this.music = music;
        this.format = format;
    }

    @Override
    public PcmFormat getFormat()
    {
        return format;
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * Fewer frames than asked mark the end of the track, which releases the native decoder.
     * </p>
     *
     * @throws IllegalStateException If the source is closed.
     */
    @Override
    public int read(short[] target, int offset, int frames)
    {
        final boolean negative = offset < 0 || frames < 0;
        if (target == null || negative || offset > target.length - (long) frames * Sc68.CHANNELS)
        {
            throw new IllegalArgumentException("Invalid frame range: " + offset + '+' + frames);
        }
        if (closed)
        {
            throw new IllegalStateException("Source closed");
        }
        if (ended || frames == 0)
        {
            return 0;
        }
        try
        {
            final int read = music.read(target, offset, frames);
            if (read < frames)
            {
                end();
            }
            return read;
        }
        catch (final IOException exception)
        {
            end();
            throw new AudioDecodingException("Music emulation failed: " + exception.getMessage(), exception);
        }
    }

    /**
     * Releases the native decoder, if the track has not ended yet; closing again does nothing.
     */
    @Override
    public void close()
    {
        closed = true;
        end();
    }

    /**
     * Ends the track: releases the native decoder; the source then reads no frame.
     */
    private void end()
    {
        if (!ended)
        {
            ended = true;
            music.close();
        }
    }
}
