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
package com.b3dgs.lionengine.android.verification;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.CRC32;
import java.util.zip.DeflaterOutputStream;

/**
 * Writes an 8-bit RGBA PNG image without filter, for the device tests that need an image file the decoders read.
 */
final class DevicePng
{
    /** The signature of a PNG file. */
    private static final byte[] SIGNATURE =
    {
        (byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'
    };

    /**
     * Not instantiable.
     */
    private DevicePng()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Writes an RGBA image.
     *
     * @param width The width, in pixels.
     * @param height The height, in pixels.
     * @param argb The pixels, row by row, {@code 0xAARRGGBB}.
     * @return The bytes of the file.
     */
    static byte[] rgba(int width, int height, int... argb)
    {
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        output.write(SIGNATURE, 0, SIGNATURE.length);
        final ByteArrayOutputStream header = new ByteArrayOutputStream();
        writeInt(header, width);
        writeInt(header, height);
        header.write(8);
        header.write(6);
        header.write(0);
        header.write(0);
        header.write(0);
        chunk(output, "IHDR", header.toByteArray());
        final ByteArrayOutputStream data = new ByteArrayOutputStream();
        try (DeflaterOutputStream deflater = new DeflaterOutputStream(data))
        {
            for (int y = 0; y < height; y++)
            {
                deflater.write(0);
                for (int x = 0; x < width; x++)
                {
                    final int pixel = argb[y * width + x];
                    deflater.write(pixel >>> 16);
                    deflater.write(pixel >>> 8);
                    deflater.write(pixel);
                    deflater.write(pixel >>> 24);
                }
            }
        }
        catch (final IOException exception)
        {
            throw new IllegalStateException(exception);
        }
        chunk(output, "IDAT", data.toByteArray());
        chunk(output, "IEND", new byte[0]);
        return output.toByteArray();
    }

    /**
     * Writes a chunk.
     *
     * @param output The file.
     * @param type The four characters of its type.
     * @param data The data.
     */
    private static void chunk(ByteArrayOutputStream output, String type, byte[] data)
    {
        writeInt(output, data.length);
        final byte[] name = type.getBytes(StandardCharsets.US_ASCII);
        output.write(name, 0, name.length);
        output.write(data, 0, data.length);
        final CRC32 crc = new CRC32();
        crc.update(name);
        crc.update(data);
        writeInt(output, (int) crc.getValue());
    }

    /**
     * Writes a big-endian integer.
     *
     * @param output The file.
     * @param value The value.
     */
    private static void writeInt(ByteArrayOutputStream output, int value)
    {
        output.write(value >>> 24);
        output.write(value >>> 16);
        output.write(value >>> 8);
        output.write(value);
    }
}
