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
package com.b3dgs.lionengine.android.verification;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.util.HashSet;
import java.util.Set;

import org.junit.Test;
import org.junit.runner.RunWith;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.Tileset;

/**
 * Runs {@code tilemap} on Android API 21 (ADR-0044): a new map is empty, tiles are set, read and cleared by tile
 * coordinates from the bottom-left cell, a cell beyond each edge and a tile outside the tileset are refused, invalid
 * sizes and a number of cells above {@code Integer.MAX_VALUE} are refused without acquiring the tileset, and the map
 * keeps the tileset image after the scene released its group until it is closed, once, after which it refuses every
 * use; rendering adds one command per visible non-empty tile, the bottom row at the bottom of the view, with the
 * margin, and nothing for a rectangle outside the map (ADR-0087). Expected values are the ones of the JVM tests of
 * {@code lionengine-tilemap} (TileMapTest, TileMapRenderTest). The tileset image
 * comes from a stand-in decoder, so that the test needs no image encoder.
 */
@RunWith(AndroidJUnit4.class)
public final class TileMapTest
{
    /** Key of the tileset image, decoded by the stand-in decoder. */
    private static final ResourceKey IMAGE = new ResourceKey("tiles/ground.raw");
    /** Id of the tileset sheet. */
    private static final ResourceKey TILES = new ResourceKey("tiles/ground.tsj");
    /** Width of the map in tiles. */
    private static final int WIDTH = 5;
    /** Height of the map in tiles. */
    private static final int HEIGHT = 3;
    /** Number of tiles of the tileset: 3 by 2 cells of 16 pixels in a 48 by 32 image. */
    private static final int TILE_COUNT = 6;

    /**
     * Creates the test.
     */
    public TileMapTest()
    {
        super();
    }

    /**
     * Creates a cache whose stand-in decoder gives a 48 by 32 image to the keys ending with {@code raw}, with the
     * tileset image in memory.
     *
     * @param textures The texture store.
     * @return The cache.
     * @throws IOException If the image cannot be written.
     */
    private static ImageCache createCache(TextureStore textures) throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(IMAGE))
        {
            output.write(0);
        }
        final ImageCache cache = new ImageCache(new Resources(memory), textures);
        cache.setDecoder("raw", input -> new PixelBuffer(48, 32));
        return cache;
    }

    /**
     * A new map has its size, the tile size of the sheet and only empty cells; set, get and clear work at the four
     * corners from the bottom-left cell, a cell beyond each edge and a tile outside the tileset are refused, and a
     * refused change changes nothing (REQ-MAP-001, REQ-MAP-003).
     *
     * @throws IOException If the image cannot be written.
     */
    @Test
    public void testGrid() throws IOException
    {
        final SheetGroup group = new SheetGroup(createCache(new Textures()));
        group.add(TILES, IMAGE, new SheetGrid(16, 16));
        final TileMap map = new TileMap(group, TILES, WIDTH, HEIGHT);

        assertEquals(WIDTH, map.getWidth());
        assertEquals(HEIGHT, map.getHeight());
        assertEquals(16, map.getTileWidth());
        assertEquals(16, map.getTileHeight());
        assertEquals(TILE_COUNT, map.getTileset().getTileCount());
        for (int ty = 0; ty < HEIGHT; ty++)
        {
            for (int tx = 0; tx < WIDTH; tx++)
            {
                assertTrue(map.isEmpty(tx, ty));
            }
        }

        map.set(0, 0, 1);
        map.set(WIDTH - 1, 0, 2);
        map.set(0, HEIGHT - 1, 3);
        map.set(WIDTH - 1, HEIGHT - 1, TILE_COUNT - 1);
        map.clear(0, HEIGHT - 1);
        map.set(2, 1, TileMap.EMPTY);

        assertEquals(1, map.get(0, 0));
        assertEquals(2, map.get(WIDTH - 1, 0));
        assertEquals(TileMap.EMPTY, map.get(0, HEIGHT - 1));
        assertEquals(TILE_COUNT - 1, map.get(WIDTH - 1, HEIGHT - 1));
        assertTrue(map.isEmpty(2, 1));
        final int[][] outside = {{-1, 0}, {WIDTH, 0}, {0, -1}, {0, HEIGHT}, {Integer.MIN_VALUE, Integer.MAX_VALUE}};
        for (final int[] cell : outside)
        {
            assertThrows(IndexOutOfBoundsException.class, () -> map.get(cell[0], cell[1]));
            assertThrows(IndexOutOfBoundsException.class, () -> map.set(cell[0], cell[1], 1));
            assertThrows(IndexOutOfBoundsException.class, () -> map.clear(cell[0], cell[1]));
        }
        assertThrows(IllegalArgumentException.class, () -> map.set(0, 0, TILE_COUNT));
        assertThrows(IllegalArgumentException.class, () -> map.set(0, 0, -2));
        assertEquals(1, map.get(0, 0));
        map.close();
        group.release();
    }

    /**
     * Sizes below {@code 1}, a number of cells above {@code Integer.MAX_VALUE} and a tileset not in the group are
     * refused without acquiring a handle on the group.
     *
     * @throws IOException If the image cannot be written.
     */
    @Test
    public void testRefusedMaps() throws IOException
    {
        final ImageCache cache = createCache(new Textures());
        final SheetGroup group = new SheetGroup(cache);
        group.add(TILES, IMAGE, new SheetGrid(16, 16));
        final ResourceKey unknown = new ResourceKey("tiles/water.tsj");

        assertThrows(IllegalArgumentException.class, () -> new TileMap(group, TILES, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new TileMap(group, TILES, 1, -1));
        assertThrows(IllegalArgumentException.class, () -> new TileMap(group, TILES, 65_536, 65_536));
        assertThrows(IllegalArgumentException.class, () -> new TileMap(group, TILES, Integer.MAX_VALUE, 2));
        assertThrows(IllegalArgumentException.class, () -> new TileMap(null, TILES, 1, 1));
        assertThrows(IllegalStateException.class, () -> new TileMap(group, unknown, 1, 1));

        group.release();
        assertEquals(0, cache.size());
    }

    /**
     * The map keeps the tileset image after the scene released its group, releases it with its texture when closed,
     * once, and then refuses every use, on the map and its tileset (REQ-RES-003, REQ-RES-005, ADR-0028).
     *
     * @throws IOException If the image cannot be written.
     */
    @Test
    public void testTilesetRelease() throws IOException
    {
        final Textures textures = new Textures();
        final ImageCache cache = createCache(textures);
        final SheetGroup group = new SheetGroup(cache);
        group.add(TILES, IMAGE, new SheetGrid(16, 16));
        final TileMap map = new TileMap(group, TILES, WIDTH, HEIGHT);
        final Tileset tileset = map.getTileset();

        group.release();
        assertEquals(1, cache.size());
        assertEquals(1, textures.alive.size());
        assertEquals(TILES, tileset.getId());

        map.close();
        map.close();

        assertTrue(map.isClosed());
        assertEquals(0, cache.size());
        assertTrue(textures.alive.isEmpty());
        assertThrows(IllegalStateException.class, map::getWidth);
        assertThrows(IllegalStateException.class, () -> map.get(0, 0));
        assertThrows(IllegalStateException.class, () -> map.set(0, 0, 1));
        assertThrows(IllegalStateException.class, () -> map.clear(0, 0));
        assertThrows(IllegalStateException.class, tileset::getSheet);
    }

    /**
     * Rendering adds one command per non-empty tile of the rectangle plus the margin, with the source rectangle of its
     * sheet cell, its position relative to the view with the bottom row at the bottom (Y flip) and the layer of the
     * map; a rectangle outside the map, even at the ends of the {@code int} range, adds nothing; rendering never
     * changes the map, and a closed map refuses it (REQ-MAP-005, REQ-LOOP-006, ADR-0087).
     *
     * @throws IOException If the image cannot be written.
     */
    @Test
    public void testRender() throws IOException
    {
        final SheetGroup group = new SheetGroup(createCache(new Textures()));
        group.add(TILES, IMAGE, new SheetGrid(16, 16));
        final TileMap map = new TileMap(group, TILES, WIDTH, HEIGHT);
        for (int ty = 0; ty < HEIGHT; ty++)
        {
            for (int tx = 0; tx < WIDTH; tx++)
            {
                map.set(tx, ty, (tx + ty * WIDTH) % TILE_COUNT);
            }
        }
        map.clear(1, 1);
        final CommandBuffer commands = new CommandBuffer(320, 320, 1);

        assertEquals(TileMap.DEFAULT_RENDER_MARGIN, map.getRenderMargin());
        map.setRenderMargin(0);
        map.setLayer(2);
        map.render(commands, 0, 0, WIDTH * 16, HEIGHT * 16);

        assertEquals(WIDTH * HEIGHT - 1, commands.size());
        assertEquals(0.0F, commands.getX(0), 0.0F);
        assertEquals(0.0F, commands.getY(0), 0.0F);
        assertEquals(16, commands.getSourceX(0));
        assertEquals(16, commands.getSourceY(0));
        assertEquals(2, commands.getLayer(0));
        final int last = commands.size() - 1;
        assertEquals((WIDTH - 1) * 16.0F, commands.getX(last), 0.0F);
        assertEquals((HEIGHT - 1) * 16.0F, commands.getY(last), 0.0F);
        assertEquals(16, commands.getSourceX(last));
        assertEquals(16, commands.getSourceY(last));

        commands.clear();
        map.render(commands, 8, 4, 32, 16);
        assertEquals(5, commands.size());
        assertEquals(-8.0F, commands.getX(2), 0.0F);
        assertEquals(4.0F, commands.getY(2), 0.0F);

        commands.clear();
        map.setRenderMargin(1);
        map.render(commands, 16, 16, 16, 16);
        assertEquals(8, commands.size());
        assertEquals(-16.0F, commands.getX(0), 0.0F);
        assertEquals(-16.0F, commands.getY(0), 0.0F);

        commands.clear();
        map.setRenderMargin(0);
        map.render(commands, -1000, -1000, 900, 900);
        map.render(commands, Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE);
        map.render(commands, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE);
        assertEquals(0, commands.size());
        assertThrows(IllegalArgumentException.class, () -> map.setRenderMargin(-1));
        assertThrows(IllegalArgumentException.class, () -> map.render(commands, 0, 0, 0, 1));
        assertTrue(map.isEmpty(1, 1));
        assertEquals(1, map.get(1, 0));

        map.close();
        assertThrows(IllegalStateException.class, () -> map.render(commands, 0, 0, 1, 1));
        group.release();
    }

    /**
     * Texture store that only counts the textures alive.
     */
    private static final class Textures implements TextureStore
    {
        /** Textures created and not released. */
        private final Set<Integer> alive = new HashSet<>();
        /** Next texture handle. */
        private int next = 1;

        /**
         * Creates the store.
         */
        Textures()
        {
            super();
        }

        @Override
        public int create(int width, int height, int[] argb)
        {
            final int texture = next++;
            alive.add(Integer.valueOf(texture));
            return texture;
        }

        @Override
        public void prepare(int texture)
        {
            // Nothing to upload.
        }

        @Override
        public void release(int texture)
        {
            alive.remove(Integer.valueOf(texture));
        }
    }
}
