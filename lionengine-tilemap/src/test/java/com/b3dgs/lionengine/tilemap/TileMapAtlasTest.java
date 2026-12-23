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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageAtlas;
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
 * Tests of a {@link TileMap} over a packed tileset: the tiles and the chunks draw the picture of the tileset with its
 * own texture, the normal map packed at the same place gives the same normals, and a normal map elsewhere in its
 * texture is refused (ADR-0228, REQ-ATLAS-002, REQ-SPRITE-017).
 */
final class TileMapAtlasTest
{
    /** Key of a tall image packed first, so the tileset is away from the corner of the page. */
    private static final ResourceKey FILLER = new ResourceKey("tiles/filler.png");
    /** Key of the tileset image: 12 by 8 pixels, 3 by 2 tiles of 4 by 4 pixels. */
    private static final ResourceKey IMAGE = new ResourceKey("tiles/ground.png");
    /** Key of the normal map of the tileset: 12 by 8 pixels. */
    private static final ResourceKey NORMAL = new ResourceKey("tiles/ground-normal.png");
    /** Key of an image of the size of the filler, packed before the normal map. */
    private static final ResourceKey NORMAL_FILLER = new ResourceKey("tiles/filler-normal.png");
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

    /**
     * Creates pixels that all differ, the first row with transparent pixels.
     *
     * @param width The width.
     * @param height The height.
     * @param seed The first color.
     * @return The pixels.
     */
    private static int[] pixels(int width, int height, int seed)
    {
        final int[] pixels = new int[width * height];
        for (int i = 0; i < pixels.length; i++)
        {
            pixels[i] = i % 7 == 0 && i < width ? 0 : 0xFF000000 | (i + seed) * 0x010203;
        }
        return pixels;
    }

    /**
     * Draws the colors or the normals of the commands into a picture of the view: the source rectangle of each entry
     * at its position, clipped to the view, transparent colors skipped.
     *
     * @param world The world of the commands.
     * @param normals {@code true} for the pixels of the normal maps, {@code false} for the colors.
     * @return The picture, row-major from the top.
     */
    private static int[] draw(World world, boolean normals)
    {
        final RecordingBackend backend = world.backend;
        final int[] picture = new int[VIEW_WIDTH * VIEW_HEIGHT];
        final RenderCommand command = new RenderCommand();
        for (int rank = 0; rank < world.commands.size(); rank++)
        {
            world.commands.read(rank, command);
            final int[] colors = backend.getPixels(command.getTexture());
            final int stride = backend.getTextureWidth(command.getTexture());
            final int read = normals ? command.getNormalMap() : command.getTexture();
            final int[] texels = backend.getPixels(read);
            final int readStride = backend.getTextureWidth(read);
            for (int py = 0; py < command.getSourceHeight(); py++)
            {
                for (int px = 0; px < command.getSourceWidth(); px++)
                {
                    final int x = (int) command.getX() + px;
                    final int y = (int) command.getY() + py;
                    final int texelX = command.getSourceX() + px;
                    final int texelY = command.getSourceY() + py;
                    final boolean inside = x >= 0 && x < VIEW_WIDTH && y >= 0 && y < VIEW_HEIGHT;
                    if (inside && colors[texelY * stride + texelX] >>> 24 != 0)
                    {
                        picture[y * VIEW_WIDTH + x] = texels[texelY * readStride + texelX];
                    }
                }
            }
        }
        return picture;
    }

    /**
     * Renders a view of the map, tile by tile or by chunks.
     *
     * @param world The world.
     * @param chunks The chunks, {@code null} to render tile by tile.
     * @param x The left edge of the view, in map pixels.
     * @param y The bottom edge of the view, in map pixels.
     */
    private static void render(World world, TileMapChunks chunks, int x, int y)
    {
        world.commands.clear();
        if (chunks == null)
        {
            world.map.render(world.commands, x, y, VIEW_WIDTH, VIEW_HEIGHT);
        }
        else
        {
            chunks.render(world.commands, x, y, VIEW_WIDTH, VIEW_HEIGHT);
        }
    }

    /**
     * The tiles and the chunks of a packed tileset draw the picture of the tileset with its own texture, the tiles
     * from the page of the tileset.
     *
     * @param x The left edge of the view, in map pixels.
     * @param y The bottom edge of the view, in map pixels.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, 0", "5, 3", "11, 7", "-7, -5", "30, 20"
    })
    void testSamePicture(int x, int y)
    {
        final World plain = new World(false);
        final World packed = new World(true);
        final TileMapChunks chunks = TileMapChunks.create(packed.map, packed.backend.getTextureStore(), CHUNK, CHUNKS);

        render(plain, null, x, y);
        final int[] expected = draw(plain, false);
        render(packed, null, x, y);

        assertArrayEquals(expected, draw(packed, false));
        final RenderCommand drawn = new RenderCommand();
        packed.commands.readEntry(0, drawn);
        assertEquals(packed.tileset.getTexture(), drawn.getTexture());
        final RenderCommand other = new RenderCommand();
        plain.commands.readEntry(0, other);
        assertNotEquals(other.getSourceX(), drawn.getSourceX());

        render(packed, chunks, x, y);

        assertArrayEquals(expected, draw(packed, false));
        chunks.close();
    }

    /**
     * A normal map packed at the place of the tileset in another page gives the tiles and the chunks the normals of
     * the tileset with its own texture.
     */
    @Test
    void testNormalMap()
    {
        final World plain = new World(false);
        final World packed = new World(true);
        plain.map.setNormalMap(plain.cache.load(NORMAL));
        final Image normal = packed.cache.pack(List.of(NORMAL_FILLER, NORMAL)).get(NORMAL);
        packed.map.setNormalMap(normal);
        final TileMapChunks chunks = TileMapChunks.create(packed.map, packed.backend.getTextureStore(), CHUNK, CHUNKS);

        render(plain, null, 2, 3);
        final int[] expected = draw(plain, true);
        render(packed, null, 2, 3);

        assertSame(normal, packed.map.getNormalMap());
        final RenderCommand drawn = new RenderCommand();
        packed.commands.readEntry(0, drawn);
        assertEquals(normal.getTexture(), drawn.getNormalMap());
        assertArrayEquals(expected, draw(packed, true));

        render(packed, chunks, 2, 3);

        assertArrayEquals(expected, draw(packed, true));
        chunks.close();
    }

    /**
     * The chunks of a packed tileset bake its oriented cells and their turned normals as those of the same tileset with
     * its own texture (ADR-0231).
     */
    @Test
    void testOrientedChunks()
    {
        final World plain = new World(false, true);
        final World packed = new World(true, true);
        plain.map.setNormalMap(plain.cache.load(NORMAL));
        packed.map.setNormalMap(packed.cache.pack(List.of(NORMAL_FILLER, NORMAL)).get(NORMAL));
        final TileMapChunks own = TileMapChunks.create(plain.map, plain.backend.getTextureStore(), CHUNK, CHUNKS);
        final TileMapChunks paged = TileMapChunks.create(packed.map, packed.backend.getTextureStore(), CHUNK, CHUNKS);

        render(plain, own, 5, 3);
        final int[] colors = draw(plain, false);
        final int[] normals = draw(plain, true);
        render(packed, paged, 5, 3);

        assertNotEquals(TileOrientation.NONE, packed.map.getOrientation(1, 0));
        assertArrayEquals(colors, draw(packed, false));
        assertArrayEquals(normals, draw(packed, true));
        own.close();
        paged.close();
    }

    /**
     * A normal map of the size of a packed tileset but with its own texture, or packed elsewhere in its page, is
     * refused and changes nothing.
     */
    @Test
    void testNormalMapElsewhere()
    {
        final World packed = new World(true);
        final Image elsewhere = packed.cache.pack(List.of(NORMAL)).get(NORMAL);
        final Image alone = packed.cache.add(NORMAL, "alone", elsewhere.copyToBuffer());

        assertNotEquals(packed.tileset.getTextureX(), elsewhere.getTextureX());
        assertThrows(IllegalArgumentException.class, () -> packed.map.setNormalMap(elsewhere));
        assertThrows(IllegalArgumentException.class, () -> packed.map.setNormalMap(alone));
        assertNull(packed.map.getNormalMap());
    }

    /**
     * A map, its tileset packed or with its own texture, and the commands of a view.
     */
    private static final class World
    {
        /** The render backend, which keeps the pixels of the textures. */
        private final RecordingBackend backend = new RecordingBackend();
        /** The image cache. */
        private final ImageCache cache;
        /** The tileset image. */
        private final Image tileset;
        /** The map: every cell filled, upright or in every orientation. */
        private final TileMap map;
        /** The command buffer of the frame. */
        private final CommandBuffer commands = new CommandBuffer(VIEW_WIDTH, VIEW_HEIGHT, 1);

        /**
         * Creates the world, its cells upright.
         *
         * @param packed {@code true} to pack the filler and the tileset first.
         */
        World(boolean packed)
        {
            this(packed, false);
        }

        /**
         * Creates the world.
         *
         * @param packed {@code true} to pack the filler and the tileset first.
         * @param oriented {@code true} to give the cells every orientation in turn, {@code false} to keep them upright.
         */
        World(boolean packed, boolean oriented)
        {
            final FakeResourceProvider provider = new FakeResourceProvider(false);
            provider.put(FILLER, PngWriter.rgba(3, 14, pixels(3, 14, 300)).write());
            provider.put(NORMAL_FILLER, PngWriter.rgba(3, 14, pixels(3, 14, 700)).write());
            provider.put(IMAGE, PngWriter.rgba(IMAGE_WIDTH, IMAGE_HEIGHT, pixels(IMAGE_WIDTH, IMAGE_HEIGHT, 1)).write());
            provider.put(NORMAL,
                         PngWriter.rgba(IMAGE_WIDTH, IMAGE_HEIGHT, pixels(IMAGE_WIDTH, IMAGE_HEIGHT, 500)).write());
            cache = new ImageCache(new Resources(provider), backend);
            if (packed)
            {
                final ImageAtlas atlas = cache.pack(List.of(FILLER, IMAGE));
                assertEquals(1, atlas.getPageCount());
            }
            final SheetGroup group = new SheetGroup(cache);
            tileset = group.add(TILES, IMAGE, new SheetGrid(TILE, TILE)).getImage();
            map = new TileMap(group, TILES, WIDTH, HEIGHT);
            for (int ty = 0; ty < HEIGHT; ty++)
            {
                for (int tx = 0; tx < WIDTH; tx++)
                {
                    final int tile = (tx * 5 + ty * 3) % TILE_COUNT;
                    map.set(tx, ty, tile, oriented ? (tx + ty * 3) % TileOrientation.COUNT : TileOrientation.NONE);
                }
            }
        }
    }
}
