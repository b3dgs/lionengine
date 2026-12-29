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
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.AnimationLoop;
import com.b3dgs.lionengine.graphics.Image;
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
 * Tests of {@link TileLayoutView}: the place, the order and the layer of the tiles, the ones in view only, the raised
 * cells and the cell under a point (REQ-MAP-026, REQ-MAP-027, ADR-0610).
 */
final class TileLayoutViewTest
{
    /** Key of the tileset image: 4 tiles of 16 by 24 pixels in a row. */
    private static final ResourceKey IMAGE = new ResourceKey("tiles/houses.png");
    /** Id of the tileset sheet. */
    private static final ResourceKey TILES = new ResourceKey("tiles/houses.tsj");
    /** Width of a tile, in pixels: the width of a cell. */
    private static final int TILE_WIDTH = 16;
    /** Height of a tile, in pixels: three times the height of a cell. */
    private static final int TILE_HEIGHT = 24;
    /** Number of tiles. */
    private static final int TILE_COUNT = 4;
    /** Height of a cell, in pixels. */
    private static final int CELL_HEIGHT = 8;
    /** Width of the map, in cells. */
    private static final int WIDTH = 4;
    /** Height of the map, in cells. */
    private static final int HEIGHT = 3;
    /** Size of the frame. */
    private static final int FRAME = 100;
    /** Bytes tolerated for the measure itself. */
    private static final long TOLERANCE = 1024L;
    /** Measured frames. */
    private static final int FRAMES = 500;

    /** The image cache. */
    private ImageCache cache;
    /** The group of the tileset. */
    private SheetGroup group;
    /** The map, empty. */
    private TileMap map;
    /** The commands of a frame. */
    private CommandBuffer commands;

    /**
     * Creates the test.
     */
    TileLayoutViewTest()
    {
        super();
    }

    /**
     * Gives the layouts of the size of the map.
     *
     * @return The layouts.
     */
    static List<TileLayout> layouts()
    {
        return List.of(new IsometricLayout(WIDTH, HEIGHT, TILE_WIDTH, CELL_HEIGHT),
                       new HexagonalLayout(WIDTH, HEIGHT, TILE_WIDTH, CELL_HEIGHT, 4, TileStagger.ODD_ROWS),
                       new HexagonalLayout(WIDTH, HEIGHT, TILE_WIDTH, CELL_HEIGHT, 4, TileStagger.EVEN_COLUMNS));
    }

    /**
     * Prepares an empty map.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        final int width = TILE_WIDTH * TILE_COUNT;
        provider.put(IMAGE, PngWriter.rgba(width, TILE_HEIGHT, new int[width * TILE_HEIGHT]).write());
        cache = new ImageCache(new Resources(provider), new RecordingBackend());
        group = new SheetGroup(cache);
        group.add(TILES, IMAGE, new SheetGrid(TILE_WIDTH, TILE_HEIGHT));
        map = new TileMap(group, TILES, WIDTH, HEIGHT);
        commands = new CommandBuffer(FRAME, FRAME, 1);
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
     * Places a tile in every cell.
     */
    private void fill()
    {
        for (int ty = 0; ty < HEIGHT; ty++)
        {
            for (int tx = 0; tx < WIDTH; tx++)
            {
                map.set(tx, ty, (tx + ty) % TILE_COUNT);
            }
        }
    }

    /**
     * Describes the commands of the frame in the order they are drawn.
     *
     * @return For each one its position, its tile and its layer.
     */
    private List<String> describe()
    {
        final List<String> found = new ArrayList<>();
        final RenderCommand command = new RenderCommand();
        for (int rank = 0; rank < commands.size(); rank++)
        {
            commands.read(rank, command);
            found.add(describe((int) command.getX(),
                               (int) command.getY(),
                               command.getSourceX() / TILE_WIDTH,
                               command.getLayer()));
        }
        return found;
    }

    /**
     * Describes a command.
     *
     * @param x The left edge of the tile.
     * @param y The top edge of the tile.
     * @param tile The tile.
     * @param layer The layer.
     * @return The description.
     */
    private static String describe(int x, int y, int tile, int layer)
    {
        return x + "," + y + " tile " + tile + " layer " + layer;
    }

    /**
     * The heights of the whole map replace those of its cells, and raise the tiles and the cell under a point.
     */
    @Test
    void testSetHeights()
    {
        fill();
        final IsometricLayout layout = new IsometricLayout(WIDTH, HEIGHT, TILE_WIDTH, CELL_HEIGHT);
        final TileLayoutView view = new TileLayoutView(map, layout);
        view.setHeight(0, 0, 40);
        final int[] steps = new int[WIDTH * HEIGHT];
        steps[WIDTH - 1] = 3;
        view.setHeights(new TileHeights(WIDTH, HEIGHT, 5, steps));

        final double px = layout.getCellLeft(WIDTH - 1, 0) + TILE_WIDTH / 2.0;
        final double py = layout.getCellBottom(WIDTH - 1, 0) + CELL_HEIGHT / 2.0;
        assertAll(() -> assertEquals(0, view.getHeight(0, 0)),
                  () -> assertEquals(15, view.getHeight(WIDTH - 1, 0)),
                  () -> assertEquals(WIDTH - 1, view.getCellAt(px, py + 15.0)));

        final TileHeights other = new TileHeights(HEIGHT, WIDTH, 5, steps);
        assertThrows(IllegalArgumentException.class, () -> view.setHeights(other));
        assertEquals(15, view.getHeight(WIDTH - 1, 0));

        view.setHeights(null);
        assertEquals(0, view.getHeight(WIDTH - 1, 0));
        assertEquals(WIDTH - 1, view.getCellAt(px, py));
    }

    /**
     * The tiles of an isometric map are drawn from the farthest to the nearest, their images from the bottom of their
     * cell up.
     */
    @Test
    void testIsometricOrder()
    {
        map.set(0, 0, 0);
        map.set(3, 0, 1);
        map.set(0, 2, 2);
        map.set(1, 1, 3);
        map.setLayer(5);
        final TileLayoutView view = new TileLayoutView(map, new IsometricLayout(WIDTH, HEIGHT, TILE_WIDTH, CELL_HEIGHT));

        view.render(commands, 0, 0, FRAME, FRAME);

        assertEquals(List.of(describe(16, 100 - 20 - 24, 2, 5),
                             describe(0, 100 - 12 - 24, 0, 5),
                             describe(16, 100 - 12 - 24, 3, 5),
                             describe(24, 100 - 24, 1, 5)),
                     describe());
    }

    /**
     * A sorted view gives each depth line a layer, an object the one between the tiles behind and before it, and a
     * building placed or removed shows in the next frame.
     */
    @Test
    void testDepthSorted()
    {
        map.setLayer(10);
        final TileLayoutView view = new TileLayoutView(map, new IsometricLayout(WIDTH, HEIGHT, TILE_WIDTH, CELL_HEIGHT));
        assertFalse(view.isDepthSorted());
        view.setDepthSorted(true);
        assertTrue(view.isDepthSorted());
        assertEquals(13, view.getLayerCount());

        map.set(0, 2, 0);
        map.set(1, 1, 1);
        map.set(3, 0, 2);
        view.render(commands, 0, 0, FRAME, FRAME);
        assertEquals(List.of(describe(16, 100 - 20 - 24, 0, 11),
                             describe(16, 100 - 12 - 24, 1, 15),
                             describe(24, 100 - 24, 2, 21)),
                     describe());

        final int center = 12 + CELL_HEIGHT / 2;
        assertAll(() -> assertEquals(16, view.getLayerAt(center), "On the building"),
                  () -> assertEquals(14, view.getLayerAt(center + 0.1), "Just behind it"),
                  () -> assertEquals(10, view.getLayerAt(1000.0), "Behind every tile"),
                  () -> assertEquals(22, view.getLayerAt(-1000.0), "Before every tile"));

        map.clear(1, 1);
        commands.clear();
        view.render(commands, 0, 0, FRAME, FRAME);
        assertEquals(2, commands.size());
    }

    /**
     * Whatever the rectangle, the tiles drawn are those whose image is in it, and nothing else.
     *
     * @param layout The layout.
     */
    @ParameterizedTest
    @MethodSource("layouts")
    void testCulling(TileLayout layout)
    {
        fill();
        final TileLayoutView view = new TileLayoutView(map, layout);
        map.getTileset().setImageOffset(3, -2);
        for (int pass = 0; pass < 2; pass++)
        {
            for (int y = -TILE_HEIGHT - 4; y < layout.getPixelHeight() + 40; y += 3)
            {
                for (int x = -TILE_WIDTH - 4; x < layout.getPixelWidth() + 4; x += 3)
                {
                    commands.clear();
                    view.render(commands, x, y, 13, 9, 2, 1);
                    final List<String> expected = visible(view, x, y);
                    final List<String> found = describe();
                    Collections.sort(expected);
                    Collections.sort(found);
                    assertEquals(expected, found);
                }
            }
            view.setHeight(2, 1, 30);
            view.setHeight(0, 2, 5);
        }
    }

    /**
     * Describes the tiles of the full map whose image is in a rectangle of 13 by 9 pixels and margins of 2 and 1, or
     * raised over it.
     *
     * @param view The view.
     * @param x The left edge of the rectangle.
     * @param y The bottom edge of the rectangle.
     * @return The commands expected, in no order.
     */
    private static List<String> visible(TileLayoutView view, int x, int y)
    {
        final List<String> expected = new ArrayList<>();
        for (int ty = 0; ty < HEIGHT; ty++)
        {
            for (int tx = 0; tx < WIDTH; tx++)
            {
                final int left = view.getLayout().getCellLeft(tx, ty) + 3;
                final int bottom = view.getLayout().getCellBottom(tx, ty) - 2 + view.getHeight(tx, ty);
                if (left < x + 15 && left + TILE_WIDTH > x - 2 && bottom - view.getHeight(tx, ty) < y + 10
                    && bottom + TILE_HEIGHT > y - 1)
                {
                    expected.add(describe(left - x, y + 9 - bottom - TILE_HEIGHT, (tx + ty) % TILE_COUNT, 0));
                }
            }
        }
        return expected;
    }

    /**
     * The cell under a point follows the raised ground: the nearest raised shape holding the point.
     *
     * @param layout The layout.
     */
    @ParameterizedTest
    @MethodSource("layouts")
    void testRaisedCellAt(TileLayout layout)
    {
        final TileLayoutView view = new TileLayoutView(map, layout);
        assertSame(map, view.getMap());
        assertEquals(layout.getCellAt(20.3, 9.1), view.getCellAt(20.3, 9.1));

        view.setHeight(2, 0, 11);
        view.setHeight(1, 1, 20);
        view.setHeight(3, 2, 3);
        for (double py = -1.77; py < layout.getPixelHeight() + 25.0; py += 1.0)
        {
            for (double px = -1.77; px < layout.getPixelWidth() + 2.0; px += 1.0)
            {
                assertEquals(nearest(view, px, py), view.getCellAt(px, py), px + ", " + py);
            }
        }
    }

    /**
     * Finds the nearest cell whose raised shape holds a point, by testing them all.
     *
     * @param view The view.
     * @param px The horizontal position.
     * @param py The vertical position.
     * @return The cell.
     */
    private static int nearest(TileLayoutView view, double px, double py)
    {
        int nearest = TileLayout.NONE;
        int best = Integer.MAX_VALUE;
        final TileLayout layout = view.getLayout();
        for (int cell = 0; cell < WIDTH * HEIGHT; cell++)
        {
            final int tx = layout.getColumn(cell);
            final int ty = layout.getRow(cell);
            final int bottom = layout.getCellBottom(tx, ty);
            if (layout.getCellAt(px, py - view.getHeight(tx, ty)) == cell && bottom < best)
            {
                best = bottom;
                nearest = cell;
            }
        }
        return nearest;
    }

    /**
     * A tile keeps its animation, its orientation and its normal map.
     */
    @Test
    void testTileFeatures()
    {
        map.getTileset().setAnimation(0, new Animation(new int[]
        {
            0, 3
        }, 0.5, AnimationLoop.LOOP));
        map.set(1, 1, 0, TileOrientation.FLIP_HORIZONTAL);
        final Image normals = cache.load(IMAGE);
        map.setNormalMap(normals);
        map.update(0.6);
        final TileLayoutView view = new TileLayoutView(map, new IsometricLayout(WIDTH, HEIGHT, TILE_WIDTH, CELL_HEIGHT));

        view.render(commands, 0, 0, FRAME, FRAME);

        final RenderCommand command = new RenderCommand();
        commands.read(0, command);
        assertAll(() -> assertEquals(3 * TILE_WIDTH, command.getSourceX()),
                  () -> assertEquals(-1.0F, command.getScaleX()),
                  () -> assertEquals(16.0F + TILE_WIDTH / 2.0F, command.getX()),
                  () -> assertEquals(normals.getTexture(), command.getNormalMap()));
        normals.release();
    }

    /**
     * Drawing and picking allocate nothing.
     */
    @Test
    void testAllocatesNothing()
    {
        fill();
        final TileLayoutView view = new TileLayoutView(map, new IsometricLayout(WIDTH, HEIGHT, TILE_WIDTH, CELL_HEIGHT));
        view.setDepthSorted(true);
        view.setHeight(1, 1, 7);
        final int[] total = new int[2];
        final Runnable frames = () ->
        {
            for (int i = 0; i < FRAMES; i++)
            {
                commands.clear();
                view.render(commands, 0, 0, FRAME, FRAME);
                total[0] = commands.size();
                total[1] = view.getCellAt(24.0, 23.0) + view.getLayerAt(-i);
            }
        };
        frames.run();

        final long allocated = AllocationMeasure.steadyState(frames, TOLERANCE);

        assertTrue(allocated < TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertArrayEquals(new int[]
        {
            WIDTH * HEIGHT, 5 + view.getLayerCount() - 1
        }, total);
    }

    /**
     * Wrong arguments are refused, and a closed map draws no more.
     */
    @Test
    void testRefused()
    {
        final TileLayout layout = new IsometricLayout(WIDTH, HEIGHT, TILE_WIDTH, CELL_HEIGHT);
        final TileLayoutView view = new TileLayoutView(map, layout);
        final TileLayout other = new IsometricLayout(HEIGHT, WIDTH, TILE_WIDTH, CELL_HEIGHT);
        assertAll(() -> assertThrows(IllegalArgumentException.class, () -> new TileLayoutView(null, layout)),
                  () -> assertThrows(IllegalArgumentException.class, () -> new TileLayoutView(map, null)),
                  () -> assertThrows(IllegalArgumentException.class, () -> new TileLayoutView(map, other)),
                  () -> assertThrows(IllegalArgumentException.class, () -> view.setHeight(0, 0, -1)),
                  () -> assertThrows(IndexOutOfBoundsException.class, () -> view.setHeight(WIDTH, 0, 1)),
                  () -> assertThrows(IndexOutOfBoundsException.class, () -> view.getHeight(0, HEIGHT)),
                  () -> assertThrows(IllegalArgumentException.class, () -> view.render(null, 0, 0, 1, 1)),
                  () -> assertThrows(IllegalArgumentException.class, () -> view.render(commands, 0, 0, 0, 1)),
                  () -> assertThrows(IllegalArgumentException.class,
                                     () -> view.render(commands, 0, 0, 1, 1, 0, -1)));
        map.close();
        assertThrows(IllegalStateException.class, () -> view.render(commands, 0, 0, 1, 1));
    }
}
