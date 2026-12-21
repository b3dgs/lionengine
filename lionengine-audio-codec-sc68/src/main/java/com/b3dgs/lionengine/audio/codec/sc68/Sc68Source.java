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
 * A track that loops by its own code (ADR-0453), such as a Sonic Arranger subsong restarting at its restart position,
 * is emulated without end and cut after the frames of its first play: the source then keeps its native decoder until
 * {@link #close()}, and {@link #continueLoop()} lets the emulation go on, the code of the music playing its loop.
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
    /** Message of a source read after its close. */
    private static final String SOURCE_CLOSED = "Source closed";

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
        return open(data, track, sampleRate, 0L);
    }

    /**
     * Opens a track of a music, which loops by its own code after its first play when the first play is given
     * (ADR-0453).
     *
     * @param data The bytes of the music, an SC68 or SNDH file.
     * @param track The track, from 1.
     * @param sampleRate The output rate in Hz.
     * @param firstFrames The frames of the first play of a track looping by its own code, emulated without end then;
     *            {@code 0} for a track played once, its length the one its file states.
     * @return The source, positioned at the first frame.
     * @throws AudioDecodingException If sc68 cannot load the music or start the track, or the track does not exist.
     */
    static Sc68Source open(byte[] data, int track, int sampleRate, long firstFrames)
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
            final boolean loops = firstFrames > 0L;
            music.play(track, loops ? Sc68.LOOP_FOREVER : 1);
            return new Sc68Source(music, new PcmFormat(music.getRate(), PcmFormat.STEREO), firstFrames);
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
    /** {@code true} if the track loops by its own code: the source goes on after its first play. */
    private final boolean loops;
    /** The frames left before the end of the first play of a looping track, {@link Long#MAX_VALUE} once looping. */
    private long remaining;

    /**
     * Creates a source.
     *
     * @param music The native decoder, playing the track.
     * @param format The format of the frames.
     * @param firstFrames The frames of the first play of a track looping by its own code, {@code 0} for none.
     */
    private Sc68Source(Sc68 music, PcmFormat format, long firstFrames)
    {
        super();

        this.music = music;
        this.format = format;
        loops = firstFrames > 0L;
        remaining = loops ? firstFrames : Long.MAX_VALUE;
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
     * Fewer frames than asked mark the end of the track, which releases the native decoder, except at the end of the
     * first play of a track looping by its own code: the source keeps it for {@link #continueLoop()}.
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
            throw new IllegalStateException(SOURCE_CLOSED);
        }
        final int wanted = (int) Math.min(frames, remaining);
        if (ended || wanted == 0)
        {
            return 0;
        }
        final int read = emulate(target, offset, wanted);
        if (read < wanted)
        {
            end();
        }
        else if (remaining != Long.MAX_VALUE)
        {
            remaining -= read;
        }
        return read;
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * A track looping by its own code goes on after its first play, the emulation playing its loop without end; any
     * other track has no loop of its own.
     * </p>
     *
     * @throws IllegalStateException If the source is closed.
     */
    @Override
    public boolean continueLoop()
    {
        if (closed)
        {
            throw new IllegalStateException(SOURCE_CLOSED);
        }
        final boolean goesOn = loops && !ended && remaining == 0L;
        if (goesOn)
        {
            remaining = Long.MAX_VALUE;
        }
        return goesOn;
    }

    /**
     * Reads frames from the native decoder.
     *
     * @param target The array receiving the interleaved samples.
     * @param offset The index of the first sample written.
     * @param frames The frames wanted (positive).
     * @return The frames written.
     * @throws AudioDecodingException If the emulation fails; the track has ended then.
     */
    private int emulate(short[] target, int offset, int frames)
    {
        try
        {
            return music.read(target, offset, frames);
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
