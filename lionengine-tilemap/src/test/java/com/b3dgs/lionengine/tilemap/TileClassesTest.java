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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.physics.TileSides;

/**
 * Tests of {@link TileClasses}: the values, the classes of a tileset in their order, the orientation applied to the
 * slopes and the sides, and the refusals (REQ-MAP-024, ADR-0434).
 */
final class TileClassesTest
{
    /** The maps of the test. */
    private LearntTiles tiles;
    /** The classes of the test tileset. */
    private TileClasses classes;

    /**
     * Creates the test.
     */
    TileClassesTest()
    {
        super();
    }

    /**
     * Creates the classes of the test tileset.
     */
    @BeforeEach
    void prepare()
    {
        tiles = new LearntTiles();
        classes = new TileClasses(tiles.map(".").getTileset());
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
     * A value is a tile times the number of orientations plus its orientation, the empty value {@code -1}.
     */
    @Test
    void testValues()
    {
        assertEquals(TileClasses.EMPTY_VALUE, TileClasses.valueOf(TileMap.EMPTY, TileOrientation.NONE));
        assertEquals(LearntTiles.HILL * TileOrientation.COUNT + TileOrientation.ROTATE_180,
                     TileClasses.valueOf(LearntTiles.HILL, TileOrientation.ROTATE_180));
        final int value = TileClasses.valueOf(LearntTiles.WALL, TileOrientation.FLIP_VERTICAL);
        assertEquals(LearntTiles.WALL, TileClasses.tileOf(value));
        assertEquals(TileOrientation.FLIP_VERTICAL, TileClasses.orientationOf(value));
        assertEquals(TileMap.EMPTY, TileClasses.tileOf(TileClasses.EMPTY_VALUE));
        assertEquals(TileOrientation.NONE, TileClasses.orientationOf(TileClasses.EMPTY_VALUE));
        assertEquals(TileMap.MAX_TILES * TileOrientation.COUNT - 1,
                     TileClasses.valueOf(TileMap.MAX_TILES - 1, TileOrientation.COUNT - 1));

        assertThrows(IllegalArgumentException.class, () -> TileClasses.valueOf(0, TileOrientation.COUNT));
        assertThrows(IllegalArgumentException.class, () -> TileClasses.valueOf(TileMap.EMPTY, 1));
        assertThrows(IllegalArgumentException.class, () -> TileClasses.valueOf(TileMap.MAX_TILES, 0));
        assertThrows(IllegalArgumentException.class, () -> TileClasses.valueOf(-2, 0));
    }

    /**
     * The classes are numbered empty first, then by the first value of each, by tile then orientation; the tiles
     * without collision, sides and marks are of the empty class.
     */
    @Test
    void testOrder()
    {
        assertEquals(LearntTiles.TILES, classes.getTilesetId());
        assertEquals(LearntTiles.COUNT, classes.getTileCount());
        assertEquals(LearntTiles.COUNT * TileOrientation.COUNT, classes.getValueCount());
        assertEquals(8, classes.getCount());
        assertEquals(TileClasses.EMPTY, classes.classOf(TileClasses.EMPTY_VALUE));
        assertEquals(TileClasses.EMPTY, classOf(LearntTiles.SKY, TileOrientation.NONE));
        assertEquals(TileClasses.EMPTY, classOf(LearntTiles.CLOUD, TileOrientation.ROTATE_90));
        assertEquals(1, classOf(LearntTiles.ROCK, TileOrientation.NONE));
        assertEquals(1, classOf(LearntTiles.GRASS, TileOrientation.FLIP_HORIZONTAL));
        assertEquals(2, classOf(LearntTiles.PLANK, TileOrientation.NONE));
        assertEquals(3, classOf(LearntTiles.HILL, TileOrientation.NONE));
        assertEquals(4, classOf(LearntTiles.HILL, TileOrientation.FLIP_HORIZONTAL));
        assertEquals(5, classOf(LearntTiles.WALL, TileOrientation.NONE));
        assertEquals(6, classOf(LearntTiles.WALL, TileOrientation.FLIP_HORIZONTAL));
        assertEquals(7, classOf(LearntTiles.SPIKE, TileOrientation.NONE));

        assertEquals(TileCollision.EMPTY, classes.getCollision(TileClasses.EMPTY));
        assertEquals(TileCollision.SOLID, classes.getCollision(1));
        assertEquals(TileCollision.ONE_WAY, classes.getCollision(2));
        assertEquals(LearntTiles.HURT, classes.getMarks(7));
        assertEquals(0, classes.getMarks(1));
    }

    /**
     * The horizontal flip swaps the heights of a slope and the left and right sides; the vertical and diagonal flips
     * change neither.
     */
    @Test
    void testOrientation()
    {
        assertEquals(TileCollision.SLOPE, classes.getCollision(3));
        assertEquals(0.0, classes.getSlopeLeft(3));
        assertEquals(1.0, classes.getSlopeRight(3));
        assertEquals(1.0, classes.getSlopeLeft(4));
        assertEquals(0.0, classes.getSlopeRight(4));
        assertEquals(3, classOf(LearntTiles.HILL, TileOrientation.FLIP_VERTICAL));
        assertEquals(3, classOf(LearntTiles.HILL, TileOrientation.FLIP_DIAGONAL));
        assertEquals(4, classOf(LearntTiles.HILL, TileOrientation.ROTATE_180));

        assertEquals(TileSides.LEFT, classes.getSides(5));
        assertEquals(TileSides.RIGHT, classes.getSides(6));
        assertEquals(5, classOf(LearntTiles.WALL, TileOrientation.FLIP_VERTICAL));
        assertEquals(6, classOf(LearntTiles.WALL, TileOrientation.ROTATE_270));
        assertEquals(TileSides.NONE, classes.getSides(1));
        assertEquals(0.0, classes.getSlopeLeft(1));
    }

    /**
     * The classes are read once: a later change of the tileset changes none.
     */
    @Test
    void testSnapshot()
    {
        final TileMap map = tiles.map(".");
        final TileClasses before = new TileClasses(map.getTileset());
        map.getTileset().setCollision(LearntTiles.SKY, TileCollision.SOLID);

        assertEquals(TileClasses.EMPTY, before.classOf(TileClasses.valueOf(LearntTiles.SKY, 0)));
        assertEquals(1, new TileClasses(map.getTileset()).classOf(TileClasses.valueOf(LearntTiles.SKY, 0)));
        assertTrue(before.isOf(map));
        assertFalse(before.isOf(tiles.map(LearntTiles.OTHER, ".")));
    }

    /**
     * A value or a class out of range, a {@code null} tileset and a closed map are refused.
     */
    @Test
    void testRefusals()
    {
        final int values = classes.getValueCount();
        final int count = classes.getCount();

        assertThrows(IllegalArgumentException.class, () -> classes.classOf(values));
        assertThrows(IllegalArgumentException.class, () -> classes.classOf(-2));
        assertThrows(IllegalArgumentException.class, () -> classes.getCollision(count));
        assertThrows(IllegalArgumentException.class, () -> classes.getSides(-1));
        assertThrows(IllegalArgumentException.class, () -> new TileClasses(null));
        final TileMap map = tiles.map(".");
        final Tileset tileset = map.getTileset();
        map.close();
        assertThrows(IllegalStateException.class, () -> new TileClasses(tileset));
    }

    /**
     * Returns the class of a tile with an orientation.
     *
     * @param tile The tile.
     * @param orientation The orientation.
     * @return The class.
     */
    private int classOf(int tile, int orientation)
    {
        return classes.classOf(TileClasses.valueOf(tile, orientation));
    }
}
