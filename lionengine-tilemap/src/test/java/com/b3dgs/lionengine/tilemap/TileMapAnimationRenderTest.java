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
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.AnimationLoop;
import com.b3dgs.lionengine.graphics.Animator;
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
 * Tests of the drawing of animated tiles: the tiles and the chunks of {@link TileMapChunks} give, at every frame, the
 * picture of a map holding the current frames in the same orientations, and the same normals within one unit of the
 * encoding; a frame change bakes nothing, a set or removed animation bakes the chunks again; nothing is allocated
 * (REQ-MAP-013, REQ-MAP-005, REQ-SPRITE-017, ADR-0158, ADR-0223, ADR-0236).
 */
final class TileMapAnimationRenderTest
{
    /** Key of the tileset image: 12 by 8 pixels, 3 by 2 tiles of 4 by 4 pixels. */
    private static final ResourceKey IMAGE = new ResourceKey("tiles/ground.png");
    /** Key of the normal map of the tileset: 12 by 8 pixels. */
    private static final ResourceKey NORMAL = new ResourceKey("tiles/ground-normal.png");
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
    /** Step of the loop, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Largest value of a color component. */
    private static final int COMPONENT = 255;
    /** Layer of the map. */
    private static final int LAYER = 3;
    /** Bytes tolerated for the allocation measurement itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /** The render backend, which keeps the pixels of the textures. */
    private RecordingBackend backend;
    /** The texture store of the chunks, counting the textures created. */
    private CountingStore textures;
    /** The image cache. */
    private ImageCache cache;
    /** The sheet group. */
    private SheetGroup group;
    /** The map: every cell filled, mixed orientations, three animated tiles. */
    private TileMap map;
    /** The animators of the animated tiles, fed with the steps of the map, indexed by tile. */
    private Animator[] animators;
    /** The command buffer of the frame. */
    private CommandBuffer commands;
    /** The raster of the view. */
    private TileRaster raster;

    /**
     * Creates the test.
     */
    TileMapAnimationRenderTest()
    {
        super();
    }

    /**
     * Creates the pixels of an image of the tileset size, all different, a few of the first row transparent.
     *
     * @param seed The first color.
     * @return The pixels.
     */
    private static int[] pixels(int seed)
    {
        final int[] pixels = new int[IMAGE_WIDTH * IMAGE_HEIGHT];
        for (int i = 0; i < pixels.length; i++)
        {
            pixels[i] = i % 7 == 0 && i < IMAGE_WIDTH ? 0 : 0xFF000000 | (i + seed) * 0x010203;
        }
        return pixels;
    }

    /**
     * Returns the tile of a cell of the test maps.
     *
     * @param tx The horizontal tile coordinate.
     * @param ty The vertical tile coordinate.
     * @return The tile.
     */
    private static int tile(int tx, int ty)
    {
        return (tx * 5 + ty * 3) % TILE_COUNT;
    }

    /**
     * Prepares a tileset whose pixels all differ, its normal map, a map of mixed orientations with three animated
     * tiles, one per loop mode, and a command buffer.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(IMAGE_WIDTH, IMAGE_HEIGHT, pixels(1)).write());
        provider.put(NORMAL, PngWriter.rgba(IMAGE_WIDTH, IMAGE_HEIGHT, pixels(37)).write());
        backend = new RecordingBackend();
        textures = new CountingStore(backend);
        cache = new ImageCache(new Resources(provider), backend);
        group = new SheetGroup(cache);
        group.add(TILES, IMAGE, new SheetGrid(TILE, TILE));
        map = new TileMap(group, TILES, WIDTH, HEIGHT);
        map.setLayer(LAYER);
        for (int ty = 0; ty < HEIGHT; ty++)
        {
            for (int tx = 0; tx < WIDTH; tx++)
            {
                map.set(tx, ty, tile(tx, ty), (tx * 3 + ty) % TileOrientation.COUNT);
            }
        }
        animators = new Animator[TILE_COUNT];
        animate(1, new Animation(new int[]
        {
            1, 2, 5
        }, 0.1, AnimationLoop.LOOP));
        animate(4, new Animation(new int[]
        {
            4, 0, 3
        }, new double[]
        {
            0.05, 0.1, 0.15
        }, AnimationLoop.PING_PONG));
        animate(3, new Animation(new int[]
        {
            3, 1
        }, 0.25, AnimationLoop.ONCE));
        commands = new CommandBuffer(VIEW_WIDTH, VIEW_HEIGHT, 1);
        raster = new TileRaster(backend, VIEW_WIDTH, VIEW_HEIGHT);
    }

    /**
     * Sets the animation of a tile on the map and plays it on an animator of the test.
     *
     * @param tile The tile.
     * @param animation The animation.
     */
    private void animate(int tile, Animation animation)
    {
        map.getTileset().setAnimation(tile, animation);
        animators[tile] = new Animator();
        animators[tile].play(animation);
    }

    /**
     * Advances the map and the animators of the test by one step.
     */
    private void step()
    {
        map.update(STEP);
        for (final Animator animator : animators)
        {
            if (animator != null)
            {
                animator.update(STEP);
            }
        }
    }

    /**
     * Draws the view with the map, tile by tile.
     *
     * @param drawn The map.
     * @param x The left edge of the view, in map pixels.
     * @param y The bottom edge of the view, in map pixels.
     * @param normals {@code true} to draw the normals, {@code false} for the colors.
     * @return The picture.
     */
    private int[] drawTiles(TileMap drawn, int x, int y, boolean normals)
    {
        commands.clear();
        drawn.render(commands, x, y, VIEW_WIDTH, VIEW_HEIGHT);
        return raster.draw(commands, normals);
    }

    /**
     * Draws the view with the chunks.
     *
     * @param chunks The chunks.
     * @param x The left edge of the view, in map pixels.
     * @param y The bottom edge of the view, in map pixels.
     * @param normals {@code true} to draw the normals, {@code false} for the colors.
     * @return The picture.
     */
    private int[] drawChunks(TileMapChunks chunks, int x, int y, boolean normals)
    {
        commands.clear();
        chunks.render(commands, x, y, VIEW_WIDTH, VIEW_HEIGHT);
        return raster.draw(commands, normals);
    }

    /**
     * Draws the view with a map holding, in the same orientations, the tile each cell shows: the frame of the animator
     * of its tile, or the tile.
     *
     * @param x The left edge of the view, in map pixels.
     * @param y The bottom edge of the view, in map pixels.
     * @return The picture.
     */
    private int[] drawExpected(int x, int y)
    {
        final TileMap reference = new TileMap(group, TILES, WIDTH, HEIGHT);
        for (int ty = 0; ty < HEIGHT; ty++)
        {
            for (int tx = 0; tx < WIDTH; tx++)
            {
                final int placed = map.get(tx, ty);
                final int shown = animators[placed] == null ? placed : animators[placed].getFrame();
                reference.set(tx, ty, shown, map.getOrientation(tx, ty));
            }
        }
        final int[] picture = drawTiles(reference, x, y, false);
        reference.close();
        return picture;
    }

    /**
     * At every frame of a second of steps, the tiles and the chunks give the picture of the frames each cell shows,
     * with their orientations; the chunks bake nothing after the first frame, and when the chunks kept are too few
     * the chunks beyond them, drawn tile by tile, show the frames too.
     *
     * @param maxChunks The largest number of chunks kept.
     * @param x The left edge of the view, in map pixels.
     * @param y The bottom edge of the view, in map pixels.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "12, 0, 0", "12, 5, 3", "12, 17, 13", "12, -3, 2", "2, 5, 3"
    })
    void testPictureEveryFrame(int maxChunks, int x, int y)
    {
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, maxChunks);
        drawChunks(chunks, x, y, false);
        final int baked = textures.created;

        for (int frame = 0; frame < 60; frame++)
        {
            final int[] expected = drawExpected(x, y);
            assertArrayEquals(expected, drawTiles(map, x, y, false), "Frame " + frame);
            assertArrayEquals(expected, drawChunks(chunks, x, y, false), "Frame " + frame);
            step();
        }
        assertEquals(baked, textures.created);
    }

    /**
     * A chunk whose cells are all animated is baked transparent and draws them over it: right after its entry, at
     * the layer of the map, from its top row down, each row from the left.
     */
    @Test
    void testAnimatedChunk()
    {
        for (int ty = 0; ty < CHUNK; ty++)
        {
            for (int tx = 0; tx < CHUNK; tx++)
            {
                map.set(tx, ty, 1, tx % TileOrientation.COUNT);
            }
        }
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, CHUNKS);
        for (int i = 0; i < 7; i++)
        {
            step();
        }

        commands.clear();
        chunks.render(commands, 0, 0, CHUNK * TILE, CHUNK * TILE);

        assertEquals(1 + CHUNK * CHUNK, commands.size());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        final int chunk = command.getTexture();
        for (final int pixel : backend.getPixels(chunk))
        {
            assertEquals(0, pixel);
        }
        final int frame = map.getTileset().getSheet().getCellX(2);
        for (int i = 1; i < commands.size(); i++)
        {
            final int row = CHUNK - 1 - (i - 1) / CHUNK;
            final int column = (i - 1) % CHUNK;
            // An upright cell is placed by its top-left corner, an oriented one by its center.
            final float center = column == 0 ? 0.0f : TILE / 2.0f;
            commands.readEntry(i, command);
            assertEquals(LAYER, command.getLayer());
            assertEquals(frame, command.getSourceX());
            assertEquals((CHUNK - 1 - row) * TILE + center, command.getY(), 0.0f);
            assertEquals(column * TILE + center, command.getX(), 0.0f);
        }
        final int[] expected = drawExpected(0, 0);
        assertArrayEquals(expected, drawChunks(chunks, 0, 0, false));
    }

    /**
     * The normals of the animated cells drawn over the chunks are those drawn tile by tile, within one unit of the
     * encoding per component, at several frames.
     *
     * @param steps The steps before the drawing.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        0, 4, 9, 17, 31
    })
    void testNormals(int steps)
    {
        map.setNormalMap(cache.load(NORMAL));
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, CHUNKS);
        drawChunks(chunks, 5, 3, true);
        for (int i = 0; i < steps; i++)
        {
            step();
        }

        final int[] tiles = drawTiles(map, 5, 3, true);
        final int[] baked = drawChunks(chunks, 5, 3, true);

        int covered = 0;
        for (int i = 0; i < tiles.length; i++)
        {
            assertEquals(tiles[i] == 0, baked[i] == 0, "Pixel " + i);
            for (int shift = 0; shift < 24; shift += 8)
            {
                final int tile = tiles[i] >> shift & COMPONENT;
                final int chunk = baked[i] >> shift & COMPONENT;
                assertTrue(Math.abs(tile - chunk) <= 1, "Pixel " + i + ": " + tile + ", " + chunk);
            }
            if (tiles[i] != 0)
            {
                covered++;
            }
        }
        assertTrue(covered > VIEW_WIDTH * VIEW_HEIGHT / 2);
    }

    /**
     * Setting or removing an animation bakes the chunks again at their next frame, which give the picture of the
     * tiles; setting none on a tile without one bakes nothing.
     */
    @Test
    void testAnimationChangeBakesAgain()
    {
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, CHUNKS);
        drawChunks(chunks, 5, 3, false);
        int baked = textures.created;

        animate(0, new Animation(new int[]
        {
            5, 2
        }, 0.1, AnimationLoop.LOOP));
        assertArrayEquals(drawExpected(5, 3), drawChunks(chunks, 5, 3, false));
        assertTrue(textures.created > baked);
        baked = textures.created;

        map.getTileset().setAnimation(1, null);
        animators[1] = null;
        assertArrayEquals(drawExpected(5, 3), drawChunks(chunks, 5, 3, false));
        assertTrue(textures.created > baked);
        baked = textures.created;

        map.getTileset().setAnimation(2, null);
        drawChunks(chunks, 5, 3, false);
        assertEquals(baked, textures.created);
    }

    /**
     * Advancing the animations and drawing baked chunks with animated cells allocate nothing, measured in steady state
     * by {@link AllocationMeasure}.
     */
    @Test
    void testAllocatesNothing()
    {
        map.setNormalMap(cache.load(NORMAL));
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, CHUNKS);
        final long[] total = new long[1];
        final Runnable round = () ->
        {
            for (int frame = 0; frame < 1000; frame++)
            {
                map.update(STEP);
                commands.clear();
                chunks.render(commands, frame % 20, 0, VIEW_WIDTH, VIEW_HEIGHT - TILE);
                total[0] += commands.size();
            }
        };
        round.run();

        final long allocated = AllocationMeasure.steadyState(round, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(total[0] > 0L);
    }

    /**
     * A texture store that counts the textures it creates.
     */
    private static final class CountingStore implements TextureStore
    {
        /** The store of the backend. */
        private final TextureStore store;
        /** The number of textures created. */
        private int created;

        /**
         * Creates the store.
         *
         * @param store The store of the backend.
         */
        CountingStore(TextureStore store)
        {
            super();

            this.store = store;
        }

        @Override
        public int create(int width, int height, int[] argb)
        {
            created++;
            return store.create(width, height, argb);
        }

        @Override
        public void prepare(int texture)
        {
            store.prepare(texture);
        }

        @Override
        public void release(int texture)
        {
            store.release(texture);
        }
    }
}
