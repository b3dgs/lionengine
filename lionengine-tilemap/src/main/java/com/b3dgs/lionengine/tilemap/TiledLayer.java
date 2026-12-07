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

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.zip.GZIPInputStream;
import java.util.zip.InflaterInputStream;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonValue;

/**
 * The cells of the tile layer of a Tiled map, decoded into the cells of a {@link TileMap} (ADR-0028, ADR-0032,
 * ADR-0088, ADR-0229, ADR-0230).
 *
 * <p>
 * Fields read: {@code width} and {@code height} (those of the map when present), {@code encoding} ({@code csv}, the
 * default, for a JSON array of global tile ids, or {@code base64}), {@code compression} (none by default, {@code zlib}
 * or {@code gzip} with base64; {@code zstd} is refused) and {@code data}. Base64 data holds one unsigned 32-bit
 * little-endian global tile id per cell; zlib and gzip go through {@code java.util.zip}. Tiled writes the rows from the
 * top: the first row of the data is the top row of the map, so the rows are flipped into the cells, which start with
 * the bottom row (ADR-0028, decision 2). A global tile id of {@code 0} is {@link TileMap#EMPTY}, any other the tile
 * {@code gid - firstgid}, below the tile count of the tileset, once the flags of the four high bits are taken out. The
 * flip flags give the orientation of the cell ({@link TileOrientation}): bit {@code 31} the horizontal flip, bit
 * {@code 30} the vertical one, bit {@code 29} the diagonal one; bit {@code 28}, the hexagonal rotation, is refused, and
 * so are the diagonal flag on a map whose tiles are not square and a flag on an empty cell.
 * </p>
 */
final class TiledLayer
{
    /** Field of the width. */
    static final String WIDTH_FIELD = "width";
    /** Field of the height. */
    static final String HEIGHT_FIELD = "height";
    /** Field of the data. */
    private static final String DATA = "data";
    /** Field of the encoding. */
    private static final String ENCODING = "encoding";
    /** Field of the compression. */
    private static final String COMPRESSION = "compression";
    /** Encoding of a JSON array. */
    private static final String CSV = "csv";
    /** Base64 encoding. */
    private static final String BASE64 = "base64";
    /** No compression. */
    private static final String NONE = "";
    /** Zlib compression. */
    private static final String ZLIB = "zlib";
    /** Gzip compression. */
    private static final String GZIP = "gzip";
    /** Flip and rotation flags of a global tile id: horizontal, vertical, diagonal and hexagonal rotation. */
    private static final long FLAGS = 0xF000_0000L;
    /** Horizontal flip flag of a global tile id. */
    private static final long FLIPPED_HORIZONTALLY = 0x8000_0000L;
    /** Vertical flip flag of a global tile id. */
    private static final long FLIPPED_VERTICALLY = 0x4000_0000L;
    /** Diagonal flip flag of a global tile id. */
    private static final long FLIPPED_DIAGONALLY = 0x2000_0000L;
    /** Hexagonal rotation flag of a global tile id, refused. */
    private static final long ROTATED_HEXAGONAL = 0x1000_0000L;
    /** Largest global tile id. */
    private static final long MAX_GID = 0xFFFF_FFFFL;
    /** Bytes of a global tile id. */
    private static final int GID_BYTES = 4;
    /** Bits of a byte. */
    private static final int BYTE_BITS = 8;
    /** Mask of a byte. */
    private static final int BYTE_MASK = 0xFF;
    /** Size of the read buffer in bytes, a multiple of {@link #GID_BYTES}. */
    private static final int BUFFER_SIZE = 4096;
    /** Message part of a cell. */
    private static final String AT_CELL = " at cell ";
    /** Message part of a number of cells. */
    private static final String CELLS_MESSAGE = " cells";

    /** The layer object, for the errors. */
    private final Configuration configuration;
    /** The width of the map in tiles. */
    private final int width;
    /** The height of the map in tiles. */
    private final int height;
    /** The first global tile id of the tileset. */
    private final long firstGid;
    /** The number of tiles of the tileset. */
    private final int tileCount;
    /** {@code true} if the tiles are square, so that the diagonal flag is accepted. */
    private final boolean square;
    /** The cells, from the bottom row. */
    private final int[] cells;

    /**
     * Reads and decodes the cells of a tile layer.
     *
     * @param configuration The layer object.
     * @param width The width of the map in tiles.
     * @param height The height of the map in tiles, {@code width * height} at most {@link Integer#MAX_VALUE}.
     * @param firstGid The first global tile id of the tileset, positive.
     * @param tileCount The number of tiles of the tileset, positive, at most {@link TileMap#MAX_TILES}.
     * @param square {@code true} if the tiles of the map are square, so that the diagonal flag is accepted.
     * @return The cells, from the bottom row: the cell {@code (tx, ty)} at {@code ty * width + tx}, each a value of a
     *         {@link TileMap} cell, its orientation included.
     * @throws DefinitionException If the layer is not valid.
     */
    static int[] decode(Configuration configuration, int width, int height, int firstGid, int tileCount, boolean square)
    {
        return new TiledLayer(configuration, width, height, firstGid, tileCount, square).getCells();
    }

    /**
     * Reads and decodes a tile layer.
     *
     * @param configuration The layer object.
     * @param width The width of the map in tiles.
     * @param height The height of the map in tiles, {@code width * height} at most {@link Integer#MAX_VALUE}.
     * @param firstGid The first global tile id of the tileset, positive.
     * @param tileCount The number of tiles of the tileset, positive, at most {@link TileMap#MAX_TILES}.
     * @param square {@code true} if the tiles of the map are square, so that the diagonal flag is accepted.
     * @throws DefinitionException If the layer is not valid.
     */
    TiledLayer(Configuration configuration, int width, int height, int firstGid, int tileCount, boolean square)
    {
        super();

        this.configuration = configuration;
        this.width = width;
        this.height = height;
        this.firstGid = firstGid;
        this.tileCount = tileCount;
        this.square = square;
        checkSize(WIDTH_FIELD, width);
        checkSize(HEIGHT_FIELD, height);
        final String encoding = configuration.getString(ENCODING, CSV);
        final String compression = configuration.getString(COMPRESSION, NONE);
        cells = new int[width * height];
        if (CSV.equals(encoding))
        {
            if (!NONE.equals(compression))
            {
                throw configuration.createError(COMPRESSION, "Compression needs the base64 encoding: " + compression);
            }
            readArray(configuration.getArray(DATA));
        }
        else if (BASE64.equals(encoding))
        {
            if (!NONE.equals(compression) && !ZLIB.equals(compression) && !GZIP.equals(compression))
            {
                throw configuration.createError(COMPRESSION, "Unsupported compression: " + compression);
            }
            readBase64(compression);
        }
        else
        {
            throw configuration.createError(ENCODING, "Unsupported encoding: " + encoding);
        }
    }

    /**
     * Returns the cells.
     *
     * @return The cells, from the bottom row: the cell {@code (tx, ty)} at {@code ty * width + tx}, each a value of a
     *         {@link TileMap} cell.
     */
    int[] getCells()
    {
        return cells;
    }

    /**
     * Checks that a size of the layer, when given, is the one of the map.
     *
     * @param name The field.
     * @param expected The size of the map.
     * @throws DefinitionException If the size differs.
     */
    private void checkSize(String name, int expected)
    {
        final int size = configuration.getInt(name, expected);
        if (size != expected)
        {
            throw configuration.createError(name, "Layer size differs from the map: " + size + ", map " + expected);
        }
    }

    /**
     * Reads the cells of a JSON array.
     *
     * @param data The array of global tile ids.
     * @throws DefinitionException If the number of values or a value is not valid.
     */
    private void readArray(JsonArray data)
    {
        if (data.size() != cells.length)
        {
            throw configuration.createError(DATA,
                                            "Wrong number of cells: " + data.size() + ", expected " + cells.length);
        }
        for (int i = 0; i < cells.length; i++)
        {
            final JsonValue value = data.get(i);
            put(i, value.asLong(), value);
        }
    }

    /**
     * Reads the cells of base64 data, compressed or not.
     *
     * @param compression The compression: none, zlib or gzip.
     * @throws DefinitionException If the base64 text, the compressed data or a value is not valid.
     */
    private void readBase64(String compression)
    {
        final byte[] bytes;
        try
        {
            bytes = Base64Decoder.decode(configuration.getString(DATA));
        }
        catch (final IllegalArgumentException exception)
        {
            throw error("Invalid base64 data: " + exception.getMessage(), exception);
        }
        try (InputStream input = open(compression, bytes))
        {
            readStream(input);
        }
        catch (final IOException exception)
        {
            throw error("Invalid " + compression + " data: " + exception.getMessage(), exception);
        }
    }

    /**
     * Opens the stream of the decoded bytes.
     *
     * @param compression The compression: none, zlib or gzip.
     * @param bytes The bytes decoded from base64.
     * @return The stream of the global tile ids.
     * @throws IOException If the gzip header is not valid.
     */
    private static InputStream open(String compression, byte[] bytes) throws IOException
    {
        final InputStream input = new ByteArrayInputStream(bytes);
        final InputStream stream;
        if (ZLIB.equals(compression))
        {
            stream = new InflaterInputStream(input);
        }
        else if (GZIP.equals(compression))
        {
            stream = new GZIPInputStream(input);
        }
        else
        {
            stream = input;
        }
        return stream;
    }

    /**
     * Reads the global tile ids of a stream, one per cell, and checks that it ends after the last one.
     *
     * @param input The stream.
     * @throws IOException If the compressed data is not valid.
     * @throws DefinitionException If the stream is too short or too long, or a value is not valid.
     */
    private void readStream(InputStream input) throws IOException
    {
        final byte[] buffer = new byte[BUFFER_SIZE];
        int index = 0;
        while (index < cells.length)
        {
            final int length = (int) Math.min(buffer.length, (long) (cells.length - index) * GID_BYTES);
            if (!readFully(input, buffer, length))
            {
                throw configuration.createError(DATA, "Layer data shorter than " + cells.length + CELLS_MESSAGE);
            }
            for (int i = 0; i < length; i += GID_BYTES)
            {
                put(index, readGid(buffer, i), null);
                index++;
            }
        }
        if (input.read() >= 0)
        {
            throw configuration.createError(DATA, "Layer data longer than " + cells.length + CELLS_MESSAGE);
        }
    }

    /**
     * Reads bytes until a length or the end of a stream.
     *
     * @param input The stream.
     * @param buffer The buffer.
     * @param length The number of bytes to read.
     * @return {@code true} if the bytes were read, {@code false} if the stream ended first.
     * @throws IOException If the stream cannot be read.
     */
    private static boolean readFully(InputStream input, byte[] buffer, int length) throws IOException
    {
        int done = 0;
        int count = 0;
        while (done < length && count >= 0)
        {
            count = input.read(buffer, done, length - done);
            if (count > 0)
            {
                done += count;
            }
        }
        return done == length;
    }

    /**
     * Reads an unsigned 32-bit little-endian value.
     *
     * @param buffer The buffer.
     * @param offset The offset of the first byte.
     * @return The value.
     */
    private static long readGid(byte[] buffer, int offset)
    {
        long value = 0L;
        for (int i = GID_BYTES - 1; i >= 0; i--)
        {
            value = value << BYTE_BITS | buffer[offset + i] & BYTE_MASK;
        }
        return value;
    }

    /**
     * Stores the tile and the orientation of a global tile id, the data index counted from the top row.
     *
     * @param index The index of the cell in the data, row by row from the top row.
     * @param gid The global tile id, with its flags.
     * @param location The value to locate an error at, {@code null} for the data field.
     * @throws DefinitionException If the id is not a 32-bit value, has a refused flag, or is not empty and outside the
     *             tileset.
     */
    private void put(int index, long gid, JsonValue location)
    {
        if (gid < 0L || gid > MAX_GID)
        {
            throw invalid("Invalid tile id: " + gid + AT_CELL + index, location);
        }
        final int orientation = readOrientation(index, gid, location);
        final long id = gid & ~FLAGS;
        int cell = TileMap.EMPTY;
        if (id != 0L)
        {
            final long value = id - firstGid;
            if (value < 0L || value >= tileCount)
            {
                throw invalid("Tile outside the tileset: gid " + gid + AT_CELL + index, location);
            }
            cell = TileCells.cellOf((int) value, orientation);
        }
        else if (orientation != TileOrientation.NONE)
        {
            throw invalid("Flip flags on an empty cell: gid " + gid + AT_CELL + index, location);
        }
        final int row = height - 1 - index / width;
        cells[row * width + index % width] = cell;
    }

    /**
     * Reads the orientation of the flip flags of a global tile id (ADR-0229, decision 1).
     *
     * @param index The index of the cell in the data, for the errors.
     * @param gid The global tile id, a 32-bit value.
     * @param location The value to locate an error at, {@code null} for the data field.
     * @return The orientation: bit {@code 31} {@link TileOrientation#FLIP_HORIZONTAL}, bit {@code 30}
     *         {@link TileOrientation#FLIP_VERTICAL}, bit {@code 29} {@link TileOrientation#FLIP_DIAGONAL}.
     * @throws DefinitionException If the hexagonal rotation flag is set, or the diagonal flag on tiles that are not
     *             square.
     */
    private int readOrientation(int index, long gid, JsonValue location)
    {
        if ((gid & ROTATED_HEXAGONAL) != 0L)
        {
            throw invalid("Hexagonal rotation flag is not supported: gid " + gid + AT_CELL + index, location);
        }
        int orientation = TileOrientation.NONE;
        if ((gid & FLIPPED_HORIZONTALLY) != 0L)
        {
            orientation |= TileOrientation.FLIP_HORIZONTAL;
        }
        if ((gid & FLIPPED_VERTICALLY) != 0L)
        {
            orientation |= TileOrientation.FLIP_VERTICAL;
        }
        if ((gid & FLIPPED_DIAGONALLY) != 0L)
        {
            if (!square)
            {
                throw invalid("Diagonal flip of tiles that are not square: gid " + gid + AT_CELL + index, location);
            }
            orientation |= TileOrientation.FLIP_DIAGONAL;
        }
        return orientation;
    }

    /**
     * Creates the error of an invalid value.
     *
     * @param message The message.
     * @param location The value, {@code null} for the data field.
     * @return The error, to throw.
     */
    private DefinitionException invalid(String message, JsonValue location)
    {
        if (location == null)
        {
            return configuration.createError(DATA, message);
        }
        return new DefinitionException(message, location, null, DATA);
    }

    /**
     * Creates the error of invalid data, located at the data.
     *
     * @param message The message.
     * @param cause The cause.
     * @return The error, to throw.
     */
    private DefinitionException error(String message, Throwable cause)
    {
        final DefinitionException error = configuration.createError(DATA, message);
        error.initCause(cause);
        return error;
    }
}
