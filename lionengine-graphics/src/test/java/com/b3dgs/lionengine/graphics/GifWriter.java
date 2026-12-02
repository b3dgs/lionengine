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

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Writer of GIF images in memory, for the tests of {@link GifDecoder} and of the modules that load GIF images
 * (ADR-0045, ADR-0120).
 *
 * <p>
 * Published in the {@code graphics} test JAR. The LZW data is written without compression: every index is one code of
 * the first code size, and a clear code comes before the table would grow the code size, which every decoder reads.
 * The logical screen has the size of the image unless {@link #setFrame(int, int, int, int)} places the image in it;
 * the indexes are given row by row from the top, and written in the interlaced order when asked.
 * </p>
 *
 * @since 11.0.0
 */
public final class GifWriter
{
    /** Introducer of an extension. */
    private static final int EXTENSION = 0x21;
    /** Introducer of an image descriptor. */
    private static final int IMAGE = 0x2C;
    /** Trailer of the file. */
    private static final int TRAILER = 0x3B;
    /** Label of the graphic control extension. */
    private static final int GRAPHIC_CONTROL = 0xF9;
    /** Largest size of a data sub-block. */
    private static final int SUB_BLOCK = 255;
    /** First row and row step of each pass of an interlaced image. */
    private static final int[][] PASSES =
    {
        {
            0, 8
        },
        {
            4, 8
        },
        {
            2, 4
        },
        {
            1, 2
        }
    };

    /**
     * Returns the size field of a color table of a number of entries.
     *
     * @param entries The number of entries, a power of two from 2 to 256.
     * @return The size field, {@code log2(entries) - 1}.
     */
    private static int sizeField(int entries)
    {
        return Integer.numberOfTrailingZeros(entries) - 1;
    }

    /**
     * Returns a color table padded with black to a power of two of at least 2 entries.
     *
     * @param rgb The colors, packed {@code 0xRRGGBB}.
     * @return The padded table.
     */
    private static int[] padded(int[] rgb)
    {
        int size = 2;
        while (size < rgb.length)
        {
            size *= 2;
        }
        final int[] table = new int[size];
        System.arraycopy(rgb, 0, table, 0, rgb.length);
        return table;
    }

    /** Width of the logical screen. */
    private final int screenWidth;
    /** Height of the logical screen. */
    private final int screenHeight;
    /** Extensions written before the image, each with its label and its data. */
    private final List<byte[]> extensions = new ArrayList<>();
    /** Version: {@code 87a} or {@code 89a}. */
    private String version = "89a";
    /** Global color table, {@code null} if none. */
    private int[] global;
    /** Local color table, {@code null} if none. */
    private int[] local;
    /** Transparent index, {@code -1} if none. */
    private int transparent = -1;
    /** Left edge of the image in the logical screen. */
    private int left;
    /** Top edge of the image in the logical screen. */
    private int top;
    /** Width of the image. */
    private int width;
    /** Height of the image. */
    private int height;
    /** {@code true} to write the rows interlaced. */
    private boolean interlaced;
    /** Indexes of the image, row by row from the top. */
    private int[] indexes = new int[0];
    /** Indexes of a second image, {@code null} if none. */
    private int[] second;
    /** Minimum code size, {@code 0} to derive it from the color table. */
    private int minCodeSize;

    /**
     * Creates the writer of an image of the size of its logical screen.
     *
     * @param width The width.
     * @param height The height.
     */
    public GifWriter(int width, int height)
    {
        super();

        screenWidth = width;
        screenHeight = height;
        this.width = width;
        this.height = height;
    }

    /**
     * Sets the version.
     *
     * @param value {@code 87a} or {@code 89a}, or anything else for an invalid header.
     * @return This writer.
     */
    public GifWriter setVersion(String value)
    {
        version = value;
        return this;
    }

    /**
     * Sets the global color table.
     *
     * @param rgb The colors, packed {@code 0xRRGGBB}, at most 256; padded with black to a power of two.
     * @return This writer.
     */
    public GifWriter setGlobalTable(int... rgb)
    {
        global = padded(rgb);
        return this;
    }

    /**
     * Sets the local color table of the image.
     *
     * @param rgb The colors, packed {@code 0xRRGGBB}, at most 256; padded with black to a power of two.
     * @return This writer.
     */
    public GifWriter setLocalTable(int... rgb)
    {
        local = padded(rgb);
        return this;
    }

    /**
     * Sets the transparent index, written in a graphic control extension before the image.
     *
     * @param index The index.
     * @return This writer.
     */
    public GifWriter setTransparent(int index)
    {
        transparent = index;
        return this;
    }

    /**
     * Places the image in the logical screen.
     *
     * @param x The left edge.
     * @param y The top edge.
     * @param w The width of the image.
     * @param h The height of the image.
     * @return This writer.
     */
    public GifWriter setFrame(int x, int y, int w, int h)
    {
        left = x;
        top = y;
        width = w;
        height = h;
        return this;
    }

    /**
     * Writes the rows interlaced.
     *
     * @param value {@code true} to interlace.
     * @return This writer.
     */
    public GifWriter setInterlaced(boolean value)
    {
        interlaced = value;
        return this;
    }

    /**
     * Sets the indexes of the image.
     *
     * @param values The indexes, row by row from the top.
     * @return This writer.
     */
    public GifWriter setIndexes(int... values)
    {
        indexes = values.clone();
        return this;
    }

    /**
     * Adds a second image after the first one, of the same size and position.
     *
     * @param values The indexes, row by row from the top.
     * @return This writer.
     */
    public GifWriter setSecondImage(int... values)
    {
        second = values.clone();
        return this;
    }

    /**
     * Sets the minimum code size instead of deriving it from the color table.
     *
     * @param value The minimum code size.
     * @return This writer.
     */
    public GifWriter setMinCodeSize(int value)
    {
        minCodeSize = value;
        return this;
    }

    /**
     * Adds an extension before the image, with one data sub-block.
     *
     * @param label The label of the extension.
     * @param data The data of its sub-block.
     * @return This writer.
     */
    public GifWriter addExtension(int label, byte[] data)
    {
        final byte[] extension = new byte[data.length + 1];
        extension[0] = (byte) label;
        System.arraycopy(data, 0, extension, 1, data.length);
        extensions.add(extension);
        return this;
    }

    /**
     * Writes the image.
     *
     * @return The bytes of the GIF file.
     */
    public byte[] write()
    {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.writeBytes(("GIF" + version).getBytes(StandardCharsets.US_ASCII));
        writeShort(out, screenWidth);
        writeShort(out, screenHeight);
        out.write(global == null ? 0 : 0x80 | 0x70 | sizeField(global.length));
        out.write(0);
        out.write(0);
        if (global != null)
        {
            writeTable(out, global);
        }
        for (final byte[] extension : extensions)
        {
            out.write(EXTENSION);
            out.write(extension[0]);
            out.write(extension.length - 1);
            out.write(extension, 1, extension.length - 1);
            out.write(0);
        }
        if (transparent >= 0)
        {
            out.writeBytes(new byte[]
            {
                EXTENSION, (byte) GRAPHIC_CONTROL, 4, 1, 0, 0, (byte) transparent, 0
            });
        }
        writeImage(out, indexes);
        if (second != null)
        {
            writeImage(out, second);
        }
        out.write(TRAILER);
        return out.toByteArray();
    }

    /**
     * Writes an image descriptor, its local table and its data.
     *
     * @param out The output.
     * @param values The indexes, row by row from the top.
     */
    private void writeImage(ByteArrayOutputStream out, int[] values)
    {
        out.write(IMAGE);
        writeShort(out, left);
        writeShort(out, top);
        writeShort(out, width);
        writeShort(out, height);
        int packed = interlaced ? 0x40 : 0;
        if (local != null)
        {
            packed |= 0x80 | sizeField(local.length);
        }
        out.write(packed);
        if (local != null)
        {
            writeTable(out, local);
        }
        final int[] table = local != null ? local : global;
        final int entries = table == null ? 4 : table.length;
        final int codeSize = minCodeSize > 0 ? minCodeSize : Math.max(2, sizeField(entries) + 1);
        out.write(codeSize);
        writeData(out, ordered(values), codeSize);
    }

    /**
     * Returns the indexes in the order of the data: row by row, or by pass when interlaced.
     *
     * @param values The indexes, row by row from the top.
     * @return The indexes in the order of the data.
     */
    private int[] ordered(int[] values)
    {
        if (!interlaced)
        {
            return values;
        }
        final int[] data = new int[values.length];
        int line = 0;
        for (final int[] pass : PASSES)
        {
            for (int y = pass[0]; y < height; y += pass[1])
            {
                System.arraycopy(values, y * width, data, line * width, width);
                line++;
            }
        }
        return data;
    }

    /**
     * Writes LZW data without compression, in sub-blocks, ended by the end code and an empty sub-block.
     *
     * @param out The output.
     * @param values The indexes in the order of the data.
     * @param codeSize The minimum code size.
     */
    private static void writeData(ByteArrayOutputStream out, int[] values, int codeSize)
    {
        final int clear = 1 << codeSize;
        final int size = codeSize + 1;
        // After a clear code, the table grows the code size at the (2^codeSize - 1)th code.
        final int group = clear - 2;
        final ByteArrayOutputStream codes = new ByteArrayOutputStream();
        final int[] bits = new int[2];
        int inGroup = group;
        for (final int value : values)
        {
            if (inGroup == group)
            {
                writeCode(codes, bits, clear, size);
                inGroup = 0;
            }
            writeCode(codes, bits, value, size);
            inGroup++;
        }
        writeCode(codes, bits, clear + 1, size);
        if (bits[1] > 0)
        {
            codes.write(bits[0]);
        }
        final byte[] data = codes.toByteArray();
        for (int offset = 0; offset < data.length; offset += SUB_BLOCK)
        {
            final int length = Math.min(SUB_BLOCK, data.length - offset);
            out.write(length);
            out.write(data, offset, length);
        }
        out.write(0);
    }

    /**
     * Writes one code, least significant bit first.
     *
     * @param codes The output of the bytes.
     * @param bits The pending bits and their count.
     * @param code The code.
     * @param size The code size.
     */
    private static void writeCode(ByteArrayOutputStream codes, int[] bits, int code, int size)
    {
        bits[0] |= code << bits[1];
        bits[1] += size;
        while (bits[1] >= 8)
        {
            codes.write(bits[0] & 0xFF);
            bits[0] >>>= 8;
            bits[1] -= 8;
        }
    }

    /**
     * Writes a color table.
     *
     * @param out The output.
     * @param table The colors, packed {@code 0xRRGGBB}.
     */
    private static void writeTable(ByteArrayOutputStream out, int[] table)
    {
        for (final int rgb : table)
        {
            out.write(rgb >> 16 & 0xFF);
            out.write(rgb >> 8 & 0xFF);
            out.write(rgb & 0xFF);
        }
    }

    /**
     * Writes a little-endian 16-bit value.
     *
     * @param out The output.
     * @param value The value.
     */
    private static void writeShort(ByteArrayOutputStream out, int value)
    {
        out.write(value & 0xFF);
        out.write(value >> 8 & 0xFF);
    }
}
