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
package com.b3dgs.lionengine.level;

/**
 * The text of the rows of the marks of a tile layer (REQ-MAP-023, ADR-0424): the cells of a row separated by one space,
 * a cell {@code .} without own mark or its mask in lower-case hexadecimal without prefix, its first digit not
 * {@code 0}, at most 8 digits ({@code 1} the mark {@code 0}, {@code a} the marks {@code 1} and {@code 3},
 * {@code 80000000} the mark {@code 31}).
 */
final class MarkRows
{
    /** Error start: a token that is not a mask of marks. */
    static final String ERROR_MARKS = "Invalid marks at tx ";

    /** A cell without own mark. */
    private static final char NONE = '.';
    /** The separator of the cells. */
    private static final char SEPARATOR = ' ';
    /** The most digits of a mask. */
    private static final int MAX_DIGITS = Integer.SIZE / 4;
    /** The bits of a digit. */
    private static final int DIGIT_BITS = 4;
    /** The value of the first letter digit. */
    private static final int DECIMAL = 10;
    /** The separator before the token of an error. */
    private static final String TOKEN = ": ";

    /**
     * Decodes a row of marks into the marks of a layer.
     *
     * @param row The text of the row.
     * @param width The cells of the row.
     * @param marks The marks of the layer, row by row from the bottom.
     * @param offset The index of the first cell of the row in the marks.
     * @throws IllegalArgumentException If the row has another number of cells than the width, or a token is not a mask
     *             of marks, naming its column.
     */
    static void decode(String row, int width, int[] marks, int offset)
    {
        TileRows.checkCount(row, width);
        final int length = row.length();
        int start = 0;
        for (int tx = 0; tx < width; tx++)
        {
            int end = row.indexOf(SEPARATOR, start);
            if (end < 0)
            {
                end = length;
            }
            marks[offset + tx] = decodeCell(row, start, end, tx);
            start = end + 1;
        }
    }

    /**
     * Encodes a row of marks.
     *
     * @param marks The marks of the layer, row by row from the bottom.
     * @param offset The index of the first cell of the row.
     * @param width The cells of the row.
     * @return The text of the row.
     */
    static String encode(int[] marks, int offset, int width)
    {
        final StringBuilder row = new StringBuilder(width * 2);
        for (int tx = 0; tx < width; tx++)
        {
            if (tx > 0)
            {
                row.append(SEPARATOR);
            }
            final int mark = marks[offset + tx];
            if (mark == 0)
            {
                row.append(NONE);
            }
            else
            {
                row.append(Integer.toHexString(mark));
            }
        }
        return row.toString();
    }

    /**
     * Decodes a cell.
     *
     * @param row The text of the row.
     * @param start The first character of the cell.
     * @param end The character after the cell.
     * @param tx The column of the cell.
     * @return The marks of the cell.
     * @throws IllegalArgumentException If the token is not a mask of marks.
     */
    private static int decodeCell(String row, int start, int end, int tx)
    {
        final int digits = end - start;
        int mark = 0;
        if (digits != 1 || row.charAt(start) != NONE)
        {
            if (digits < 1 || digits > MAX_DIGITS || row.charAt(start) == '0')
            {
                throw invalid(row, start, end, tx);
            }
            for (int i = start; i < end; i++)
            {
                final int value = digitOf(row.charAt(i));
                if (value < 0)
                {
                    throw invalid(row, start, end, tx);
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
     * @return The value, {@code -1} if the character is not {@code 0} to {@code 9} or {@code a} to {@code f}.
     */
    private static int digitOf(char digit)
    {
        int value = -1;
        if (digit >= '0' && digit <= '9')
        {
            value = digit - '0';
        }
        else if (digit >= 'a' && digit <= 'f')
        {
            value = digit - 'a' + DECIMAL;
        }
        return value;
    }

    /**
     * Returns the error of a token that is not a mask of marks.
     *
     * @param row The text of the row.
     * @param start The first character of the token.
     * @param end The character after the token.
     * @param tx The column of the token.
     * @return The error.
     */
    private static IllegalArgumentException invalid(String row, int start, int end, int tx)
    {
        return new IllegalArgumentException(ERROR_MARKS + tx + TOKEN + row.substring(start, end));
    }

    /**
     * Private constructor.
     */
    private MarkRows()
    {
        throw new UnsupportedOperationException();
    }
}
