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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.Base64;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.GZIPOutputStream;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;

/**
 * Test {@link TiledLayer} directly on layer objects of a 2 × 2 map and a tileset of 4 tiles from the global id 1: the
 * encodings, the flip flags and every refusal of the class, reached without the map loader before it (REQ-MAP-004,
 * REQ-MAP-012, ADR-0229, review finding Q12).
 */
final class TiledLayerTest
{
    /** Width and height of the map in tiles. */
    private static final int SIZE = 2;
    /** First global id of the tileset. */
    private static final int FIRST_GID = 1;
    /** Number of tiles of the tileset. */
    private static final int TILES = 4;
    /** Path of the data field. */
    private static final String DATA = "$.data";

    /**
     * Reads a layer object.
     *
     * @param json The layer object.
     * @return The configuration of the layer.
     */
    private static Configuration layer(String json)
    {
        return new Configuration(new JsonReader().read(json, "layer.json").asObject());
    }

    /**
     * Decodes a layer of square tiles.
     *
     * @param json The layer object.
     * @return The cells.
     */
    private static int[] decode(String json)
    {
        return decode(layer(json), FIRST_GID, true);
    }

    /**
     * Decodes a layer over one tileset.
     *
     * @param configuration The layer object.
     * @param firstGid The first global tile id of the tileset.
     * @param square {@code true} if the tiles are square.
     * @return The cells.
     */
    private static int[] decode(Configuration configuration, int firstGid, boolean square)
    {
        final TiledRanges ranges = new TiledRanges(new int[]
        {
            firstGid
        }, new int[]
        {
            TILES
        }, new String[]
        {
            "one"
        });
        return new TiledLayer(configuration, SIZE, SIZE, ranges, square, TiledLayer.ROTATED_HEXAGONAL).getCells();
    }

    /**
     * Asserts that a layer of square tiles is refused.
     *
     * @param json The layer object.
     * @param message The start of the message.
     * @param path The path of the value the error is located at.
     * @return The error.
     */
    private static DefinitionException assertRefused(String json, String message, String path)
    {
        final Configuration configuration = layer(json);
        final DefinitionException exception = assertThrows(DefinitionException.class,
                                                           () -> decode(configuration, FIRST_GID, true));
        assertTrue(exception.getMessage().startsWith(message), exception.getMessage());
        assertEquals(path, exception.getPath());
        return exception;
    }

    /**
     * Returns the global ids as little-endian bytes.
     *
     * @param gids The global ids.
     * @return The bytes.
     */
    private static byte[] bytes(long... gids)
    {
        final byte[] bytes = new byte[gids.length * Integer.BYTES];
        for (int i = 0; i < gids.length; i++)
        {
            for (int b = 0; b < Integer.BYTES; b++)
            {
                bytes[i * Integer.BYTES + b] = (byte) (gids[i] >>> (b * Byte.SIZE));
            }
        }
        return bytes;
    }

    /**
     * Compresses bytes.
     *
     * @param gzip {@code true} for gzip, {@code false} for zlib.
     * @param bytes The bytes.
     * @return The compressed bytes.
     */
    private static byte[] compress(boolean gzip, byte[] bytes)
    {
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (OutputStream stream = gzip ? new GZIPOutputStream(output) : new DeflaterOutputStream(output))
        {
            stream.write(bytes);
        }
        catch (final IOException exception)
        {
            throw new UncheckedIOException(exception);
        }
        return output.toByteArray();
    }

    /**
     * Returns a base64 layer object.
     *
     * @param compression The compression, empty for none.
     * @param bytes The data.
     * @return The layer object.
     */
    private static String base64(String compression, byte[] bytes)
    {
        return "{\"encoding\": \"base64\", \"compression\": \"" + compression + "\", \"data\": \""
               + Base64.getEncoder().encodeToString(bytes)
               + "\"}";
    }

    /**
     * Returns the expected cells of the ids {@code 1, 2, 3, 0}, read from the top row.
     *
     * @return The cells, from the bottom row.
     */
    private static int[] expected()
    {
        return new int[]
        {
            TileCells.cellOf(2, TileOrientation.NONE), TileMap.EMPTY, TileCells.cellOf(0, TileOrientation.NONE),
            TileCells.cellOf(1, TileOrientation.NONE)
        };
    }

    /**
     * Test the values of a JSON array, the top row first, stored from the bottom row.
     */
    @Test
    void testArray()
    {
        assertArrayEquals(expected(), decode("{\"width\": 2, \"height\": 2, \"data\": [1, 2, 3, 0]}"));
    }

    /**
     * Test the base64 data, uncompressed, zlib and gzip.
     */
    @Test
    void testBase64()
    {
        final byte[] bytes = bytes(1, 2, 3, 0);

        assertArrayEquals(expected(), decode(base64("", bytes)));
        assertArrayEquals(expected(), decode(base64("zlib", compress(false, bytes))));
        assertArrayEquals(expected(), decode(base64("gzip", compress(true, bytes))));
    }

    /**
     * Test the flip flags read as orientations.
     */
    @Test
    void testFlags()
    {
        final int[] cells = decode("{\"data\": [2147483649, 1073741826, 2684354563, 3758096388]}");

        assertArrayEquals(new int[]
        {
            TileCells.cellOf(2, TileOrientation.ROTATE_270), TileCells.cellOf(3, TileOrientation.COUNT - 1),
            TileCells.cellOf(0, TileOrientation.FLIP_HORIZONTAL), TileCells.cellOf(1, TileOrientation.FLIP_VERTICAL)
        }, cells);
    }

    /**
     * Test a layer width that differs from the map.
     */
    @Test
    void testWidthDiffers()
    {
        assertRefused("{\"width\": 3, \"data\": [1, 2, 3, 0]}", "Layer size differs from the map: 3, map 2", "$.width");
    }

    /**
     * Test a layer height that differs from the map.
     */
    @Test
    void testHeightDiffers()
    {
        assertRefused("{\"height\": 1, \"data\": [1, 2]}", "Layer size differs from the map: 1, map 2", "$.height");
    }

    /**
     * Test a compression without the base64 encoding.
     */
    @Test
    void testCompressionOfArray()
    {
        assertRefused("{\"compression\": \"zlib\", \"data\": [1, 2, 3, 0]}",
                      "Compression needs the base64 encoding: zlib",
                      "$.compression");
    }

    /**
     * Test an unknown compression.
     */
    @Test
    void testCompressionUnknown()
    {
        assertRefused(base64("zstd", bytes(1, 2, 3, 0)), "Unsupported compression: zstd", "$.compression");
    }

    /**
     * Test an unknown encoding.
     */
    @Test
    void testEncodingUnknown()
    {
        assertRefused("{\"encoding\": \"xml\", \"data\": \"\"}", "Unsupported encoding: xml", "$.encoding");
    }

    /**
     * Test an array of another number of cells.
     */
    @Test
    void testArrayCount()
    {
        assertRefused("{\"data\": [1, 2, 3]}", "Wrong number of cells: 3, expected 4", DATA);
    }

    /**
     * Test a negative id, located at its value.
     */
    @Test
    void testIdNegative()
    {
        assertRefused("{\"data\": [1, 2, -1, 0]}", "Invalid tile id: -1 at cell 2", "$.data[2]");
    }

    /**
     * Test an id above 32 bits.
     */
    @Test
    void testIdTooLarge()
    {
        assertRefused("{\"data\": [4294967296, 2, 3, 0]}", "Invalid tile id: 4294967296 at cell 0", "$.data[0]");
    }

    /**
     * Test an id after the last tile of the tileset.
     */
    @Test
    void testIdAfterTileset()
    {
        assertRefused("{\"data\": [1, 5, 3, 0]}", "Tile outside the tileset: gid 5 at cell 1", "$.data[1]");
    }

    /**
     * Test an id before the first tile of the tileset.
     */
    @Test
    void testIdBeforeTileset()
    {
        final Configuration configuration = layer("{\"data\": [1, 2, 3, 0]}");
        final DefinitionException exception = assertThrows(DefinitionException.class,
                                                           () -> decode(configuration, 2, true));

        assertTrue(exception.getMessage().startsWith("Tile outside the tileset: gid 1 at cell 0"),
                   exception.getMessage());
    }

    /**
     * Test flip flags on an empty cell.
     */
    @Test
    void testFlagsOnEmpty()
    {
        assertRefused("{\"data\": [2147483648, 2, 3, 0]}",
                      "Flip flags on an empty cell: gid 2147483648 at cell 0",
                      "$.data[0]");
    }

    /**
     * Test the hexagonal rotation flag.
     */
    @Test
    void testHexagonal()
    {
        assertRefused("{\"data\": [268435457, 2, 3, 0]}",
                      "Hexagonal rotation flag is not supported: gid 268435457 at cell 0",
                      "$.data[0]");
    }

    /**
     * Test the diagonal flag on tiles that are not square.
     */
    @Test
    void testDiagonalNotSquare()
    {
        final Configuration configuration = layer("{\"data\": [536870913, 2, 3, 0]}");
        final DefinitionException exception = assertThrows(DefinitionException.class,
                                                           () -> decode(configuration, FIRST_GID, false));

        assertTrue(exception.getMessage()
                            .startsWith("Diagonal flip of tiles that are not square: gid 536870913 at cell 0"),
                   exception.getMessage());
        assertEquals("$.data[0]", exception.getPath());
    }

    /**
     * Test base64 text that is not valid.
     */
    @Test
    void testBase64Invalid()
    {
        final DefinitionException exception = assertRefused("{\"encoding\": \"base64\", \"data\": \"AA@A\"}",
                                                            "Invalid base64 data: ",
                                                            DATA);

        assertInstanceOf(IllegalArgumentException.class, exception.getCause());
    }

    /**
     * Test base64 data shorter than the cells.
     */
    @Test
    void testBase64Short()
    {
        assertRefused(base64("", bytes(1, 2, 3)), "Layer data shorter than 4 cells", DATA);
    }

    /**
     * Test base64 data that does not end on a whole id.
     */
    @Test
    void testBase64PartialId()
    {
        final byte[] bytes = bytes(1, 2, 3, 0);

        assertRefused(base64("", Arrays.copyOf(bytes, bytes.length - 1)),
                      "Layer data shorter than 4 cells",
                      DATA);
    }

    /**
     * Test base64 data longer than the cells.
     */
    @Test
    void testBase64Long()
    {
        assertRefused(base64("", bytes(1, 2, 3, 0, 1)), "Layer data longer than 4 cells", DATA);
    }

    /**
     * Test an id of base64 data outside the tileset, located at the data.
     */
    @Test
    void testBase64IdOutside()
    {
        assertRefused(base64("", bytes(1, 2, 9, 0)), "Tile outside the tileset: gid 9 at cell 2", DATA);
    }

    /**
     * Test zlib data that is not valid.
     */
    @Test
    void testZlibInvalid()
    {
        final DefinitionException exception = assertRefused(base64("zlib", bytes(1, 2, 3, 0)),
                                                            "Invalid zlib data: ",
                                                            DATA);

        assertInstanceOf(IOException.class, exception.getCause());
    }

    /**
     * Test gzip data without its header.
     */
    @Test
    void testGzipInvalid()
    {
        final DefinitionException exception = assertRefused(base64("gzip", compress(false, bytes(1, 2, 3, 0))),
                                                            "Invalid gzip data: ",
                                                            DATA);

        assertInstanceOf(IOException.class, exception.getCause());
    }

    /**
     * Creates the ranges of two tilesets of 4 tiles, {@code ground} from the global id 1 and {@code trees} from 7,
     * leaving the ids 5 and 6 outside both.
     *
     * @return The ranges.
     */
    private static TiledRanges two()
    {
        return new TiledRanges(new int[]
        {
            1, 7
        }, new int[]
        {
            TILES, TILES
        }, new String[]
        {
            "ground", "trees"
        });
    }

    /**
     * Test a layer whose cells are all in the second tileset: its tiles counted from its first id, its tileset the
     * second one; an empty layer takes the first tileset (ADR-0291).
     */
    @Test
    void testSecondTileset()
    {
        final TiledLayer trees = new TiledLayer(layer("{\"data\": [7, 0, 10, 2147483656]}"), SIZE, SIZE, two(), true, TiledLayer.ROTATED_HEXAGONAL);
        final TiledLayer empty = new TiledLayer(layer("{\"data\": [0, 0, 0, 0]}"), SIZE, SIZE, two(), true, TiledLayer.ROTATED_HEXAGONAL);

        assertEquals(1, trees.getTileset());
        assertEquals(0, trees.getCells()[2]);
        assertEquals(TileMap.EMPTY, trees.getCells()[3]);
        assertEquals(3, TileCells.tileOf(trees.getCells()[0]));
        assertEquals(1, TileCells.tileOf(trees.getCells()[1]));
        assertEquals(TileOrientation.FLIP_HORIZONTAL, TileCells.orientationOf(trees.getCells()[1]));
        assertEquals(0, empty.getTileset());
    }

    /**
     * Test a layer whose cells use two tilesets: refused at the first cell of the second one, naming the layer and
     * both tilesets.
     */
    @Test
    void testTwoTilesets()
    {
        final Configuration configuration = layer("{\"name\": \"mixed\", \"data\": [0, 8, 1, 0]}");
        final TiledRanges ranges = two();

        final DefinitionException exception = assertThrows(DefinitionException.class,
                                                           () -> new TiledLayer(configuration,
                                                                                SIZE,
                                                                                SIZE,
                                                                                ranges,
                                                                                true,
                                                                                TiledLayer.ROTATED_HEXAGONAL));

        assertTrue(exception.getMessage()
                            .startsWith("Layer \"mixed\" uses two tilesets: \"trees\" (firstgid 7) and \"ground\" "
                                        + "(firstgid 1) at cell 2"),
                   exception.getMessage());
        assertEquals("$.data[2]", exception.getPath());
    }

    /**
     * Test a global id between the end of the first tileset and the first id of the second one: outside the tileset
     * whose range holds it.
     */
    @Test
    void testBetweenTilesets()
    {
        final Configuration configuration = layer("{\"data\": [1, 5, 0, 0]}");
        final TiledRanges ranges = two();

        final DefinitionException exception = assertThrows(DefinitionException.class,
                                                           () -> new TiledLayer(configuration,
                                                                                SIZE,
                                                                                SIZE,
                                                                                ranges,
                                                                                true,
                                                                                TiledLayer.ROTATED_HEXAGONAL));

        assertTrue(exception.getMessage().startsWith("Tile outside the tileset: gid 5 at cell 1"),
                   exception.getMessage());
    }
}
