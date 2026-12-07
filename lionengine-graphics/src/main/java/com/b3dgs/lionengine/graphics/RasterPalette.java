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

import java.util.Arrays;

import com.b3dgs.lionengine.DefinitionException;

/**
 * Raster palette: the few colors of an image, the source colors, and the sets of colors that replace them line by line
 * of the logical frame, such as the steps of a vertical gradient or the colors of an object under water (ADR-0245,
 * REQ-RASTER-003).
 *
 * <p>
 * A palette holds {@code K} source colors, all different, and {@code N} replacement rows of {@code K} colors each.
 * Colors are {@code 0xRRGGBB}. Row {@code 0} is the row of the source colors, as they appear in the art; rows
 * {@code 1} to {@code N} are their replacements: a {@link LineProgram} says which row each line of the frame uses, and
 * a {@link LinePalette} holds the colors of each line. A palette is read from an image ({@link #of(PixelBuffer)},
 * {@link RasterPaletteLoader}): its width is {@code K}, at most {@value #MAX_COLORS}; its first row holds the source
 * colors and each next row one replacement row, so its height is {@code N + 1}, at least {@code 2}; every pixel is
 * opaque.
 * </p>
 *
 * <p>
 * The <em>slot</em> of a pixel ({@link #getSlot(int)}, {@link #index(PixelBuffer)}) names its source color in one
 * byte: {@code 0} for a fully transparent pixel and for a color that is not a source color, {@code s + 1} for a pixel
 * whose red, green and blue are those of the source color {@code s}, whatever its alpha. The slots of an image depend
 * on the source colors only: {@link #getSourceKey()} names them, for the cache of the baked slots.
 * </p>
 *
 * <p>
 * Immutable and thread-safe; equal by value. Reading a color or a slot allocates nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class RasterPalette
{
    /** Largest number of source colors of a palette: the slots {@code 1} to {@code 255} of a byte. */
    public static final int MAX_COLORS = 255;

    /** Mask of the red, green and blue of a color. */
    private static final int RGB = 0xFFFFFF;
    /** Shift of the alpha of a pixel. */
    private static final int ALPHA_SHIFT = 24;
    /** Alpha of an opaque pixel. */
    private static final int OPAQUE = 0xFF;
    /** Mask reading a byte as an unsigned value. */
    private static final int BYTE = 0xFF;
    /** Name of the pixels argument, for the messages. */
    private static final String NAME_PIXELS = "Pixels";
    /** Slots of the table of the source colors: a power of two above twice the largest number of colors. */
    private static final int TABLE_SIZE = 512;
    /** Mask of an index of the table. */
    private static final int TABLE_MASK = TABLE_SIZE - 1;
    /** Value of a free slot of the table: no color has bits above the red. */
    private static final int FREE = -1;
    /** Multiplier spreading the colors over the table (the golden ratio in 32 bits). */
    private static final int SPREAD = 0x9E3779B9;
    /** Shift keeping the high bits of a spread color as an index of the table. */
    private static final int SPREAD_SHIFT = 23;
    /** Digits of a color in the source key. */
    private static final int DIGITS = 6;
    /** Hexadecimal radix. */
    private static final int HEX = 16;
    /** Bits of a hexadecimal digit. */
    private static final int DIGIT_BITS = 4;
    /** Start of the source key. */
    private static final String KEY_OPEN = "raster(";
    /** Error message of an image too wide. */
    private static final String ERROR_WIDTH = "More than " + MAX_COLORS + " source colors";
    /** Error message of an image without replacement row. */
    private static final String ERROR_HEIGHT = "No replacement row under the row of the source colors";
    /** Error message of a pixel that is not opaque. */
    private static final String ERROR_OPAQUE = "Color not opaque";
    /** Error message of a source color given twice, before the column of the first one. */
    private static final String ERROR_TWICE = "Source color already given in column ";

    /**
     * Creates a palette from the pixels of a palette image: its width is the number of source colors, its first row
     * the source colors as they appear in the art, each next row one replacement row.
     *
     * @param pixels The pixels of the image, read and not kept (never {@code null}).
     * @return The palette.
     * @throws IllegalArgumentException If {@code pixels} is {@code null}, wider than {@value #MAX_COLORS} pixels or
     *             lower than two rows, or if a pixel is not opaque or a source color is given twice; the message ends
     *             with the row and the column of the mistake, both from {@code 1}.
     */
    public static RasterPalette of(PixelBuffer pixels)
    {
        ImageCache.checkNotNull(pixels, NAME_PIXELS);
        return read(pixels, null);
    }

    /**
     * Creates a palette from the pixels of a palette image, for a loader.
     *
     * @param pixels The pixels of the image.
     * @param source The name of the file the mistakes are reported with, {@code null} to report them as refused
     *            arguments.
     * @return The palette.
     * @throws DefinitionException If the image is not a palette and {@code source} is given: its line is the row and
     *             its column the column of the mistake, both from {@code 1}.
     * @throws IllegalArgumentException If the image is not a palette and {@code source} is {@code null}.
     */
    static RasterPalette read(PixelBuffer pixels, String source)
    {
        final int width = pixels.getWidth();
        if (width > MAX_COLORS)
        {
            throw refusal(ERROR_WIDTH, source, 0, MAX_COLORS);
        }
        final int height = pixels.getHeight();
        if (height < 2)
        {
            throw refusal(ERROR_HEIGHT, source, 1, 0);
        }
        final int[] argb = pixels.array();
        final int[] colors = new int[width * height];
        for (int i = 0; i < colors.length; i++)
        {
            if (argb[i] >>> ALPHA_SHIFT != OPAQUE)
            {
                throw refusal(ERROR_OPAQUE, source, i / width, i % width);
            }
            colors[i] = argb[i] & RGB;
        }
        final int[] table = new int[TABLE_SIZE];
        final byte[] slots = new byte[TABLE_SIZE];
        Arrays.fill(table, FREE);
        for (int color = 0; color < width; color++)
        {
            final int index = find(table, colors[color]);
            if (table[index] != FREE)
            {
                throw refusal(ERROR_TWICE + (slots[index] & BYTE), source, 0, color);
            }
            table[index] = colors[color];
            slots[index] = (byte) (color + 1);
        }
        return new RasterPalette(width, colors, table, slots);
    }

    /**
     * Creates the exception of an image that is not a palette.
     *
     * @param message The mistake.
     * @param source The name of the file, {@code null} for a refused argument.
     * @param row The row of the mistake, from {@code 0}.
     * @param column The column of the mistake, from {@code 0}.
     * @return The exception to throw.
     */
    private static RuntimeException refusal(String message, String source, int row, int column)
    {
        final RuntimeException exception;
        if (source == null)
        {
            exception = new IllegalArgumentException(message + ": row " + (row + 1) + ", column " + (column + 1));
        }
        else
        {
            exception = new DefinitionException(message, source, row + 1, column + 1, null);
        }
        return exception;
    }

    /**
     * Finds the place of a color in a table of source colors.
     *
     * @param table The table, {@link #FREE} in its free slots.
     * @param rgb The color, {@code 0xRRGGBB}.
     * @return The index of the color, or of the free slot where it would be put.
     */
    private static int find(int[] table, int rgb)
    {
        int index = rgb * SPREAD >>> SPREAD_SHIFT;
        while (table[index] != FREE && table[index] != rgb)
        {
            index = index + 1 & TABLE_MASK;
        }
        return index;
    }

    /** Number of source colors. */
    private final int colorCount;
    /** Number of replacement rows. */
    private final int rowCount;
    /** Colors, {@code 0xRRGGBB}, row by row: the source colors, then each replacement row. */
    private final int[] colors;
    /** Source colors by their place in the table, {@link #FREE} in the free slots. */
    private final int[] table;
    /** Slot of the source color at each place of the table. */
    private final byte[] slots;
    /** Text naming the source colors. */
    private final String sourceKey;

    /**
     * Creates a palette from checked values.
     *
     * @param colorCount The number of source colors.
     * @param colors The colors, row by row, owned by the palette.
     * @param table The table of the source colors.
     * @param slots The slot of each place of the table.
     */
    private RasterPalette(int colorCount, int[] colors, int[] table, byte[] slots)
    {
        super();

        this.colorCount = colorCount;
        rowCount = colors.length / colorCount - 1;
        this.colors = colors;
        this.table = table;
        this.slots = slots;
        final StringBuilder text = new StringBuilder(KEY_OPEN);
        for (int color = 0; color < colorCount; color++)
        {
            if (color > 0)
            {
                text.append(',');
            }
            for (int digit = DIGITS - 1; digit >= 0; digit--)
            {
                final int value = colors[color] >>> digit * DIGIT_BITS & HEX - 1;
                text.append(Character.toUpperCase(Character.forDigit(value, HEX)));
            }
        }
        sourceKey = text.append(')').toString();
    }

    /**
     * Returns the number of source colors, {@code K}: also the number of colors of each row.
     *
     * @return The number of source colors, in {@code [1, 255]}.
     */
    public int getColorCount()
    {
        return colorCount;
    }

    /**
     * Returns the number of replacement rows, {@code N}: the rows a {@link LineProgram} names {@code 1} to {@code N}.
     *
     * @return The number of replacement rows, at least {@code 1}.
     */
    public int getRowCount()
    {
        return rowCount;
    }

    /**
     * Returns a source color.
     *
     * @param color The source color, in {@code [0, getColorCount())}.
     * @return The color as it appears in the art, {@code 0xRRGGBB}.
     * @throws IndexOutOfBoundsException If {@code color} is outside {@code [0, getColorCount())}.
     */
    public int getSource(int color)
    {
        return getColor(0, color);
    }

    /**
     * Returns the color of a row.
     *
     * @param row The row, in {@code [0, getRowCount()]}: {@code 0} for the source colors, {@code 1} to
     *            {@code getRowCount()} for a replacement row.
     * @param color The source color replaced, in {@code [0, getColorCount())}.
     * @return The color, {@code 0xRRGGBB}.
     * @throws IndexOutOfBoundsException If {@code row} or {@code color} is outside its range.
     */
    public int getColor(int row, int color)
    {
        if (row < 0 || row > rowCount || color < 0 || color >= colorCount)
        {
            throw new IndexOutOfBoundsException("Color " + color + " of row " + row + " outside " + this);
        }
        return colors[row * colorCount + color];
    }

    /**
     * Returns the slot of a pixel: the source color it is drawn with.
     *
     * @param argb The pixel, {@code 0xAARRGGBB} with straight alpha.
     * @return {@code 0} for a fully transparent pixel or a color that is not a source color, {@code s + 1} for a pixel
     *         whose red, green and blue are those of the source color {@code s}, whatever its alpha.
     */
    public int getSlot(int argb)
    {
        int slot = 0;
        if (argb >>> ALPHA_SHIFT != 0)
        {
            final int rgb = argb & RGB;
            final int index = find(table, rgb);
            if (table[index] == rgb)
            {
                slot = slots[index] & BYTE;
            }
        }
        return slot;
    }

    /**
     * Computes the slots of the pixels of an image, one byte per pixel: what a render backend keeps as the index map
     * of the image, a quarter of its pixels in memory.
     *
     * @param pixels The pixels of the image, read and not kept (never {@code null}).
     * @return A new array of {@code width * height} slots, row by row from the top-left corner, each as
     *         {@link #getSlot(int)} gives it, read as an unsigned byte.
     * @throws IllegalArgumentException If {@code pixels} is {@code null}.
     */
    public byte[] index(PixelBuffer pixels)
    {
        ImageCache.checkNotNull(pixels, NAME_PIXELS);
        final int[] argb = pixels.array();
        final byte[] result = new byte[argb.length];
        int previous = 0;
        byte slot = 0;
        for (int i = 0; i < argb.length; i++)
        {
            final int pixel = argb[i];
            if (pixel != previous)
            {
                previous = pixel;
                slot = (byte) getSlot(pixel);
            }
            result[i] = slot;
        }
        return result;
    }

    /**
     * Returns the text naming the source colors, in their order: {@code raster(RRGGBB,RRGGBB,...)}, upper case. Two
     * palettes with the same text give the same slots to every image, so the baked slots of an image are cached under
     * its own key followed by this text.
     *
     * @return The text (never {@code null}).
     */
    public String getSourceKey()
    {
        return sourceKey;
    }

    /**
     * Copies the colors of a row into an array, for the package.
     *
     * @param row The row, in {@code [0, getRowCount()]}.
     * @param target The array receiving {@code getColorCount()} colors.
     * @param offset The index of the first color in the array.
     */
    void copyRow(int row, int[] target, int offset)
    {
        System.arraycopy(colors, row * colorCount, target, offset, colorCount);
    }

    @Override
    public boolean equals(Object object)
    {
        return object instanceof final RasterPalette other
               && colorCount == other.colorCount
               && Arrays.equals(colors, other.colors);
    }

    @Override
    public int hashCode()
    {
        return Arrays.hashCode(colors) + colorCount;
    }

    /**
     * Returns the source key followed by the number of replacement rows, for the messages.
     *
     * @return The text, for example {@code raster(C0C0C0,609040) x 34 rows}.
     */
    @Override
    public String toString()
    {
        return sourceKey + " x " + rowCount + " rows";
    }
}
