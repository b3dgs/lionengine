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
package com.b3dgs.lionengine.audio.codec.adplug;

import java.io.IOException;
import java.util.Map;

import com.b3dgs.adplug.AdPlug;
import com.b3dgs.lionengine.audio.AudioDecodingException;
import com.b3dgs.lionengine.audio.PcmFormat;
import com.b3dgs.lionengine.audio.PcmSource;

/**
 * Frames of one subsong decoded by AdPlug (ADR-0360).
 *
 * <p>
 * Holds a native decoder, released as soon as the subsong ends or fails, or by {@link #close()}, which the owner of
 * the source calls once it no longer reads it, for example when the music is stopped before its end (ADR-0359).
 * Reading copies the frames decoded by the native library into the target and allocates nothing.
 * </p>
 *
 * <p>
 * Threads: not thread-safe; one thread reads it at a time (ADR-0068).
 * </p>
 */
final class AdPlugSource implements PcmSource
{
    /** Start of the messages about a subsong. */
    private static final String SUBSONG = "Subsong ";

    /**
     * Opens a subsong of a music: one play of it, the engine looping the sound itself (ADR-0069).
     *
     * @param name The file name of the music, its extension giving the format.
     * @param data The bytes of the music.
     * @param companions The files the format reads besides the music, by name (not copied).
     * @param track The subsong, from 1.
     * @param sampleRate The output rate in Hz.
     * @param emulator The OPL emulator.
     * @return The source, positioned at the first frame.
     * @throws AudioDecodingException If AdPlug cannot play the music, or the subsong does not exist.
     */
    static AdPlugSource open(String name,
                             byte[] data,
                             Map<String, byte[]> companions,
                             int track,
                             int sampleRate,
                             AdPlugEmulator emulator)
    {
        final AdPlug music;
        try
        {
            final int chip = emulator == AdPlugEmulator.WOODY ? AdPlug.EMULATOR_WOODY : AdPlug.EMULATOR_NUKED;
            music = AdPlug.open(name, data, companions, sampleRate, chip);
        }
        catch (final IOException exception)
        {
            throw new AudioDecodingException("Music refused by AdPlug: " + exception.getMessage(), exception);
        }
        try
        {
            final int subsongs = music.getSubsongs();
            if (track > subsongs)
            {
                throw new AudioDecodingException(SUBSONG + track + " not in the music, which has " + subsongs);
            }
            music.play(track);
            return new AdPlugSource(music, new PcmFormat(music.getRate(), PcmFormat.STEREO));
        }
        catch (final IOException exception)
        {
            music.close();
            throw new AudioDecodingException(SUBSONG + track + " refused by AdPlug: " + exception.getMessage(),
                                             exception);
        }
        catch (final AudioDecodingException exception)
        {
            music.close();
            throw exception;
        }
    }

    /** The native decoder, closed at the end. */
    private final AdPlug music;
    /** The format: stereo at the output rate. */
    private final PcmFormat format;
    /** {@code true} once the subsong has ended or failed: the native decoder is released. */
    private boolean ended;
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates a source.
     *
     * @param music The native decoder, playing the subsong.
     * @param format The format of the frames.
     */
    private AdPlugSource(AdPlug music, PcmFormat format)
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
     * Fewer frames than asked mark the end of the subsong, which releases the native decoder.
     * </p>
     *
     * @throws IllegalStateException If the source is closed.
     */
    @Override
    public int read(short[] target, int offset, int frames)
    {
        final boolean negative = offset < 0 || frames < 0;
        if (target == null || negative || offset > target.length - (long) frames * AdPlug.CHANNELS)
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
            throw new AudioDecodingException("Music replay failed: " + exception.getMessage(), exception);
        }
    }

    /**
     * Releases the native decoder, if the subsong has not ended yet; closing again does nothing.
     */
    @Override
    public void close()
    {
        closed = true;
        end();
    }

    /**
     * Ends the subsong: releases the native decoder; the source then reads no frame.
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
