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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.List;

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
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the orientation of the cells of a {@link TileMap} and of {@link TileOrientation}: the constants, reading
 * and setting, the refusals, the notifications, the neighbors of a destroy, the collision kept, the render entry of
 * each orientation, the cell encoding and the largest tileset (REQ-MAP-012, ADR-0229, ADR-0231).
 */
final class TileMapOrientationTest
{
    /** Key of the tileset image: 12 by 8 pixels. */
    private static final ResourceKey IMAGE = new ResourceKey("tiles/ground.png");
    /** Id of the tileset sheet of square tiles: 3 by 2 tiles of 4 by 4 pixels. */
    private static final ResourceKey SQUARE = new ResourceKey("tiles/square.tsj");
    /** Id of the tileset sheet of tiles that are not square: 3 by 2 tiles of 4 by 8 pixels. */
    private static final ResourceKey TALL = new ResourceKey("tiles/tall.tsj");
    /** Size of a square tile in pixels. */
    private static final int TILE = 4;
    /** Width of the map in tiles. */
    private static final int WIDTH = 3;
    /** Height of the map in tiles. */
    private static final int HEIGHT = 3;
    /** Width of the view in pixels: the whole map. */
    private static final int VIEW = WIDTH * TILE;

    /** The scene's handle on the sheet group. */
    private SheetGroup group;
    /** The map of square tiles. */
    private TileMap map;
    /** The changes received by the listener, {@code tx, ty, old, tile} each. */
    private List<int[]> changes;

    /**
     * Creates the test.
     */
    TileMapOrientationTest()
    {
        super();
    }

    /**
     * Prepares a group of two sheets over one image, a map of square tiles and a listener recording the changes.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(3 * TILE, 2 * TILE, new int[6 * TILE * TILE]).write());
        group = new SheetGroup(new ImageCache(new Resources(provider), new RecordingBackend()));
        group.add(SQUARE, IMAGE, new SheetGrid(TILE, TILE));
        group.add(TALL, IMAGE, new SheetGrid(TILE, 2 * TILE));
        map = new TileMap(group, SQUARE, WIDTH, HEIGHT);
        changes = new ArrayList<>();
        map.setTileChangedListener((tx, ty, old, tile) -> changes.add(new int[]
        {
            tx, ty, old, tile
        }));
    }

    /**
     * Closes the map and releases the group.
     */
    @AfterEach
    void cleanUp()
    {
        map.close();
        group.release();
    }

    /**
     * Checks the changes received by the listener, then forgets them.
     *
     * @param expected The expected changes, {@code tx, ty, old, tile} each, in order.
     */
    private void assertChanges(int[]... expected)
    {
        assertEquals(expected.length, changes.size());
        for (int i = 0; i < expected.length; i++)
        {
            for (int j = 0; j < expected[i].length; j++)
            {
                assertEquals(expected[i][j], changes.get(i)[j], "Change " + i + ", value " + j);
            }
        }
        changes.clear();
    }

    /**
     * The orientations are Tiled's bits: the rotations are their combinations, every value of {@code [0, 8)} is valid
     * and the diagonal bit tells the swapped axes.
     */
    @Test
    void testConstants()
    {
        assertEquals(0, TileOrientation.NONE);
        assertEquals(1, TileOrientation.FLIP_HORIZONTAL);
        assertEquals(2, TileOrientation.FLIP_VERTICAL);
        assertEquals(4, TileOrientation.FLIP_DIAGONAL);
        assertEquals(6, TileOrientation.ROTATE_90);
        assertEquals(3, TileOrientation.ROTATE_180);
        assertEquals(5, TileOrientation.ROTATE_270);
        assertEquals(8, TileOrientation.COUNT);
        for (int orientation = 0; orientation < TileOrientation.COUNT; orientation++)
        {
            assertTrue(TileOrientation.isValid(orientation));
            assertEquals(orientation >= TileOrientation.FLIP_DIAGONAL, TileOrientation.isDiagonal(orientation));
        }
        assertFalse(TileOrientation.isValid(-1));
        assertFalse(TileOrientation.isValid(TileOrientation.COUNT));
        assertFalse(TileOrientation.isValid(Integer.MIN_VALUE));
    }

    /**
     * The constant class and the cell arithmetic have no instance.
     *
     * @throws ReflectiveOperationException If a constructor cannot be reached.
     */
    @Test
    void testNoInstance() throws ReflectiveOperationException
    {
        for (final Class<?> type : List.of(TileOrientation.class, TileCells.class))
        {
            final Constructor<?> constructor = type.getDeclaredConstructor();
            constructor.setAccessible(true);

            final InvocationTargetException error = assertThrows(InvocationTargetException.class,
                                                                 constructor::newInstance);
            assertInstanceOf(UnsupportedOperationException.class, error.getCause());
        }
    }

    /**
     * A new map and an empty cell are upright; a tile set with an orientation keeps its tile and reads its orientation;
     * a tile set alone is upright.
     *
     * @param orientation The orientation.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        0, 1, 2, 3, 4, 5, 6, 7
    })
    void testSetAndGet(int orientation)
    {
        assertEquals(TileOrientation.NONE, map.getOrientation(1, 2));

        map.set(1, 2, 5, orientation);

        assertEquals(5, map.get(1, 2));
        assertEquals(orientation, map.getOrientation(1, 2));
        assertFalse(map.isEmpty(1, 2));
        assertEquals(TileOrientation.NONE, map.getOrientation(0, 2));

        map.set(1, 2, 5);

        assertEquals(5, map.get(1, 2));
        assertEquals(TileOrientation.NONE, map.getOrientation(1, 2));

        map.set(1, 2, 0, orientation);
        map.clear(1, 2);

        assertTrue(map.isEmpty(1, 2));
        assertEquals(TileMap.EMPTY, map.get(1, 2));
        assertEquals(TileOrientation.NONE, map.getOrientation(1, 2));
        map.set(2, 0, TileMap.EMPTY, TileOrientation.NONE);
        assertTrue(map.isEmpty(2, 0));
    }

    /**
     * A value outside {@code [0, 8)}, an orientation with an empty cell and the diagonal bit on tiles that are not
     * square are refused, nothing changed and nothing reported; the flips are accepted on tiles that are not square.
     */
    @Test
    void testRefusals()
    {
        map.set(1, 1, 2, TileOrientation.FLIP_VERTICAL);
        changes.clear();

        final IllegalArgumentException outside = assertThrows(IllegalArgumentException.class,
                                                              () -> map.set(1, 1, 3, TileOrientation.COUNT));
        assertEquals("Orientation outside [0, 7]: 8", outside.getMessage());
        assertThrows(IllegalArgumentException.class, () -> map.set(1, 1, 3, -1));
        final IllegalArgumentException empty = assertThrows(IllegalArgumentException.class,
                                                            () -> map.set(1, 1, TileMap.EMPTY, 1));
        assertEquals("Orientation of an empty cell: 1", empty.getMessage());
        assertEquals(2, map.get(1, 1));
        assertEquals(TileOrientation.FLIP_VERTICAL, map.getOrientation(1, 1));
        assertChanges();

        final TileMap tall = new TileMap(group, TALL, WIDTH, HEIGHT);
        for (int orientation = TileOrientation.FLIP_DIAGONAL; orientation < TileOrientation.COUNT; orientation++)
        {
            final int value = orientation;
            final IllegalArgumentException diagonal = assertThrows(IllegalArgumentException.class,
                                                                   () -> tall.set(0, 0, 1, value));
            assertEquals("Diagonal flip of tiles that are not square: 4x8", diagonal.getMessage());
            assertTrue(tall.isEmpty(0, 0));
        }
        tall.set(0, 0, 1, TileOrientation.ROTATE_180);
        assertEquals(TileOrientation.ROTATE_180, tall.getOrientation(0, 0));
        tall.close();
    }

    /**
     * The arguments are checked in order: the cell, then the tile, then the orientation; a closed map refuses first.
     */
    @Test
    void testCheckOrder()
    {
        assertThrows(IndexOutOfBoundsException.class, () -> map.set(WIDTH, 0, -2, -1));
        assertThrows(IndexOutOfBoundsException.class, () -> map.getOrientation(0, HEIGHT));
        assertThrows(IndexOutOfBoundsException.class, () -> map.getOrientation(-1, 0));
        final IllegalArgumentException tile = assertThrows(IllegalArgumentException.class,
                                                           () -> map.set(0, 0, 6, TileOrientation.COUNT));
        assertTrue(tile.getMessage().startsWith("Tile outside the tileset: 6"), tile.getMessage());
        assertChanges();

        final TileMap closed = new TileMap(group, SQUARE, 1, 1);
        closed.close();
        assertThrows(IllegalStateException.class, () -> closed.set(1, 1, 6, TileOrientation.COUNT));
        assertThrows(IllegalStateException.class, () -> closed.getOrientation(0, 0));
    }

    /**
     * A change of the orientation alone is reported with the same old and new tile; a call that leaves the tile and
     * the orientation as they were reports nothing; setting a turned tile upright is a change.
     */
    @Test
    void testNotifications()
    {
        map.set(0, 0, 3, TileOrientation.ROTATE_90);
        assertChanges(new int[]
        {
            0, 0, TileMap.EMPTY, 3
        });

        map.set(0, 0, 3, TileOrientation.ROTATE_90);
        assertChanges();

        map.set(0, 0, 3, TileOrientation.FLIP_HORIZONTAL);
        assertChanges(new int[]
        {
            0, 0, 3, 3
        });

        map.set(0, 0, 3);
        assertChanges(new int[]
        {
            0, 0, 3, 3
        });

        map.set(0, 0, 3);
        map.set(0, 0, 3, TileOrientation.NONE);
        assertChanges();

        map.set(0, 0, 4, TileOrientation.ROTATE_270);
        map.clear(0, 0);
        assertChanges(new int[]
        {
            0, 0, 3, 4
        }, new int[]
        {
            0, 0, 4, TileMap.EMPTY
        });
    }

    /**
     * A neighbor re-evaluated by a destroy takes the tile of its rule upright: a turned neighbor whose rule gives its
     * own tile changes and is reported, an upright one is left as it is.
     */
    @Test
    void testDestroyNeighborsUpright()
    {
        map.getTileset().setAutoTileRules(new AutoTileRules.Builder().add(0, 0, 5).build());
        map.set(1, 1, 0);
        map.set(1, 2, 5, TileOrientation.ROTATE_180);
        map.set(2, 1, 5);
        map.set(0, 0, 1, TileOrientation.FLIP_DIAGONAL);
        changes.clear();

        map.destroy(1, 1);

        assertChanges(new int[]
        {
            1, 1, 0, TileMap.EMPTY
        }, new int[]
        {
            1, 2, 5, 5
        }, new int[]
        {
            0, 0, 1, 5
        });
        assertEquals(TileOrientation.NONE, map.getOrientation(1, 2));
        assertEquals(TileOrientation.NONE, map.getOrientation(2, 1));
        assertEquals(TileOrientation.NONE, map.getOrientation(0, 0));
        assertEquals(5, map.get(0, 0));
    }

    /**
     * The orientation does not change the collision of a cell: a turned solid tile is a full box, a turned one-way tile
     * a platform.
     */
    @Test
    void testCollisionIgnoresOrientation()
    {
        map.getTileset().setCollision(1, TileCollision.SOLID);
        map.getTileset().setCollision(2, TileCollision.ONE_WAY);
        map.set(0, 0, 1, TileOrientation.ROTATE_180);
        map.set(2, 0, 1, TileOrientation.FLIP_DIAGONAL);
        map.set(1, 2, 2, TileOrientation.FLIP_VERTICAL);
        map.set(2, 2, 3, TileOrientation.ROTATE_90);
        final Box area = new Box(1.5, 1.5, 3.0, 3.0);
        final Box[] results =
        {
            new Box(), new Box(), new Box()
        };

        assertEquals(2, map.query(area, results));
        assertEquals(0.5, results[0].getX());
        assertEquals(2.5, results[1].getX());
        assertEquals(1, map.queryPlatforms(area, results));
        assertEquals(1.5, results[0].getX());
        assertEquals(2.5, results[0].getY());
    }

    /**
     * An upright cell is drawn with the default pivot, scale and rotation at its top-left corner; an oriented cell
     * with its pivot at the center of the tile, drawn at the center of the cell, with the scale and rotation of the
     * table of {@link TileMap#render(CommandBuffer, int, int, int, int)}.
     *
     * @param orientation The orientation.
     * @param scaleX The expected horizontal scale.
     * @param scaleY The expected vertical scale.
     * @param rotation The expected rotation, in degrees counter-clockwise on screen.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "1, -1, 1, 0", "2, 1, -1, 0", "3, -1, -1, 0", "4, -1, 1, 90", "5, 1, 1, 270", "6, 1, 1, 90", "7, -1, 1, 270"
    })
    void testRenderEntry(int orientation, float scaleX, float scaleY, float rotation)
    {
        map.set(0, 2, 4);
        map.set(2, 0, 4, orientation);
        final CommandBuffer commands = new CommandBuffer(VIEW, VIEW, 1);

        map.render(commands, 0, 0, VIEW, VIEW);

        assertEquals(2, commands.size());
        final RenderCommand upright = new RenderCommand();
        commands.read(0, upright);
        assertEquals(0.0F, upright.getX());
        assertEquals(0.0F, upright.getY());
        assertEquals(0.0F, upright.getPivotX());
        assertEquals(0.0F, upright.getPivotY());
        assertEquals(1.0F, upright.getScaleX());
        assertEquals(1.0F, upright.getScaleY());
        assertEquals(0.0F, upright.getRotation());
        final RenderCommand oriented = new RenderCommand();
        commands.read(1, oriented);
        assertEquals(upright.getTexture(), oriented.getTexture());
        assertEquals(upright.getSourceX(), oriented.getSourceX());
        assertEquals(upright.getSourceY(), oriented.getSourceY());
        assertEquals(TILE, oriented.getSourceWidth());
        assertEquals(TILE, oriented.getSourceHeight());
        assertEquals(TILE / 2.0F, oriented.getPivotX());
        assertEquals(TILE / 2.0F, oriented.getPivotY());
        assertEquals(2 * TILE + TILE / 2.0F, oriented.getX());
        assertEquals(2 * TILE + TILE / 2.0F, oriented.getY());
        assertEquals(scaleX, oriented.getScaleX());
        assertEquals(scaleY, oriented.getScaleY());
        assertEquals(rotation, oriented.getRotation());
    }

    /**
     * A cell value holds the tile in its low bits and the orientation above them, any tile below
     * {@link TileMap#MAX_TILES} with any orientation; an empty cell has no orientation.
     */
    @Test
    void testCellEncoding()
    {
        assertEquals(28, Integer.numberOfTrailingZeros(TileMap.MAX_TILES));
        assertEquals(1, Integer.bitCount(TileMap.MAX_TILES));
        assertEquals(TileMap.EMPTY, TileCells.cellOf(TileMap.EMPTY, TileOrientation.NONE));
        assertEquals(TileMap.EMPTY, TileCells.tileOf(TileMap.EMPTY));
        assertEquals(TileOrientation.NONE, TileCells.orientationOf(TileMap.EMPTY));
        for (int orientation = 0; orientation < TileOrientation.COUNT; orientation++)
        {
            for (final int tile : new int[]
            {
                0, 1, TileMap.MAX_TILES - 1
            })
            {
                final int cell = TileCells.cellOf(tile, orientation);
                assertTrue(cell >= 0);
                assertEquals(tile, TileCells.tileOf(cell));
                assertEquals(orientation, TileCells.orientationOf(cell));
            }
        }
        assertEquals(7, TileCells.cellOf(7, TileOrientation.NONE));
    }

    /**
     * A tileset of at most {@link TileMap#MAX_TILES} tiles is accepted, a larger one refused.
     */
    @Test
    void testTileCount()
    {
        TileCells.checkTileCount(TileMap.MAX_TILES);
        TileCells.checkTileCount(1);

        final IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                                                            () -> TileCells.checkTileCount(TileMap.MAX_TILES + 1));
        assertEquals("Too many tiles in the tileset: 268435457 (at most 268435456)", error.getMessage());
    }
}
