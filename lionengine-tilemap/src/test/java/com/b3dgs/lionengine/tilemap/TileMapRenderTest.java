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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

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
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the viewport rendering of {@link TileMap}: the visible tile range (edges, partial tiles, outside the map,
 * margin), one command per visible non-empty tile with its source rectangle, position and layer, the Y flip, the map
 * never changed and a cost independent of the map size (REQ-MAP-005, REQ-LOOP-006, ADR-0009, ADR-0028, ADR-0029,
 * ADR-0087).
 */
final class TileMapRenderTest
{
    /** Key of the tileset image: 48 by 32 pixels, 3 by 2 tiles of 16 by 16 pixels. */
    private static final ResourceKey IMAGE = new ResourceKey("tiles/ground.png");
    /** Id of the tileset sheet. */
    private static final ResourceKey TILES = new ResourceKey("tiles/ground.tsj");
    /** Size of a tile in pixels. */
    private static final int TILE = 16;
    /** Number of tiles of the tileset. */
    private static final int TILE_COUNT = 6;
    /** Width of the map in tiles. */
    private static final int WIDTH = 5;
    /** Height of the map in tiles. */
    private static final int HEIGHT = 3;
    /** Width of the map in pixels. */
    private static final int PIXEL_WIDTH = WIDTH * TILE;
    /** Height of the map in pixels. */
    private static final int PIXEL_HEIGHT = HEIGHT * TILE;
    /** Logical frame size of the command buffers. */
    private static final int FRAME = 320;

    /** The image cache. */
    private ImageCache cache;
    /** The scene's handle on the sheet group. */
    private SheetGroup group;
    /** The command buffer of the frame. */
    private CommandBuffer commands;

    /**
     * Creates the test.
     */
    TileMapRenderTest()
    {
        super();
    }

    /**
     * Prepares a cache, a group holding the tileset and a command buffer.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(48, 32, new int[48 * 32]).write());
        cache = new ImageCache(new Resources(provider), new RecordingBackend());
        group = new SheetGroup(cache);
        group.add(TILES, IMAGE, new SheetGrid(TILE, TILE));
        commands = new CommandBuffer(FRAME, FRAME, 1);
    }

    /**
     * The first tile of a range: the tile holding the first pixel, minus the margin, never below {@code 0}.
     *
     * @param start The first pixel.
     * @param margin The margin.
     * @param expected The first tile.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, 0, 0", "15, 0, 0", "16, 0, 1", "17, 0, 1", "-1, 0, 0", "-17, 0, 0", "32, 1, 1", "16, 1, 0", "0, 1, 0",
        "64, 2, 2", "2147483647, 0, 134217727", "-2147483648, 2147483647, 0", "160, 2147483647, 0"
    })
    void testFirstTile(int start, int margin, long expected)
    {
        assertEquals(expected, TileCells.firstTile(start, TILE, margin));
    }

    /**
     * The last tile of a range: the tile holding the last pixel, plus the margin, never beyond the map; below
     * {@code 0} when the span ends left of the map.
     *
     * @param start The first pixel.
     * @param length The length.
     * @param margin The margin.
     * @param expected The last tile.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, 16, 0, 0", "0, 17, 0, 1", "8, 16, 0, 1", "15, 1, 0, 0", "16, 1, 0, 1", "0, 80, 0, 4", "0, 1000, 0, 4",
        "-32, 16, 0, -2", "-32, 16, 1, -1", "-16, 16, 1, 0", "-16, 16, 0, -1", "48, 16, 1, 4", "48, 16, 3, 4",
        "2147483647, 2147483647, 2147483647, 4", "-2147483648, 1, 0, -134217728"
    })
    void testLastTile(int start, int length, int margin, long expected)
    {
        assertEquals(expected, TileCells.lastTile(start, length, TILE, margin, WIDTH));
    }

    /**
     * A new map renders with a margin of one tile at layer {@code 0}; the margin and the layer are set and read back.
     */
    @Test
    void testDefaults()
    {
        final TileMap map = new TileMap(group, TILES, WIDTH, HEIGHT);

        assertEquals(1, TileMap.DEFAULT_RENDER_MARGIN);
        assertEquals(TileMap.DEFAULT_RENDER_MARGIN, map.getRenderMargin());
        assertEquals(0, map.getLayer());

        map.setRenderMargin(0);
        map.setLayer(-3);

        assertEquals(0, map.getRenderMargin());
        assertEquals(-3, map.getLayer());
        map.setRenderMargin(Integer.MAX_VALUE);
        assertEquals(Integer.MAX_VALUE, map.getRenderMargin());
        map.close();
    }

    /**
     * A negative margin is refused and leaves the margin unchanged.
     */
    @Test
    void testNegativeMargin()
    {
        final TileMap map = new TileMap(group, TILES, WIDTH, HEIGHT);
        map.setRenderMargin(2);

        final IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                                () -> map.setRenderMargin(-1));

        assertEquals("Render margin must not be negative: -1", exception.getMessage());
        assertEquals(2, map.getRenderMargin());
        map.close();
    }

    /**
     * A rectangle covering the map exactly draws every tile once, the bottom row at the bottom of the viewport (Y
     * flip), with the source rectangle of its sheet cell, the texture of the tileset and the layer of the map, from the
     * top row down and each row from the left.
     */
    @Test
    void testWholeMap()
    {
        final TileMap map = filled(WIDTH, HEIGHT);
        map.setRenderMargin(0);
        map.setLayer(2);

        map.render(commands, 0, 0, PIXEL_WIDTH, PIXEL_HEIGHT);

        assertEquals(WIDTH * HEIGHT, commands.size());
        final int texture = map.getTileset().getSheet().getImage().getTexture();
        int entry = 0;
        final RenderCommand command = new RenderCommand();
        for (int ty = HEIGHT - 1; ty >= 0; ty--)
        {
            for (int tx = 0; tx < WIDTH; tx++)
            {
                final int tile = tileOf(tx, ty);
                commands.readEntry(entry, command);
                assertEquals(texture, command.getTexture());
                assertEquals(tile % 3 * TILE, command.getSourceX());
                assertEquals(tile / 3 * TILE, command.getSourceY());
                assertEquals(TILE, command.getSourceWidth());
                assertEquals(TILE, command.getSourceHeight());
                assertEquals(tx * TILE, command.getX());
                assertEquals(PIXEL_HEIGHT - (ty + 1) * TILE, command.getY());
                assertEquals(2, command.getLayer());
                entry++;
            }
        }
        commands.readEntry(WIDTH * (HEIGHT - 1), command);
        assertEquals(PIXEL_HEIGHT - TILE, command.getY());
        commands.readEntry(0, command);
        assertEquals(0.0F, command.getY());
        map.close();
    }

    /**
     * A rectangle starting inside a tile draws the partly visible tiles, offset by the scroll: the bottom-left corner
     * of the rectangle at the bottom-left of the viewport.
     */
    @Test
    void testPartialTiles()
    {
        final TileMap map = filled(WIDTH, HEIGHT);
        map.setRenderMargin(0);

        map.render(commands, 8, 4, 32, 16);

        assertEquals(6, commands.size());
        assertCell(0, 0, 1, map);
        assertCell(5, 2, 0, map);
        final RenderCommand command = new RenderCommand();
        commands.readEntry(1, command);
        assertEquals(8.0F, command.getX());
        assertEquals(-12.0F, command.getY());
        commands.readEntry(3, command);
        assertEquals(-8.0F, command.getX());
        assertEquals(4.0F, command.getY());
        map.close();
    }

    /**
     * A rectangle aligned on the tiles draws only the tiles it covers: the tile after its right and top edges is left
     * out with a margin of {@code 0}.
     */
    @Test
    void testAlignedEdges()
    {
        final TileMap map = filled(WIDTH, HEIGHT);
        map.setRenderMargin(0);

        map.render(commands, TILE, TILE, TILE, TILE);

        assertEquals(1, commands.size());
        assertCell(0, 1, 1, map);
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(0.0F, command.getX());
        assertEquals(0.0F, command.getY());
        map.close();
    }

    /**
     * The margin adds the tiles around the visible ones on each side, clamped to the map.
     */
    @Test
    void testMargin()
    {
        final TileMap map = filled(WIDTH, HEIGHT);

        map.render(commands, TILE, TILE, TILE, TILE);

        assertEquals(9, commands.size());
        assertCell(0, 0, 2, map);
        assertCell(8, 2, 0, map);
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(-TILE, command.getX());
        assertEquals(-TILE, command.getY());

        commands.clear();
        map.setRenderMargin(2);
        map.render(commands, 0, 0, TILE, TILE);

        assertEquals(9, commands.size());
        assertCell(0, 0, 2, map);
        assertCell(8, 2, 0, map);

        commands.clear();
        map.setRenderMargin(Integer.MAX_VALUE);
        map.render(commands, 0, 0, 1, 1);

        assertEquals(WIDTH * HEIGHT, commands.size());
        map.close();
    }

    /**
     * A rectangle outside the map draws nothing; the margin draws the edge tiles of a rectangle just outside it, the
     * margin applying vertically too.
     */
    @Test
    void testOutsideMap()
    {
        final TileMap map = filled(WIDTH, HEIGHT);
        map.setRenderMargin(0);

        map.render(commands, PIXEL_WIDTH, 0, TILE, TILE);
        map.render(commands, -TILE, 0, TILE, TILE);
        map.render(commands, 0, PIXEL_HEIGHT, TILE, TILE);
        map.render(commands, 0, -TILE, TILE, TILE);
        map.render(commands, -1000, -1000, 999, 999);
        map.render(commands, Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE);
        map.render(commands, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE);

        assertEquals(0, commands.size());

        map.setRenderMargin(1);
        map.render(commands, PIXEL_WIDTH, 0, TILE, TILE);

        assertEquals(2, commands.size());
        assertCell(0, 4, 1, map);
        assertCell(1, 4, 0, map);
        final RenderCommand command = new RenderCommand();
        commands.readEntry(1, command);
        assertEquals(-TILE, command.getX());
        assertEquals(0.0F, command.getY());
        commands.readEntry(0, command);
        assertEquals(-TILE, command.getY());
        map.close();
    }

    /**
     * Empty cells add no command, and rendering never changes the map.
     */
    @Test
    void testEmptyCellsAndReadOnly()
    {
        final TileMap map = new TileMap(group, TILES, WIDTH, HEIGHT);
        map.set(1, 0, 4);
        map.set(3, 2, 0);
        final int[] before = map.getCells().clone();

        map.render(commands, 0, 0, PIXEL_WIDTH, PIXEL_HEIGHT);

        assertEquals(2, commands.size());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(3 * TILE, command.getX());
        assertEquals(0.0F, command.getY());
        assertEquals(0, command.getSourceX());
        commands.readEntry(1, command);
        assertEquals(TILE, command.getX());
        assertEquals(2 * TILE, command.getY());
        assertEquals(TILE, command.getSourceX());
        assertEquals(TILE, command.getSourceY());
        assertArrayEquals(before, map.getCells());
        assertEquals(1, map.getRenderMargin());
        map.close();
    }

    /**
     * The positions are relative to the current viewport of the buffer, which the map neither sets nor resets.
     */
    @Test
    void testViewportOfBuffer()
    {
        final TileMap map = filled(WIDTH, HEIGHT);
        map.setRenderMargin(0);
        commands.setViewport(new Viewport(100, 50, TILE, TILE));

        map.render(commands, 0, 0, TILE, TILE);

        assertEquals(1, commands.size());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(0.0F, command.getX());
        assertEquals(0.0F, command.getY());
        assertEquals(100, command.getViewportX());
        assertEquals(50, command.getViewportY());
        map.close();
    }

    /**
     * The same rectangle adds the same commands on a map of 10 by 10 tiles and on one of 1000 by 1000 tiles, 7 columns
     * by 6 rows with the default margin: the cost does not depend on the map size.
     */
    @Test
    void testIndependentOfMapSize()
    {
        final TileMap small = filled(10, 10);
        final TileMap large = filled(1000, 1000);
        final CommandBuffer other = new CommandBuffer(FRAME, FRAME, 1);

        small.render(commands, 40, 24, 64, 48);
        large.render(other, 40, 24, 64, 48);

        assertEquals(7 * 6, commands.size());
        assertEquals(commands.size(), other.size());
        final RenderCommand command = new RenderCommand();
        final RenderCommand second = new RenderCommand();
        for (int entry = 0; entry < commands.size(); entry++)
        {
            commands.readEntry(entry, command);
            other.readEntry(entry, second);
            assertEquals(command.getX(), second.getX());
            assertEquals(command.getY(), second.getY());
            assertEquals(command.getSourceX(), second.getSourceX());
            assertEquals(command.getSourceY(), second.getSourceY());
        }
        small.close();
        large.close();
    }

    /**
     * A {@code null} buffer and sizes below {@code 1} are refused before anything is added.
     */
    @Test
    void testInvalidArguments()
    {
        final TileMap map = filled(WIDTH, HEIGHT);

        assertEquals("Commands must not be null",
                     assertThrows(IllegalArgumentException.class, () -> map.render(null, 0, 0, 1, 1)).getMessage());
        assertEquals("Render width must be positive: 0",
                     assertThrows(IllegalArgumentException.class, () -> map.render(commands, 0, 0, 0, 1))
                             .getMessage());
        assertEquals("Render height must be positive: -1",
                     assertThrows(IllegalArgumentException.class, () -> map.render(commands, 0, 0, 1, -1))
                             .getMessage());
        assertEquals(0, commands.size());
        map.close();
    }

    /**
     * Once closed, rendering and the render settings throw an {@link IllegalStateException}, before any check of their
     * arguments, and add nothing.
     */
    @Test
    void testClosed()
    {
        final TileMap map = filled(WIDTH, HEIGHT);
        map.close();

        assertEquals(TileMap.ERROR_CLOSED,
                     assertThrows(IllegalStateException.class, () -> map.render(commands, 0, 0, 1, 1)).getMessage());
        assertEquals(TileMap.ERROR_CLOSED,
                     assertThrows(IllegalStateException.class, () -> map.render(null, 0, 0, 0, 0)).getMessage());
        assertEquals(TileMap.ERROR_CLOSED,
                     assertThrows(IllegalStateException.class, map::getRenderMargin).getMessage());
        assertEquals(TileMap.ERROR_CLOSED,
                     assertThrows(IllegalStateException.class, () -> map.setRenderMargin(-1)).getMessage());
        assertEquals(TileMap.ERROR_CLOSED, assertThrows(IllegalStateException.class, map::getLayer).getMessage());
        assertEquals(TileMap.ERROR_CLOSED,
                     assertThrows(IllegalStateException.class, () -> map.setLayer(1)).getMessage());
        assertEquals(0, commands.size());
    }

    /**
     * Creates a map with every cell set to {@link #tileOf(int, int)}.
     *
     * @param width The width in tiles.
     * @param height The height in tiles.
     * @return The map.
     */
    private TileMap filled(int width, int height)
    {
        final TileMap map = new TileMap(group, TILES, width, height);
        for (int ty = 0; ty < height; ty++)
        {
            for (int tx = 0; tx < width; tx++)
            {
                map.set(tx, ty, tileOf(tx, ty));
            }
        }
        return map;
    }

    /**
     * Returns the tile set at a cell by {@link #filled(int, int)}.
     *
     * @param tx The horizontal tile coordinate.
     * @param ty The vertical tile coordinate.
     * @return The tile.
     */
    private static int tileOf(int tx, int ty)
    {
        return (tx + ty * WIDTH) % TILE_COUNT;
    }

    /**
     * Checks that an entry draws a cell: its source rectangle is the sheet cell of the tile of the cell.
     *
     * @param entry The entry.
     * @param tx The horizontal tile coordinate.
     * @param ty The vertical tile coordinate.
     * @param map The map.
     */
    private void assertCell(int entry, int tx, int ty, TileMap map)
    {
        final int tile = map.get(tx, ty);
        final RenderCommand command = new RenderCommand();
        commands.readEntry(entry, command);
        assertEquals(tile % 3 * TILE, command.getSourceX(), "Source X of entry " + entry);
        assertEquals(tile / 3 * TILE, command.getSourceY(), "Source Y of entry " + entry);
    }
}
