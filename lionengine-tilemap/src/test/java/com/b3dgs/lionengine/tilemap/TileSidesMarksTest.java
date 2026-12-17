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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.SidedBox;
import com.b3dgs.lionengine.physics.TileSides;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the sides and the marks of the tiles of a {@link Tileset}, of the side query of {@link TileMap} and of
 * {@link TileMarks}: the checks of the sides by collision, the sides cleared by a new collision, the horizontal flip of
 * the sides of a cell, the own marks of a cell beside those of its tile, a map placed elsewhere and the closed map
 * (REQ-MAP-021, REQ-MAP-023, ADR-0424).
 */
final class TileSidesMarksTest
{
    /** Key of the tileset image: 4 by 1 tiles of 1 pixel. */
    private static final ResourceKey IMAGE = new ResourceKey("tiles/sided.png");
    /** Id of the tileset sheet. */
    private static final ResourceKey TILES = new ResourceKey("tiles/sided.tsj");
    /** Tiles of the tileset. */
    private static final int TILE_COUNT = 4;
    /** Columns of the map. */
    private static final int WIDTH = 4;
    /** Rows of the map. */
    private static final int HEIGHT = 3;
    /** The solid tile. */
    private static final int ROCK = 0;
    /** The one-way tile. */
    private static final int PLANK = 1;
    /** The slope tile. */
    private static final int HILL = 2;
    /** The sided tile. */
    private static final int WALL = 3;
    /** The mark 31. */
    private static final int HIGHEST = 1 << 31;

    /** The group of the sheet. */
    private SheetGroup group;
    /** The map. */
    private TileMap map;
    /** The tileset of the map. */
    private Tileset tileset;

    /**
     * Creates the test.
     */
    TileSidesMarksTest()
    {
        super();
    }

    /**
     * Creates a map of 4 by 3 cells of 1 m and its tileset: a solid, a one-way, a slope and an empty tile.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(TILE_COUNT, 1, new int[TILE_COUNT]).write());
        group = new SheetGroup(new ImageCache(new Resources(provider), new RecordingBackend()));
        group.add(TILES, IMAGE, new SheetGrid(1, 1));
        map = new TileMap(group, TILES, WIDTH, HEIGHT);
        tileset = map.getTileset();
        tileset.setCollision(ROCK, TileCollision.SOLID);
        tileset.setCollision(PLANK, TileCollision.ONE_WAY);
        tileset.setSlope(HILL, -1.0, 2.0);
    }

    /**
     * Closes the map and releases the group.
     */
    @AfterEach
    void release()
    {
        map.close();
        group.release();
    }

    /**
     * The sides of an empty or a slope tile are kept, a solid or one-way tile takes none, a slope takes no top, and a
     * mask outside {@link TileSides} is refused; nothing changes on a refusal.
     */
    @Test
    void testSides()
    {
        tileset.setSides(WALL, TileSides.LEFT | TileSides.TOP);
        tileset.setSides(HILL, TileSides.LEFT | TileSides.BOTTOM);
        tileset.setSides(ROCK, TileSides.NONE);

        assertEquals(TileSides.LEFT | TileSides.TOP, tileset.getSides(WALL));
        assertEquals(TileSides.LEFT | TileSides.BOTTOM, tileset.getSides(HILL));
        assertEquals(TileSides.NONE, tileset.getSides(ROCK));
        assertEquals("Sides of a solid or one-way tile are fixed: 0",
                     assertThrows(IllegalArgumentException.class,
                                  () -> tileset.setSides(ROCK, TileSides.LEFT)).getMessage());
        assertEquals("Sides of a solid or one-way tile are fixed: 1",
                     assertThrows(IllegalArgumentException.class,
                                  () -> tileset.setSides(PLANK, TileSides.ALL)).getMessage());
        assertEquals("Top side on a slope tile: 2",
                     assertThrows(IllegalArgumentException.class,
                                  () -> tileset.setSides(HILL, TileSides.TOP)).getMessage());
        assertEquals("Sides are not a mask of TileSides: 16",
                     assertThrows(IllegalArgumentException.class, () -> tileset.setSides(WALL, 16)).getMessage());
        assertThrows(IllegalArgumentException.class, () -> tileset.setSides(WALL, -1));
        assertThrows(IllegalArgumentException.class, () -> tileset.setSides(TILE_COUNT, TileSides.LEFT));
        assertThrows(IllegalArgumentException.class, () -> tileset.getSides(TileMap.EMPTY));
        assertEquals(TileSides.LEFT | TileSides.TOP, tileset.getSides(WALL));
        assertEquals(TileSides.LEFT | TileSides.BOTTOM, tileset.getSides(HILL));
    }

    /**
     * A new collision or a new slope clears the sides of a tile.
     */
    @Test
    void testSidesCleared()
    {
        tileset.setSides(WALL, TileSides.ALL);
        tileset.setSides(HILL, TileSides.RIGHT);

        tileset.setCollision(WALL, TileCollision.EMPTY);
        tileset.setSlope(HILL, 0.0, 1.0);

        assertEquals(TileSides.NONE, tileset.getSides(WALL));
        assertEquals(TileSides.NONE, tileset.getSides(HILL));
    }

    /**
     * The side query finds the sided cells only, a slope tile with sides included, as boxes of the cell with the sides
     * of their tile, the left and the right swapped by the horizontal flip only, in the world placement of the map.
     */
    @Test
    void testQuerySides()
    {
        tileset.setSides(WALL, TileSides.LEFT | TileSides.TOP);
        tileset.setSides(HILL, TileSides.RIGHT);
        map.set(0, 0, ROCK);
        map.set(1, 0, PLANK);
        map.set(2, 0, WALL);
        map.set(3, 0, WALL, TileOrientation.FLIP_HORIZONTAL);
        map.set(0, 1, WALL, TileOrientation.FLIP_VERTICAL);
        map.set(1, 1, HILL, TileOrientation.ROTATE_180);
        map.setPlacement(-2.0, 1.0, 2.0);
        final SidedBox[] results =
        {
            new SidedBox(), new SidedBox(), new SidedBox(), new SidedBox(), new SidedBox()
        };

        final int count = map.querySides(new Box(0.0, 3.0, 20.0, 20.0), results);

        assertEquals(4, count);
        assertSided(results[0], 3.0, 2.0, TileSides.LEFT | TileSides.TOP);
        assertSided(results[1], 5.0, 2.0, TileSides.RIGHT | TileSides.TOP);
        assertSided(results[2], -1.0, 4.0, TileSides.LEFT | TileSides.TOP);
        assertSided(results[3], 1.0, 4.0, TileSides.LEFT);
        assertEquals(0.0, results[4].getWidth());
        assertEquals(1, map.querySides(new Box(3.0, 2.0, 1.0, 1.0), results));
        assertEquals(0, map.querySides(new Box(30.0, 2.0, 1.0, 1.0), results));
        final Box area = new Box();
        assertThrows(IllegalArgumentException.class, () -> map.querySides(null, results));
        assertThrows(IllegalArgumentException.class, () -> map.querySides(area, null));
    }

    /**
     * Checks a found cell.
     *
     * @param box The found cell.
     * @param x The expected center x.
     * @param y The expected center y.
     * @param sides The expected sides.
     */
    private static void assertSided(SidedBox box, double x, double y, int sides)
    {
        assertEquals(x, box.getX(), 1e-12);
        assertEquals(y, box.getY(), 1e-12);
        assertEquals(2.0, box.getWidth());
        assertEquals(2.0, box.getHeight());
        assertEquals(sides, box.getSides());
    }

    /**
     * The marks of a tile are kept and any mask is accepted.
     */
    @Test
    void testTileMarks()
    {
        tileset.setMarks(WALL, HIGHEST | 1);
        tileset.setMarks(ROCK, -1);

        assertEquals(HIGHEST | 1, tileset.getMarks(WALL));
        assertEquals(-1, tileset.getMarks(ROCK));
        assertEquals(0, tileset.getMarks(PLANK));
        assertThrows(IllegalArgumentException.class, () -> tileset.setMarks(TILE_COUNT, 1));
        assertThrows(IllegalArgumentException.class, () -> tileset.getMarks(-2));
    }

    /**
     * The marks of a cell are its own marks and those of its tile; adding, removing and setting change the own marks
     * only; setting a tile or destroying it keeps the own marks.
     */
    @Test
    void testCellMarks()
    {
        final TileMarks marks = new TileMarks(map);
        tileset.setMarks(WALL, 2);
        map.set(1, 2, WALL);

        marks.add(1, 2, 1 | 4);
        marks.remove(1, 2, 4 | 8);
        marks.add(3, 0, HIGHEST);

        assertSame(map, marks.getMap());
        assertEquals(1, marks.getOwn(1, 2));
        assertEquals(1 | 2, marks.get(1, 2));
        assertEquals(HIGHEST, marks.get(3, 0));
        assertEquals(1 | 2, marks.getMarks(1.5, 2.5));
        assertEquals(1 | 2, marks.getMarks(1.0, 2.0));
        assertEquals(0, marks.getMarks(2.0, 2.5));
        map.set(1, 2, TileMap.EMPTY);
        assertEquals(1, marks.get(1, 2));
        marks.set(1, 2, 0);
        assertEquals(0, marks.get(1, 2));
        map.set(1, 2, WALL);
        assertEquals(2, marks.get(1, 2));
        marks.set(1, 2, 8);
        map.set(1, 2, WALL, TileOrientation.ROTATE_90);
        assertEquals(8 | 2, marks.get(1, 2));
        map.destroy(1, 2);
        assertEquals(8, marks.get(1, 2));
        assertEquals(8, marks.getOwn(1, 2));
    }

    /**
     * A map placed elsewhere places its marked cells, a point outside or not a number has none, and the query clips
     * the area to the map.
     */
    @Test
    void testPlacedMarks()
    {
        final TileMarks marks = new TileMarks(map);
        marks.set(0, 0, 1);
        marks.set(3, 2, 1);
        map.setPlacement(-2.0, 1.0, 2.0);
        final Box[] results =
        {
            new Box(), new Box(), new Box()
        };

        assertEquals(1, marks.getMarks(-2.0, 1.0));
        assertEquals(0, marks.getMarks(-2.1, 1.0));
        assertEquals(1, marks.getMarks(5.9, 6.9));
        assertEquals(0, marks.getMarks(6.0, 6.9));
        assertEquals(0, marks.getMarks(Double.NaN, 1.0));
        assertEquals(0, marks.getMarks(0.0, Double.NEGATIVE_INFINITY));
        assertEquals(2, marks.query(new Box(0.0, 0.0, 100.0, 100.0), 1, results));
        assertEquals(-1.0, results[0].getX(), 1e-12);
        assertEquals(2.0, results[0].getY(), 1e-12);
        assertEquals(5.0, results[1].getX(), 1e-12);
        assertEquals(6.0, results[1].getY(), 1e-12);
        assertEquals(0, marks.query(new Box(0.0, 0.0, 100.0, 100.0), 2, results));
        assertEquals(0, marks.query(new Box(100.0, 0.0, 1.0, 1.0), 1, results));
        final Box area = new Box();
        assertThrows(IllegalArgumentException.class, () -> marks.query(null, 1, results));
        assertThrows(IllegalArgumentException.class, () -> marks.query(area, 1, null));
    }

    /**
     * A cell outside the map, a {@code null} map and a closed map are refused.
     */
    @Test
    void testRefused()
    {
        final TileMarks marks = new TileMarks(map);

        assertEquals("Cell outside the map: 4, 0",
                     assertThrows(IndexOutOfBoundsException.class, () -> marks.set(WIDTH, 0, 1)).getMessage());
        assertThrows(IndexOutOfBoundsException.class, () -> marks.get(0, HEIGHT));
        assertThrows(IndexOutOfBoundsException.class, () -> marks.add(-1, 0, 1));
        assertThrows(IndexOutOfBoundsException.class, () -> marks.remove(0, -1, 1));
        assertThrows(IndexOutOfBoundsException.class, () -> marks.getOwn(0, -1));
        assertThrows(IllegalArgumentException.class, () -> new TileMarks(null));
        final Box area = new Box();
        final Box[] boxes = new Box[0];
        final SidedBox[] cells = new SidedBox[0];
        map.close();
        assertThrows(IllegalStateException.class, () -> marks.get(0, 0));
        assertThrows(IllegalStateException.class, () -> marks.getMarks(0.5, 0.5));
        assertThrows(IllegalStateException.class, () -> marks.query(area, 1, boxes));
        assertThrows(IllegalStateException.class, () -> new TileMarks(map));
        assertThrows(IllegalStateException.class, () -> map.querySides(area, cells));
    }
}
