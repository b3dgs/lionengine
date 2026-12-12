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

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.b3dgs.adlmidi.AdlMidi;
import com.b3dgs.lionengine.audio.AudioDecodingException;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.PcmFormat;

/**
 * The checks of the decoder settings, the reading of a file within its byte limit, and the decoding of a song entirely
 * in blocks within the frame limit (ADR-0369).
 */
final class AdlMidiDecoding
{
    /** Size of the read buffer. */
    private static final int READ_BUFFER = 8192;

    /**
     * Checks the sample rate and frame limit of a decoder.
     *
     * @param sampleRate The output rate in Hz.
     * @param maxFrames The frame limit.
     * @throws IllegalArgumentException If the rate is outside the range of libADLMIDI, or the limit is not positive.
     */
    static void checkSettings(int sampleRate, int maxFrames)
    {
        if (sampleRate < AdlMidi.RATE_MIN || sampleRate > AdlMidi.RATE_MAX)
        {
            throw new IllegalArgumentException("Sample rate out of [" + AdlMidi.RATE_MIN + ", " + AdlMidi.RATE_MAX
                                               + "]: " + sampleRate);
        }
        if (maxFrames <= 0)
        {
            throw new IllegalArgumentException("Frame limit not positive: " + maxFrames);
        }
    }

    /**
     * Checks an emulator.
     *
     * @param emulator The emulator.
     * @return The emulator.
     * @throws IllegalArgumentException If the emulator is {@code null}.
     */
    static AdlMidiEmulator checkEmulator(AdlMidiEmulator emulator)
    {
        if (emulator == null)
        {
            throw new IllegalArgumentException("Emulator must not be null");
        }
        return emulator;
    }

    /**
     * Checks a song number.
     *
     * @param track The song, from 1.
     * @throws IllegalArgumentException If the song is below 1.
     */
    static void checkTrack(int track)
    {
        if (track < 1)
        {
            throw new IllegalArgumentException("Song below 1: " + track);
        }
    }

    /**
     * Checks an extension against those of libADLMIDI.
     *
     * @param extension The extension, without dot, case ignored.
     * @return The extension in lowercase.
     * @throws IllegalArgumentException If the extension is {@code null} or not one of libADLMIDI.
     * @throws UnsatisfiedLinkError If the libADLMIDI natives of the running system are missing.
     */
    static String extension(String extension)
    {
        if (extension == null)
        {
            throw new IllegalArgumentException("Extension must not be null");
        }
        final String lower = extension.toLowerCase(Locale.ROOT);
        if (!AdlMidi.getExtensions().contains(lower))
        {
            throw new IllegalArgumentException("Extension not played by libADLMIDI: " + extension);
        }
        return lower;
    }

    /**
     * Checks the number of an embedded bank.
     *
     * @param bank The bank.
     * @return The bank.
     * @throws IllegalArgumentException If the bank is not one of {@link AdlMidiDecoder#getBanks()}.
     * @throws UnsatisfiedLinkError If the libADLMIDI natives of the running system are missing.
     */
    static int bank(int bank)
    {
        final int banks = AdlMidi.getBanks();
        if (bank < 0 || bank >= banks)
        {
            throw new IllegalArgumentException("Bank " + bank + " out of [0, " + (banks - 1) + ']');
        }
        return bank;
    }

    /**
     * Checks and copies a bank file.
     *
     * @param bankFile The bytes of the bank file.
     * @return The copy.
     * @throws IllegalArgumentException If the bytes are {@code null}, empty or above
     *             {@link AdlMidiDecoder#MAX_FILE_BYTES}.
     */
    static byte[] bankFile(byte[] bankFile)
    {
        if (bankFile == null || bankFile.length == 0 || bankFile.length > AdlMidiDecoder.MAX_FILE_BYTES)
        {
            throw new IllegalArgumentException("Bank file of 1 to " + AdlMidiDecoder.MAX_FILE_BYTES
                                               + " bytes expected");
        }
        return bankFile.clone();
    }

    /**
     * Reads a whole file, refusing it above a size.
     *
     * @param input The stream, read to its end and not closed.
     * @param maxBytes The largest accepted size, in bytes.
     * @return The bytes.
     * @throws IOException If reading fails.
     * @throws AudioDecodingException If the file is empty or larger than the limit.
     * @throws IllegalArgumentException If {@code input} is {@code null}.
     */
    static byte[] readAll(InputStream input, int maxBytes) throws IOException
    {
        if (input == null)
        {
            throw new IllegalArgumentException("Input must not be null");
        }
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        final byte[] buffer = new byte[READ_BUFFER];
        int read = input.read(buffer);
        while (read >= 0)
        {
            if (output.size() + read > maxBytes)
            {
                throw new AudioDecodingException("Music file of more than " + maxBytes + " bytes refused");
            }
            output.write(buffer, 0, read);
            read = input.read(buffer);
        }
        if (output.size() == 0)
        {
            throw new AudioDecodingException("Empty music file");
        }
        return output.toByteArray();
    }

    /**
     * Decodes a song entirely, in blocks of at most {@link AdlMidiDecoder#BLOCK_FRAMES} frames each allocated only
     * within the frame limit, then copied into the buffer. The native decoder is released before returning.
     *
     * @param source The source of the song.
     * @param maxFrames The frame limit.
     * @return The samples of the song.
     * @throws AudioDecodingException If the song has more frames than the limit, or the replay fails.
     */
    static PcmBuffer decode(AdlMidiSource source, int maxFrames)
    {
        try (source)
        {
            final PcmFormat format = source.getFormat();
            final int channels = format.channels();
            final List<short[]> blocks = new ArrayList<>();
            int frames = 0;
            boolean more = true;
            while (more)
            {
                final int wanted = Math.min(AdlMidiDecoder.BLOCK_FRAMES, maxFrames - frames);
                if (wanted == 0)
                {
                    checkEnded(source, channels, maxFrames);
                    more = false;
                }
                else
                {
                    final short[] block = new short[wanted * channels];
                    final int read = source.read(block, 0, wanted);
                    blocks.add(block);
                    frames += read;
                    more = read == wanted;
                }
            }
            final short[] samples = new short[frames * channels];
            int copied = 0;
            for (final short[] block : blocks)
            {
                final int length = Math.min(block.length, samples.length - copied);
                System.arraycopy(block, 0, samples, copied, length);
                copied += length;
            }
            return new PcmBuffer(format, samples);
        }
    }

    /**
     * Checks that a source has no frame left, once the frame limit is reached.
     *
     * @param source The source.
     * @param channels The channel count.
     * @param maxFrames The frame limit.
     * @throws AudioDecodingException If a frame more decodes.
     */
    private static void checkEnded(AdlMidiSource source, int channels, int maxFrames)
    {
        if (source.read(new short[channels], 0, 1) > 0)
        {
            throw new AudioDecodingException("Music of more than " + maxFrames + " frames refused, limit " + maxFrames);
        }
    }

    /**
     * Private constructor.
     */
    private AdlMidiDecoding()
    {
        throw new UnsupportedOperationException();
    }
}
