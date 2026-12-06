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
package com.b3dgs.lionengine.graphics;

import java.io.IOException;
import java.io.OutputStream;
import java.util.zip.CRC32;
import java.util.zip.DeflaterOutputStream;

/**
 * Built-in pure-Java PNG encoder, the counterpart of {@link PngDecoder}, identical on every platform and in headless
 * tests (ADR-0199, REQ-FE-004).
 *
 * <p>
 * Writes a {@link PixelBuffer} as a truecolor image of 8 bits per channel, without interlacing: RGB (color type 2) when
 * every pixel is opaque, which a frame capture always is, RGBA (color type 6) with straight alpha otherwise. The
 * chunks are {@code IHDR}, {@code IDAT} and {@code IEND}; the image data is the zlib stream of {@code Deflater} at its
 * default level, the CRC is the one of {@link CRC32}, and every row uses the filter {@code None}. No other chunk is
 * written.
 * </p>
 *
 * <p>
 * An image above the size limits of ADR-0054 (a width or a height above {@link PngDecoder#MAX_DIMENSION}, or more
 * pixels than {@link PngDecoder#DEFAULT_MAX_PIXELS}) is refused before anything is written, so that {@link PngDecoder}
 * reads back every file this encoder writes, to equal pixels.
 * </p>
 *
 * <p>
 * The encoder writes the stream and does not close it: the caller opened it and closes it, as for the decoders
 * (ADR-0026). It encodes row by row, holding one row and one chunk besides the compressed output, and uses
 * {@code Deflater} and {@link CRC32} from {@code java.util.zip}, available on Android. It keeps no state and is a class
 * of static methods, so it may encode on several threads at once, each with its own image and stream (ADR-0019).
 * </p>
 *
 * @since 11.0.0
 */
public final class PngEncoder
{
    /** Color type of RGB images. */
    static final int COLOR_RGB = 2;
    /** Color type of RGBA images. */
    static final int COLOR_RGBA = 6;

    /** Signature of a PNG stream. */
    private static final byte[] SIGNATURE =
    {
        (byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'
    };
    /** Number of bytes of a chunk length, type or CRC. */
    private static final int INT_BYTES = 4;
    /** Bits in a byte. */
    private static final int BYTE_BITS = 8;
    /** Number of bytes of the header data. */
    private static final int HEADER_BYTES = 13;
    /** Number of bytes of an RGB pixel. */
    private static final int RGB_BYTES = 3;
    /** Number of bytes of an RGBA pixel. */
    private static final int RGBA_BYTES = 4;
    /** Bit depth of a channel. */
    private static final int DEPTH = 8;
    /** Alpha of an opaque pixel, in the high byte. */
    private static final int OPAQUE = 0xFF000000;
    /** Shift of the red channel. */
    private static final int RED = 16;
    /** Shift of the alpha channel. */
    private static final int ALPHA = 24;
    /** Error message of a {@code null} argument. */
    private static final String ERROR_NULL = "Argument must not be null: ";
    /** Error message of a size above the limits. */
    private static final String ERROR_SIZE = "Image above the size limits: ";

    /**
     * Checks that an image size is within the limits of ADR-0054.
     *
     * @param width The width in pixels.
     * @param height The height in pixels.
     * @throws IllegalArgumentException If the width or the height is above {@link PngDecoder#MAX_DIMENSION}, or the
     *             pixel count above {@link PngDecoder#DEFAULT_MAX_PIXELS}.
     */
    static void checkSize(int width, int height)
    {
        if (width > PngDecoder.MAX_DIMENSION
            || height > PngDecoder.MAX_DIMENSION
            || (long) width * height > PngDecoder.DEFAULT_MAX_PIXELS)
        {
            throw new IllegalArgumentException(ERROR_SIZE + width + " x " + height);
        }
    }

    /**
     * Tells whether every pixel of an image is opaque.
     *
     * @param image The image.
     * @return {@code true} if the alpha of every pixel is {@code 255}.
     */
    static boolean isOpaque(PixelBuffer image)
    {
        final int width = image.getWidth();
        final int height = image.getHeight();
        for (int y = 0; y < height; y++)
        {
            for (int x = 0; x < width; x++)
            {
                if ((image.getPixel(x, y) & OPAQUE) != OPAQUE)
                {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Writes an integer, most significant byte first.
     *
     * @param value The value.
     * @param bytes The destination.
     * @param offset The index of the first byte written.
     */
    private static void putInt(int value, byte[] bytes, int offset)
    {
        for (int i = 0; i < INT_BYTES; i++)
        {
            bytes[offset + i] = (byte) (value >>> ((INT_BYTES - 1 - i) * BYTE_BITS));
        }
    }

    /**
     * Writes a chunk: length, type, data and CRC.
     *
     * @param output The stream.
     * @param type The chunk type.
     * @param data The data.
     * @param offset The index of the first data byte.
     * @param length The number of data bytes.
     * @throws IOException If writing fails.
     */
    static void writeChunk(OutputStream output, int type, byte[] data, int offset, int length)
            throws IOException
    {
        final byte[] field = new byte[INT_BYTES];
        final CRC32 crc = new CRC32();
        putInt(length, field, 0);
        output.write(field);
        putInt(type, field, 0);
        output.write(field);
        crc.update(field);
        output.write(data, offset, length);
        crc.update(data, offset, length);
        putInt((int) crc.getValue(), field, 0);
        output.write(field);
    }

    /**
     * Fills a row with the filter type {@code None} and the samples of the pixels of a line.
     *
     * @param image The image.
     * @param y The line.
     * @param alpha {@code true} to write four samples per pixel, {@code false} to write three.
     * @param row The row, the filter byte first.
     */
    private static void fillRow(PixelBuffer image, int y, boolean alpha, byte[] row)
    {
        final int step = alpha ? RGBA_BYTES : RGB_BYTES;
        row[0] = 0;
        for (int x = 0; x < image.getWidth(); x++)
        {
            final int argb = image.getPixel(x, y);
            final int index = 1 + x * step;
            row[index] = (byte) (argb >>> RED);
            row[index + 1] = (byte) (argb >>> BYTE_BITS);
            row[index + 2] = (byte) argb;
            if (alpha)
            {
                row[index + RGB_BYTES] = (byte) (argb >>> ALPHA);
            }
        }
    }

    /**
     * Not instantiable: the encoder keeps no state.
     */
    private PngEncoder()
    {
        super();
    }

    /**
     * Writes an image as a PNG stream. The stream is not closed, and not flushed beyond what its own writes do.
     *
     * @param image The image to write.
     * @param output The stream to write to, owned by the caller.
     * @throws IllegalArgumentException If the image or the stream is {@code null}, or the image is above the size
     *             limits of ADR-0054 (nothing is written then).
     * @throws IOException If writing fails.
     */
    public static void encode(PixelBuffer image, OutputStream output) throws IOException
    {
        if (image == null)
        {
            throw new IllegalArgumentException(ERROR_NULL + "image");
        }
        if (output == null)
        {
            throw new IllegalArgumentException(ERROR_NULL + "output");
        }
        final int width = image.getWidth();
        final int height = image.getHeight();
        checkSize(width, height);

        final boolean alpha = !isOpaque(image);
        output.write(SIGNATURE);
        writeHeader(output, width, height, alpha ? COLOR_RGBA : COLOR_RGB);
        writeData(image, alpha, output);
        writeChunk(output, PngChunks.IEND, new byte[0], 0, 0);
    }

    /**
     * Writes the header chunk.
     *
     * @param output The stream.
     * @param width The width in pixels.
     * @param height The height in pixels.
     * @param colorType The color type.
     * @throws IOException If writing fails.
     */
    private static void writeHeader(OutputStream output, int width, int height, int colorType) throws IOException
    {
        final byte[] data = new byte[HEADER_BYTES];
        putInt(width, data, 0);
        putInt(height, data, INT_BYTES);
        data[2 * INT_BYTES] = DEPTH;
        data[2 * INT_BYTES + 1] = (byte) colorType;
        writeChunk(output, PngChunks.IHDR, data, 0, HEADER_BYTES);
    }

    /**
     * Writes the image data chunks: the rows, filtered and compressed.
     *
     * @param image The image.
     * @param alpha {@code true} to write the alpha channel.
     * @param output The stream.
     * @throws IOException If writing fails.
     */
    private static void writeData(PixelBuffer image, boolean alpha, OutputStream output) throws IOException
    {
        final byte[] row = new byte[1 + image.getWidth() * (alpha ? RGBA_BYTES : RGB_BYTES)];
        try (DeflaterOutputStream compressed = new DeflaterOutputStream(new PngIdatStream(output)))
        {
            for (int y = 0; y < image.getHeight(); y++)
            {
                fillRow(image, y, alpha, row);
                compressed.write(row);
            }
        }
    }
}
