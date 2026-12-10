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
package com.b3dgs.lionengine.showcase.bog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.tilemap.AutoTileRules;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.Tileset;

/**
 * Tests the borders of the forest (ADR-0314): the 47 shapes of the forest made of 9 pieces, the inside and its 8
 * borders, placed by the auto-tiling of the forest layer; a felled tree updates its neighbours.
 */
final class ForestTest
{
    /** Size of a tile, in pixels. */
    private static final int TILE = 16;
    /** Size of the test layer, in cells. */
    private static final int SIZE = 10;
    /** The color of the bark of a trunk, {@code 0xAARRGGBB}. */
    private static final int BARK = 0xFF42_3226;
    /** The shape of the north border: every neighbour but those at the north. */
    private static final int NORTH = AutoTileRules.ALL
                                     & ~(AutoTileRules.NORTH | AutoTileRules.NORTH_EAST | AutoTileRules.NORTH_WEST);
    /** The shape of the south border: every neighbour but those at the south. */
    private static final int SOUTH = AutoTileRules.ALL
                                     & ~(AutoTileRules.SOUTH | AutoTileRules.SOUTH_EAST | AutoTileRules.SOUTH_WEST);

    /** The maps. */
    private Fixtures fixtures;
    /** The forest layer of the test. */
    private TileMap forest;
    /** The tileset of the forest. */
    private Tileset tileset;

    /**
     * Creates an empty forest layer over the tileset of the maps, with its rules.
     */
    @BeforeEach
    void open()
    {
        fixtures = new Fixtures();
        final Tileset model = fixtures.getMaps().getCrossing().getMap(Level.FOREST_LAYER).getTileset();
        forest = new TileMap(fixtures.getGroup(), model.getId(), SIZE, SIZE);
        tileset = forest.getTileset();
        tileset.setAutoTileRules(model.getAutoTileRules());
    }

    /**
     * Closes the layer and the maps.
     */
    @AfterEach
    void close()
    {
        forest.close();
        fixtures.close();
    }

    /**
     * Returns the alpha of a pixel of a tile.
     *
     * @param tile The tile.
     * @param x The column, from the left.
     * @param y The row, from the top.
     * @return The alpha.
     */
    private int alpha(int tile, int x, int y)
    {
        return pixel(tile, x, y) >>> 24;
    }

    /**
     * Returns a pixel of a tile.
     *
     * @param tile The tile.
     * @param x The column, from the left.
     * @param y The row, from the top.
     * @return The pixel, {@code 0xAARRGGBB}.
     */
    private int pixel(int tile, int x, int y)
    {
        final SpriteSheet sheet = tileset.getSheet();
        final Image image = sheet.getImage();
        return image.getPixel(sheet.getCellX(tile) - image.getTextureX() + x,
                              sheet.getCellY(tile) - image.getTextureY() + y);
    }

    /**
     * The inside of a forest is canopy everywhere; the north border is open at its top; the south border shows the
     * trunks under the canopy; a lone tree, the four corners, is open at its corners and shows its trunk.
     */
    @Test
    void testPieces()
    {
        final AutoTileRules rules = tileset.getAutoTileRules();
        final int inside = rules.match(AutoTileRules.ALL);
        for (int y = 0; y < TILE; y++)
        {
            for (int x = 0; x < TILE; x++)
            {
                assertEquals(0xFF, alpha(inside, x, y));
            }
        }
        final int north = rules.match(NORTH);
        assertEquals(0, alpha(north, TILE / 2, 0));
        assertEquals(0xFF, alpha(north, TILE / 2, TILE - 1));
        final int south = rules.match(SOUTH);
        assertEquals(0xFF, alpha(south, TILE / 2, 0));
        assertEquals(BARK, pixel(south, TILE / 2 - 1, TILE - 4));
        final int lone = rules.match(0);
        assertEquals(0, alpha(lone, 0, 0));
        assertEquals(0, alpha(lone, TILE - 1, 0));
        assertEquals(0xFF, alpha(lone, TILE / 2, TILE / 2 - 2));
        assertEquals(BARK, pixel(lone, TILE / 2 - 1, TILE - 4));
    }

    /**
     * The quarters of a shape are those of the pieces of their two sides: the north-west quarter of the north border
     * is the north-west quarter of a cell open at the north and the east, the south-east quarter of the north border is
     * the inside.
     */
    @Test
    void testQuarters()
    {
        final AutoTileRules rules = tileset.getAutoTileRules();
        final int north = rules.match(NORTH);
        final int northEast = rules.match(AutoTileRules.SOUTH | AutoTileRules.SOUTH_WEST | AutoTileRules.WEST);
        final int inside = rules.match(AutoTileRules.ALL);
        for (int y = 0; y < TILE / 2; y++)
        {
            for (int x = 0; x < TILE / 2; x++)
            {
                assertEquals(pixel(northEast, x, y), pixel(north, x, y));
                assertEquals(pixel(inside, x + TILE / 2, y + TILE / 2), pixel(north, x + TILE / 2, y + TILE / 2));
            }
        }
    }

    /**
     * A block of forest auto-tiled has its inside and its 8 borders, each of its own shape; a felled tree makes its
     * neighbours borders.
     */
    @Test
    void testBlock()
    {
        for (int y = 2; y <= 6; y++)
        {
            for (int x = 2; x <= 6; x++)
            {
                forest.set(x, y, Level.SHAPES - 1);
            }
        }
        forest.autoTile();
        final AutoTileRules rules = tileset.getAutoTileRules();
        final int inside = rules.match(AutoTileRules.ALL);
        assertEquals(inside, forest.get(4, 4));
        assertEquals(rules.match(NORTH), forest.get(4, 6));
        assertEquals(rules.match(SOUTH), forest.get(4, 2));
        final int[] corners =
        {
            forest.get(2, 6), forest.get(6, 6), forest.get(6, 2), forest.get(2, 2), forest.get(2, 4), forest.get(6, 4)
        };
        for (int i = 0; i < corners.length; i++)
        {
            assertNotEquals(inside, corners[i]);
            for (int j = i + 1; j < corners.length; j++)
            {
                assertNotEquals(corners[i], corners[j]);
            }
        }
        forest.destroy(4, 4);
        assertTrue(forest.isEmpty(4, 4));
        assertEquals(rules.match(AutoTileRules.ALL & ~AutoTileRules.SOUTH), forest.get(4, 5));
        assertNotEquals(inside, forest.get(4, 5));
        assertNotEquals(inside, forest.get(3, 3));
    }
}
