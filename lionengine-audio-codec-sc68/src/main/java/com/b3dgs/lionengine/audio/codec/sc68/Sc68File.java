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

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import com.b3dgs.lionengine.audio.AudioDecodingException;

/**
 * The SC68 file format, as far as the decoders need it (ADR-0358): the completeness check of an SC68 file, and the
 * writing of an SC68 file around 68000 code and data, used to play Sonic Arranger modules.
 *
 * <p>
 * An SC68 file is the 56 bytes of {@link #HEADER}, then the chunk {@code SC68} holding all the others: each chunk is
 * {@code SC}, two identifier characters, its size in 4 bytes little endian, then its data. sc68 calls the code at its
 * load address with {@code d0} set to the {@code D0} value of the track (init), then at +4 (stop), then at +8 once per
 * frame of the replay rate (play).
 * </p>
 */
final class Sc68File
{
    /** The text starting an SC68 file, its terminating zero included. */
    static final String HEADER = "SC68 Music-file / (c) (BeN)jamin Gerard / SasHipA-Dev  \0";
    /** The hardware flag of an Amiga music (Paula). */
    static final int HARDWARE_AMIGA = 4;

    /** Start of the message of a truncated file. */
    private static final String TRUNCATED = "Truncated SC68 file: ";
    /** Size of the file header and of the header of the chunk holding the others. */
    private static final int FILE_HEADER = 64;
    /** Mask of a byte. */
    private static final int BYTE = 0xFF;
    /** Bits of a byte. */
    private static final int BITS = 8;

    /**
     * Checks that a file starting with {@link #HEADER} holds all the bytes its main chunk declares. A file of another
     * format (packed, SNDH) is left to sc68.
     *
     * @param data The file.
     * @throws AudioDecodingException If the file starts as an SC68 file and is shorter than it declares.
     */
    static void checkComplete(byte[] data)
    {
        final byte[] header = HEADER.getBytes(StandardCharsets.ISO_8859_1);
        if (data.length < header.length || !startsWith(data, header))
        {
            return;
        }
        if (data.length < FILE_HEADER)
        {
            throw new AudioDecodingException(TRUNCATED + data.length + " bytes");
        }
        final long size = readLittle(data, FILE_HEADER - Integer.BYTES);
        if (data.length - FILE_HEADER < size)
        {
            throw new AudioDecodingException(TRUNCATED + (data.length - FILE_HEADER) + " bytes of "
                                             + size);
        }
    }

    /**
     * Writes an SC68 file of several tracks sharing the same code and data.
     *
     * @param name The name of the music.
     * @param data The code and data, loaded at {@code loadAddress} for every track.
     * @param tracks The tracks.
     * @return The file.
     */
    static byte[] write(String name, byte[] data, List<Track> tracks)
    {
        final ByteArrayOutputStream body = new ByteArrayOutputStream();
        chunk(body, "FN", (name + '\0').getBytes(StandardCharsets.ISO_8859_1));
        for (int i = 0; i < tracks.size(); i++)
        {
            final Track track = tracks.get(i);
            chunk(body, "MU", new byte[0]);
            chunk(body, "AT", little(track.loadAddress()));
            chunk(body, "TY", little(track.hardware()));
            chunk(body, "FQ", little(track.rate()));
            chunk(body, "FR", little(track.frames()));
            chunk(body, "D0", little(track.d0()));
            if (i == 0)
            {
                // The next tracks inherit the data of the previous one.
                chunk(body, "DA", data);
            }
        }
        chunk(body, "EF", new byte[0]);

        final ByteArrayOutputStream file = new ByteArrayOutputStream();
        put(file, HEADER.getBytes(StandardCharsets.ISO_8859_1));
        put(file, "SC68".getBytes(StandardCharsets.ISO_8859_1));
        put(file, little(body.size()));
        put(file, body.toByteArray());
        return file.toByteArray();
    }

    /**
     * Writes a chunk.
     *
     * @param output The output.
     * @param id The two identifier characters.
     * @param data The data.
     */
    private static void chunk(ByteArrayOutputStream output, String id, byte[] data)
    {
        put(output, ("SC" + id).getBytes(StandardCharsets.ISO_8859_1));
        put(output, little(data.length));
        put(output, data);
    }

    /**
     * Writes bytes ({@code writeBytes} is above the Android minimum, API 26).
     *
     * @param output The output.
     * @param bytes The bytes.
     */
    private static void put(ByteArrayOutputStream output, byte[] bytes)
    {
        output.write(bytes, 0, bytes.length);
    }

    /**
     * Encodes a value in 4 bytes little endian.
     *
     * @param value The value.
     * @return The bytes.
     */
    private static byte[] little(int value)
    {
        final byte[] bytes = new byte[Integer.BYTES];
        for (int i = 0; i < bytes.length; i++)
        {
            bytes[i] = (byte) (value >>> (i * BITS));
        }
        return bytes;
    }

    /**
     * Reads 4 bytes little endian, unsigned.
     *
     * @param data The data.
     * @param offset The first byte.
     * @return The value.
     */
    private static long readLittle(byte[] data, int offset)
    {
        long value = 0L;
        for (int i = Integer.BYTES - 1; i >= 0; i--)
        {
            value = value << BITS | data[offset + i] & BYTE;
        }
        return value;
    }

    /**
     * Tells if data starts with bytes.
     *
     * @param data The data.
     * @param prefix The bytes.
     * @return {@code true} if it does.
     */
    private static boolean startsWith(byte[] data, byte[] prefix)
    {
        for (int i = 0; i < prefix.length; i++)
        {
            if (data[i] != prefix[i])
            {
                return false;
            }
        }
        return true;
    }

    /**
     * Private constructor.
     */
    private Sc68File()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * A track of a written file.
     *
     * @param loadAddress The 68000 address the data is loaded at.
     * @param hardware The hardware flags ({@link #HARDWARE_AMIGA}).
     * @param rate The replay rate in Hz: the play code is called this many times per second.
     * @param frames The length of one play, in replay frames.
     * @param d0 The value of {@code d0} given to the init code.
     */
    record Track(int loadAddress, int hardware, int rate, int frames, int d0)
    {
        // Value type.
    }
}
