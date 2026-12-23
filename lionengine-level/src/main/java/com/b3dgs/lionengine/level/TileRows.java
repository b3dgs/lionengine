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

import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileOrientation;

/**
 * The rows of text of a tile layer and of a block of a blocks file ({@link TileBlocks}) (ADR-0380, level-format.md,
 * "Rows of a tile layer"): the cells of a row separated by one space, a cell {@code .} when empty, else the index of
 * its tile followed by the letters of its orientation, {@code d}, {@code h} and {@code v} in that order; and the cells
 * packed in an {@code int}, the tile in the low bits and the orientation above it, {@link TileMap#EMPTY} for an empty
 * cell.
 */
final class TileRows
{
    /** Error start: a row of another number of cells. */
    static final String ERROR_COUNT = "Row of ";
    /** Error start: a token that is not a cell. */
    static final String ERROR_CELL = "Invalid cell at tx ";
    /** Error start: a tile index above the limit of a tileset. */
    static final String ERROR_LIMIT = "Tile index above the limit of ";

    /** An empty cell. */
    private static final char EMPTY_CELL = '.';
    /** The separator of the cells of a row. */
    private static final char SEPARATOR = ' ';
    /** The letter of the diagonal flip. */
    private static final char DIAGONAL = 'd';
    /** The letter of the horizontal flip. */
    private static final char HORIZONTAL = 'h';
    /** The letter of the vertical flip. */
    private static final char VERTICAL = 'v';
    /** The bits of the tile of a packed cell. */
    private static final int TILE_MASK = TileMap.MAX_TILES - 1;
    /** The position of the orientation in a packed cell. */
    private static final int ORIENTATION_SHIFT = Integer.numberOfTrailingZeros(TileMap.MAX_TILES);
    /** The most digits of a tile index below {@link TileMap#MAX_TILES}. */
    private static final int MAX_DIGITS = Integer.toString(TILE_MASK).length();
    /** The decimal base. */
    private static final int BASE = 10;
    /** The most characters of a token shown in an error. */
    private static final int SHOWN = 32;
    /** The end of a token cut in an error. */
    private static final String CUT = "...";
    /** The separator before the token in an error. */
    private static final String TOKEN = ": ";

    /**
     * Packs a cell.
     *
     * @param tile The tile, {@link TileMap#EMPTY} or in {@code [0, TileMap.MAX_TILES)}.
     * @param orientation The orientation, valid, {@link TileOrientation#NONE} for an empty cell.
     * @return The packed cell.
     */
    static int pack(int tile, int orientation)
    {
        int cell = TileMap.EMPTY;
        if (tile != TileMap.EMPTY)
        {
            cell = tile | orientation << ORIENTATION_SHIFT;
        }
        return cell;
    }

    /**
     * Returns the tile of a packed cell.
     *
     * @param cell The packed cell.
     * @return The tile, {@link TileMap#EMPTY} for an empty cell.
     */
    static int tileOf(int cell)
    {
        int tile = TileMap.EMPTY;
        if (cell != TileMap.EMPTY)
        {
            tile = cell & TILE_MASK;
        }
        return tile;
    }

    /**
     * Returns the orientation of a packed cell.
     *
     * @param cell The packed cell.
     * @return The orientation, {@link TileOrientation#NONE} for an empty cell.
     */
    static int orientationOf(int cell)
    {
        int orientation = TileOrientation.NONE;
        if (cell != TileMap.EMPTY)
        {
            orientation = cell >>> ORIENTATION_SHIFT;
        }
        return orientation;
    }

    /**
     * Decodes a row into packed cells.
     *
     * @param row The text of the row.
     * @param width The number of cells of the row.
     * @param cells The cells of the layer, written from {@code offset}.
     * @param offset The index of the first cell of the row in {@code cells}.
     * @throws IllegalArgumentException If the row has another number of cells, a token is not a cell, or a tile index
     *             is not below {@link TileMap#MAX_TILES}; the message names the cell and the limit.
     */
    static void decode(String row, int width, int[] cells, int offset)
    {
        final int length = row.length();
        int start = 0;
        int count = 0;
        while (start <= length)
        {
            int end = row.indexOf(SEPARATOR, start);
            if (end < 0)
            {
                end = length;
            }
            if (count < width)
            {
                cells[offset + count] = decodeCell(row, start, end, count);
            }
            count++;
            start = end + 1;
        }
        if (count != width)
        {
            throw countError(count, width);
        }
    }

    /**
     * Checks the number of cells of a row, without decoding them.
     *
     * @param row The text of the row.
     * @param width The number of cells of the row.
     * @throws IllegalArgumentException If the row has another number of cells; the message names both numbers.
     */
    static void checkCount(String row, int width)
    {
        final int count = count(row);
        if (count != width)
        {
            throw countError(count, width);
        }
    }

    /**
     * Returns the number of cells of a row, without decoding them: its spaces plus one.
     *
     * @param row The text of the row.
     * @return The number of cells.
     */
    static int count(String row)
    {
        final int length = row.length();
        int count = 1;
        for (int i = 0; i < length; i++)
        {
            if (row.charAt(i) == SEPARATOR)
            {
                count++;
            }
        }
        return count;
    }

    /**
     * Encodes a row of packed cells.
     *
     * @param cells The cells of the layer.
     * @param offset The index of the first cell of the row in {@code cells}.
     * @param width The number of cells of the row.
     * @return The text of the row.
     */
    static String encode(int[] cells, int offset, int width)
    {
        final StringBuilder row = new StringBuilder(width * 2);
        for (int tx = 0; tx < width; tx++)
        {
            if (tx > 0)
            {
                row.append(SEPARATOR);
            }
            final int cell = cells[offset + tx];
            if (cell == TileMap.EMPTY)
            {
                row.append(EMPTY_CELL);
            }
            else
            {
                row.append(tileOf(cell));
                appendOrientation(row, orientationOf(cell));
            }
        }
        return row.toString();
    }

    /**
     * Decodes a cell.
     *
     * @param row The text of the row.
     * @param start The first index of the token (included).
     * @param end The last index of the token (excluded).
     * @param tx The column of the cell, for the errors.
     * @return The packed cell.
     * @throws IllegalArgumentException If the token is not a cell, or its tile index is not below
     *             {@link TileMap#MAX_TILES}.
     */
    private static int decodeCell(String row, int start, int end, int tx)
    {
        if (end - start == 1 && row.charAt(start) == EMPTY_CELL)
        {
            return TileMap.EMPTY;
        }
        int digits = start;
        while (digits < end && isDigit(row.charAt(digits)))
        {
            digits++;
        }
        if (digits == start || row.charAt(start) == '0' && digits - start > 1)
        {
            throw invalid(row, start, end, tx);
        }
        final int tile = decodeTile(row, start, digits, end, tx);
        return pack(tile, decodeOrientation(row, start, digits, end, tx));
    }

    /**
     * Decodes the index of the tile of a cell, below {@link TileMap#MAX_TILES}.
     *
     * @param row The text of the row.
     * @param start The first index of the token (included), its first digit.
     * @param digits The index after the last digit.
     * @param end The last index of the token (excluded), for the errors.
     * @param tx The column of the cell, for the errors.
     * @return The tile.
     * @throws IllegalArgumentException If the index is not below {@link TileMap#MAX_TILES}.
     */
    private static int decodeTile(String row, int start, int digits, int end, int tx)
    {
        if (digits - start > MAX_DIGITS)
        {
            throw overLimit(row, start, end, tx);
        }
        int tile = 0;
        for (int i = start; i < digits; i++)
        {
            tile = tile * BASE + row.charAt(i) - '0';
        }
        if (tile > TILE_MASK)
        {
            throw overLimit(row, start, end, tx);
        }
        return tile;
    }

    /**
     * Decodes the letters of the orientation of a cell: {@code d}, {@code h} and {@code v}, each at most once, in that
     * order.
     *
     * @param row The text of the row.
     * @param start The first index of the token (included), for the errors.
     * @param letters The index of the first letter (included).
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
            throw invalid(row, start, end, tx);
        }
        return orientation;
    }

    /**
     * Appends the letters of an orientation.
     *
     * @param row The row being written.
     * @param orientation The orientation.
     */
    private static void appendOrientation(StringBuilder row, int orientation)
    {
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
     * Creates the error of a row of another number of cells.
     *
     * @param count The number of cells of the row.
     * @param width The number of cells expected.
     * @return The error, to throw.
     */
    private static IllegalArgumentException countError(int count, int width)
    {
        return new IllegalArgumentException(ERROR_COUNT + count + " cells, expected " + width
                                            + " (the width of the level)");
    }

    /**
     * Creates the error of a token that is not a cell.
     *
     * @param row The text of the row.
     * @param start The first index of the token (included).
     * @param end The last index of the token (excluded).
     * @param tx The column of the cell.
     * @return The error, to throw.
     */
    private static IllegalArgumentException invalid(String row, int start, int end, int tx)
    {
        return new IllegalArgumentException(ERROR_CELL + tx + ", expected " + EMPTY_CELL
                                            + " or a tile index followed by the letters d, h and v in that order"
                                            + TOKEN + shown(row, start, end));
    }

    /**
     * Creates the error of a tile index above the limit of a tileset.
     *
     * @param row The text of the row.
     * @param start The first index of the token (included).
     * @param end The last index of the token (excluded).
     * @param tx The column of the cell.
     * @return The error, to throw.
     */
    private static IllegalArgumentException overLimit(String row, int start, int end, int tx)
    {
        return new IllegalArgumentException(ERROR_LIMIT + TILE_MASK + " (TileMap.MAX_TILES tiles per tileset) at tx "
                                            + tx + TOKEN + shown(row, start, end));
    }

    /**
     * Returns a token as an error shows it: whole, or its first characters.
     *
     * @param row The text of the row.
     * @param start The first index of the token (included).
     * @param end The last index of the token (excluded).
     * @return The token, cut after {@value #SHOWN} characters.
     */
    private static String shown(String row, int start, int end)
    {
        final String token;
        if (end - start > SHOWN)
        {
            token = row.substring(start, start + SHOWN) + CUT;
        }
        else
        {
            token = row.substring(start, end);
        }
        return token;
    }

    /**
     * Private constructor.
     */
    private TileRows()
    {
        throw new UnsupportedOperationException();
    }
}
