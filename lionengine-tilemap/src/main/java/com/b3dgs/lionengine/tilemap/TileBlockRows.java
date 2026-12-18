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
package com.b3dgs.lionengine.tilemap;

/**
 * The rows of text of a block, in the encoding of the rows of a tile layer of the level file (ADR-0380, ADR-0424,
 * ADR-0434): the cells of a row separated by one space; a value {@code .} when empty, else the index of its tile
 * followed by the letters of its orientation, {@code d}, {@code h} and {@code v} in that order; own marks {@code .} for
 * none, else their mask in lower-case hexadecimal without prefix, at most 8 digits, the first one not {@code 0}.
 *
 * <p>
 * The level module writes the same encoding for its layers; {@code tilemap} cannot use it ({@code level} depends on
 * {@code tilemap}), so it is written again here.
 * </p>
 */
final class TileBlockRows
{
    /** An empty cell, or a cell without mark. */
    private static final char NONE = '.';
    /** The separator of the cells of a row. */
    private static final char SEPARATOR = ' ';
    /** The letter of the diagonal flip. */
    private static final char DIAGONAL = 'd';
    /** The letter of the horizontal flip. */
    private static final char HORIZONTAL = 'h';
    /** The letter of the vertical flip. */
    private static final char VERTICAL = 'v';
    /** The most digits of a tile index below {@link TileMap#MAX_TILES}. */
    private static final int MAX_DIGITS = Integer.toString(TileMap.MAX_TILES - 1).length();
    /** The most digits of a mask of marks. */
    private static final int MAX_MARK_DIGITS = Integer.SIZE / 4;
    /** The bits of a hexadecimal digit. */
    private static final int DIGIT_BITS = 4;
    /** The decimal base, also the value of the hexadecimal digit {@code a}. */
    private static final int BASE = 10;
    /** Error start: a token that is not a value. */
    private static final String ERROR_CELL = "Invalid cell at tx ";
    /** Error start: a token that is not marks. */
    private static final String ERROR_MARKS = "Invalid marks at tx ";
    /** The separator before the token in an error. */
    private static final String TOKEN = ": ";

    /**
     * Private constructor.
     */
    private TileBlockRows()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns the number of cells of a row: its spaces plus one.
     *
     * @param row The text of the row.
     * @return The number of cells.
     */
    static int count(String row)
    {
        int count = 1;
        for (int i = 0; i < row.length(); i++)
        {
            if (row.charAt(i) == SEPARATOR)
            {
                count++;
            }
        }
        return count;
    }

    /**
     * Decodes a row of values.
     *
     * @param row The text of the row, of {@code width} cells.
     * @param width The number of cells of the row.
     * @param values The values, written from {@code offset}.
     * @param offset The index of the first cell of the row.
     * @param marks {@code true} for a row of own marks, {@code false} for a row of values.
     * @throws IllegalArgumentException If a token is not a cell; the message names its column.
     */
    static void decode(String row, int width, int[] values, int offset, boolean marks)
    {
        int start = 0;
        for (int tx = 0; tx < width; tx++)
        {
            int end = row.indexOf(SEPARATOR, start);
            if (end < 0)
            {
                end = row.length();
            }
            values[offset + tx] = marks ? decodeMarks(row, start, end, tx) : decodeValue(row, start, end, tx);
            start = end + 1;
        }
    }

    /**
     * Encodes a row of values or of own marks.
     *
     * @param values The values or the marks.
     * @param offset The index of the first cell of the row.
     * @param width The number of cells of the row.
     * @param marks {@code true} for a row of own marks, {@code false} for a row of values.
     * @return The text of the row.
     */
    static String encode(int[] values, int offset, int width, boolean marks)
    {
        final StringBuilder row = new StringBuilder(width * 2);
        for (int tx = 0; tx < width; tx++)
        {
            if (tx > 0)
            {
                row.append(SEPARATOR);
            }
            final int value = values[offset + tx];
            if (marks)
            {
                appendMarks(row, value);
            }
            else
            {
                appendValue(row, value);
            }
        }
        return row.toString();
    }

    /**
     * Appends a value.
     *
     * @param row The row being written.
     * @param value The value.
     */
    private static void appendValue(StringBuilder row, int value)
    {
        if (value == TileClasses.EMPTY_VALUE)
        {
            row.append(NONE);
        }
        else
        {
            row.append(TileClasses.tileOf(value));
            final int orientation = TileClasses.orientationOf(value);
            if ((orientation & TileOrientation.FLIP_DIAGONAL) != 0)
            {
                row.append(DIAGONAL);
            }
            if ((orientation & TileOrientation.FLIP_HORIZONTAL) != 0)
            {
                row.append(HORIZONTAL);
            }
            if ((orientation & TileOrientation.FLIP_VERTICAL) != 0)
            {
                row.append(VERTICAL);
            }
        }
    }

    /**
     * Appends own marks.
     *
     * @param row The row being written.
     * @param marks The mask of the marks.
     */
    private static void appendMarks(StringBuilder row, int marks)
    {
        if (marks == 0)
        {
            row.append(NONE);
        }
        else
        {
            row.append(Integer.toHexString(marks));
        }
    }

    /**
     * Decodes a value.
     *
     * @param row The text of the row.
     * @param start The first index of the token (included).
     * @param end The last index of the token (excluded).
     * @param tx The column of the cell, for the errors.
     * @return The value.
     * @throws IllegalArgumentException If the token is not a value.
     */
    private static int decodeValue(String row, int start, int end, int tx)
    {
        if (end - start == 1 && row.charAt(start) == NONE)
        {
            return TileClasses.EMPTY_VALUE;
        }
        int digits = start;
        while (digits < end && isDigit(row.charAt(digits)))
        {
            digits++;
        }
        if (digits == start || row.charAt(start) == '0' && digits - start > 1 || digits - start > MAX_DIGITS)
        {
            throw invalid(ERROR_CELL, row, start, end, tx);
        }
        final int tile = decodeTile(row, start, digits, end, tx);
        return tile * TileOrientation.COUNT + decodeOrientation(row, start, digits, end, tx);
    }

    /**
     * Decodes the index of the tile of a value, below {@link TileMap#MAX_TILES}.
     *
     * @param row The text of the row.
     * @param start The first digit.
     * @param digits The index after the last digit, at most {@link #MAX_DIGITS} digits.
     * @param end The last index of the token (excluded), for the errors.
     * @param tx The column of the cell, for the errors.
     * @return The tile.
     * @throws IllegalArgumentException If the index is not below {@link TileMap#MAX_TILES}.
     */
    private static int decodeTile(String row, int start, int digits, int end, int tx)
    {
        long tile = 0L;
        for (int i = start; i < digits; i++)
        {
            tile = tile * BASE + row.charAt(i) - '0';
        }
        if (tile >= TileMap.MAX_TILES)
        {
            throw invalid("Tile index above the limit at tx ", row, start, end, tx);
        }
        return (int) tile;
    }

    /**
     * Decodes the letters of an orientation: {@code d}, {@code h} and {@code v}, each at most once, in that order.
     *
     * @param row The text of the row.
     * @param start The first index of the token, for the errors.
     * @param letters The index of the first letter.
     * @param end The last index of the token (excluded).
     * @param tx The column of the cell, for the errors.
     * @return The orientation.
     * @throws IllegalArgumentException If a character is not one of the letters in their order.
     */
    private static int decodeOrientation(String row, int start, int letters, int end, int tx)
    {
        int index = letters;
        int orientation = TileOrientation.NONE;
        if (index < end && row.charAt(index) == DIAGONAL)
        {
            orientation |= TileOrientation.FLIP_DIAGONAL;
            index++;
        }
        if (index < end && row.charAt(index) == HORIZONTAL)
        {
            orientation |= TileOrientation.FLIP_HORIZONTAL;
            index++;
        }
        if (index < end && row.charAt(index) == VERTICAL)
        {
            orientation |= TileOrientation.FLIP_VERTICAL;
            index++;
        }
        if (index != end)
        {
            throw invalid(ERROR_CELL, row, start, end, tx);
        }
        return orientation;
    }

    /**
     * Decodes own marks.
     *
     * @param row The text of the row.
     * @param start The first index of the token (included).
     * @param end The last index of the token (excluded).
     * @param tx The column of the cell, for the errors.
     * @return The mask of the marks.
     * @throws IllegalArgumentException If the token is not marks.
     */
    private static int decodeMarks(String row, int start, int end, int tx)
    {
        final int digits = end - start;
        int mark = 0;
        if (digits != 1 || row.charAt(start) != NONE)
        {
            if (digits < 1 || digits > MAX_MARK_DIGITS || row.charAt(start) == '0')
            {
                throw invalid(ERROR_MARKS, row, start, end, tx);
            }
            for (int i = start; i < end; i++)
            {
                final int value = hexDigit(row.charAt(i));
                if (value < 0)
                {
                    throw invalid(ERROR_MARKS, row, start, end, tx);
                }
                mark = mark << DIGIT_BITS | value;
            }
        }
        return mark;
    }

    /**
     * Returns the value of a lower-case hexadecimal digit.
     *
     * @param digit The character.
     * @return The value, {@code -1} if the character is not a lower-case hexadecimal digit.
     */
    private static int hexDigit(char digit)
    {
        int value = -1;
        if (isDigit(digit))
        {
            value = digit - '0';
        }
        else if (digit >= 'a' && digit <= 'f')
        {
            value = digit - 'a' + BASE;
        }
        return value;
    }

    /**
     * Tells whether a character is an ASCII digit.
     *
     * @param c The character.
     * @return {@code true} for {@code 0} to {@code 9}.
     */
    private static boolean isDigit(char c)
    {
        return c >= '0' && c <= '9';
    }

    /**
     * Creates the error of a token.
     *
     * @param start The start of the message.
     * @param row The text of the row.
     * @param from The first index of the token (included).
     * @param end The last index of the token (excluded).
     * @param tx The column of the cell.
     * @return The error, to throw.
     */
    private static IllegalArgumentException invalid(String start, String row, int from, int end, int tx)
    {
        return new IllegalArgumentException(start + tx + TOKEN + row.substring(from, end));
    }
}
