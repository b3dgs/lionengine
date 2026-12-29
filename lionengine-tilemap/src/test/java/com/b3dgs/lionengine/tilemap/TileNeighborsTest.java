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

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the auto-tiling of cells that are not square: the neighbors of the mask are the cells that share a side in
 * the drawn layout, and tiles placed and removed join theirs (REQ-MAP-029, ADR-0616).
 */
final class TileNeighborsTest
{
    /** Key of the tileset image: 16 by 16 tiles of one pixel, one per mask. */
    private static final ResourceKey IMAGE = new ResourceKey("tiles/roads.png");
    /** Id of the tileset sheet. */
    private static final ResourceKey TILES = new ResourceKey("tiles/roads.tsj");
    /** Side of the image, in tiles. */
    private static final int SIDE = 16;
    /** Side of the map, in cells. */
    private static final int SIZE = 5;
    /** The sides of a square and of a diamond. */
    private static final int SIDES = AutoTileRules.NORTH | AutoTileRules.EAST | AutoTileRules.SOUTH | AutoTileRules.WEST;

    /** The horizontal side of the neighbor of each bit. */
    private static final int[] RIGHT = {0, 1, 1, 1, 0, -1, -1, -1};
    /** The vertical side of the neighbor of each bit. */
    private static final int[] UP = {1, 1, 0, -1, -1, -1, 0, 1};

    /** The group of the tileset. */
    private SheetGroup group;
    /** The map. */
    private TileMap map;

    /**
     * Creates the test.
     */
    TileNeighborsTest()
    {
        super();
    }

    /**
     * Prepares an empty map whose rules give each filled cell the tile of its mask.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(SIDE, SIDE, new int[SIDE * SIDE]).write());
        group = new SheetGroup(new ImageCache(new Resources(provider), new RecordingBackend()));
        group.add(TILES, IMAGE, new SheetGrid(1, 1));
        map = new TileMap(group, TILES, SIZE, SIZE);
        final AutoTileRules.Builder builder = new AutoTileRules.Builder();
        for (int mask = 0; mask < SIDE * SIDE; mask++)
        {
            builder.add(mask, ~mask & 0xFF, mask);
        }
        map.getTileset().setAutoTileRules(builder.build());
    }

    /**
     * Closes the map.
     */
    @AfterEach
    void close()
    {
        map.close();
        group.release();
    }

    /**
     * Counts the corners two cells share in a layout.
     *
     * @param layout The layout.
     * @param tx The column of the first cell.
     * @param ty The row of the first cell.
     * @param x The column of the second cell.
     * @param y The row of the second cell.
     * @return The corners.
     */
    private static int countShared(TileLayout layout, int tx, int ty, int x, int y)
    {
        final Set<String> corners = new HashSet<>();
        final int[] xs = new int[TileLayout.MAX_OUTLINE];
        final int[] ys = new int[TileLayout.MAX_OUTLINE];
        int count = layout.getOutline(tx, ty, xs, ys);
        for (int i = 0; i < count; i++)
        {
            corners.add(xs[i] + "," + ys[i]);
        }
        int shared = 0;
        count = layout.getOutline(x, y, xs, ys);
        for (int i = 0; i < count; i++)
        {
            if (corners.contains(xs[i] + "," + ys[i]))
            {
                shared++;
            }
        }
        return shared;
    }

    /**
     * The neighbors of a hexagon are the six cells that share a side with it, each on the side its bit names.
     *
     * @param stagger The stagger.
     */
    @ParameterizedTest
    @EnumSource(TileStagger.class)
    void testHexagons(TileStagger stagger)
    {
        final TileLayout layout = new HexagonalLayout(SIZE, SIZE, 16, 16, 8, stagger);
        for (int cell = 0; cell < 4; cell++)
        {
            final int tx = 2 + cell % 2;
            final int ty = 2 + cell / 2;
            final int[] around = TileNeighbors.of(stagger, tx, ty);
            final Set<String> found = new HashSet<>();
            for (int bit = 0; bit < TileNeighbors.COUNT; bit++)
            {
                if (TileNeighbors.has(around, bit))
                {
                    final int x = tx + TileNeighbors.getX(around, bit);
                    final int y = ty + TileNeighbors.getY(around, bit);
                    found.add(x + "," + y);
                    assertEquals(2, countShared(layout, tx, ty, x, y));
                    assertEquals(RIGHT[bit],
                                 Integer.signum(layout.getCellLeft(x, y) - layout.getCellLeft(tx, ty)));
                    assertEquals(UP[bit],
                                 Integer.signum(layout.getCellBottom(x, y) - layout.getCellBottom(tx, ty)));
                }
            }
            assertEquals(6, found.size());
        }
    }

    /**
     * The four sides of a diamond are the four sides of the mask of rows and columns: north up to the right, east down
     * to the right.
     */
    @Test
    void testDiamonds()
    {
        final TileLayout layout = new IsometricLayout(SIZE, SIZE, 16, 8);
        final int[] around = TileNeighbors.of(null, 2, 2);
        for (int bit = 0; bit < TileNeighbors.COUNT; bit++)
        {
            final int x = 2 + TileNeighbors.getX(around, bit);
            final int y = 2 + TileNeighbors.getY(around, bit);
            assertEquals((SIDES >> bit & 1) + 1, countShared(layout, 2, 2, x, y));
        }
        assertEquals(layout.getCellLeft(2, 2) + 8, layout.getCellLeft(2, 3));
        assertEquals(layout.getCellBottom(2, 2) + 4, layout.getCellBottom(2, 3));
        assertEquals(layout.getCellLeft(2, 2) + 8, layout.getCellLeft(3, 2));
        assertEquals(layout.getCellBottom(2, 2) - 4, layout.getCellBottom(3, 2));
    }

    /**
     * A tile placed on hexagons takes the mask of its six neighbors and gives them theirs; removed, they forget it.
     *
     * @param stagger The stagger.
     */
    @ParameterizedTest
    @EnumSource(TileStagger.class)
    void testPlace(TileStagger stagger)
    {
        map.getTileset().setStagger(stagger);
        assertSame(stagger, map.getTileset().getStagger());
        final int missing = stagger.isRows() ? AutoTileRules.NORTH | AutoTileRules.SOUTH
                                             : AutoTileRules.EAST | AutoTileRules.WEST;
        for (int cell = 0; cell < SIZE * SIZE; cell++)
        {
            map.place(cell % SIZE, cell / SIZE, 0);
        }
        assertEquals(0xFF & ~missing, map.get(2, 2));
        assertEquals(0xFF & ~missing, map.get(3, 3));

        map.destroy(2, 2);
        final int[] around = TileNeighbors.of(stagger, 2, 2);
        int changed = 0;
        for (int bit = 0; bit < TileNeighbors.COUNT; bit++)
        {
            if (TileNeighbors.has(around, bit))
            {
                final int opposite = 1 << (bit + 4) % TileNeighbors.COUNT;
                final int tile = map.get(2 + TileNeighbors.getX(around, bit), 2 + TileNeighbors.getY(around, bit));
                assertEquals(0xFF & ~missing & ~opposite, tile);
                changed++;
            }
        }
        assertEquals(6, changed);

        final int before = map.get(1, 2);
        map.autoTile();
        assertEquals(before, map.get(1, 2));
    }

    /**
     * Rows and columns have the eight neighbors, by default and again once the stagger is taken off.
     */
    @Test
    void testDefault()
    {
        assertNull(map.getTileset().getStagger());
        map.getTileset().setStagger(TileStagger.ODD_ROWS);
        map.getTileset().setStagger(null);
        for (int cell = 0; cell < SIZE * SIZE; cell++)
        {
            map.place(cell % SIZE, cell / SIZE, 0);
        }
        assertEquals(0xFF, map.get(2, 2));
    }

    /**
     * The stagger of a closed map is refused, that of a layout is the one of its hexagons.
     */
    @Test
    void testStagger()
    {
        final TileMap closed = new TileMap(group, TILES, 1, 1);
        final Tileset tileset = closed.getTileset();
        closed.close();
        assertAll(() -> assertThrows(IllegalStateException.class, () -> tileset.setStagger(null)),
                  () -> assertThrows(IllegalStateException.class, tileset::getStagger),
                  () -> assertNull(TileStagger.of(null)),
                  () -> assertNull(TileStagger.of(new IsometricLayout(1, 1, 2, 2))),
                  () -> assertSame(TileStagger.EVEN_COLUMNS,
                                   TileStagger.of(new HexagonalLayout(1, 1, 8, 8, 4, TileStagger.EVEN_COLUMNS))));
    }
}
