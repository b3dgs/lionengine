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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link TileMapChunks}: the same picture as the rendering of the map tile by tile, one command per chunk
 * holding a tile, the chunks baked once, baked again after a change, dropped beyond the limit and drawn tile by tile
 * when a frame shows more than the limit, the refusals, the closing and no allocation once baked (REQ-MAP-005,
 * REQ-SPRITE-007, ADR-0158).
 */
final class TileMapChunksTest
{
    /** Key of the tileset image: 12 by 8 pixels, 3 by 2 tiles of 4 by 4 pixels. */
    private static final ResourceKey IMAGE = new ResourceKey("tiles/ground.png");
    /** Id of the tileset sheet. */
    private static final ResourceKey TILES = new ResourceKey("tiles/ground.tsj");
    /** Size of a tile in pixels. */
    private static final int TILE = 4;
    /** Width of the tileset image in pixels. */
    private static final int IMAGE_WIDTH = 12;
    /** Height of the tileset image in pixels. */
    private static final int IMAGE_HEIGHT = 8;
    /** Number of tiles of the tileset. */
    private static final int TILE_COUNT = 6;
    /** Width of the map in tiles. */
    private static final int WIDTH = 10;
    /** Height of the map in tiles. */
    private static final int HEIGHT = 7;
    /** Side of a chunk in tiles: 4 by 3 chunks, the last column 2 tiles wide and the top row 1 tile high. */
    private static final int CHUNK = 3;
    /** Number of chunks of the map. */
    private static final int CHUNKS = 12;
    /** Width of the view in pixels. */
    private static final int VIEW_WIDTH = 24;
    /** Height of the view in pixels. */
    private static final int VIEW_HEIGHT = 16;
    /** Bytes tolerated for the allocation measurement itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /** The render backend, which keeps the pixels of the textures. */
    private RecordingBackend backend;
    /** The texture store of the backend. */
    private TextureStore textures;
    /** The scene's handle on the sheet group. */
    private SheetGroup group;
    /** The map: every cell filled but the chunk column 2 of the bottom chunk row, left empty. */
    private TileMap map;
    /** The command buffer of the frame. */
    private CommandBuffer commands;

    /**
     * Creates the test.
     */
    TileMapChunksTest()
    {
        super();
    }

    /**
     * Prepares a tileset whose pixels all differ (one tile with transparent pixels), a map and a command buffer.
     */
    @BeforeEach
    void prepare()
    {
        final int[] pixels = new int[IMAGE_WIDTH * IMAGE_HEIGHT];
        for (int i = 0; i < pixels.length; i++)
        {
            pixels[i] = i % 7 == 0 && i < IMAGE_WIDTH ? 0 : 0xFF000000 | (i + 1) * 0x010203;
        }
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(IMAGE_WIDTH, IMAGE_HEIGHT, pixels).write());
        backend = new RecordingBackend();
        textures = backend.getTextureStore();
        group = new SheetGroup(new ImageCache(new Resources(provider), backend));
        group.add(TILES, IMAGE, new SheetGrid(TILE, TILE));
        map = new TileMap(group, TILES, WIDTH, HEIGHT);
        for (int ty = 0; ty < HEIGHT; ty++)
        {
            for (int tx = 0; tx < WIDTH; tx++)
            {
                if (ty >= CHUNK || tx / CHUNK != 2)
                {
                    map.set(tx, ty, (tx * 5 + ty * 3) % TILE_COUNT);
                }
            }
        }
        commands = new CommandBuffer(VIEW_WIDTH, VIEW_HEIGHT, 1);
    }

    /**
     * Draws the commands of the buffer into a picture of the view, as a backend does: the source rectangle of each
     * entry copied at its position, clipped to the view, transparent pixels skipped.
     *
     * @return The picture, row-major from the top.
     */
    private int[] draw()
    {
        final int[] picture = new int[VIEW_WIDTH * VIEW_HEIGHT];
        final RenderCommand command = new RenderCommand();
        for (int rank = 0; rank < commands.size(); rank++)
        {
            commands.read(rank, command);
            final int[] texture = backend.getPixels(command.getTexture());
            final int stride = backend.getTextureWidth(command.getTexture());
            for (int py = 0; py < command.getSourceHeight(); py++)
            {
                for (int px = 0; px < command.getSourceWidth(); px++)
                {
                    final int x = (int) command.getX() + px;
                    final int y = (int) command.getY() + py;
                    final int pixel = texture[(command.getSourceY() + py) * stride + command.getSourceX() + px];
                    if (x >= 0 && x < VIEW_WIDTH && y >= 0 && y < VIEW_HEIGHT && pixel >>> 24 != 0)
                    {
                        picture[y * VIEW_WIDTH + x] = pixel;
                    }
                }
            }
        }
        return picture;
    }

    /**
     * Draws the view with the map, tile by tile.
     *
     * @param x The left edge of the view, in map pixels.
     * @param y The bottom edge of the view, in map pixels.
     * @return The picture.
     */
    private int[] drawTiles(int x, int y)
    {
        commands.clear();
        map.render(commands, x, y, VIEW_WIDTH, VIEW_HEIGHT);
        return draw();
    }

    /**
     * Draws the view with the chunks.
     *
     * @param chunks The chunks.
     * @param x The left edge of the view, in map pixels.
     * @param y The bottom edge of the view, in map pixels.
     * @return The picture.
     */
    private int[] drawChunks(TileMapChunks chunks, int x, int y)
    {
        commands.clear();
        chunks.render(commands, x, y, VIEW_WIDTH, VIEW_HEIGHT);
        return draw();
    }

    /**
     * The chunks draw the picture of the map, whatever the view: inside, across the edges and outside the map.
     *
     * @param x The left edge of the view, in map pixels.
     * @param y The bottom edge of the view, in map pixels.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, 0", "1, 1", "5, 3", "11, 7", "12, 12", "16, 12", "-7, -5", "30, 20", "39, 27", "40, 0", "0, 28", "-24, 0",
        "0, -16", "1000, 1000"
    })
    void testSamePicture(int x, int y)
    {
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, CHUNKS);

        assertArrayEquals(drawTiles(x, y), drawChunks(chunks, x, y));
        assertArrayEquals(drawTiles(x + 3, y + 2), drawChunks(chunks, x + 3, y + 2));
    }

    /**
     * With a margin, both renderings add the tiles around the rectangle at the places the rectangle gives them, so that
     * the picture of the rectangle is the same and what is beside it is drawn too (ADR-0557).
     */
    @Test
    void testMargin()
    {
        final RenderCommand command = new RenderCommand();
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, CHUNKS);
        map.setRenderMargin(0);
        commands.clear();
        map.render(commands, TILE * 2, TILE * 2, TILE, TILE);
        assertEquals(1, commands.size());

        commands.clear();
        map.render(commands, TILE * 2, TILE * 2, TILE, TILE, 1, TILE);
        assertEquals(9, commands.size());
        commands.readEntry(0, command);
        assertEquals(-TILE, command.getX());
        assertEquals(-TILE, command.getY());
        commands.readEntry(8, command);
        assertEquals(TILE, command.getX());
        assertEquals(TILE, command.getY());

        commands.clear();
        map.render(commands, 3, 5, VIEW_WIDTH, VIEW_HEIGHT);
        final int[] picture = draw();
        commands.clear();
        chunks.render(commands, 3, 5, VIEW_WIDTH, VIEW_HEIGHT, 40, 30);
        assertArrayEquals(picture, draw());
        commands.clear();
        map.render(commands, 3, 5, VIEW_WIDTH, VIEW_HEIGHT, 40, 30);
        assertArrayEquals(picture, draw());

        assertThrows(IllegalArgumentException.class, () -> map.render(commands, 0, 0, 1, 1, -1, 0));
        assertThrows(IllegalArgumentException.class, () -> map.render(commands, 0, 0, 1, 1, 0, -1));
        assertThrows(IllegalArgumentException.class, () -> chunks.render(commands, 0, 0, 1, 1, -1, 0));
        chunks.close();
    }

    /**
     * A view adds one command per chunk it shows that holds a tile, at the layer of the map, each a texture of the
     * chunk size; a chunk is baked once and a chunk without tile takes no texture.
     */
    @Test
    void testOneCommandPerChunk()
    {
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, CHUNKS);
        map.setLayer(4);

        assertEquals(CHUNK, chunks.getChunkTiles());
        assertEquals(CHUNKS, chunks.getMaxChunks());
        assertEquals(0, chunks.getBakedCount());

        commands.clear();
        chunks.render(commands, 0, 0, VIEW_WIDTH, VIEW_HEIGHT);
        // 24 by 16 pixels from the corner: chunk columns 0 and 1, chunk rows 0 and 1.
        assertEquals(4, commands.size());
        assertEquals(4, chunks.getBakedCount());
        final RenderCommand command = new RenderCommand();
        commands.read(0, command);
        assertEquals(4, command.getLayer());
        assertEquals(CHUNK * TILE, command.getSourceWidth());
        assertEquals(CHUNK * TILE, command.getSourceHeight());
        assertEquals(0.0F, command.getX());
        assertEquals(VIEW_HEIGHT - 2.0F * CHUNK * TILE, command.getY());
        final int first = command.getTexture();

        commands.clear();
        chunks.render(commands, 0, 0, VIEW_WIDTH, VIEW_HEIGHT);
        commands.read(0, command);
        assertEquals(first, command.getTexture());
        assertEquals(4, chunks.getBakedCount());

        // The whole map: 12 chunks, one of them empty; the edge chunks are smaller.
        final CommandBuffer wide = new CommandBuffer(WIDTH * TILE, HEIGHT * TILE, 1);
        chunks.render(wide, 0, 0, WIDTH * TILE, HEIGHT * TILE);
        assertEquals(CHUNKS - 1, wide.size());
        assertEquals(CHUNKS - 1, chunks.getBakedCount());
        wide.read(0, command);
        assertEquals(TILE, command.getSourceHeight());
        wide.read(CHUNKS - 2, command);
        assertEquals((WIDTH - 3 * CHUNK) * TILE, command.getSourceWidth());
    }

    /**
     * A changed cell bakes its chunk again at the next frame, with a new texture and the old one released; emptying a
     * chunk releases its texture; filling an empty chunk bakes it.
     */
    @Test
    void testChanges()
    {
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, CHUNKS);
        assertArrayEquals(drawTiles(0, 0), drawChunks(chunks, 0, 0));
        final RenderCommand command = new RenderCommand();
        commands.read(commands.size() - 2, command);
        final int before = command.getTexture();

        map.set(1, 1, (map.get(1, 1) + 1) % TILE_COUNT);
        map.destroy(4, 4);
        final int[] expected = drawTiles(0, 0);
        assertArrayEquals(expected, drawChunks(chunks, 0, 0));
        assertFalse(backend.isAlive(before));
        assertEquals(4, chunks.getBakedCount());

        for (int ty = 0; ty < CHUNK; ty++)
        {
            for (int tx = 0; tx < CHUNK; tx++)
            {
                map.clear(tx, ty);
            }
        }
        assertArrayEquals(drawTiles(0, 0), drawChunks(chunks, 0, 0));
        assertEquals(3, commands.size());
        assertEquals(3, chunks.getBakedCount());

        map.set(7, 1, 2);
        assertArrayEquals(drawTiles(12, 0), drawChunks(chunks, 12, 0));
        assertEquals(5, chunks.getBakedCount());
    }

    /**
     * The cells changed by an auto-tiling and by a place bake their chunks again at the next frame, the old textures
     * released, and the picture stays the one of the map (REQ-MAP-016, ADR-0275).
     */
    @Test
    void testAutoTile()
    {
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, CHUNKS);
        assertArrayEquals(drawTiles(0, 0), drawChunks(chunks, 0, 0));
        final RenderCommand command = new RenderCommand();
        commands.read(0, command);
        final int before = command.getTexture();
        map.getTileset()
           .setAutoTileRules(new AutoTileRules.Builder().add(0, AutoTileRules.SOUTH, 1).add(0, 0, 2).build());

        map.autoTile(0, CHUNK, WIDTH, HEIGHT - CHUNK);

        assertEquals(1, map.get(7, CHUNK));
        assertEquals(2, map.get(0, CHUNK));
        assertEquals(2, map.get(0, HEIGHT - 1));
        assertArrayEquals(drawTiles(0, 0), drawChunks(chunks, 0, 0));
        assertFalse(backend.isAlive(before));

        map.place(7, 1, 4);

        assertEquals(1, map.get(7, 1));
        assertArrayEquals(drawTiles(12, 0), drawChunks(chunks, 12, 0));
    }

    /**
     * Beyond the limit, a frame draws the remaining chunks tile by tile, and a later frame drops the chunks drawn
     * longest ago for the ones it shows; the picture stays the one of the map.
     */
    @Test
    void testLimit()
    {
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, 2);

        assertArrayEquals(drawTiles(0, 12), drawChunks(chunks, 0, 12));
        // Four chunks shown: two baked, two drawn tile by tile, 9 tiles each.
        assertEquals(2 + 2 * CHUNK * CHUNK, commands.size());
        assertEquals(2, chunks.getBakedCount());

        // Elsewhere: the two chunks of the first frame are dropped for two of this one.
        assertArrayEquals(drawTiles(24, 12), drawChunks(chunks, 24, 12));
        assertEquals(2, chunks.getBakedCount());
        assertArrayEquals(drawTiles(0, 12), drawChunks(chunks, 0, 12));
        assertEquals(2, chunks.getBakedCount());
    }

    /**
     * Invalid arguments are refused, and a map takes one set of chunks at a time.
     */
    @Test
    void testRefusals()
    {
        assertThrows(IllegalArgumentException.class, () -> TileMapChunks.create(null, textures, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> TileMapChunks.create(map, null, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> TileMapChunks.create(map, textures, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> TileMapChunks.create(map, textures, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> TileMapChunks.create(map, textures, 30_000, 1));

        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, CHUNKS);
        assertThrows(IllegalStateException.class, () -> TileMapChunks.create(map, textures, CHUNK, CHUNKS));
        assertThrows(IllegalArgumentException.class, () -> chunks.render(null, 0, 0, VIEW_WIDTH, VIEW_HEIGHT));
        assertThrows(IllegalArgumentException.class, () -> chunks.render(commands, 0, 0, 0, VIEW_HEIGHT));
        assertThrows(IllegalArgumentException.class, () -> chunks.render(commands, 0, 0, VIEW_WIDTH, 0));
        assertEquals(0, commands.size());
    }

    /**
     * Closing releases the textures, is idempotent, refuses a later render and lets the map take new chunks; closing
     * the map closes its chunks.
     */
    @Test
    void testClose()
    {
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, CHUNKS);
        drawChunks(chunks, 0, 0);
        final RenderCommand command = new RenderCommand();
        commands.read(0, command);
        final int texture = command.getTexture();
        assertTrue(backend.isAlive(texture));

        chunks.close();
        chunks.close();
        assertTrue(chunks.isClosed());
        assertFalse(backend.isAlive(texture));
        assertEquals(0, chunks.getBakedCount());
        assertThrows(IllegalStateException.class, () -> chunks.render(commands, 0, 0, VIEW_WIDTH, VIEW_HEIGHT));
        map.set(0, 0, 1);

        final TileMapChunks again = TileMapChunks.create(map, textures, CHUNK, CHUNKS);
        assertArrayEquals(drawTiles(0, 0), drawChunks(again, 0, 0));
        commands.read(0, command);
        final int other = command.getTexture();
        map.close();
        assertTrue(again.isClosed());
        assertFalse(backend.isAlive(other));
        assertThrows(IllegalStateException.class, () -> TileMapChunks.create(map, textures, CHUNK, CHUNKS));
    }

    /**
     * Frames over chunks already baked allocate nothing, measured in steady state by {@link AllocationMeasure}.
     */
    @Test
    void testBakedFramesAllocateNothing()
    {
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, CHUNKS);
        final long[] total = new long[1];
        frames(chunks);

        final long allocated = AllocationMeasure.steadyState(() -> total[0] = frames(chunks), ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(total[0] > 0L);
    }

    /**
     * Renders many frames scrolling over the map.
     *
     * @param chunks The chunks.
     * @return The number of commands added.
     */
    private long frames(TileMapChunks chunks)
    {
        long total = 0L;
        for (int frame = 0; frame < 1000; frame++)
        {
            commands.clear();
            chunks.render(commands, frame % 20, frame % 13, VIEW_WIDTH, VIEW_HEIGHT);
            total += commands.size();
        }
        return total;
    }

    /**
     * A map refused to close on another thread keeps its chunks, with their textures.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testCloseOnOtherThreadKeepsChunks() throws InterruptedException
    {
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, CHUNKS);
        drawChunks(chunks, 0, 0);
        final int baked = chunks.getBakedCount();
        final IllegalStateException[] refused = new IllegalStateException[1];
        final Thread other = new Thread(() -> refused[0] = assertThrows(IllegalStateException.class, map::close));
        other.start();
        other.join();

        assertNotNull(refused[0]);
        assertFalse(map.isClosed());
        assertFalse(chunks.isClosed());
        assertEquals(baked, chunks.getBakedCount());
        assertArrayEquals(drawTiles(0, 0), drawChunks(chunks, 0, 0));

        map.close();
        assertTrue(chunks.isClosed());
    }
}
