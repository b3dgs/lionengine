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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the tile collision of {@link TileMap}: the collision property of the {@link Tileset}, the world placement
 * and the shape query (boxes at the edges, partial overlap, outside the map, origin and tile size, order, collision
 * after set, clear and destroy) (REQ-MAP-008, REQ-MAP-002, ADR-0028, ADR-0090).
 */
final class TileMapCollisionTest
{
    /** Key of the tileset image: 2 by 2 tiles of 1 pixel. */
    private static final ResourceKey IMAGE = new ResourceKey("tiles/ground.png");
    /** Id of the tileset sheet. */
    private static final ResourceKey TILES = new ResourceKey("tiles/ground.tsj");
    /** Width of the map in tiles. */
    private static final int WIDTH = 4;
    /** Height of the map in tiles. */
    private static final int HEIGHT = 3;
    /** A solid tile. */
    private static final int ROCK = 0;
    /** A tile left empty in collision. */
    private static final int GRASS = 1;
    /** A one-way platform tile. */
    private static final int PLANK = 2;
    /** A marker value no cell has. */
    private static final double MARKER = 99.0;

    /** The scene's handle on the sheet group. */
    private SheetGroup group;
    /** The map, 4 by 3 tiles, full of {@link #ROCK}. */
    private TileMap map;
    /** The result buffer, eight boxes holding the marker. */
    private Box[] results;

    /**
     * Creates the test.
     */
    TileMapCollisionTest()
    {
        super();
    }

    /**
     * Prepares a group holding the tileset, a 4 by 3 map full of {@link #ROCK}, solid, and a buffer of eight boxes.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(2, 2, new int[4]).write());
        group = new SheetGroup(new ImageCache(new Resources(provider), new RecordingBackend()));
        group.add(TILES, IMAGE, new SheetGrid(1, 1));
        map = new TileMap(group, TILES, WIDTH, HEIGHT);
        map.getTileset().setCollision(ROCK, TileCollision.SOLID);
        for (int ty = 0; ty < HEIGHT; ty++)
        {
            for (int tx = 0; tx < WIDTH; tx++)
            {
                map.set(tx, ty, ROCK);
            }
        }
        results = new Box[8];
        for (int i = 0; i < results.length; i++)
        {
            results[i] = new Box(MARKER, MARKER, 1.0, 1.0);
        }
    }

    /**
     * Closes the map and releases the group.
     */
    @AfterEach
    void close()
    {
        map.close();
        group.release();
    }

    /**
     * Queries an area.
     *
     * @param x The center of the area, in meters.
     * @param y The center of the area, in meters.
     * @param width The width of the area, in meters.
     * @param height The height of the area, in meters.
     * @return The number of found cells.
     */
    private int query(double x, double y, double width, double height)
    {
        return map.query(new Box(x, y, width, height), results);
    }

    /**
     * Checks a written box.
     *
     * @param index The index in the results.
     * @param x The expected center.
     * @param y The expected center.
     * @param size The expected side.
     */
    private void assertBox(int index, double x, double y, double size)
    {
        assertEquals(x, results[index].getX(), "x of " + index);
        assertEquals(y, results[index].getY(), "y of " + index);
        assertEquals(size, results[index].getWidth(), "width of " + index);
        assertEquals(size, results[index].getHeight(), "height of " + index);
    }

    /**
     * Checks that the boxes from an index on hold the marker.
     *
     * @param from The first unwritten index.
     */
    private void assertUnwritten(int from)
    {
        for (int i = from; i < results.length; i++)
        {
            assertEquals(MARKER, results[i].getX(), "x of " + i);
        }
    }

    /**
     * Every tile is empty in collision by default; a tile set solid is solid, set empty again empty.
     */
    @Test
    void testCollisionProperty()
    {
        final Tileset tileset = map.getTileset();
        assertSame(TileCollision.SOLID, tileset.getCollision(ROCK));
        for (int tile = 1; tile < tileset.getTileCount(); tile++)
        {
            assertSame(TileCollision.EMPTY, tileset.getCollision(tile));
        }

        tileset.setCollision(3, TileCollision.SOLID);
        assertSame(TileCollision.SOLID, tileset.getCollision(3));
        tileset.setCollision(3, TileCollision.EMPTY);
        assertSame(TileCollision.EMPTY, tileset.getCollision(3));
    }

    /**
     * A tile outside the tileset, {@code EMPTY} included, and a {@code null} property are refused; nothing changes.
     *
     * @param tile The tile.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        TileMap.EMPTY, -2, 4, Integer.MAX_VALUE, Integer.MIN_VALUE
    })
    void testCollisionRefusedTile(int tile)
    {
        final Tileset tileset = map.getTileset();

        assertThrows(IllegalArgumentException.class, () -> tileset.getCollision(tile));
        assertThrows(IllegalArgumentException.class, () -> tileset.setCollision(tile, TileCollision.SOLID));
    }

    /**
     * A {@code null} property is refused and the tile keeps its property.
     */
    @Test
    void testCollisionRefusedNull()
    {
        final Tileset tileset = map.getTileset();

        assertThrows(IllegalArgumentException.class, () -> tileset.setCollision(ROCK, null));
        assertSame(TileCollision.SOLID, tileset.getCollision(ROCK));
    }

    /**
     * The default placement: origin {@code (0, 0)}, 1 m per tile.
     */
    @Test
    void testDefaultPlacement()
    {
        assertEquals(0.0, map.getOriginX());
        assertEquals(0.0, map.getOriginY());
        assertEquals(TileMap.DEFAULT_TILE_SIZE, map.getTileSize());
        assertEquals(1.0, TileMap.DEFAULT_TILE_SIZE);
    }

    /**
     * A placement is kept as given.
     */
    @Test
    void testPlacement()
    {
        map.setPlacement(-2.5, 7.0, 0.25);

        assertEquals(-2.5, map.getOriginX());
        assertEquals(7.0, map.getOriginY());
        assertEquals(0.25, map.getTileSize());
    }

    /**
     * A placement that is not finite, a tile size that is not positive, and an edge of the map that is not finite are
     * refused; the placement is unchanged.
     *
     * @param originX The origin.
     * @param originY The origin.
     * @param tileSize The tile size.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "NaN, 0, 1", "Infinity, 0, 1", "-Infinity, 0, 1", "0, NaN, 1", "0, Infinity, 1", "0, 0, NaN", "0, 0, Infinity",
        "0, 0, 0", "0, 0, -0.0", "0, 0, -1", "1.7976931348623157E308, 0, 1.0E300",
        "0, 1.7976931348623157E308, 1.0E300", "0, 0, 1.0E308"
    })
    void testPlacementRefused(double originX, double originY, double tileSize)
    {
        map.setPlacement(1.0, 2.0, 0.5);

        assertThrows(IllegalArgumentException.class, () -> map.setPlacement(originX, originY, tileSize));

        assertEquals(1.0, map.getOriginX());
        assertEquals(2.0, map.getOriginY());
        assertEquals(0.5, map.getTileSize());
    }

    /**
     * A query writes one box per solid cell overlapping the area, rows from the bottom up, each row from the left; the
     * rest of the buffer is unchanged.
     */
    @Test
    void testOrder()
    {
        assertEquals(6, query(1.75, 1.0, 2.5, 1.5));

        assertBox(0, 0.5, 0.5, 1.0);
        assertBox(1, 1.5, 0.5, 1.0);
        assertBox(2, 2.5, 0.5, 1.0);
        assertBox(3, 0.5, 1.5, 1.0);
        assertBox(4, 1.5, 1.5, 1.0);
        assertBox(5, 2.5, 1.5, 1.0);
        assertUnwritten(6);
    }

    /**
     * A partial overlap of a cell finds it; an area inside one cell finds that cell only.
     */
    @Test
    void testPartialOverlap()
    {
        assertEquals(1, query(2.5, 1.5, 0.1, 0.1));
        assertBox(0, 2.5, 1.5, 1.0);

        assertEquals(4, query(2.0, 2.0, 0.2, 0.2));
        assertBox(0, 1.5, 1.5, 1.0);
        assertBox(1, 2.5, 1.5, 1.0);
        assertBox(2, 1.5, 2.5, 1.0);
        assertBox(3, 2.5, 2.5, 1.0);
    }

    /**
     * The cells at each edge and corner of the map are found; a cell that only touches the area is not.
     */
    @Test
    void testEdges()
    {
        assertEquals(1, query(0.25, 0.25, 0.5, 0.5));
        assertBox(0, 0.5, 0.5, 1.0);
        assertEquals(1, query(3.75, 2.75, 0.5, 0.5));
        assertBox(0, 3.5, 2.5, 1.0);
        assertEquals(1, query(0.25, 2.75, 0.5, 0.5));
        assertBox(0, 0.5, 2.5, 1.0);
        assertEquals(1, query(3.75, 0.25, 0.5, 0.5));
        assertBox(0, 3.5, 0.5, 1.0);

        // Exactly one cell: its neighbors only touch it.
        assertEquals(1, query(1.5, 1.5, 1.0, 1.0));
        assertBox(0, 1.5, 1.5, 1.0);
    }

    /**
     * An area partly outside the map finds only the cells inside; an area outside the map, touching it or not, finds
     * nothing; an area larger than the map finds every cell.
     */
    @Test
    void testOutside()
    {
        assertEquals(0, query(-0.5, 1.5, 1.0, 1.0));
        assertEquals(0, query(4.5, 1.5, 1.0, 1.0));
        assertEquals(0, query(1.5, -0.5, 1.0, 1.0));
        assertEquals(0, query(1.5, 3.5, 1.0, 1.0));
        assertEquals(0, query(-10.0, -10.0, 1.0, 1.0));
        assertEquals(0, query(1.0E300, -1.0E300, 1.0, 1.0));
        assertUnwritten(0);

        assertEquals(2, query(-1.0, 1.0, 3.0, 0.5));
        assertBox(0, 0.5, 0.5, 1.0);
        assertBox(1, 0.5, 1.5, 1.0);
        assertEquals(1, query(4.0, 3.0, 1.0, 1.0));
        assertBox(0, 3.5, 2.5, 1.0);

        assertEquals(WIDTH * HEIGHT, query(2.0, 1.5, 1.0E300, 1.0E300));
        assertEquals(WIDTH * HEIGHT, query(0.0, 0.0, Double.MAX_VALUE, Double.MAX_VALUE));
    }

    /**
     * The placement moves and scales the boxes; an area inside each cell finds that cell only, despite the rounding of
     * a tile size that is not a power of two.
     */
    @Test
    void testPlacementBoxes()
    {
        map.setPlacement(-2.0, 10.0, 0.5);

        assertEquals(0, query(0.5, 0.5, 1.0, 1.0));
        assertEquals(1, query(-1.9, 10.1, 0.01, 0.01));
        assertBox(0, -1.75, 10.25, 0.5);
        assertEquals(1, query(-0.25, 11.5, 0.2, 0.2));
        assertBox(0, -0.25, 11.25, 0.5);
        assertEquals(2, query(-0.25, 11.0, 0.2, 0.2));
        assertBox(0, -0.25, 10.75, 0.5);
        assertBox(1, -0.25, 11.25, 0.5);

        map.setPlacement(0.1, 0.3, 0.1);
        for (int ty = 0; ty < HEIGHT; ty++)
        {
            for (int tx = 0; tx < WIDTH; tx++)
            {
                final double x = 0.1 + (tx + 0.5) * 0.1;
                final double y = 0.3 + (ty + 0.5) * 0.1;
                assertEquals(1, query(x, y, 0.05, 0.05), tx + ", " + ty);
                assertBox(0, x, y, 0.1);
            }
        }
    }

    /**
     * A cell whose tile is empty in collision, and an empty cell, are not found; changing the property of a tile
     * changes every cell holding it at the next query.
     */
    @Test
    void testEmptyCollision()
    {
        map.set(1, 0, GRASS);
        map.clear(2, 0);

        assertEquals(2, query(2.0, 0.5, 4.0, 0.5));
        assertBox(0, 0.5, 0.5, 1.0);
        assertBox(1, 3.5, 0.5, 1.0);

        map.getTileset().setCollision(GRASS, TileCollision.SOLID);
        assertEquals(3, query(2.0, 0.5, 4.0, 0.5));
        assertBox(1, 1.5, 0.5, 1.0);

        map.getTileset().setCollision(ROCK, TileCollision.EMPTY);
        assertEquals(1, query(2.0, 0.5, 4.0, 0.5));
        assertBox(0, 1.5, 0.5, 1.0);
    }

    /**
     * Collision follows each change at once: set, clear, destroy and the neighbor updates of the auto-tiling rules
     * (REQ-MAP-002).
     */
    @Test
    void testAfterChanges()
    {
        final Box cell = new Box(1.5, 1.5, 0.5, 0.5);
        assertEquals(1, map.query(cell, results));

        map.clear(1, 1);
        assertEquals(0, map.query(cell, results));
        map.set(1, 1, GRASS);
        assertEquals(0, map.query(cell, results));
        map.set(1, 1, ROCK);
        assertEquals(1, map.query(cell, results));
        map.destroy(1, 1);
        assertEquals(0, map.query(cell, results));

        // The neighbors of a destroyed cell become grass, empty in collision.
        map.getTileset().setAutoTileRules(new AutoTileRules.Builder().add(0, 0, GRASS).build());
        map.destroy(2, 1);
        assertEquals(3, query(2.0, 1.5, 4.0, 3.0));
        assertBox(0, 0.5, 0.5, 1.0);
        assertBox(1, 0.5, 1.5, 1.0);
        assertBox(2, 0.5, 2.5, 1.0);
    }

    /**
     * The count is returned beyond the buffer, which receives the first found cells.
     */
    @Test
    void testCountBeyondBuffer()
    {
        final Box[] small =
        {
            new Box(MARKER, MARKER, 1.0, 1.0)
        };

        assertEquals(WIDTH * HEIGHT, map.query(new Box(2.0, 1.5, 4.0, 3.0), small));
        assertEquals(0.5, small[0].getX());
        assertEquals(0.5, small[0].getY());
        assertEquals(WIDTH * HEIGHT, map.query(new Box(2.0, 1.5, 4.0, 3.0), new Box[0]));
    }

    /**
     * The query reads the map from the tile-changed listener.
     */
    @Test
    void testQueryFromListener()
    {
        final int[] found = new int[1];
        map.setTileChangedListener((tx, ty, oldTile, newTile) -> found[0] = query(tx + 0.5, ty + 0.5, 0.5, 0.5));

        map.clear(0, 0);
        assertEquals(0, found[0]);
        map.set(0, 0, ROCK);
        assertEquals(1, found[0]);
    }

    /**
     * The one-way cells are found by the platform query only, with the rules of the solid query: rows from the bottom
     * up, the strict overlap, the area clipped to the map; the solid query skips them, and a property change applies
     * to the next query (REQ-MAP-009, ADR-0132).
     */
    @Test
    void testPlatforms()
    {
        map.getTileset().setCollision(PLANK, TileCollision.ONE_WAY);
        map.set(2, 1, PLANK);
        map.set(0, 2, PLANK);
        map.set(3, 2, PLANK);

        assertEquals(3, map.queryPlatforms(new Box(2.0, 1.5, 6.0, 4.0), results));
        assertBox(0, 2.5, 1.5, 1.0);
        assertBox(1, 0.5, 2.5, 1.0);
        assertBox(2, 3.5, 2.5, 1.0);
        assertUnwritten(3);
        assertEquals(9, query(2.0, 1.5, 6.0, 4.0));

        assertEquals(0, map.queryPlatforms(new Box(2.5, 2.25, 1.0, 0.5), results));
        assertEquals(0, map.queryPlatforms(new Box(2.5, 3.5, 1.0, 1.0), results));

        map.getTileset().setCollision(PLANK, TileCollision.SOLID);

        assertEquals(0, map.queryPlatforms(new Box(2.0, 1.5, 6.0, 4.0), results));
        assertEquals(12, query(2.0, 1.5, 6.0, 4.0));
    }

    /**
     * A {@code null} argument is refused; a closed map refuses the query, the placement and the collision property,
     * before the arguments.
     */
    @Test
    void testRefused()
    {
        final Box area = new Box(1.0, 1.0, 1.0, 1.0);
        assertThrows(IllegalArgumentException.class, () -> map.query(null, results));
        assertThrows(IllegalArgumentException.class, () -> map.query(area, null));
        assertThrows(IllegalArgumentException.class, () -> map.queryPlatforms(null, results));
        assertThrows(IllegalArgumentException.class, () -> map.queryPlatforms(area, null));

        final Tileset tileset = map.getTileset();
        map.close();

        assertThrows(IllegalStateException.class, () -> map.query(null, null));
        assertThrows(IllegalStateException.class, () -> map.queryPlatforms(null, null));
        assertThrows(IllegalStateException.class, () -> map.setPlacement(0.0, 0.0, 1.0));
        assertThrows(IllegalStateException.class, map::getOriginX);
        assertThrows(IllegalStateException.class, map::getOriginY);
        assertThrows(IllegalStateException.class, map::getTileSize);
        assertThrows(IllegalStateException.class, () -> tileset.getCollision(ROCK));
        assertThrows(IllegalStateException.class, () -> tileset.setCollision(ROCK, null));
        assertTrue(map.isClosed());
    }
}
