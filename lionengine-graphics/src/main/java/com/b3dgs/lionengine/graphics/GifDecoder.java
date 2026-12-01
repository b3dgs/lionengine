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
import java.io.InputStream;

/**
 * Built-in pure-Java GIF decoder: the first image of a GIF file, with its palette and its transparency, the same pixels
 * on every platform (ADR-0026, ADR-0054, ADR-0120, REQ-SPRITE-009).
 *
 * <p>
 * Accepted: GIF87a and GIF89a, a global or a local color table (the local one wins), LZW data with any minimum code
 * size from 2 to 8 (the range of the specification), interlaced or not, the transparent color of the graphic control
 * extension that precedes the first image, and any other extension (skipped). The image has the size of the logical
 * screen; the first image is placed at its position in it, clipped to it, and the pixels it does not cover are
 * transparent, as browsers show them (the background color is ignored). Pixels: straight-alpha {@code 0xAARRGGBB},
 * opaque palette colors and transparent black {@code 0x00000000} for the transparent color. For an animated GIF, only
 * the first image is decoded; the rest of the file is not read.
 * </p>
 *
 * <p>
 * Rejected with an {@link ImageDecodingException}: a stream that is not a GIF image, a truncated one, a file without
 * image, an image without color table, an index outside the color table, invalid LZW data or a minimum code size
 * outside {@code [2, 8]}, a block of unknown type, a logical screen or an image of zero size, and a logical screen or a
 * first image above the size limits of ADR-0054: more pixels than the limit of the decoder,
 * {@link PngDecoder#DEFAULT_MAX_PIXELS} by default (a GIF dimension never exceeds 65,535, below
 * {@link PngDecoder#MAX_DIMENSION}). The limits are checked from the descriptors, before the pixels are allocated.
 * </p>
 *
 * <p>
 * The {@link ImageCache} registers it for {@code gif} by default, as {@link PngDecoder} for {@code png}: the platform
 * decoders differ on GIF (the Android decoder of API 21 and 22 ignores its transparency). The decoder reads the stream
 * through a small buffer, up to the end of the first image (a few bytes more may be read), and does not close it. It
 * keeps no state: one instance may decode on several threads at once (ADR-0019).
 * </p>
 *
 * @since 11.0.0
 */
public final class GifDecoder implements ImageDecoder
{
    /** Error message of a {@code null} stream. */
    private static final String ERROR_INPUT = "Input must not be null";
    /** Error message of an invalid pixel limit. */
    private static final String ERROR_LIMIT = "Pixel limit not positive: ";
    /** Error message of a stream that is not a GIF image. */
    private static final String ERROR_SIGNATURE = "Not a GIF image";
    /** Error message of a file without image. */
    private static final String ERROR_NO_IMAGE = "GIF file without image";
    /** Error message of a block of unknown type. */
    private static final String ERROR_BLOCK = "GIF block unknown: ";
    /** Error message of an image without color table. */
    private static final String ERROR_NO_TABLE = "GIF image without color table";
    /** Error message of an index outside the color table. */
    private static final String ERROR_INDEX = "GIF index outside the color table: ";
    /** Error message of an invalid minimum code size. */
    private static final String ERROR_CODE_SIZE = "GIF minimum code size invalid: ";
    /** Error message of a size of zero or above the limits. */
    private static final String ERROR_SIZE = "GIF size invalid or too large, width and height: ";
    /** Separator of the width and the height in a message. */
    private static final String TIMES = " x ";
    /** Signature of the format, the version excluded. */
    private static final String SIGNATURE = "GIF";
    /** Versions accepted. */
    private static final String[] VERSIONS =
    {
        "87a", "89a"
    };
    /** Length of the signature and of the version. */
    private static final int PART = 3;
    /** Introducer of an extension. */
    private static final int EXTENSION = 0x21;
    /** Introducer of an image descriptor. */
    private static final int IMAGE = 0x2C;
    /** Trailer of the file. */
    private static final int TRAILER = 0x3B;
    /** Label of the graphic control extension. */
    private static final int GRAPHIC_CONTROL = 0xF9;
    /** Size of the graphic control extension data. */
    private static final int GRAPHIC_CONTROL_SIZE = 4;
    /** Flag of a color table, in the packed fields. */
    private static final int TABLE_FLAG = 0x80;
    /** Mask of the color table size, in the packed fields. */
    private static final int TABLE_SIZE = 0x07;
    /** Flag of an interlaced image, in the packed fields of the image descriptor. */
    private static final int INTERLACED = 0x40;
    /** Flag of a transparent color, in the graphic control extension. */
    private static final int TRANSPARENT_FLAG = 0x01;
    /** No transparent color. */
    private static final int NO_TRANSPARENT = -1;
    /** Smallest minimum code size. */
    private static final int MIN_MIN_CODE_SIZE = 2;
    /** Largest minimum code size. */
    private static final int MAX_MIN_CODE_SIZE = 8;
    /** Opaque alpha. */
    private static final int OPAQUE = 0xFF00_0000;
    /** Shift of the red channel. */
    private static final int RED = 16;
    /** Shift of the green channel. */
    private static final int GREEN = 8;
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
     * Reads and checks the signature and the version.
     *
     * @param reader The reader, at the first byte.
     * @throws IOException If reading fails.
     * @throws ImageDecodingException If the stream is not a GIF image.
     */
    private static void readSignature(GifReader reader) throws IOException
    {
        final StringBuilder header = new StringBuilder(PART * 2);
        for (int i = 0; i < PART * 2; i++)
        {
            header.append((char) reader.readByte());
        }
        final String text = header.toString();
        final String version = text.substring(PART);
        if (!text.startsWith(SIGNATURE) || !(VERSIONS[0].equals(version) || VERSIONS[1].equals(version)))
        {
            throw new ImageDecodingException(ERROR_SIGNATURE);
        }
    }

    /**
     * Reads a color table.
     *
     * @param reader The reader, at the first entry.
     * @param packed The packed fields giving the size of the table.
     * @return The colors, packed {@code 0xAARRGGBB}, opaque.
     * @throws IOException If reading fails.
     * @throws ImageDecodingException If the stream ends.
     */
    private static int[] readTable(GifReader reader, int packed) throws IOException
    {
        final int[] table = new int[2 << (packed & TABLE_SIZE)];
        for (int i = 0; i < table.length; i++)
        {
            final int red = reader.readByte();
            final int green = reader.readByte();
            table[i] = OPAQUE | red << RED | green << GREEN | reader.readByte();
        }
        return table;
    }

    /**
     * Reads the extensions and returns at the first image descriptor.
     *
     * @param reader The reader, after the logical screen and its color table.
     * @return The transparent index of the graphic control extension before the image, {@link #NO_TRANSPARENT} if
     *         none.
     * @throws IOException If reading fails.
     * @throws ImageDecodingException If the file ends without image or has a block of unknown type.
     */
    private static int readToImage(GifReader reader) throws IOException
    {
        int transparent = NO_TRANSPARENT;
        int block = reader.readByte();
        while (block != IMAGE)
        {
            if (block == TRAILER)
            {
                throw new ImageDecodingException(ERROR_NO_IMAGE);
            }
            if (block != EXTENSION)
            {
                throw new ImageDecodingException(ERROR_BLOCK + block);
            }
            if (reader.readByte() == GRAPHIC_CONTROL)
            {
                transparent = readGraphicControl(reader);
            }
            else
            {
                reader.skipSubBlocks();
            }
            block = reader.readByte();
        }
        return transparent;
    }

    /**
     * Reads a graphic control extension.
     *
     * @param reader The reader, after the label of the extension.
     * @return The transparent index, {@link #NO_TRANSPARENT} if none.
     * @throws IOException If reading fails.
     * @throws ImageDecodingException If the stream ends.
     */
    private static int readGraphicControl(GifReader reader) throws IOException
    {
        int transparent = NO_TRANSPARENT;
        final int size = reader.readByte();
        if (size == GRAPHIC_CONTROL_SIZE)
        {
            final int packed = reader.readByte();
            // Delay time: ignored.
            reader.readShort();
            final int index = reader.readByte();
            if ((packed & TRANSPARENT_FLAG) != 0)
            {
                transparent = index;
            }
        }
        else
        {
            // Not the size of the specification: skipped, without transparency.
            for (int i = 0; i < size; i++)
            {
                reader.readByte();
            }
        }
        reader.skipSubBlocks();
        return transparent;
    }

    /**
     * Returns the row of each line of the data.
     *
     * @param height The height of the image.
     * @param interlaced {@code true} if the lines are interlaced.
     * @return The row of the image of each line, in the order of the data.
     */
    private static int[] rows(int height, boolean interlaced)
    {
        final int[] rows = new int[height];
        if (interlaced)
        {
            int line = 0;
            for (final int[] pass : PASSES)
            {
                for (int y = pass[0]; y < height; y += pass[1])
                {
                    rows[line] = y;
                    line++;
                }
            }
        }
        else
        {
            for (int y = 0; y < height; y++)
            {
                rows[y] = y;
            }
        }
        return rows;
    }

    /** Largest pixel count of a decoded image. */
    private final int maxPixels;

    /**
     * Creates the decoder with the default pixel limit, {@link PngDecoder#DEFAULT_MAX_PIXELS}.
     */
    public GifDecoder()
    {
        this(PngDecoder.DEFAULT_MAX_PIXELS);
    }

    /**
     * Creates the decoder with a pixel limit (ADR-0054).
     *
     * @param maxPixels The largest pixel count (width times height) of a decoded image and of its first image
     *            (positive); a game that loads untrusted images, or that targets devices with little memory, sets it
     *            below {@link PngDecoder#DEFAULT_MAX_PIXELS}.
     * @throws IllegalArgumentException If {@code maxPixels} is not positive.
     */
    public GifDecoder(int maxPixels)
    {
        super();

        if (maxPixels <= 0)
        {
            throw new IllegalArgumentException(ERROR_LIMIT + maxPixels);
        }
        this.maxPixels = maxPixels;
    }

    @Override
    public PixelBuffer decode(InputStream input) throws IOException
    {
        if (input == null)
        {
            throw new IllegalArgumentException(ERROR_INPUT);
        }
        final GifReader reader = new GifReader(input);
        readSignature(reader);
        final int width = reader.readShort();
        final int height = reader.readShort();
        final int packed = reader.readByte();
        // Background color and pixel aspect ratio: ignored.
        reader.readShort();
        checkSize(width, height);
        final int[] global = (packed & TABLE_FLAG) == 0 ? null : readTable(reader, packed);
        final int transparent = readToImage(reader);
        final PixelBuffer pixels = new PixelBuffer(width, height);
        readImage(reader, global, transparent, pixels);
        return pixels;
    }

    /**
     * Checks a size against the limits, before its pixels exist.
     *
     * @param width The width in pixels.
     * @param height The height in pixels.
     * @throws ImageDecodingException If the width or the height is zero, or the pixel count is above the limit.
     */
    private void checkSize(int width, int height)
    {
        if (width == 0 || height == 0 || (long) width * height > maxPixels)
        {
            throw new ImageDecodingException(ERROR_SIZE + width + TIMES + height);
        }
    }

    /**
     * Reads the first image and draws it into the logical screen.
     *
     * @param reader The reader, after the introducer of the image descriptor.
     * @param global The global color table, {@code null} if none.
     * @param transparent The transparent index, {@link #NO_TRANSPARENT} if none.
     * @param pixels The logical screen, transparent.
     * @throws IOException If reading fails.
     * @throws ImageDecodingException If the image is invalid.
     */
    private void readImage(GifReader reader, int[] global, int transparent, PixelBuffer pixels) throws IOException
    {
        final Frame frame = new Frame(reader);
        final int packed = reader.readByte();
        checkSize(frame.width, frame.height);
        final int[] table = (packed & TABLE_FLAG) == 0 ? global : readTable(reader, packed);
        if (table == null)
        {
            throw new ImageDecodingException(ERROR_NO_TABLE);
        }
        final int minCodeSize = reader.readByte();
        if (minCodeSize < MIN_MIN_CODE_SIZE || minCodeSize > MAX_MIN_CODE_SIZE)
        {
            throw new ImageDecodingException(ERROR_CODE_SIZE + minCodeSize);
        }
        final byte[] indexes = new byte[frame.width * frame.height];
        new GifLzw(reader, minCodeSize).decode(indexes);
        frame.draw(indexes, rows(frame.height, (packed & INTERLACED) != 0), table, transparent, pixels);
    }

    /**
     * Position and size of the first image, read from its descriptor.
     */
    private static final class Frame
    {
        /** Column of its left edge in the logical screen. */
        private final int left;
        /** Row of its top edge in the logical screen. */
        private final int top;
        /** Width in pixels. */
        private final int width;
        /** Height in pixels. */
        private final int height;

        /**
         * Reads the position and the size of the image.
         *
         * @param reader The reader, after the introducer of the image descriptor.
         * @throws IOException If reading fails.
         * @throws ImageDecodingException If the stream ends.
         */
        Frame(GifReader reader) throws IOException
        {
            super();

            left = reader.readShort();
            top = reader.readShort();
            width = reader.readShort();
            height = reader.readShort();
        }

        /**
         * Draws the image into the logical screen, clipped to it.
         *
         * @param indexes The indexes of the image, in the order of the data.
         * @param rows The row of the image of each line of the data.
         * @param table The color table.
         * @param transparent The transparent index, {@link #NO_TRANSPARENT} if none.
         * @param pixels The logical screen.
         * @throws ImageDecodingException If an index is outside the color table.
         */
        void draw(byte[] indexes, int[] rows, int[] table, int transparent, PixelBuffer pixels)
        {
            final int[] argb = pixels.array();
            final int screenWidth = pixels.getWidth();
            for (int line = 0; line < height; line++)
            {
                final int y = top + rows[line];
                final boolean visible = y < pixels.getHeight();
                final int start = line * width;
                for (int x = 0; x < width; x++)
                {
                    final int index = indexes[start + x] & 0xFF;
                    if (index >= table.length)
                    {
                        throw new ImageDecodingException(ERROR_INDEX + index);
                    }
                    final int column = left + x;
                    if (visible && column < screenWidth && index != transparent)
                    {
                        argb[y * screenWidth + column] = table[index];
                    }
                }
            }
        }
    }
}
