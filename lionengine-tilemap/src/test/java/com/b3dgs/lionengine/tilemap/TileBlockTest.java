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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.physics.TileSides;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Tests of {@link TileBlock} and {@link TileBlocks}: a block cut from a map with its marks, put into another and read
 * back, its named sides and the blocks that meet, the refusals (REQ-MAP-025, owner decision 2 A, ADR-0434).
 */
final class TileBlockTest
{
    /** A mark of a cell. */
    private static final int MARK = 1 << 5;

    /** The maps of the test. */
    private LearntTiles tiles;

    /**
     * Creates the test.
     */
    TileBlockTest()
    {
        super();
    }

    /**
     * Creates the sheets.
     */
    @BeforeEach
    void prepare()
    {
        tiles = new LearntTiles();
    }

    /**
     * Closes the maps.
     */
    @AfterEach
    void release()
    {
        tiles.close();
    }

    /**
     * A block cut with marks holds the values of the rectangle, empty included, and the own marks; put into another
     * map, every cell of its rectangle takes them, one notification per real change in the order of the visit.
     */
    @Test
    void testCutAndPut()
    {
        final TileMap source = tiles.map("2 5h .",
                                         "1 1 0");
        final TileMarks sourceMarks = new TileMarks(source);
        sourceMarks.set(1, 1, MARK);
        final TileBlock block = TileBlock.cut("hill", source, sourceMarks, 0, 0, 3, 2);

        assertEquals("hill", block.getName());
        assertEquals(3, block.getWidth());
        assertEquals(2, block.getHeight());
        assertEquals(TileClasses.valueOf(LearntTiles.GRASS, 0), block.getValue(0, 0));
        assertEquals(TileClasses.valueOf(LearntTiles.HILL, TileOrientation.FLIP_HORIZONTAL), block.getValue(1, 1));
        assertEquals(TileClasses.EMPTY_VALUE, block.getValue(2, 1));
        assertTrue(block.hasMarks());
        assertEquals(MARK, block.getMarks(1, 1));
        assertEquals(0, block.getMarks(0, 0));

        final TileMap target = tiles.map("3 3 3 3",
                                         "3 3 3 3",
                                         "3 1 0 3");
        final TileMarks targetMarks = new TileMarks(target);
        targetMarks.set(2, 1, MARK << 1);
        final List<String> changes = new ArrayList<>();
        target.setTileChangedListener((tx, ty, oldTile, newTile) -> changes.add(tx + "," + ty));
        block.put(target, targetMarks, 1, 0);

        assertEquals("3 3 3 3\n3 2 5h .\n3 1 1 0\n", LearntTiles.text(target));
        assertEquals(List.of("2,0", "3,0", "1,1", "2,1", "3,1"), changes);
        assertEquals(MARK, targetMarks.getOwn(2, 1));
        assertEquals(0, targetMarks.getOwn(1, 0));

        final TileBlock back = TileBlock.cut("hill", target, targetMarks, 1, 0, 3, 2);
        assertEquals(block, back);
        assertEquals(block.hashCode(), back.hashCode());
    }

    /**
     * A block cut without marks, or whose cells have no own mark, holds none; put without marks it changes no mark,
     * with marks it clears the own marks of its rectangle.
     */
    @Test
    void testWithoutMarks()
    {
        final TileMap source = tiles.map("0 1");
        final TileBlock plain = TileBlock.cut("plain", source, null, 0, 0, 2, 1);
        final TileBlock unmarked = TileBlock.cut("plain", source, new TileMarks(source), 0, 0, 2, 1);

        assertFalse(plain.hasMarks());
        assertEquals(0, plain.getMarks(1, 0));
        assertEquals(plain, unmarked);

        final TileMap target = tiles.map("2 2");
        final TileMarks marks = new TileMarks(target);
        marks.set(0, 0, MARK);
        plain.put(target, null, 0, 0);
        assertEquals(MARK, marks.getOwn(0, 0));
        plain.put(target, marks, 0, 0);
        assertEquals(0, marks.getOwn(0, 0));
        assertEquals("0 1\n", LearntTiles.text(target));
    }

    /**
     * Each side may carry a name; two blocks meet on two facing sides of the same name; a side named again replaces
     * it, {@code null} removes it, the block itself unchanged.
     */
    @Test
    void testSides()
    {
        final TileBlock base = new TileBlock("a", 1, 1, new int[]
        {
            0
        }, null);
        final TileBlock left = base.withSide(TileSides.RIGHT, "grass").withSide(TileSides.TOP, "sky");
        final TileBlock right = new TileBlock("b", 1, 1, new int[]
        {
            TileClasses.EMPTY_VALUE
        }, null).withSide(TileSides.LEFT, "grass").withSide(TileSides.BOTTOM, "rock");

        assertNull(base.getSide(TileSides.RIGHT));
        assertEquals("grass", left.getSide(TileSides.RIGHT));
        assertTrue(left.meets(TileSides.RIGHT, right));
        assertTrue(right.meets(TileSides.LEFT, left));
        assertFalse(left.meets(TileSides.LEFT, right));
        assertFalse(left.meets(TileSides.TOP, right));
        assertFalse(base.meets(TileSides.BOTTOM, right));
        assertNull(left.withSide(TileSides.TOP, null).getSide(TileSides.TOP));
        assertEquals("sky", left.getSide(TileSides.TOP));
        assertNotEquals(base, left);
        assertNotEquals(base, right);
        assertNotEquals(base, new Object());
        assertEquals(base, base.withSide(TileSides.LEFT, null));
        assertTrue(base.toString().contains("a"));

        assertThrows(IllegalArgumentException.class, () -> base.getSide(TileSides.LEFT | TileSides.TOP));
        assertThrows(IllegalArgumentException.class, () -> base.getSide(TileSides.NONE));
        assertThrows(IllegalArgumentException.class, () -> base.getSide(1 << 4));
        assertThrows(IllegalArgumentException.class, () -> base.withSide(TileSides.LEFT, ""));
        final String tooLong = "x".repeat(65);
        assertThrows(IllegalArgumentException.class, () -> base.withSide(TileSides.LEFT, tooLong));
        assertThrows(IllegalArgumentException.class, () -> base.meets(TileSides.LEFT, null));
    }

    /**
     * A name of another length, a size not positive, values or marks of another number, a value below the empty value
     * and a cell outside the block are refused.
     */
    @Test
    void testRefusals()
    {
        final int[] one =
        {
            0
        };
        final int[] two =
        {
            0, 0
        };
        final int[] low =
        {
            -2
        };
        final String longName = "x".repeat(TileBlock.MAX_NAME + 1);

        assertThrows(IllegalArgumentException.class, () -> new TileBlock(null, 1, 1, one, null));
        assertThrows(IllegalArgumentException.class, () -> new TileBlock("", 1, 1, one, null));
        assertThrows(IllegalArgumentException.class, () -> new TileBlock(longName, 1, 1, one, null));
        assertThrows(IllegalArgumentException.class, () -> new TileBlock("a", 0, 1, one, null));
        assertThrows(IllegalArgumentException.class, () -> new TileBlock("a", 1, 0, one, null));
        assertThrows(IllegalArgumentException.class, () -> new TileBlock("a", 1, 1, two, null));
        assertThrows(IllegalArgumentException.class, () -> new TileBlock("a", 1, 1, null, null));
        assertThrows(IllegalArgumentException.class, () -> new TileBlock("a", 1, 1, low, null));
        assertThrows(IllegalArgumentException.class, () -> new TileBlock("a", 1, 1, one, two));
        final TileBlock block = new TileBlock("a", 1, 1, one, one);
        assertThrows(IndexOutOfBoundsException.class, () -> block.getValue(1, 0));
        assertThrows(IndexOutOfBoundsException.class, () -> block.getValue(0, -1));
        assertThrows(IndexOutOfBoundsException.class, () -> block.getMarks(-1, 0));
        assertThrows(IndexOutOfBoundsException.class, () -> block.getMarks(0, 1));
        assertFalse(block.hasMarks());
    }

    /**
     * A cut or a put with a {@code null}, closed or too small map, marks of another map, a tile outside the tileset or
     * a diagonal flip on tiles not square is refused, nothing changed.
     */
    @Test
    void testMapRefusals()
    {
        final TileMap map = tiles.map("0 0",
                                      "0 0");
        final TileMap other = tiles.map("0");
        final TileMarks otherMarks = new TileMarks(other);
        final TileMap closed = tiles.map("0");
        closed.close();
        final TileBlock wide = new TileBlock("wide", 3, 1, new int[]
        {
            0, 0, 0
        }, null);
        final TileBlock outside = new TileBlock("outside", 1, 1, new int[]
        {
            TileClasses.valueOf(LearntTiles.COUNT, 0)
        }, null);

        assertThrows(IllegalArgumentException.class, () -> TileBlock.cut("a", null, null, 0, 0, 1, 1));
        assertThrows(IllegalStateException.class, () -> TileBlock.cut("a", closed, null, 0, 0, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> TileBlock.cut("a", map, otherMarks, 0, 0, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> TileBlock.cut("", map, null, 0, 0, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> TileBlock.cut("a", map, null, 0, 0, 0, 1));
        assertThrows(IndexOutOfBoundsException.class, () -> TileBlock.cut("a", map, null, 1, 0, 2, 1));
        assertThrows(IllegalArgumentException.class, () -> wide.put(null, null, 0, 0));
        assertThrows(IllegalStateException.class, () -> wide.put(closed, null, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> wide.put(map, otherMarks, 0, 0));
        assertThrows(IndexOutOfBoundsException.class, () -> wide.put(map, null, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> outside.put(map, null, 0, 0));
        assertEquals("0 0\n0 0\n", LearntTiles.text(map));
    }

    /**
     * The blocks keep their order and refuse a {@code null} block, a name given twice and a {@code null} tileset.
     */
    @Test
    void testBlocks()
    {
        final ResourceKey key = new ResourceKey("tiles/learnt.json");
        final TileBlocks blocks = new TileBlocks(key);
        final TileBlock first = new TileBlock("first", 1, 1, new int[]
        {
            0
        }, null);
        final TileBlock second = new TileBlock("second", 1, 1, new int[]
        {
            1
        }, null);
        blocks.add(first);
        blocks.add(second);

        assertSame(key, blocks.getTileset());
        assertEquals(2, blocks.size());
        assertSame(first, blocks.get(0));
        assertSame(second, blocks.get("second"));
        assertNull(blocks.get("third"));
        assertThrows(IllegalArgumentException.class, () -> blocks.add(first));
        assertThrows(IllegalArgumentException.class, () -> blocks.add(null));
        assertThrows(IllegalArgumentException.class, () -> new TileBlocks(null));
        assertThrows(IndexOutOfBoundsException.class, () -> blocks.get(2));
        assertEquals(2, blocks.size());
    }
}
