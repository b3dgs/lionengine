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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.RandomSource;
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
 * Tests of {@link TileMapOverview}: the mean colors of the tiles, the pixels against an independent reference
 * composition (given colors, computed means, transparent and empty cells, several layers), a change shown after the
 * next update only, a texture created only when a pixel changed and the previous one released, the entry of the
 * rendering at scales 1 and 2, the point turned into a cell at the edges, the refusals, the closing, a map closed
 * first, and no allocation (REQ-MAP-017, ADR-0272, ADR-0282).
 */
final class TileMapOverviewTest
{
    /** Key of the tileset image: 8 by 2 pixels, 4 tiles of 2 by 2 pixels. */
    private static final ResourceKey IMAGE = new ResourceKey("tiles/overview.png");
    /** Id of the tileset sheet. */
    private static final ResourceKey TILES = new ResourceKey("tiles/overview.tsj");
    /** Side of a tile in pixels. */
    private static final int TILE = 2;
    /** Number of tiles of the tileset. */
    private static final int TILE_COUNT = 4;
    /** Opaque red tile, its mean. */
    private static final int RED = 0xFFFF0000;
    /** Tile of mixed alpha: opaque black, half white, transparent, a quarter of blue. */
    private static final int MIXED = 1;
    /** The transparent tile. */
    private static final int CLEAR = 2;
    /** Half-transparent tile, its mean. */
    private static final int HALF = 0x80336699;
    /** Width of the maps in cells: not square, to tell the axes apart. */
    private static final int WIDTH = 6;
    /** Height of the maps in cells. */
    private static final int HEIGHT = 4;
    /** Number of random level compositions checked. */
    private static final int SEEDS = 100;
    /** Bytes tolerated for the allocation measurement itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /** The render backend, which keeps the pixels of the textures. */
    private RecordingBackend backend;
    /** The texture store, counting the textures created. */
    private CountingStore textures;
    /** The scene's handle on the sheet group. */
    private SheetGroup group;
    /** The bottom map. */
    private TileMap ground;
    /** The middle map. */
    private TileMap water;
    /** The top map. */
    private TileMap forest;

    /**
     * Creates the test.
     */
    TileMapOverviewTest()
    {
        super();
    }

    /**
     * Prepares a tileset of four tiles of known pixels and three empty maps of 6 by 4 cells over it.
     */
    @BeforeEach
    void prepare()
    {
        final int[] pixels =
        {
            RED, RED, 0xFF000000, 0x80FFFFFF, 0, 0, HALF, HALF, RED, RED, 0x00123456, 0x400000FF, 0, 0, HALF, HALF
        };
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(TILE * TILE_COUNT, TILE, pixels).write());
        backend = new RecordingBackend();
        textures = new CountingStore(backend);
        group = new SheetGroup(new ImageCache(new Resources(provider), backend));
        group.add(TILES, IMAGE, new SheetGrid(TILE, TILE));
        ground = new TileMap(group, TILES, WIDTH, HEIGHT);
        water = new TileMap(group, TILES, WIDTH, HEIGHT);
        forest = new TileMap(group, TILES, WIDTH, HEIGHT);
    }

    /**
     * Closes the maps and releases the group.
     */
    @AfterEach
    void cleanUp()
    {
        ground.close();
        water.close();
        forest.close();
        group.release();
    }

    /**
     * Returns the pixels of the current texture of an overview.
     *
     * @param overview The overview.
     * @return The pixels, as the backend keeps them.
     */
    private int[] pixels(TileMapOverview overview)
    {
        return backend.getPixels(overview.getTexture());
    }

    /**
     * Composes colors from the bottom one with the straight-alpha over operator, in straight form, rounded once: the
     * reference of the overview, written apart from it.
     *
     * @param colors The colors, the bottom one first, {@code null} for an empty cell.
     * @return The pixel.
     */
    private static int reference(Integer... colors)
    {
        double alpha = 0.0;
        double red = 0.0;
        double green = 0.0;
        double blue = 0.0;
        for (final Integer color : colors)
        {
            if (color != null)
            {
                final int value = color.intValue();
                final double source = (value >>> 24) / 255.0;
                final double out = source + alpha * (1.0 - source);
                if (out > 0.0)
                {
                    final double below = alpha * (1.0 - source);
                    red = ((value >> 16 & 0xFF) * source + red * below) / out;
                    green = ((value >> 8 & 0xFF) * source + green * below) / out;
                    blue = ((value & 0xFF) * source + blue * below) / out;
                }
                alpha = out;
            }
        }
        if (alpha == 0.0)
        {
            return 0;
        }
        return (int) Math.floor(alpha * 255.0 + 0.5) << 24
               | (int) Math.floor(red + 0.5) << 16
               | (int) Math.floor(green + 0.5) << 8
               | (int) Math.floor(blue + 0.5);
    }

    /**
     * The mean of a tile weights each channel by the alpha of its texels and takes the mean alpha; a transparent tile
     * is {@code 0}.
     */
    @Test
    void testMeanColors()
    {
        // Mixed: alpha 255 + 128 + 0 + 64 = 447, mean 111.75; red and green 128 * 255 / 447 = 73.02; blue (128 + 64)
        // * 255 / 447 = 109.53.
        assertArrayEquals(new int[]
        {
            RED, 0x7049496E, 0, HALF
        }, TileMapOverview.getMeanColors(ground));
        assertThrows(IllegalArgumentException.class, () -> TileMapOverview.getMeanColors(null));
        forest.close();
        assertThrows(IllegalStateException.class, () -> TileMapOverview.getMeanColors(forest));
    }

    /**
     * Over random levels of three layers with empty cells, given colors with random alpha below and above and the
     * mean colors between, every pixel is the reference composition of its cell, the top row of the image the top
     * row of the maps; the same after random changes and an update.
     */
    @Test
    void testComposition()
    {
        final int[] means = TileMapOverview.getMeanColors(water);
        for (int seed = 0; seed < SEEDS; seed++)
        {
            final RandomSource random = new RandomSource(seed);
            final int[] bottom = randomColors(random);
            final int[] top = randomColors(random);
            final TileMap[] maps =
            {
                ground, water, forest
            };
            for (final TileMap map : maps)
            {
                fill(map, random);
            }
            final TileMapOverview overview = TileMapOverview.create(List.of(ground, water, forest),
                                                                    textures,
                                                                    List.of(bottom, means, top));
            assertComposition(overview, bottom, means, top);

            for (int change = 0; change < WIDTH * HEIGHT; change++)
            {
                maps[random.nextInt(maps.length)].set(random.nextInt(WIDTH),
                                                      random.nextInt(HEIGHT),
                                                      random.nextInt(TILE_COUNT + 1) - 1);
            }
            overview.update();
            assertComposition(overview, bottom, means, top);
            overview.close();
        }
    }

    /**
     * Fills a map with random tiles, a third of its cells empty.
     *
     * @param map The map.
     * @param random The random source.
     */
    private static void fill(TileMap map, RandomSource random)
    {
        for (int ty = 0; ty < HEIGHT; ty++)
        {
            for (int tx = 0; tx < WIDTH; tx++)
            {
                if (random.nextInt(3) == 0)
                {
                    map.clear(tx, ty);
                }
                else
                {
                    map.set(tx, ty, random.nextInt(TILE_COUNT), random.nextInt(8));
                }
            }
        }
    }

    /**
     * Returns random colors, one per tile, their alpha often {@code 0} or {@code 255}.
     *
     * @param random The random source.
     * @return The colors.
     */
    private static int[] randomColors(RandomSource random)
    {
        final int[] colors = new int[TILE_COUNT];
        for (int tile = 0; tile < TILE_COUNT; tile++)
        {
            final int choice = random.nextInt(4);
            final int alpha;
            if (choice == 0)
            {
                alpha = 0;
            }
            else if (choice == 1)
            {
                alpha = 255;
            }
            else
            {
                alpha = random.nextInt(256);
            }
            colors[tile] = alpha << 24 | random.nextInt(0x100_0000);
        }
        return colors;
    }

    /**
     * Checks every pixel of an overview of the three maps against the reference.
     *
     * @param overview The overview.
     * @param bottom The colors of the ground.
     * @param middle The colors of the water.
     * @param top The colors of the forest.
     */
    private void assertComposition(TileMapOverview overview, int[] bottom, int[] middle, int[] top)
    {
        final int[] pixels = pixels(overview);
        assertEquals(WIDTH, backend.getTextureWidth(overview.getTexture()));
        assertEquals(HEIGHT, backend.getTextureHeight(overview.getTexture()));
        for (int ty = 0; ty < HEIGHT; ty++)
        {
            for (int tx = 0; tx < WIDTH; tx++)
            {
                final int expected = reference(color(ground, tx, ty, bottom),
                                               color(water, tx, ty, middle),
                                               color(forest, tx, ty, top));
                final int pixel = pixels[(HEIGHT - 1 - ty) * WIDTH + tx];
                final int x = tx;
                final int y = ty;
                assertEquals(expected,
                             pixel,
                             () -> "Cell " + x + ", " + y + ": " + Integer.toHexString(pixel));
            }
        }
    }

    /**
     * Returns the color of a cell of a map.
     *
     * @param map The map.
     * @param tx The column.
     * @param ty The row.
     * @param colors The colors of the tiles.
     * @return The color, {@code null} for an empty cell.
     */
    private static Integer color(TileMap map, int tx, int ty, int[] colors)
    {
        final int tile = map.get(tx, ty);
        return tile == TileMap.EMPTY ? null : Integer.valueOf(colors[tile]);
    }

    /**
     * Hand-computed pixels: a half red over an opaque blue, a transparent color over a tile, an empty cell, the mean
     * colors by default, and a cell at the top-left corner of the map at the start of the image.
     */
    @Test
    void testKnownPixels()
    {
        ground.set(0, HEIGHT - 1, 0);
        ground.set(1, 0, 0);
        water.set(1, 0, MIXED);
        ground.set(2, 0, 3);
        water.set(2, 0, CLEAR);
        final int[] blue =
        {
            0xFF0000FF, 0xFF0000FF, 0xFF0000FF, 0xFF0000FF
        };
        final int[] half =
        {
            0x80FF0000, 0x80FF0000, 0, 0x80FF0000, 0xFFFFFFFF
        };

        final TileMapOverview given = TileMapOverview.create(List.of(ground, water), textures, List.of(blue, half));
        final int[] pixels = pixels(given);
        assertEquals(0xFF0000FF, pixels[0]);
        // 128 of red over blue: alpha 1, red 128, blue 255 * 127 / 255 = 127.
        assertEquals(0xFF80007F, pixels[(HEIGHT - 1) * WIDTH + 1]);
        assertEquals(0xFF0000FF, pixels[(HEIGHT - 1) * WIDTH + 2]);
        assertEquals(0, pixels[WIDTH]);
        given.close();

        final TileMapOverview means = TileMapOverview.create(List.of(ground, water), textures);
        final int[] mean = pixels(means);
        assertEquals(RED, mean[0]);
        assertEquals(reference(Integer.valueOf(RED), Integer.valueOf(0x7049496E)), mean[(HEIGHT - 1) * WIDTH + 1]);
        assertEquals(HALF, mean[(HEIGHT - 1) * WIDTH + 2]);
        means.close();
    }

    /**
     * A change is shown after the next update only: the texture and its pixels stay until then; the update creates a
     * new texture from the other array and releases the previous one; an update without change, or whose changes
     * leave every pixel as it was (the orientation alone, a tile of the same color, a cell changed and changed back),
     * creates nothing; the auto-tiling, a place and a destruction mark their cells too, beside the chunks of the map.
     */
    @Test
    void testUpdate()
    {
        final int[] colors =
        {
            RED, 0xFF00FF00, 0, RED
        };
        for (int ty = 0; ty < HEIGHT; ty++)
        {
            for (int tx = 0; tx < WIDTH; tx++)
            {
                ground.set(tx, ty, 1);
            }
        }
        final TileMapChunks chunks = TileMapChunks.create(ground, textures, 2, 4);
        final TileMapOverview overview = TileMapOverview.create(List.of(ground), textures, List.of(colors));
        assertEquals(1, textures.created);
        final int first = overview.getTexture();
        final int[] before = pixels(overview).clone();
        final int corner = (HEIGHT - 1) * WIDTH;

        ground.set(0, 0, 0);
        assertEquals(first, overview.getTexture());
        assertArrayEquals(before, pixels(overview));

        overview.update();
        final int second = overview.getTexture();
        assertNotEquals(first, second);
        assertFalse(backend.isAlive(first));
        assertTrue(backend.isAlive(second));
        assertEquals(2, textures.created);
        before[corner] = RED;
        assertArrayEquals(before, pixels(overview));

        overview.update();
        ground.set(0, 0, 0, TileOrientation.ROTATE_90);
        ground.set(0, 0, 3);
        ground.set(1, 0, 2);
        ground.set(1, 0, 1);
        overview.update();
        assertEquals(second, overview.getTexture());
        assertEquals(2, textures.created);

        ground.getTileset().setAutoTileRules(new AutoTileRules.Builder().add(0, 0, 3).build());
        ground.autoTile(3, 1, 1, 1);
        ground.place(WIDTH - 1, HEIGHT - 1, 1);
        ground.destroy(0, HEIGHT - 1);
        overview.update();
        assertEquals(3, textures.created);
        final int[] after = pixels(overview);
        assertEquals(RED, after[(HEIGHT - 2) * WIDTH + 3]);
        assertEquals(RED, after[WIDTH - 1]);
        assertEquals(RED, after[WIDTH + WIDTH - 2]);
        assertEquals(0, after[0]);
        assertEquals(RED, after[1]);
        assertEquals(0xFF00FF00, after[2]);
        assertEquals(4, chunks.getMaxChunks());
        overview.close();
        chunks.close();
        assertEquals(textures.created, textures.released);
    }

    /**
     * The rendering adds one entry of the whole image at the position, scaled on both axes around its top-left
     * corner, at the default layer, which the game changes through the buffer; the pixels of a cell cover a square of
     * the scale.
     *
     * @param scale The scale.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "1", "2"
    })
    void testRender(int scale)
    {
        final TileMapOverview overview = TileMapOverview.create(List.of(ground, forest), textures);
        final CommandBuffer commands = new CommandBuffer(320, 240, 1);

        overview.render(commands, -3, 12, scale);
        commands.layer(7);

        assertEquals(1, commands.size());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(overview.getTexture(), command.getTexture());
        assertEquals(0, command.getSourceX());
        assertEquals(0, command.getSourceY());
        assertEquals(WIDTH, command.getSourceWidth());
        assertEquals(HEIGHT, command.getSourceHeight());
        assertEquals(-3.0F, command.getX());
        assertEquals(12.0F, command.getY());
        assertEquals((float) scale, command.getScaleX());
        assertEquals((float) scale, command.getScaleY());
        assertEquals(0.0F, command.getPivotX());
        assertEquals(0.0F, command.getPivotY());
        assertEquals(0.0F, command.getRotation());
        assertEquals(7, command.getLayer());
        assertEquals(CommandBuffer.NO_NORMAL_MAP, command.getNormalMap());
        overview.close();
    }

    /**
     * A point is turned into the cell under it, rows from the bottom, at each edge and beyond, at scales 1 and 2, and
     * at the ends of the {@code int} range.
     *
     * @param scale The scale.
     * @param x The left edge of the overview.
     * @param y The top edge of the overview.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "1, 0, 12", "2, 0, 12", "2, -5, -9", "1, 30, 0"
    })
    void testCellOfPoint(int scale, int x, int y)
    {
        final TileMapOverview overview = TileMapOverview.create(List.of(ground), textures);

        assertEquals(-1, overview.getCellX(x - 1, x, scale));
        assertEquals(0, overview.getCellX(x, x, scale));
        assertEquals(0, overview.getCellX(x + scale - 1, x, scale));
        assertEquals(1, overview.getCellX(x + scale, x, scale));
        assertEquals(WIDTH - 1, overview.getCellX(x + WIDTH * scale - 1, x, scale));
        assertEquals(-1, overview.getCellX(x + WIDTH * scale, x, scale));
        assertEquals(-1, overview.getCellY(y - 1, y, scale));
        assertEquals(HEIGHT - 1, overview.getCellY(y, y, scale));
        assertEquals(HEIGHT - 1, overview.getCellY(y + scale - 1, y, scale));
        assertEquals(HEIGHT - 2, overview.getCellY(y + scale, y, scale));
        assertEquals(0, overview.getCellY(y + HEIGHT * scale - 1, y, scale));
        assertEquals(-1, overview.getCellY(y + HEIGHT * scale, y, scale));
        assertEquals(-1, overview.getCellX(Integer.MIN_VALUE, Integer.MAX_VALUE, scale));
        assertEquals(-1, overview.getCellX(Integer.MAX_VALUE, Integer.MIN_VALUE, scale));
        assertEquals(-1, overview.getCellY(Integer.MAX_VALUE, Integer.MIN_VALUE, scale));
        overview.close();
    }

    /**
     * Invalid arguments are refused and build nothing: no texture is left, no map is hooked.
     */
    @Test
    void testRefusals()
    {
        final List<TileMap> one = List.of(ground);
        final int[] colors = new int[TILE_COUNT];
        final List<int[]> some = List.of(colors);
        final List<TileMap> none = List.of();
        final List<TileMap> withNull = Arrays.asList(ground, null);
        final List<TileMap> twice = List.of(ground, water, ground);
        final TileMap small = new TileMap(group, TILES, WIDTH, HEIGHT - 1);
        final TileMap wide = new TileMap(group, TILES, WIDTH + 1, HEIGHT);
        final List<TileMap> smaller = List.of(ground, small);
        final List<TileMap> wider = List.of(ground, wide);
        final List<int[]> nullColors = Arrays.asList((int[]) null);
        final List<int[]> shortColors = List.of(new int[TILE_COUNT - 1]);
        final List<int[]> twoColors = List.of(colors, colors);

        assertThrows(IllegalArgumentException.class, () -> TileMapOverview.create(one, null));
        assertThrows(IllegalArgumentException.class, () -> TileMapOverview.create(null, textures));
        assertThrows(IllegalArgumentException.class, () -> TileMapOverview.create(none, textures));
        assertThrows(IllegalArgumentException.class, () -> TileMapOverview.create(withNull, textures));
        assertThrows(IllegalArgumentException.class, () -> TileMapOverview.create(twice, textures));
        assertThrows(IllegalArgumentException.class, () -> TileMapOverview.create(smaller, textures));
        assertThrows(IllegalArgumentException.class, () -> TileMapOverview.create(wider, textures));
        assertThrows(IllegalArgumentException.class, () -> TileMapOverview.create(one, textures, null));
        assertThrows(IllegalArgumentException.class, () -> TileMapOverview.create(one, textures, twoColors));
        assertThrows(IllegalArgumentException.class, () -> TileMapOverview.create(one, textures, nullColors));
        assertThrows(IllegalArgumentException.class, () -> TileMapOverview.create(one, textures, shortColors));
        small.close();
        final List<TileMap> closed = List.of(small);
        assertThrows(IllegalStateException.class, () -> TileMapOverview.create(closed, textures));
        assertEquals(0, textures.created);

        final TileMapOverview first = TileMapOverview.create(one, textures, some);
        final CommandBuffer commands = new CommandBuffer(16, 16, 1);
        assertThrows(IllegalArgumentException.class, () -> first.render(null, 0, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> first.render(commands, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> first.getCellX(0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> first.getCellY(0, 0, -1));
        assertEquals(0, commands.size());
        first.close();
        wide.close();
    }

    /**
     * Two overviews of one map both follow its cells, before the listeners of the game, even one that throws; closing
     * one leaves the other listening (ADR-0462).
     */
    @Test
    void testTwoOverviews()
    {
        final TileMapOverview first = TileMapOverview.create(List.of(ground), textures);
        final IllegalStateException failure = new IllegalStateException("game");
        ground.addTileChangedListener((tx, ty, oldTile, newTile) ->
        {
            throw failure;
        });
        final TileMapOverview second = TileMapOverview.create(List.of(ground, water), textures);
        final int pixel = (HEIGHT - 1) * WIDTH;

        assertSame(failure, assertThrows(IllegalStateException.class, () -> ground.set(0, 0, 0)));
        first.update();
        second.update();
        assertEquals(RED, pixels(first)[pixel]);
        assertEquals(RED, pixels(second)[pixel]);

        first.close();
        assertThrows(IllegalStateException.class, () -> ground.clear(0, 0));
        second.update();
        assertEquals(0, pixels(second)[pixel]);
        second.close();
    }

    /**
     * Closing releases the texture, stops listening to the maps, which take a new overview, is idempotent and refuses
     * every later call but closing; a map closed before its overview makes its update and its rendering throw.
     */
    @Test
    void testClose()
    {
        final TileMapOverview overview = TileMapOverview.create(List.of(ground, water), textures);
        final int texture = overview.getTexture();
        final CommandBuffer commands = new CommandBuffer(16, 16, 1);

        overview.close();
        overview.close();

        assertTrue(overview.isClosed());
        assertFalse(backend.isAlive(texture));
        assertThrows(IllegalStateException.class, overview::update);
        assertThrows(IllegalStateException.class, () -> overview.render(commands, 0, 0, 1));
        assertThrows(IllegalStateException.class, () -> overview.render(null, 0, 0, 0));
        assertThrows(IllegalStateException.class, () -> overview.getCellX(0, 0, 1));
        assertThrows(IllegalStateException.class, () -> overview.getCellY(0, 0, 1));
        assertThrows(IllegalStateException.class, overview::getTexture);
        ground.set(0, 0, 0);

        final TileMapOverview again = TileMapOverview.create(List.of(water, ground), textures);
        assertEquals(RED, pixels(again)[(HEIGHT - 1) * WIDTH]);
        water.close();
        ground.set(1, 0, 0);
        assertThrows(IllegalStateException.class, again::update);
        assertThrows(IllegalStateException.class, () -> again.render(commands, 0, 0, 1));
        assertEquals(0, again.getCellX(0, 0, 1));
        assertEquals(0, commands.size());
        assertFalse(again.isClosed());
        again.close();
        assertEquals(textures.created, textures.released);
        final TileMapOverview last = TileMapOverview.create(List.of(ground), textures);
        assertEquals(textures.created - 1, textures.released);
        last.close();
    }

    /**
     * Updates with every cell changed, renderings and point calls allocate nothing, measured in steady state by
     * {@link AllocationMeasure}, with a texture store that allocates nothing itself.
     */
    @Test
    void testUpdateAndRenderAllocateNothing()
    {
        final CountingStore store = new CountingStore(null);
        final TileMapOverview overview = TileMapOverview.create(List.of(ground, water, forest), store);
        final CommandBuffer commands = new CommandBuffer(320, 240, 1);
        final long[] total = new long[1];
        rounds(overview, commands);

        final long allocated = AllocationMeasure.steadyState(() -> total[0] = rounds(overview, commands),
                                                             ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(total[0] > 0L);
        assertTrue(store.created > 1);
        overview.close();
    }

    /**
     * Changes every cell of a map, updates the overview and renders it, many times.
     *
     * @param overview The overview.
     * @param commands The command buffer.
     * @return A sum of the cells found under points.
     */
    private long rounds(TileMapOverview overview, CommandBuffer commands)
    {
        long total = 0L;
        for (int round = 0; round < 100; round++)
        {
            for (int ty = 0; ty < HEIGHT; ty++)
            {
                for (int tx = 0; tx < WIDTH; tx++)
                {
                    water.set(tx, ty, (tx + ty + round) % TILE_COUNT);
                }
            }
            overview.update();
            commands.clear();
            overview.render(commands, round, 2, 2);
            total += overview.getCellX(round + 3, round, 2) + overview.getCellY(round, 0, 1);
        }
        return total;
    }

    /**
     * A texture store that counts the textures it creates and releases, delegating to another one or allocating
     * nothing.
     */
    private static final class CountingStore implements TextureStore
    {
        /** The store that keeps the textures, {@code null} for none. */
        private final TextureStore delegate;
        /** Number of textures created. */
        private int created;
        /** Number of textures released. */
        private int released;

        /**
         * Creates the store.
         *
         * @param delegate The store that keeps the textures, {@code null} for none.
         */
        CountingStore(TextureStore delegate)
        {
            super();

            this.delegate = delegate;
        }

        @Override
        public int create(int width, int height, int[] argb)
        {
            created++;
            if (delegate == null)
            {
                return created;
            }
            return delegate.create(width, height, argb);
        }

        @Override
        public void prepare(int texture)
        {
            // Nothing to upload.
        }

        @Override
        public void release(int texture)
        {
            released++;
            if (delegate != null)
            {
                delegate.release(texture);
            }
        }
    }
}
