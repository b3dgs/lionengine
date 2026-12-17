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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.AnimationLoop;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.Slope;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the slope tiles of {@link TileMap}: the slope heights of the {@link Tileset}, the slope query with the world
 * placement, the horizontal flip, the slopes left out of the solid and the platform queries, an animated slope tile and
 * the refused values (REQ-MAP-014, ADR-0229, ADR-0240).
 */
final class TileMapSlopeTest
{
    /** Key of the tileset image: 4 by 2 tiles of 1 pixel. */
    private static final ResourceKey IMAGE = new ResourceKey("tiles/hills.png");
    /** Id of the tileset sheet. */
    private static final ResourceKey TILES = new ResourceKey("tiles/hills.tsj");
    /** Width of the map in tiles. */
    private static final int WIDTH = 6;
    /** Height of the map in tiles. */
    private static final int HEIGHT = 3;
    /** A solid tile. */
    private static final int ROCK = 0;
    /** A one-way platform tile. */
    private static final int PLANK = 1;
    /** A slope rising 45 degrees to the right. */
    private static final int RISE = 2;
    /** A slope falling 45 degrees to the right. */
    private static final int FALL = 3;
    /** The low half of a hill of 22.5 degrees over two tiles. */
    private static final int LOW = 4;
    /** The high half of a hill of 22.5 degrees over two tiles. */
    private static final int HIGH = 5;
    /** A flat slope at a quarter of the tile. */
    private static final int FLAT = 6;
    /** A tile left empty in collision. */
    private static final int GRASS = 7;
    /** A marker value no slope has. */
    private static final double MARKER = 99.0;

    /** The scene's handle on the sheet group. */
    private SheetGroup group;
    /** The map: rocks in the bottom row; rise, low, high, flat, plank and fall in the middle row. */
    private TileMap map;
    /** The result buffer, eight slopes holding the marker. */
    private Slope[] results;

    /**
     * Creates the test.
     */
    TileMapSlopeTest()
    {
        super();
    }

    /**
     * Prepares the map: its rocks in the bottom row, its slopes and a plank in the middle row, the top row empty.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(4, 2, new int[8]).write());
        group = new SheetGroup(new ImageCache(new Resources(provider), new RecordingBackend()));
        group.add(TILES, IMAGE, new SheetGrid(1, 1));
        map = new TileMap(group, TILES, WIDTH, HEIGHT);
        final Tileset tileset = map.getTileset();
        tileset.setCollision(ROCK, TileCollision.SOLID);
        tileset.setCollision(PLANK, TileCollision.ONE_WAY);
        tileset.setSlope(RISE, 0.0, 1.0);
        tileset.setSlope(FALL, 1.0, 0.0);
        tileset.setSlope(LOW, 0.0, 0.5);
        tileset.setSlope(HIGH, 0.5, 1.0);
        tileset.setSlope(FLAT, 0.25, 0.25);
        final int[] middle =
        {
            RISE, LOW, HIGH, FLAT, PLANK, FALL
        };
        for (int tx = 0; tx < WIDTH; tx++)
        {
            map.set(tx, 0, ROCK);
            map.set(tx, 1, middle[tx]);
        }
        results = new Slope[8];
        for (int i = 0; i < results.length; i++)
        {
            results[i] = new Slope(MARKER, MARKER, 1.0, 1.0, 1.0, 1.0);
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
     * Checks a written slope.
     *
     * @param index The index in the results.
     * @param x The expected center.
     * @param y The expected center.
     * @param size The expected side.
     * @param left The expected left height.
     * @param right The expected right height.
     */
    private void assertSlope(int index, double x, double y, double size, double left, double right)
    {
        final Slope slope = results[index];
        assertEquals(x, slope.getX(), "x of " + index);
        assertEquals(y, slope.getY(), "y of " + index);
        assertEquals(size, slope.getWidth(), "width of " + index);
        assertEquals(size, slope.getHeight(), "height of " + index);
        assertEquals(left, slope.getLeft(), "left of " + index);
        assertEquals(right, slope.getRight(), "right of " + index);
    }

    /**
     * A tile becomes a slope with its heights; the other tiles have none; setting another collision clears them.
     */
    @Test
    void testSetSlope()
    {
        final Tileset tileset = map.getTileset();

        assertSame(TileCollision.SLOPE, tileset.getCollision(LOW));
        assertEquals(0.0, tileset.getSlopeLeft(LOW));
        assertEquals(0.5, tileset.getSlopeRight(LOW));
        assertEquals(0.0, tileset.getSlopeLeft(ROCK));
        assertEquals(0.0, tileset.getSlopeRight(GRASS));

        tileset.setSlope(GRASS, 0.75, 0.125);
        tileset.setCollision(LOW, TileCollision.SOLID);

        assertSame(TileCollision.SLOPE, tileset.getCollision(GRASS));
        assertEquals(0.75, tileset.getSlopeLeft(GRASS));
        assertEquals(0.125, tileset.getSlopeRight(GRASS));
        assertSame(TileCollision.SOLID, tileset.getCollision(LOW));
        assertEquals(0.0, tileset.getSlopeLeft(LOW));
        assertEquals(0.0, tileset.getSlopeRight(LOW));
    }

    /**
     * A slope is set with its heights only: the collision {@link TileCollision#SLOPE} is refused by
     * {@link Tileset#setCollision(int, TileCollision)}, and nothing changes.
     */
    @Test
    void testSetCollisionSlopeRefused()
    {
        final Tileset tileset = map.getTileset();

        final IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                                () -> tileset.setCollision(GRASS,
                                                                                           TileCollision.SLOPE));

        assertEquals("Slope tile set without its heights: 7", exception.getMessage());
        assertSame(TileCollision.EMPTY, tileset.getCollision(GRASS));
    }

    /**
     * A height outside {@code [-1, 2]}, infinite or not a number is refused, and nothing changes.
     *
     * @param left The left height.
     * @param right The right height.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "-1.1, 0.5", "0.5, 2.1", "NaN, 0", "0, NaN", "Infinity, 0", "0, -Infinity", "-2, 3"
    })
    void testSlopeRefused(double left, double right)
    {
        final Tileset tileset = map.getTileset();

        final IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                                () -> tileset.setSlope(LOW, left, right));

        assertEquals("Slope height not in [-1, 2]: " + left + ", " + right, exception.getMessage());
        assertSame(TileCollision.SLOPE, tileset.getCollision(LOW));
        assertEquals(0.0, tileset.getSlopeLeft(LOW));
        assertEquals(0.5, tileset.getSlopeRight(LOW));
    }

    /**
     * A value that is not a tile of the tileset is refused by the slope methods.
     *
     * @param tile The refused value.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        TileMap.EMPTY, 8, Integer.MAX_VALUE
    })
    void testSlopeRefusedTile(int tile)
    {
        final Tileset tileset = map.getTileset();

        assertThrows(IllegalArgumentException.class, () -> tileset.setSlope(tile, 0.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> tileset.getSlopeLeft(tile));
        assertThrows(IllegalArgumentException.class, () -> tileset.getSlopeRight(tile));
    }

    /**
     * The slope query finds the slope cells of the middle row from the left, with the heights of their tiles, and
     * neither the rocks nor the plank.
     */
    @Test
    void testQuerySlopes()
    {
        final int count = map.querySlopes(new Box(3.0, 1.0, 6.0, 2.0), results);

        assertEquals(5, count);
        assertSlope(0, 0.5, 1.5, 1.0, 0.0, 1.0);
        assertSlope(1, 1.5, 1.5, 1.0, 0.0, 0.5);
        assertSlope(2, 2.5, 1.5, 1.0, 0.5, 1.0);
        assertSlope(3, 3.5, 1.5, 1.0, 0.25, 0.25);
        assertSlope(4, 5.5, 1.5, 1.0, 1.0, 0.0);
        assertEquals(MARKER, results[5].getX());
    }

    /**
     * The surface of the slopes in the world placement of the map, origin {@code (-3, 2)} and tiles of 0.5 m: 45
     * degrees up and down, 22.5 degrees over two tiles, flat; at the edge of two cells both are found, the left one
     * first.
     *
     * @param x The horizontal coordinate, in meters.
     * @param count The expected number of found slopes.
     * @param expected The expected vertical coordinate of the surface of the first found slope.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "-2.875, 1, 2.625", "-2.25, 1, 2.625", "-2.125, 1, 2.6875", "-1.75, 1, 2.875", "-1.375, 1, 2.625",
        "-0.375, 1, 2.875", "-2.5, 2, 3.0"
    })
    void testSurface(double x, int count, double expected)
    {
        map.setPlacement(-3.0, 2.0, 0.5);

        assertEquals(count, map.querySlopes(new Box(x, 2.75, 0.001, 0.5), results));
        assertEquals(expected, results[0].getSurfaceY(x));
        assertEquals(0.5, results[0].getWidth());
    }

    /**
     * The horizontal flip of a cell swaps the heights of its slope; the vertical and the diagonal bits do not change
     * it, so of the eight orientations, those holding the horizontal bit swap them.
     *
     * @param orientation The orientation of the cell.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        TileOrientation.NONE, TileOrientation.FLIP_HORIZONTAL, TileOrientation.FLIP_VERTICAL,
        TileOrientation.FLIP_DIAGONAL, TileOrientation.ROTATE_90, TileOrientation.ROTATE_180,
        TileOrientation.ROTATE_270, TileOrientation.FLIP_HORIZONTAL | TileOrientation.ROTATE_90
    })
    void testFlip(int orientation)
    {
        map.set(1, 2, LOW, orientation);
        final boolean swapped = (orientation & TileOrientation.FLIP_HORIZONTAL) != 0;

        assertEquals(1, map.querySlopes(new Box(1.5, 2.5, 0.5, 0.5), results));

        assertSlope(0, 1.5, 2.5, 1.0, swapped ? 0.5 : 0.0, swapped ? 0.0 : 0.5);
        assertEquals(swapped ? 2.375 : 2.125, results[0].getSurfaceY(1.25));
    }

    /**
     * The solid and the platform queries never find a slope cell; the slope query never finds a solid or a platform
     * cell.
     */
    @Test
    void testOtherQueries()
    {
        final Box row = new Box(3.0, 1.5, 6.0, 0.5);
        final Box[] boxes =
        {
            new Box(), new Box(), new Box()
        };

        assertEquals(0, map.query(row, boxes));
        assertEquals(1, map.queryPlatforms(row, boxes));
        assertEquals(4.5, boxes[0].getX());
        assertEquals(0, map.querySlopes(new Box(3.0, 0.5, 6.0, 0.5), results));
        assertEquals(6, map.query(new Box(3.0, 0.5, 6.0, 0.5), new Box[0]));
    }

    /**
     * A change of the tileset or of a cell changes the next slope query: new heights, a slope made solid, a cell
     * cleared.
     */
    @Test
    void testChanges()
    {
        final Tileset tileset = map.getTileset();
        final Box area = new Box(1.0, 1.5, 2.0, 0.5);

        tileset.setSlope(RISE, 0.5, 0.5);
        assertEquals(2, map.querySlopes(area, results));
        assertSlope(0, 0.5, 1.5, 1.0, 0.5, 0.5);

        tileset.setCollision(RISE, TileCollision.SOLID);
        map.clear(1, 1);
        assertEquals(0, map.querySlopes(area, results));
        assertEquals(1, map.query(area, new Box[0]));
    }

    /**
     * A slope tile drawn by an animation whose frames are other tiles keeps its slope: the collision is the tile
     * placed in the cell (ADR-0236).
     */
    @Test
    void testAnimatedSlope()
    {
        map.getTileset().setAnimation(RISE, new Animation(new int[]
        {
            ROCK, FALL
        }, new double[]
        {
            0.1, 0.1
        }, AnimationLoop.LOOP));
        map.update(0.15);
        final Box cell = new Box(0.5, 1.5, 0.5, 0.5);

        assertEquals(1, map.querySlopes(cell, results));
        assertSlope(0, 0.5, 1.5, 1.0, 0.0, 1.0);
        assertEquals(0, map.query(cell, new Box[0]));
    }

    /**
     * The area is clipped to the map: an area around the whole map finds the five slopes, an area outside finds none.
     */
    @Test
    void testOutside()
    {
        assertEquals(5, map.querySlopes(new Box(0.0, 0.0, 100.0, 100.0), results));
        assertEquals(0, map.querySlopes(new Box(-5.0, 1.5, 2.0, 2.0), results));
        assertEquals(0, map.querySlopes(new Box(3.0, 5.0, 6.0, 2.0), results));
        assertEquals(MARKER, results[5].getX());
    }

    /**
     * {@code null} arguments are refused; a closed map refuses the query and the slope methods of its tileset first.
     */
    @Test
    void testRefused()
    {
        final Box area = new Box(0.5, 1.5, 0.5, 0.5);
        final Tileset tileset = map.getTileset();

        assertThrows(IllegalArgumentException.class, () -> map.querySlopes(null, results));
        assertThrows(IllegalArgumentException.class, () -> map.querySlopes(area, null));

        map.close();

        assertThrows(IllegalStateException.class, () -> map.querySlopes(null, null));
        assertThrows(IllegalStateException.class, () -> tileset.setSlope(LOW, 0.0, 1.0));
        assertThrows(IllegalStateException.class, () -> tileset.getSlopeLeft(LOW));
        assertThrows(IllegalStateException.class, () -> tileset.getSlopeRight(LOW));
    }
}
