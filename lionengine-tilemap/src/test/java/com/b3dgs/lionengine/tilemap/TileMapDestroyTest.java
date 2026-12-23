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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link TileMap#destroy(int, int)}, the neighbor masks, the auto-tiling rules of the {@link Tileset} and the
 * {@link TileChangedListener}: notifications on set, clear, destroy and neighbor updates, with the old and new tiles,
 * their order and the refused changes from the listener; destroy then render (REQ-MAP-002, REQ-MAP-006, REQ-MAP-007,
 * ADR-0018, ADR-0032, ADR-0089).
 */
final class TileMapDestroyTest
{
    /** Key of the tileset image: 48 by 32 pixels, 3 by 2 tiles of 16 by 16 pixels. */
    private static final ResourceKey IMAGE = new ResourceKey("tiles/ground.png");
    /** Id of the tileset sheet. */
    private static final ResourceKey TILES = new ResourceKey("tiles/ground.tsj");
    /** Size of a tile in pixels. */
    private static final int TILE = 16;
    /** Size of the square map in tiles. */
    private static final int SIZE = 3;
    /** Rules of the test: a side that became empty gives a tile per side. */
    private static final AutoTileRules SIDES = new AutoTileRules.Builder().add(0, AutoTileRules.SOUTH, 1)
                                                                          .add(0, AutoTileRules.NORTH, 2)
                                                                          .add(0, AutoTileRules.EAST, 3)
                                                                          .add(0, AutoTileRules.WEST, 4)
                                                                          .build();

    /** The scene's handle on the sheet group. */
    private SheetGroup group;
    /** The map, 3 by 3 tiles. */
    private TileMap map;
    /** The listener writing the notifications received. */
    private final TileChangedListener recorder = this::onChange;
    /** The notifications received, {@code tx,ty,old,new;} each. */
    private StringBuilder log;

    /**
     * Creates the test.
     */
    TileMapDestroyTest()
    {
        super();
    }

    /**
     * Prepares a group holding the tileset, a 3 by 3 map full of tile {@code 0}, and a listener that logs.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(48, 32, new int[48 * 32]).write());
        final ImageCache cache = new ImageCache(new Resources(provider), new RecordingBackend());
        group = new SheetGroup(cache);
        group.add(TILES, IMAGE, new SheetGrid(TILE, TILE));
        map = new TileMap(group, TILES, SIZE, SIZE);
        fill(0);
        log = new StringBuilder();
        map.addTileChangedListener(recorder);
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
     * Sets every cell of the map, without a listener.
     *
     * @param tile The tile.
     */
    private void fill(int tile)
    {
        for (int ty = 0; ty < SIZE; ty++)
        {
            for (int tx = 0; tx < SIZE; tx++)
            {
                map.set(tx, ty, tile);
            }
        }
    }

    /**
     * Records a notification.
     *
     * @param tx The horizontal tile coordinate.
     * @param ty The vertical tile coordinate.
     * @param oldTile The old tile.
     * @param newTile The new tile.
     */
    private void onChange(int tx, int ty, int oldTile, int newTile)
    {
        log.append(tx).append(',').append(ty).append(',').append(oldTile).append(',').append(newTile).append(';');
    }

    /**
     * On a full map, every mask is full, a cell outside the map counting as not empty.
     */
    @Test
    void testNeighborsFull()
    {
        for (int ty = 0; ty < SIZE; ty++)
        {
            for (int tx = 0; tx < SIZE; tx++)
            {
                assertEquals(AutoTileRules.ALL, map.getNeighbors(tx, ty));
            }
        }
    }

    /**
     * On an empty map, the mask of a cell holds only the neighbors outside the map: at each corner, each edge, and
     * none for the center.
     *
     * @param tx The horizontal tile coordinate.
     * @param ty The vertical tile coordinate.
     * @param mask The expected mask.
     */
    @ParameterizedTest
    @CsvSource(
    {
        // Bottom-left: south-east, south, south-west, west, north-west
        "0, 0, 248",
        // Bottom edge: south-east, south, south-west
        "1, 0, 56",
        // Bottom-right: north-east, east, south-east, south, south-west
        "2, 0, 62",
        // Left edge: south-west, west, north-west
        "0, 1, 224",
        // Center: none
        "1, 1, 0",
        // Right edge: north-east, east, south-east
        "2, 1, 14",
        // Top-left: north, north-east, south-west, west, north-west
        "0, 2, 227",
        // Top edge: north, north-east, north-west
        "1, 2, 131",
        // Top-right: north, north-east, east, south-east, north-west
        "2, 2, 143"
    })
    void testNeighborsEmpty(int tx, int ty, int mask)
    {
        fill(TileMap.EMPTY);

        assertEquals(mask, map.getNeighbors(tx, ty));
    }

    /**
     * Each neighbor bit is the cell in its direction, bit 0 north then clockwise.
     */
    @Test
    void testNeighborBits()
    {
        fill(TileMap.EMPTY);
        final int[][] cells =
        {
            {
                1, 2
            },
            {
                2, 2
            },
            {
                2, 1
            },
            {
                2, 0
            },
            {
                1, 0
            },
            {
                0, 0
            },
            {
                0, 1
            },
            {
                0, 2
            }
        };
        for (int bit = 0; bit < cells.length; bit++)
        {
            map.set(cells[bit][0], cells[bit][1], 0);

            assertEquals(1 << bit, map.getNeighbors(1, 1));

            map.clear(cells[bit][0], cells[bit][1]);
        }
    }

    /**
     * Destroying the center empties it, then the 4 sides take the tile of their rule and the corners, without a match,
     * stay; the destroyed cell is notified first, then the changed neighbors from north, clockwise.
     */
    @Test
    void testDestroy()
    {
        map.getTileset().setAutoTileRules(SIDES);

        map.destroy(1, 1);

        assertEquals(TileMap.EMPTY, map.get(1, 1));
        assertEquals(1, map.get(1, 2));
        assertEquals(4, map.get(2, 1));
        assertEquals(2, map.get(1, 0));
        assertEquals(3, map.get(0, 1));
        assertEquals(0, map.get(0, 0));
        assertEquals(0, map.get(2, 0));
        assertEquals(0, map.get(0, 2));
        assertEquals(0, map.get(2, 2));
        assertEquals("1,1,0,-1;1,2,0,1;2,1,0,4;1,0,0,2;0,1,0,3;", log.toString());
    }

    /**
     * Destroying a corner re-evaluates only its 3 neighbors inside the map; the cells outside count as not empty.
     */
    @Test
    void testDestroyCorner()
    {
        map.getTileset().setAutoTileRules(SIDES);

        map.destroy(0, 0);

        assertEquals(TileMap.EMPTY, map.get(0, 0));
        assertEquals(1, map.get(0, 1));
        assertEquals(0, map.get(1, 1));
        assertEquals(4, map.get(1, 0));
        assertEquals("0,0,0,-1;0,1,0,1;1,0,0,4;", log.toString());
    }

    /**
     * Without a matching rule, or without rules, the neighbors are unchanged and only the destroyed cell is notified.
     */
    @Test
    void testDestroyNoMatch()
    {
        map.destroy(1, 1);

        assertEquals(TileMap.EMPTY, map.get(1, 1));
        assertEquals("1,1,0,-1;", log.toString());

        map.getTileset().setAutoTileRules(new AutoTileRules.Builder().add(AutoTileRules.ALL, AutoTileRules.ALL, 5)
                                                                     .build());
        map.destroy(0, 0);

        assertEquals(TileMap.EMPTY, map.get(0, 0));
        assertEquals(0, map.get(1, 0));
        assertEquals("1,1,0,-1;0,0,0,-1;", log.toString());
    }

    /**
     * The first matching rule gives the tile; a neighbor that keeps its tile is not notified; empty neighbors stay
     * empty.
     */
    @Test
    void testDestroyFirstMatch()
    {
        map.clear(0, 2);
        log.setLength(0);
        map.getTileset().setAutoTileRules(new AutoTileRules.Builder().add(0, 0, 0).add(0, 0, 5).build());

        map.destroy(1, 1);

        assertEquals(TileMap.EMPTY, map.get(0, 2));
        assertEquals(0, map.get(1, 2));
        assertEquals("1,1,0,-1;", log.toString());
    }

    /**
     * The re-evaluation does not cascade: only the 8 neighbors change.
     */
    @Test
    void testNoCascade()
    {
        map.close();
        map = new TileMap(group, TILES, 5, 1);
        for (int tx = 0; tx < 5; tx++)
        {
            map.set(tx, 0, 0);
        }
        map.addTileChangedListener(this::onChange);
        map.getTileset().setAutoTileRules(new AutoTileRules.Builder().add(0, 0, 5).build());

        map.destroy(2, 0);

        assertEquals(0, map.get(0, 0));
        assertEquals(5, map.get(1, 0));
        assertEquals(5, map.get(3, 0));
        assertEquals(0, map.get(4, 0));
        assertEquals("2,0,0,-1;3,0,0,5;1,0,0,5;", log.toString());
    }

    /**
     * Destroying an empty cell does nothing, its neighbors included.
     */
    @Test
    void testDestroyEmpty()
    {
        map.getTileset().setAutoTileRules(SIDES);
        map.clear(1, 1);
        log.setLength(0);

        map.destroy(1, 1);

        assertEquals(0, map.get(1, 2));
        assertEquals("", log.toString());
    }

    /**
     * Destroying a cell outside the map is refused, nothing changed.
     *
     * @param tx The horizontal tile coordinate.
     * @param ty The vertical tile coordinate.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "-1, 0", "3, 0", "0, -1", "0, 3"
    })
    void testDestroyOutside(int tx, int ty)
    {
        assertThrows(IndexOutOfBoundsException.class, () -> map.destroy(tx, ty));
        assertEquals("", log.toString());
    }

    /**
     * Set and clear notify each real change with the old and new tiles; a call that leaves the tile is not notified.
     */
    @Test
    void testSetClearNotify()
    {
        map.set(0, 0, 4);
        map.set(0, 0, 4);
        map.set(1, 0, TileMap.EMPTY);
        map.clear(1, 0);
        map.clear(2, 0);
        map.set(2, 0, 5);

        assertEquals("0,0,0,4;1,0,0,-1;2,0,0,-1;2,0,-1,5;", log.toString());
    }

    /**
     * Refused calls notify nothing.
     */
    @Test
    void testRefusedNotifyNothing()
    {
        assertThrows(IllegalArgumentException.class, () -> map.set(0, 0, 6));
        assertThrows(IndexOutOfBoundsException.class, () -> map.set(3, 0, 1));
        assertThrows(IndexOutOfBoundsException.class, () -> map.clear(0, 3));

        assertEquals("", log.toString());
    }

    /**
     * A removed listener receives nothing; two listeners receive each change, in the order they were added; one that
     * is {@code null}, added twice or not added is refused (ADR-0155, ADR-0462).
     */
    @Test
    void testListeners()
    {
        final TileChangedListener other = (tx, ty, oldTile, newTile) -> log.append("then ").append(newTile).append(';');
        map.addTileChangedListener(other);
        map.set(0, 0, 1);
        map.removeTileChangedListener(recorder);
        map.set(0, 0, 2);
        map.removeTileChangedListener(other);
        map.set(0, 0, 3);

        assertEquals("0,0,0,1;then 1;then 2;", log.toString());
        assertThrows(IllegalArgumentException.class, () -> map.removeTileChangedListener(other));
        assertThrows(IllegalArgumentException.class, () -> map.removeTileChangedListener(null));
        assertThrows(IllegalArgumentException.class, () -> map.addTileChangedListener(null));
        map.addTileChangedListener(other);
        assertThrows(IllegalArgumentException.class, () -> map.addTileChangedListener(other));
    }

    /**
     * A listener that throws stops the listeners after it, for this change only, and a listener removed during a
     * destroy receives the rest of it.
     */
    @Test
    void testListenersInterrupted()
    {
        map.getTileset().setAutoTileRules(SIDES);
        final IllegalStateException failure = new IllegalStateException("first");
        final TileChangedListener failing = (tx, ty, oldTile, newTile) ->
        {
            throw failure;
        };
        map.removeTileChangedListener(recorder);
        map.addTileChangedListener(failing);
        map.addTileChangedListener(recorder);
        assertSame(failure, assertThrows(IllegalStateException.class, () -> map.set(0, 0, 1)));
        assertEquals("", log.toString());

        map.removeTileChangedListener(failing);
        map.addTileChangedListener((tx, ty, oldTile, newTile) ->
        {
            if (newTile == TileMap.EMPTY)
            {
                map.removeTileChangedListener(recorder);
            }
        });
        map.destroy(1, 1);
        assertEquals("1,1,0,-1;1,2,0,1;2,1,0,4;1,0,0,2;0,1,0,3;", log.toString());
        map.set(2, 2, 5);
        assertEquals("1,1,0,-1;1,2,0,1;2,1,0,4;1,0,0,2;0,1,0,3;", log.toString());
    }

    /**
     * A change of the orientation alone is reported with the same old and new tile; the listener reads the new
     * orientation from the map; setting it again reports nothing.
     */
    @Test
    void testOrientationAlone()
    {
        final int[] orientation = new int[1];
        map.addTileChangedListener((tx, ty, oldTile, newTile) -> orientation[0] = map.getOrientation(tx, ty));

        map.set(1, 1, 0, TileOrientation.FLIP_HORIZONTAL);
        map.set(1, 1, 0, TileOrientation.FLIP_HORIZONTAL);

        assertEquals("1,1,0,0;", log.toString());
        assertEquals(TileOrientation.FLIP_HORIZONTAL, orientation[0]);
    }

    /**
     * Inside the listener, the map holds the new tile, and set, clear, destroy and close are refused.
     */
    @Test
    void testChangeFromListener()
    {
        final int[] seen = new int[1];
        map.addTileChangedListener((tx, ty, oldTile, newTile) ->
        {
            seen[0] = map.get(tx, ty);
            assertThrows(IllegalStateException.class, () -> map.set(0, 0, 1));
            assertThrows(IllegalStateException.class, () -> map.clear(0, 0));
            assertThrows(IllegalStateException.class, () -> map.destroy(0, 0));
            assertThrows(IllegalStateException.class, map::close);
        });

        map.set(1, 1, 3);

        assertEquals(3, seen[0]);
        assertEquals(0, map.get(0, 0));
        assertFalse(map.isClosed());
        map.set(0, 0, 1);
        assertEquals(1, map.get(0, 0));
    }

    /**
     * A listener added during a destroy receives the changes of the next call.
     */
    @Test
    void testListenerSetDuringDestroy()
    {
        final StringBuilder other = new StringBuilder();
        final TileChangedListener late = (x, y, o, n) -> other.append(x).append(',').append(y).append(';');
        map.getTileset().setAutoTileRules(SIDES);
        map.addTileChangedListener((tx, ty, oldTile, newTile) ->
        {
            if (newTile == TileMap.EMPTY)
            {
                map.addTileChangedListener(late);
            }
        });

        map.destroy(1, 1);
        map.set(2, 2, 5);

        assertEquals("1,1,0,-1;1,2,0,1;2,1,0,4;1,0,0,2;0,1,0,3;2,2,0,5;", log.toString());
        assertEquals("2,2;", other.toString());
    }

    /**
     * An exception of the listener propagates, the destroy stops before its remaining neighbors, and the map can
     * change again.
     */
    @Test
    void testListenerException()
    {
        map.getTileset().setAutoTileRules(SIDES);
        final IllegalStateException failure = new IllegalStateException("listener");
        map.addTileChangedListener((tx, ty, oldTile, newTile) ->
        {
            if (newTile == 1)
            {
                throw failure;
            }
        });

        assertSame(failure, assertThrows(IllegalStateException.class, () -> map.destroy(1, 1)));

        assertEquals(TileMap.EMPTY, map.get(1, 1));
        assertEquals(1, map.get(1, 2));
        assertEquals(0, map.get(2, 1));
        map.set(2, 1, 4);
        assertEquals(4, map.get(2, 1));
    }

    /**
     * The tileset has no rules by default, keeps the rules set, and refuses null rules or a tile outside it.
     */
    @Test
    void testTilesetRules()
    {
        final Tileset tileset = map.getTileset();
        final AutoTileRules outside = new AutoTileRules.Builder().add(0, 0, 6).build();
        final AutoTileRules last = new AutoTileRules.Builder().add(0, 0, 5).build();

        assertSame(AutoTileRules.NONE, tileset.getAutoTileRules());
        tileset.setAutoTileRules(SIDES);
        assertSame(SIDES, tileset.getAutoTileRules());
        assertThrows(IllegalArgumentException.class, () -> tileset.setAutoTileRules(null));
        assertThrows(IllegalArgumentException.class, () -> tileset.setAutoTileRules(outside));
        assertSame(SIDES, tileset.getAutoTileRules());
        tileset.setAutoTileRules(last);
        assertSame(last, tileset.getAutoTileRules());
        tileset.setAutoTileRules(AutoTileRules.NONE);
        assertSame(AutoTileRules.NONE, tileset.getAutoTileRules());
    }

    /**
     * A closed map refuses destroy and the listener, and its tileset refuses the rules.
     */
    @Test
    void testClosed()
    {
        final Tileset tileset = map.getTileset();
        map.close();

        assertThrows(IllegalStateException.class, () -> map.destroy(0, 0));
        assertThrows(IllegalStateException.class, () -> map.addTileChangedListener(recorder));
        assertThrows(IllegalStateException.class, () -> map.removeTileChangedListener(recorder));
        assertThrows(IllegalStateException.class, tileset::getAutoTileRules);
        assertThrows(IllegalStateException.class, () -> tileset.setAutoTileRules(SIDES));
    }

    /**
     * Destroy then render, headless: the next frame draws the 8 remaining tiles with their new sheet cells.
     */
    @Test
    void testDestroyThenRender()
    {
        map.getTileset().setAutoTileRules(SIDES);
        map.setRenderMargin(0);
        final CommandBuffer commands = new CommandBuffer(SIZE * TILE, SIZE * TILE, 16);
        map.render(commands, 0, 0, SIZE * TILE, SIZE * TILE);
        assertEquals(9, commands.size());

        map.destroy(1, 1);
        commands.clear();
        map.render(commands, 0, 0, SIZE * TILE, SIZE * TILE);

        assertEquals(8, commands.size());
        // Top row: (0, 2) tile 0, (1, 2) tile 1, (2, 2) tile 0
        final RenderCommand command = new RenderCommand();
        commands.readEntry(1, command);
        assertEquals(TILE, command.getSourceX());
        assertEquals(0, command.getSourceY());
        assertEquals(TILE, command.getX());
        // Middle row: (0, 1) tile 3, (2, 1) tile 4, the center empty
        commands.readEntry(3, command);
        assertEquals(0, command.getSourceX());
        assertEquals(TILE, command.getSourceY());
        commands.readEntry(4, command);
        assertEquals(TILE, command.getSourceX());
        assertEquals(TILE, command.getSourceY());
        assertEquals(2 * TILE, command.getX());
        // Bottom row: (1, 0) tile 2
        commands.readEntry(6, command);
        assertEquals(2 * TILE, command.getSourceX());
        assertEquals(2 * TILE, command.getY());
    }
}
