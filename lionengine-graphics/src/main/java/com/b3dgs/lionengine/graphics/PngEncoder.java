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
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;

/**
 * Built-in pure-Java PNG encoder, the counterpart of {@link PngDecoder}, identical on every platform and in headless
 * tests (ADR-0199, REQ-FE-004).
 *
 * <p>
 * Output: a truecolor image, 8 bits per channel, without interlacing. The color type is RGB (2) when every pixel is
 * opaque, which a frame capture always is, and RGBA (6) with straight alpha otherwise. The chunks are {@code IHDR},
 * {@code IDAT} (one or more) and {@code IEND}; the image data is the zlib stream of {@link Deflater} at its default
 * level, every row with the filter type {@code None}; each chunk carries the {@link CRC32} of its type and data. A
 * {@link PngDecoder} reads back the pixels exactly.
 * </p>
 *
 * <p>
 * Limits (ADR-0054): an image whose width or height is above {@link PngDecoder#MAX_DIMENSION}, or whose pixel count is
 * above the pixel limit of the encoder, {@link PngDecoder#DEFAULT_MAX_PIXELS} by default, is refused with an
 * {@link IllegalArgumentException} before anything is written, so the engine can read back every file it writes.
 * </p>
 *
 * <p>
 * The encoder writes to the stream it is given and neither flushes nor closes it: the caller opened it and closes it,
 * as for the decoders (ADR-0026). It holds one row besides the compressor and keeps no state: one instance may encode
 * on several threads at once (ADR-0019). It uses {@code Deflater}, {@code DeflaterOutputStream} and {@code CRC32} from
 * {@code java.util.zip}, available on Android.
 * </p>
 *
 * @since 11.0.0
 */
public final class PngEncoder
{
    /** Color type of an RGB image. */
    private static final int COLOR_RGB = 2;
    /** Color type of an RGBA image. */
    private static final int COLOR_RGBA = 6;
    /** Bit depth of every sample. */
    private static final int DEPTH = 8;
    /** Size of the IHDR data in bytes. */
    private static final int HEADER_BYTES = 13;
    /** Largest data of one IDAT chunk, in bytes. */
    static final int CHUNK_BYTES = 32768;
    /** Bytes of an RGB pixel. */
    private static final int RGB_BYTES = 3;
    /** Bytes of an RGBA pixel. */
    private static final int RGBA_BYTES = 4;
    /** Number of bytes of an integer. */
    private static final int INT_BYTES = 4;
    /** Mask of a byte. */
    private static final int BYTE_MASK = 0xFF;
    /** Alpha of an opaque pixel, in the top byte. */
    private static final int OPAQUE = 0xFF;
    /** Shift of the alpha channel. */
    private static final int ALPHA_SHIFT = 24;
    /** Shift of the red channel. */
    private static final int RED_SHIFT = 16;
    /** Shift of the green channel. */
    private static final int GREEN_SHIFT = 8;
    /** Filter type None. */
    private static final int FILTER_NONE = 0;
    /** The eight bytes of the PNG signature. */
    private static final byte[] SIGNATURE =
    {
        (byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'
    };
    /** Type of the header chunk. */
    private static final byte[] IHDR =
    {
        'I', 'H', 'D', 'R'
    };
    /** Type of the image data chunk. */
    static final byte[] IDAT =
    {
        'I', 'D', 'A', 'T'
    };
    /** Type of the end chunk. */
    private static final byte[] IEND =
    {
        'I', 'E', 'N', 'D'
    };
    /** Error message of a {@code null} argument. */
    private static final String ERROR_NULL = "Argument must not be null";
    /** Error message of an invalid pixel limit. */
    private static final String ERROR_LIMIT = "Pixel limit not positive: ";
    /** Error message of an image above the limits. */
    private static final String ERROR_SIZE = "Image above the PNG size limits: ";

    /**
     * Tells whether every pixel is opaque.
     *
     * @param argb The pixels, packed {@code 0xAARRGGBB}.
     * @return {@code true} if every alpha is {@code 255}.
     */
    private static boolean isOpaque(int[] argb)
    {
        for (int i = 0; i < argb.length; i++)
        {
            if (argb[i] >>> ALPHA_SHIFT != OPAQUE)
            {
                return false;
            }
        }
        return true;
    }

    /**
     * Writes one chunk: length, type, data and CRC.
     *
     * @param output The output.
     * @param type The four bytes of the type.
     * @param data The buffer that holds the data.
     * @param length The number of bytes of data.
     * @throws IOException If writing fails.
     */
    static void writeChunk(OutputStream output, byte[] type, byte[] data, int length) throws IOException
    {
        final CRC32 crc = new CRC32();
        crc.update(type, 0, type.length);
        crc.update(data, 0, length);
        writeInt(output, length);
        output.write(type, 0, type.length);
        output.write(data, 0, length);
        writeInt(output, (int) crc.getValue());
    }

    /**
     * Writes a big-endian integer.
     *
     * @param output The output.
     * @param value The integer.
     * @throws IOException If writing fails.
     */
    private static void writeInt(OutputStream output, int value) throws IOException
    {
        output.write(value >>> ALPHA_SHIFT);
        output.write(value >>> RED_SHIFT & BYTE_MASK);
        output.write(value >>> GREEN_SHIFT & BYTE_MASK);
        output.write(value & BYTE_MASK);
    }

    /**
     * Fills a row of samples, filter byte included.
     *
     * @param argb The pixels.
     * @param offset The index of the first pixel of the row.
     * @param width The number of pixels of the row.
     * @param alpha {@code true} to write the alpha channel.
     * @param row The row, filter byte first.
     */
    private static void fillRow(int[] argb, int offset, int width, boolean alpha, byte[] row)
    {
        row[0] = FILTER_NONE;
        int index = 1;
        for (int x = 0; x < width; x++)
        {
            final int pixel = argb[offset + x];
            row[index] = (byte) (pixel >>> RED_SHIFT);
            row[index + 1] = (byte) (pixel >>> GREEN_SHIFT);
            row[index + 2] = (byte) pixel;
            index += RGB_BYTES;
            if (alpha)
            {
                row[index] = (byte) (pixel >>> ALPHA_SHIFT);
                index++;
            }
        }
    }

    /**
     * Writes the header chunk.
     *
     * @param output The output.
     * @param width The width.
     * @param height The height.
     * @param colorType The color type.
     * @throws IOException If writing fails.
     */
    private static void writeHeader(OutputStream output, int width, int height, int colorType) throws IOException
    {
        final byte[] data = new byte[HEADER_BYTES];
        putInt(data, 0, width);
        putInt(data, INT_BYTES, height);
        data[2 * INT_BYTES] = DEPTH;
        data[2 * INT_BYTES + 1] = (byte) colorType;
        writeChunk(output, IHDR, data, HEADER_BYTES);
    }

    /**
     * Stores a big-endian integer.
     *
     * @param data The array.
     * @param offset The index of the first byte.
     * @param value The integer.
     */
    private static void putInt(byte[] data, int offset, int value)
    {
        data[offset] = (byte) (value >>> ALPHA_SHIFT);
        data[offset + 1] = (byte) (value >>> RED_SHIFT);
        data[offset + 2] = (byte) (value >>> GREEN_SHIFT);
        data[offset + RGB_BYTES] = (byte) value;
    }

    /**
     * Writes the compressed rows as IDAT chunks.
     *
     * @param output The output.
     * @param pixels The pixels.
     * @param alpha {@code true} to write the alpha channel.
     * @throws IOException If writing fails.
     */
    private static void writeData(OutputStream output, PixelBuffer pixels, boolean alpha) throws IOException
    {
        final int width = pixels.getWidth();
        final int[] argb = pixels.array();
        final byte[] row = new byte[1 + width * (alpha ? RGBA_BYTES : RGB_BYTES)];
        final Deflater deflater = new Deflater();
        try (PngIdatOutput chunks = new PngIdatOutput(output);
             DeflaterOutputStream compressed = new DeflaterOutputStream(chunks, deflater))
        {
            for (int y = 0; y < pixels.getHeight(); y++)
            {
                fillRow(argb, y * width, width, alpha, row);
                compressed.write(row, 0, row.length);
            }
            compressed.finish();
            chunks.flushChunk();
        }
        finally
        {
            deflater.end();
        }
    }

    /** Largest pixel count of an encoded image. */
    private final int maxPixels;

    /**
     * Creates the encoder with the default pixel limit, {@link PngDecoder#DEFAULT_MAX_PIXELS}.
     */
    public PngEncoder()
    {
        this(PngDecoder.DEFAULT_MAX_PIXELS);
    }

    /**
     * Creates the encoder with a pixel limit (ADR-0054).
     *
     * @param maxPixels The largest pixel count (width times height) of an encoded image (positive).
     * @throws IllegalArgumentException If {@code maxPixels} is not positive.
     */
    public PngEncoder(int maxPixels)
    {
        super();

        if (maxPixels <= 0)
        {
            throw new IllegalArgumentException(ERROR_LIMIT + maxPixels);
        }
        this.maxPixels = maxPixels;
    }

    /**
     * Writes an image as a PNG stream: RGB when every pixel is opaque, RGBA with straight alpha otherwise.
     *
     * @param pixels The image to write (never {@code null}).
     * @param output The stream to write to (never {@code null}); neither flushed nor closed.
     * @throws IllegalArgumentException If an argument is {@code null}, or the image is wider or higher than
     *             {@link PngDecoder#MAX_DIMENSION}, or has more pixels than the pixel limit of the encoder.
     * @throws IOException If writing fails.
     */
    public void encode(PixelBuffer pixels, OutputStream output) throws IOException
    {
        if (pixels == null || output == null)
        {
            throw new IllegalArgumentException(ERROR_NULL);
        }
        final int width = pixels.getWidth();
        final int height = pixels.getHeight();
        if (width > PngDecoder.MAX_DIMENSION || height > PngDecoder.MAX_DIMENSION
            || (long) width * height > maxPixels)
        {
            throw new IllegalArgumentException(ERROR_SIZE + width + " x " + height);
        }
        final boolean alpha = !isOpaque(pixels.array());
        output.write(SIGNATURE, 0, SIGNATURE.length);
        writeHeader(output, width, height, alpha ? COLOR_RGBA : COLOR_RGB);
        writeData(output, pixels, alpha);
        writeChunk(output, IEND, new byte[0], 0);
    }
}
