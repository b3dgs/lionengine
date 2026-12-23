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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.graphics.Image;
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
 * Tests of the normal map of {@link TileMap} and {@link TileMapChunks}: none by default, written on every tile entry,
 * the size check, a normal chunk baked beside each chunk with the pixels of the tiles, released with its chunk, baked
 * again when the normal map changes, and no allocation once baked (REQ-SPRITE-017, ADR-0158, ADR-0209, ADR-0223).
 */
final class TileMapNormalMapTest
{
    /** Key of the tileset image: 12 by 8 pixels, 3 by 2 tiles of 4 by 4 pixels. */
    private static final ResourceKey IMAGE = new ResourceKey("tiles/ground.png");
    /** Key of the normal map of the tileset: 12 by 8 pixels. */
    private static final ResourceKey NORMAL = new ResourceKey("tiles/ground-normal.png");
    /** Key of another normal map of the tileset: 12 by 8 pixels. */
    private static final ResourceKey OTHER = new ResourceKey("tiles/ground-other.png");
    /** Key of an image of another size: 4 by 4 pixels. */
    private static final ResourceKey SMALL = new ResourceKey("tiles/small.png");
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
    /** Side of a chunk in tiles. */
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
    /** The image cache. */
    private ImageCache cache;
    /** The scene's handle on the sheet group. */
    private SheetGroup group;
    /** The map: every cell filled. */
    private TileMap map;
    /** The command buffer of the frame. */
    private CommandBuffer commands;

    /**
     * Creates the test.
     */
    TileMapNormalMapTest()
    {
        super();
    }

    /**
     * Creates the pixels of an image of the tileset size, all different.
     *
     * @param seed The first color.
     * @return The pixels.
     */
    private static int[] pixels(int seed)
    {
        final int[] pixels = new int[IMAGE_WIDTH * IMAGE_HEIGHT];
        for (int i = 0; i < pixels.length; i++)
        {
            pixels[i] = 0xFF000000 | (i + seed) * 0x010203;
        }
        return pixels;
    }

    /**
     * Prepares a tileset, two normal maps of its size, a small image, a full map and a command buffer.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(IMAGE_WIDTH, IMAGE_HEIGHT, pixels(1)).write());
        provider.put(NORMAL, PngWriter.rgba(IMAGE_WIDTH, IMAGE_HEIGHT, pixels(500)).write());
        provider.put(OTHER, PngWriter.rgba(IMAGE_WIDTH, IMAGE_HEIGHT, pixels(900)).write());
        provider.put(SMALL, PngWriter.rgba(TILE, TILE, new int[TILE * TILE]).write());
        backend = new RecordingBackend();
        textures = backend.getTextureStore();
        cache = new ImageCache(new Resources(provider), backend);
        group = new SheetGroup(cache);
        group.add(TILES, IMAGE, new SheetGrid(TILE, TILE));
        map = new TileMap(group, TILES, WIDTH, HEIGHT);
        for (int ty = 0; ty < HEIGHT; ty++)
        {
            for (int tx = 0; tx < WIDTH; tx++)
            {
                map.set(tx, ty, (tx * 5 + ty * 3) % TILE_COUNT);
            }
        }
        commands = new CommandBuffer(VIEW_WIDTH, VIEW_HEIGHT, 1);
    }

    /**
     * Draws the normals of the commands of the buffer into a picture of the view: where the colors of an entry are
     * not transparent, the pixel of its normal map at the same texel, {@code 0} where there is none.
     *
     * @return The picture, row-major from the top.
     */
    private int[] drawNormals()
    {
        final int[] picture = new int[VIEW_WIDTH * VIEW_HEIGHT];
        final RenderCommand command = new RenderCommand();
        for (int rank = 0; rank < commands.size(); rank++)
        {
            commands.read(rank, command);
            final int[] colors = backend.getPixels(command.getTexture());
            final int colorStride = backend.getTextureWidth(command.getTexture());
            final int[] normals = backend.getPixels(command.getNormalMap());
            final int normalStride = backend.getTextureWidth(command.getNormalMap());
            for (int py = 0; py < command.getSourceHeight(); py++)
            {
                for (int px = 0; px < command.getSourceWidth(); px++)
                {
                    final int x = (int) command.getX() + px;
                    final int y = (int) command.getY() + py;
                    final int texelX = command.getSourceX() + px;
                    final int texelY = command.getSourceY() + py;
                    if (x >= 0 && x < VIEW_WIDTH && y >= 0 && y < VIEW_HEIGHT && colors[texelY * colorStride + texelX]
                                                                                  >>> 24 != 0)
                    {
                        picture[y * VIEW_WIDTH + x] = normals[texelY * normalStride + texelX];
                    }
                }
            }
        }
        return picture;
    }

    /**
     * Returns the normal map handle of the first command of the buffer.
     *
     * @return The handle.
     */
    private int firstNormal()
    {
        final RenderCommand command = new RenderCommand();
        commands.read(0, command);
        return command.getNormalMap();
    }

    /**
     * Without a normal map, the entries of the map and of its chunks carry none.
     */
    @Test
    void testNoneByDefault()
    {
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, CHUNKS);

        map.render(commands, 0, 0, VIEW_WIDTH, VIEW_HEIGHT);
        final RenderCommand drawn = new RenderCommand();
        for (int entry = 0; entry < commands.size(); entry++)
        {
            commands.readEntry(entry, drawn);
            assertEquals(CommandBuffer.NO_NORMAL_MAP, drawn.getNormalMap());
        }
        commands.clear();
        chunks.render(commands, 0, 0, VIEW_WIDTH, VIEW_HEIGHT);

        assertNull(map.getNormalMap());
        assertTrue(commands.size() > 0);
        assertEquals(CommandBuffer.NO_NORMAL_MAP, firstNormal());
    }

    /**
     * Every tile entry carries the normal map of the tileset, and a normal map set to {@code null} is removed.
     */
    @Test
    void testTiles()
    {
        final Image normal = cache.load(NORMAL);

        map.setNormalMap(normal);
        map.render(commands, 0, 0, VIEW_WIDTH, VIEW_HEIGHT);

        assertSame(normal, map.getNormalMap());
        assertTrue(commands.size() > 0);
        final RenderCommand drawn = new RenderCommand();
        for (int entry = 0; entry < commands.size(); entry++)
        {
            commands.readEntry(entry, drawn);
            assertEquals(normal.getTexture(), drawn.getNormalMap());
        }
        map.setNormalMap(null);
        commands.clear();
        map.render(commands, 0, 0, VIEW_WIDTH, VIEW_HEIGHT);
        assertNull(map.getNormalMap());
        commands.readEntry(0, drawn);
        assertEquals(CommandBuffer.NO_NORMAL_MAP, drawn.getNormalMap());
    }

    /**
     * An image of another size and a released image are refused and change nothing; a closed map refuses the normal
     * map; a normal map released after it was set stops the rendering of the map without adding an entry.
     */
    @Test
    void testRefusals()
    {
        final Image normal = cache.load(NORMAL);
        final Image small = cache.load(SMALL);
        final Image released = cache.load(OTHER);
        released.release();
        map.setNormalMap(normal);

        assertThrows(IllegalArgumentException.class, () -> map.setNormalMap(small));
        assertThrows(IllegalStateException.class, () -> map.setNormalMap(released));
        assertSame(normal, map.getNormalMap());
        normal.release();
        assertThrows(IllegalStateException.class, () -> map.render(commands, 0, 0, VIEW_WIDTH, VIEW_HEIGHT));
        assertEquals(0, commands.size());
        map.setNormalMap(null);
        map.close();
        assertThrows(IllegalStateException.class, () -> map.getNormalMap());
        assertThrows(IllegalStateException.class, () -> map.setNormalMap(null));
    }

    /**
     * A normal chunk is baked beside each chunk, with the normal pixels of the same tiles at the same place: the
     * normals drawn through the chunks are those drawn tile by tile.
     */
    @Test
    void testChunkNormals()
    {
        final Image normal = cache.load(NORMAL);
        map.setNormalMap(normal);
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, CHUNKS);

        map.render(commands, 5, 3, VIEW_WIDTH, VIEW_HEIGHT);
        final int[] tiles = drawNormals();
        commands.clear();
        chunks.render(commands, 5, 3, VIEW_WIDTH, VIEW_HEIGHT);
        final int[] baked = drawNormals();

        assertArrayEquals(tiles, baked);
        assertNotEquals(0, tiles[0]);
        final RenderCommand command = new RenderCommand();
        for (int rank = 0; rank < commands.size(); rank++)
        {
            commands.read(rank, command);
            assertNotEquals(CommandBuffer.NO_NORMAL_MAP, command.getNormalMap());
            assertNotEquals(command.getTexture(), command.getNormalMap());
            assertTrue(backend.isAlive(command.getNormalMap()));
        }
    }

    /**
     * The normal chunk is released with its chunk: when a cell changes and the chunk is baked again, when the chunk is
     * dropped for another, and when the chunks are closed.
     */
    @Test
    void testRelease()
    {
        map.setNormalMap(cache.load(NORMAL));
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, 1);
        chunks.render(commands, 0, 0, TILE, TILE);
        final int first = firstNormal();
        assertTrue(backend.isAlive(first));

        map.set(0, 0, (map.get(0, 0) + 1) % TILE_COUNT);
        commands.clear();
        chunks.render(commands, 0, 0, TILE, TILE);
        final int second = firstNormal();
        assertFalse(backend.isAlive(first));
        assertTrue(backend.isAlive(second));

        commands.clear();
        chunks.render(commands, WIDTH * TILE - TILE, HEIGHT * TILE - TILE, TILE, TILE);
        final int third = firstNormal();
        assertFalse(backend.isAlive(second));
        assertTrue(backend.isAlive(third));

        chunks.close();
        assertFalse(backend.isAlive(third));
    }

    /**
     * Setting another normal map, or none, bakes the chunks again with it and releases the previous normal chunks.
     */
    @Test
    void testNormalMapChanged()
    {
        map.setNormalMap(cache.load(NORMAL));
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, CHUNKS);
        chunks.render(commands, 0, 0, VIEW_WIDTH, VIEW_HEIGHT);
        final int[] before = drawNormals();
        final int first = firstNormal();

        map.setNormalMap(cache.load(OTHER));
        commands.clear();
        chunks.render(commands, 0, 0, VIEW_WIDTH, VIEW_HEIGHT);
        final int[] other = drawNormals();
        final int second = firstNormal();
        map.setNormalMap(null);
        commands.clear();
        chunks.render(commands, 0, 0, VIEW_WIDTH, VIEW_HEIGHT);

        assertFalse(backend.isAlive(first));
        assertFalse(backend.isAlive(second));
        assertEquals(CommandBuffer.NO_NORMAL_MAP, firstNormal());
        assertNotEquals(before[0], other[0]);
    }

    /**
     * A released normal map stops the baking before any texture is created, and the chunks stay usable.
     */
    @Test
    void testReleasedNormalMap()
    {
        final Image normal = cache.load(NORMAL);
        map.setNormalMap(normal);
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, CHUNKS);
        normal.release();

        assertThrows(IllegalStateException.class, () -> chunks.render(commands, 0, 0, VIEW_WIDTH, VIEW_HEIGHT));
        assertEquals(0, chunks.getBakedCount());
        map.setNormalMap(null);
        commands.clear();
        chunks.render(commands, 0, 0, VIEW_WIDTH, VIEW_HEIGHT);
        assertTrue(chunks.getBakedCount() > 0);
    }

    /**
     * Frames over chunks already baked with a normal map allocate nothing, measured in steady state.
     */
    @Test
    void testBakedFramesAllocateNothing()
    {
        map.setNormalMap(cache.load(NORMAL));
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, CHUNKS);
        final long[] total = new long[1];
        total[0] = frames(chunks);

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
}
