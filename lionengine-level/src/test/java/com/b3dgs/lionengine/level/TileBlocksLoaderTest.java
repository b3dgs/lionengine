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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.physics.TileSides;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileBlock;
import com.b3dgs.lionengine.tilemap.TileClasses;
import com.b3dgs.lionengine.tilemap.TileOrientation;

/**
 * Tests of the blocks file ({@link TileBlocksLoader}, {@link TileBlocksWriter}): a written file is read back the same,
 * and every invalid file is refused with its location (REQ-MAP-025, ADR-0434).
 */
final class TileBlocksLoaderTest
{
    /** Key of the blocks file. */
    private static final ResourceKey BLOCKS = new ResourceKey("levels/blocks.json");
    /** Key of a tileset of cells of 16 by 8 pixels. */
    private static final ResourceKey FLAT = new ResourceKey("levels/flat.json");
    /** The header of a file over the square tileset. */
    private static final String HEADER = "{\"format\": \"lionengine.blocks\", \"version\": 1,"
                                         + " \"tileset\": \"levels/tiles.json\", \"blocks\": [";
    /** The end of a file. */
    private static final String END = "]}";

    /** The provider of the resources. */
    private FakeResourceProvider provider;
    /** The loader. */
    private TileBlocksLoader loader;

    /**
     * Creates the test.
     */
    TileBlocksLoaderTest()
    {
        super();
    }

    /**
     * Prepares the tilesets and the loader.
     */
    @BeforeEach
    void prepare()
    {
        provider = new FakeResourceProvider(false);
        provider.put(LevelTilesetsTest.TILESET, LevelTilesetsTest.tileset(16, 16, 8));
        provider.put(FLAT, LevelTilesetsTest.tileset(16, 8, 8));
        loader = new TileBlocksLoader(new Resources(provider));
    }

    /**
     * Returns UTF-8 bytes.
     *
     * @param text The text.
     * @return The bytes.
     */
    private static byte[] utf8(String text)
    {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    /**
     * Loads a file of the given blocks over the square tileset.
     *
     * @param blocks The blocks members.
     * @return The blocks.
     */
    private TileBlocks load(String blocks)
    {
        provider.put(BLOCKS, utf8(HEADER + blocks + END));
        return loader.load(BLOCKS);
    }

    /**
     * Tells that a file of the given blocks is refused with a message holding the given text.
     *
     * @param blocks The blocks members.
     * @param text The expected text.
     */
    private void assertRefused(String blocks, String text)
    {
        final DefinitionException exception = assertThrows(DefinitionException.class, () -> load(blocks));
        assertTrue(exception.getMessage().contains(text), exception.getMessage());
    }

    /**
     * A written file is read back with the same blocks, sides and marks, and written again the same.
     */
    @Test
    void testRoundTrip()
    {
        final TileBlocks blocks = new TileBlocks(LevelTilesetsTest.TILESET);
        blocks.add(new TileBlock("hut", 3, 2, new int[]
        {
            0, 8, TileClasses.EMPTY_VALUE, TileClasses.valueOf(2, TileOrientation.FLIP_HORIZONTAL), 7 * 8 + 7, 3 * 8
        }, new int[]
        {
            0, 0x1f, 0, 1, 0, 0x10
        }).withSide(TileSides.LEFT, "grass").withSide(TileSides.TOP, "sky"));
        blocks.add(new TileBlock("post", 1, 1, new int[]
        {
            TileClasses.valueOf(5, TileOrientation.FLIP_VERTICAL)
        }, null).withSide(TileSides.RIGHT, "a").withSide(TileSides.BOTTOM, "b"));
        final TileBlocksWriter writer = new TileBlocksWriter();
        final byte[] bytes = writer.write(blocks);
        provider.put(BLOCKS, bytes);

        final TileBlocks read = loader.load(BLOCKS);

        assertEquals(LevelTilesetsTest.TILESET, read.getTileset());
        assertEquals(2, read.size());
        assertEquals(blocks.get(0), read.get(0));
        assertEquals(blocks.get(1), read.find("post"));
        assertArrayEquals(bytes, writer.write(read));
        final String text = new String(bytes, StandardCharsets.UTF_8);
        assertTrue(text.contains("\"0 1 .\""), text);
        assertTrue(text.contains("\"2h 7dhv 3\""), text);
        assertTrue(text.contains("\". 1f .\""), text);
    }

    /**
     * A file without blocks is read empty and written without the list.
     */
    @Test
    void testEmpty()
    {
        final TileBlocks blocks = new TileBlocks(LevelTilesetsTest.TILESET);
        final byte[] bytes = new TileBlocksWriter().write(blocks);
        provider.put(BLOCKS, bytes);

        final TileBlocks read = loader.load(BLOCKS);

        assertEquals(0, read.size());
        assertNull(read.find("hut"));
        assertFalse(new String(bytes, StandardCharsets.UTF_8).contains("\"blocks\":"));
        assertEquals(0, load("").size());
    }

    /**
     * The blocks are read in the order of the file, with their sides; a missing side is not named.
     */
    @Test
    void testRead()
    {
        final TileBlocks blocks = load("{\"name\": \"a\", \"rows\": [\"0 .\", \"1v 2\"], \"marks\": [\". 1\", \"a .\"],"
                                       + " \"sides\": {\"top\": \"sky\"}}, {\"name\": \"b\", \"rows\": [\"7\"]}");

        final TileBlock a = blocks.get(0);
        assertEquals("a", a.getName());
        assertEquals(2, a.getWidth());
        assertEquals(2, a.getHeight());
        assertEquals(0, a.getValue(0, 0));
        assertEquals(TileClasses.EMPTY_VALUE, a.getValue(1, 0));
        assertEquals(TileClasses.valueOf(1, TileOrientation.FLIP_VERTICAL), a.getValue(0, 1));
        assertEquals(1, a.getMarks(1, 0));
        assertEquals(0xa, a.getMarks(0, 1));
        assertEquals("sky", a.getSide(TileSides.TOP));
        assertNull(a.getSide(TileSides.LEFT));
        assertSame(blocks.get(1), blocks.find("b"));
    }

    /**
     * Every invalid cell, row or block is refused at its location.
     */
    @Test
    void testRefusals()
    {
        assertRefused("{\"name\": \"a\", \"rows\": [\"8\"]}", "at tx 0 outside the tileset levels/tiles.json");
        assertRefused("{\"name\": \"a\", \"rows\": [\"0 1\", \"0\"]}", "Row of 1 cells, expected 2");
        assertRefused("{\"name\": \"a\", \"rows\": [\"0\"]}, {\"name\": \"a\", \"rows\": [\"1\"]}",
                      "Block name given twice: a");
        assertRefused("{\"name\": \"a\", \"rows\": [\"1x\"]}", "Invalid cell at tx 0");
        assertRefused("{\"name\": \"a\", \"rows\": [\"01\"]}", "Invalid cell at tx 0");
        assertRefused("{\"name\": \"a\", \"rows\": [\"0 99999999999\"]}", "at tx 1");
        assertRefused("{\"name\": \"a\", \"rows\": [\"0 1\"], \"marks\": [\". g\"]}", "Invalid marks at tx 1");
        assertRefused("{\"name\": \"a\", \"rows\": [\"0 1\"], \"marks\": [\"01 .\"]}", "Invalid marks at tx 0");
        assertRefused("{\"name\": \"a\", \"rows\": [\"0 1\"], \"marks\": [\". 123456789\"]}", "Invalid marks at tx 1");
        assertRefused("{\"name\": \"a\", \"rows\": [\"0 1\"], \"marks\": [\". .\", \". .\"]}", "marks");
        assertRefused("{\"name\": \"a\", \"rows\": [\"0\"], \"sides\": {\"front\": \"x\"}}", "front");
        assertRefused("{\"name\": \"a\", \"rows\": [\"0\"], \"size\": 1}", "size");
        assertRefused("{\"name\": \"\", \"rows\": [\"0\"]}", "name");
        assertRefused("{\"rows\": [\"0\"]}", "name");
        assertRefused("{\"name\": \"a\", \"rows\": []}", "rows");
    }

    /**
     * The rows are counted before the cells are allocated: a long first row over many short ones is refused at the
     * first short row (ADR-0462).
     */
    @Test
    void testLongFirstRow()
    {
        final int side = 65_536;
        final String rows = "\"" + ". ".repeat(side - 1) + ".\"" + ", \".\"".repeat(side - 1);

        final DefinitionException exception = assertThrows(DefinitionException.class,
                                                           () -> load("{\"name\": \"a\", \"rows\": [" + rows + "]}"));

        assertTrue(exception.getMessage().startsWith("Row of 1 cells, expected 65536 (the width of the block)"),
                   exception.getMessage());
        assertEquals("$.blocks[0].rows[1]", exception.getPath());
    }

    /**
     * The header, the tileset key and the tileset are checked.
     */
    @Test
    void testTileset()
    {
        provider.put(BLOCKS,
                     utf8(HEADER.replace("levels/tiles", "levels/flat")
                          + "{\"name\": \"a\", \"rows\": [\"0 1d\"]}"
                          + END));
        final DefinitionException diagonal = assertThrows(DefinitionException.class, () -> loader.load(BLOCKS));
        assertTrue(diagonal.getMessage().contains("at tx 1"), diagonal.getMessage());
        provider.put(BLOCKS,
                     utf8(HEADER.replace("levels/tiles", "levels/flat")
                          + "{\"name\": \"a\", \"rows\": [\"0 1h\"]}"
                          + END));
        assertEquals(1, loader.load(BLOCKS).size());

        provider.put(BLOCKS, utf8(HEADER.replace("levels/tiles", "levels/missing") + END));
        assertThrows(ResourceException.class, () -> loader.load(BLOCKS));
        provider.put(BLOCKS, utf8(HEADER.replace("levels/tiles.json", "../tiles.json") + END));
        assertThrows(DefinitionException.class, () -> loader.load(BLOCKS));
        provider.put(BLOCKS, utf8(HEADER.replace("1,", "2,") + END));
        assertThrows(DefinitionException.class, () -> loader.load(BLOCKS));
        provider.put(BLOCKS, utf8(HEADER.replace("blocks\",", "tileset\",") + END));
        assertThrows(DefinitionException.class, () -> loader.load(BLOCKS));
        provider.put(BLOCKS, utf8(HEADER + END.replace("]", "], \"extra\": 1")));
        assertThrows(DefinitionException.class, () -> loader.load(BLOCKS));
        final ResourceKey none = new ResourceKey("levels/none.json");
        assertThrows(ResourceException.class, () -> loader.load(none));
    }

    /**
     * The loader, the writer and the schema refuse their invalid arguments; the published schema is the one read.
     */
    @Test
    void testArguments()
    {
        final Resources resources = new Resources(provider);
        assertThrows(IllegalArgumentException.class, () -> new TileBlocksLoader(null));
        assertThrows(IllegalArgumentException.class, () -> new TileBlocksLoader(resources, null));
        assertThrows(IllegalArgumentException.class, () -> loader.load(null));
        final TileBlocksWriter writer = new TileBlocksWriter();
        assertThrows(IllegalArgumentException.class, () -> writer.write(null));
        assertThrows(IllegalArgumentException.class, () -> new TileBlocks(null));
        assertSame(TileBlocksSchema.SCHEMA, TileBlocksLoader.getSchema());
        assertEquals(Configuration.FORMAT, TileBlocksLoader.getSchema().get(0).getName());
        assertEquals(1, new TileBlocksLoader(resources, new JsonReader()).load(save()).size());
    }

    /**
     * Saves a file of one block and returns its key.
     *
     * @return The key.
     */
    private ResourceKey save()
    {
        provider.put(BLOCKS, utf8(HEADER + "{\"name\": \"a\", \"rows\": [\"0\"]}" + END));
        return BLOCKS;
    }
}
