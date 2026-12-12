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
package com.b3dgs.lionengine.audio.codec.adlmidi;

import java.io.IOException;

import com.b3dgs.adlmidi.AdlMidi;
import com.b3dgs.lionengine.audio.AudioDecodingException;
import com.b3dgs.lionengine.audio.PcmFormat;
import com.b3dgs.lionengine.audio.PcmSource;

/**
 * Frames of one song decoded by libADLMIDI (ADR-0369).
 *
 * <p>
 * Holds a native decoder, released as soon as the song ends or fails, or by {@link #close()}, which the owner of the
 * source calls once it no longer reads it, for example when the music is stopped before its end (ADR-0359). Reading
 * copies the frames decoded by the native library into the target and allocates nothing.
 * </p>
 *
 * <p>
 * Threads: not thread-safe; one thread reads it at a time (ADR-0068).
 * </p>
 */
final class AdlMidiSource implements PcmSource
{
    /** Start of the messages about a song. */
    private static final String SONG = "Song ";

    /**
     * Opens a song of a music: one play of it, the engine looping the sound itself (ADR-0069).
     *
     * @param name The file name of the music, its extension giving the formats accepted.
     * @param data The bytes of the music.
     * @param bank The embedded bank, ignored with a bank file.
     * @param bankFile The bytes of a WOPL bank file (not copied), or {@code null} to play on the embedded bank.
     * @param track The song, from 1.
     * @param sampleRate The output rate in Hz.
     * @param emulator The OPL3 emulator.
     * @return The source, positioned at the first frame.
     * @throws AudioDecodingException If libADLMIDI cannot play the music or read the bank file, or the song does not
     *             exist.
     */
    static AdlMidiSource open(String name,
                              byte[] data,
                              int bank,
                              byte[] bankFile,
                              int track,
                              int sampleRate,
                              AdlMidiEmulator emulator)
    {
        final AdlMidi music = openMusic(name, data, bank, bankFile, sampleRate, chip(emulator));
        try
        {
            final int songs = music.getSongs();
            if (track > songs)
            {
                throw new AudioDecodingException(SONG + track + " not in the music, which has " + songs);
            }
            if (track > 1)
            {
                music.play(track);
            }
            return new AdlMidiSource(music, new PcmFormat(music.getRate(), PcmFormat.STEREO));
        }
        catch (final IOException exception)
        {
            music.close();
            throw new AudioDecodingException(SONG + track + " refused by libADLMIDI: " + exception.getMessage(),
                                             exception);
        }
        catch (final AudioDecodingException exception)
        {
            music.close();
            throw exception;
        }
    }

    /**
     * Opens a music on its bank, its first song playing.
     *
     * @param name The file name of the music.
     * @param data The bytes of the music.
     * @param bank The embedded bank, ignored with a bank file.
     * @param bankFile The bytes of a WOPL bank file, or {@code null} to play on the embedded bank.
     * @param sampleRate The output rate in Hz.
     * @param chip The emulator of the binding.
     * @return The music.
     * @throws AudioDecodingException If libADLMIDI cannot play the music or read the bank file.
     */
    private static AdlMidi openMusic(String name, byte[] data, int bank, byte[] bankFile, int sampleRate, int chip)
    {
        try
        {
            if (bankFile == null)
            {
                return AdlMidi.open(name, data, sampleRate, chip, bank);
            }
            return AdlMidi.open(name, data, sampleRate, chip, bankFile);
        }
        catch (final IOException exception)
        {
            throw new AudioDecodingException("Music refused by libADLMIDI: " + exception.getMessage(), exception);
        }
    }

    /**
     * Returns the emulator of the binding.
     *
     * @param emulator The emulator.
     * @return Its number in the binding.
     */
    private static int chip(AdlMidiEmulator emulator)
    {
        return switch (emulator)
        {
            case DOSBOX -> AdlMidi.EMULATOR_DOSBOX;
            case OPAL -> AdlMidi.EMULATOR_OPAL;
            default -> AdlMidi.EMULATOR_NUKED;
        };
    }

    /** The native decoder, closed at the end. */
    private final AdlMidi music;
    /** The format: stereo at the output rate. */
    private final PcmFormat format;
    /** {@code true} once the song has ended or failed: the native decoder is released. */
    private boolean ended;
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates a source.
     *
     * @param music The native decoder, playing the song.
     * @param format The format of the frames.
     */
    private AdlMidiSource(AdlMidi music, PcmFormat format)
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
     * Fewer frames than asked mark the end of the song, which releases the native decoder.
     * </p>
     *
     * @throws IllegalStateException If the source is closed.
     */
    @Override
    public int read(short[] target, int offset, int frames)
    {
        final boolean negative = offset < 0 || frames < 0;
        if (target == null || negative || offset > target.length - (long) frames * AdlMidi.CHANNELS)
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
     * Releases the native decoder, if the song has not ended yet; closing again does nothing.
     */
    @Override
    public void close()
    {
        closed = true;
        end();
    }

    /**
     * Ends the song: releases the native decoder; the source then reads no frame.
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
