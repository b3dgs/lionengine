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

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.b3dgs.adplug.AdPlug;
import com.b3dgs.lionengine.audio.AudioDecodingException;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.PcmFormat;

/**
 * The checks of the decoder settings, the reading of a file within its byte limit, and the decoding of a subsong
 * entirely in blocks within the frame limit (ADR-0360).
 */
final class AdPlugDecoding
{
    /** Size of the read buffer. */
    private static final int READ_BUFFER = 8192;

    /**
     * Checks the sample rate and frame limit of a decoder.
     *
     * @param sampleRate The output rate in Hz.
     * @param maxFrames The frame limit.
     * @throws IllegalArgumentException If the rate is outside the range of AdPlug, or the limit is not positive.
     */
    static void checkSettings(int sampleRate, int maxFrames)
    {
        if (sampleRate < AdPlug.RATE_MIN || sampleRate > AdPlug.RATE_MAX)
        {
            throw new IllegalArgumentException("Sample rate out of [" + AdPlug.RATE_MIN + ", " + AdPlug.RATE_MAX + "]: "
                                               + sampleRate);
        }
        if (maxFrames <= 0)
        {
            throw new IllegalArgumentException("Frame limit not positive: " + maxFrames);
        }
    }

    /**
     * Checks a subsong number.
     *
     * @param track The subsong, from 1.
     * @throws IllegalArgumentException If the subsong is below 1.
     */
    static void checkTrack(int track)
    {
        if (track < 1)
        {
            throw new IllegalArgumentException("Subsong below 1: " + track);
        }
    }

    /**
     * Checks an extension against those of AdPlug.
     *
     * @param extension The extension, without dot, case ignored.
     * @return The extension in lowercase.
     * @throws IllegalArgumentException If the extension is {@code null} or not one of AdPlug.
     * @throws UnsatisfiedLinkError If the AdPlug natives of the running system are missing.
     */
    static String extension(String extension)
    {
        if (extension == null)
        {
            throw new IllegalArgumentException("Extension must not be null");
        }
        final String lower = extension.toLowerCase(Locale.ROOT);
        if (!AdPlug.getExtensions().contains(lower))
        {
            throw new IllegalArgumentException("Extension not played by AdPlug: " + extension);
        }
        return lower;
    }

    /**
     * Checks and copies the companion files of a decoder.
     *
     * @param companions The files by name.
     * @return The copy, unmodifiable, the arrays copied too, in the order of the map.
     * @throws IllegalArgumentException If the map, a name or a file is {@code null}, there are more than
     *             {@link AdPlugDecoder#MAX_COMPANIONS} files, a name is empty, longer than
     *             {@link AdPlugDecoder#MAX_NAME} characters or holds a folder separator, or a file is empty or above
     *             {@link AdPlugDecoder#MAX_FILE_BYTES} bytes.
     */
    static Map<String, byte[]> companions(Map<String, byte[]> companions)
    {
        if (companions == null)
        {
            throw new IllegalArgumentException("Companions must not be null");
        }
        if (companions.size() > AdPlugDecoder.MAX_COMPANIONS)
        {
            throw new IllegalArgumentException("More than " + AdPlugDecoder.MAX_COMPANIONS + " companions: "
                                               + companions.size());
        }
        final Map<String, byte[]> copy = new LinkedHashMap<>();
        for (final Map.Entry<String, byte[]> companion : companions.entrySet())
        {
            final String name = companion.getKey();
            checkName(name);
            copy.put(name, checkData(name, companion.getValue()).clone());
        }
        return Collections.unmodifiableMap(copy);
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
     * Decodes a subsong entirely, in blocks of at most {@link AdPlugDecoder#BLOCK_FRAMES} frames each allocated only
     * within the frame limit, then copied into the buffer. The native decoder is released before returning.
     *
     * @param source The source of the subsong.
     * @param maxFrames The frame limit.
     * @return The samples of the subsong.
     * @throws AudioDecodingException If the subsong has more frames than the limit, or the replay fails.
     */
    static PcmBuffer decode(AdPlugSource source, int maxFrames)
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
                final int wanted = Math.min(AdPlugDecoder.BLOCK_FRAMES, maxFrames - frames);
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
     * Checks the name of a companion file.
     *
     * @param name The name.
     * @throws IllegalArgumentException If the name is {@code null}, empty, too long or holds a folder separator.
     */
    private static void checkName(String name)
    {
        if (name == null)
        {
            throw new IllegalArgumentException("Companion name must not be null");
        }
        final boolean folder = name.indexOf('/') >= 0 || name.indexOf('\\') >= 0;
        if (name.isEmpty() || name.length() > AdPlugDecoder.MAX_NAME || folder)
        {
            throw new IllegalArgumentException("Companion name of 1 to " + AdPlugDecoder.MAX_NAME
                                               + " characters without folder expected: " + name);
        }
    }

    /**
     * Checks the bytes of a companion file.
     *
     * @param name The name, for the messages.
     * @param data The bytes.
     * @return The bytes.
     * @throws IllegalArgumentException If the bytes are {@code null}, empty or above the size limit.
     */
    private static byte[] checkData(String name, byte[] data)
    {
        if (data == null || data.length == 0 || data.length > AdPlugDecoder.MAX_FILE_BYTES)
        {
            throw new IllegalArgumentException("Companion " + name + " empty or above " + AdPlugDecoder.MAX_FILE_BYTES
                                               + " bytes");
        }
        return data;
    }

    /**
     * Checks that a source has no frame left, once the frame limit is reached.
     *
     * @param source The source.
     * @param channels The channel count.
     * @param maxFrames The frame limit.
     * @throws AudioDecodingException If a frame more decodes.
     */
    private static void checkEnded(AdPlugSource source, int channels, int maxFrames)
    {
        if (source.read(new short[channels], 0, 1) > 0)
        {
            throw new AudioDecodingException("Music of more than " + maxFrames + " frames refused, limit " + maxFrames);
        }
    }

    /**
     * Private constructor.
     */
    private AdPlugDecoding()
    {
        throw new UnsupportedOperationException();
    }
}
