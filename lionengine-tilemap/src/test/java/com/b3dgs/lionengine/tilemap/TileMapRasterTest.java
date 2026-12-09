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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.AnimationLoop;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageAtlas;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.IndexMap;
import com.b3dgs.lionengine.graphics.LinePalette;
import com.b3dgs.lionengine.graphics.LineProgram;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.RasterPalette;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordedIndexMap;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the raster of {@link TileMap} and {@link TileMapChunks}: none by default, written on every tile entry, the
 * refusals, an index-map chunk baked beside each chunk, released with it, baked again when the index map changes, and
 * above all the picture of the chunks against the picture of the tiles, with the palette per line applied by the rule
 * of the page of the raster effects (REQ-RASTER-004, REQ-RASTER-001, ADR-0158, ADR-0245, ADR-0249).
 *
 * <p>
 * The pictures are drawn as the AWT backend draws, by {@link TileRaster}.
 * </p>
 */
final class TileMapRasterTest
{
    /** Key of the tileset image: 12 by 8 pixels, 3 by 2 tiles of 4 by 4 pixels, source colors among others. */
    private static final ResourceKey IMAGE = new ResourceKey("tiles/ground.png");
    /** Key of the normal map of the tileset: 12 by 8 pixels. */
    private static final ResourceKey NORMAL = new ResourceKey("tiles/ground-normal.png");
    /** Key of an image of another size: 4 by 4 pixels. */
    private static final ResourceKey SMALL = new ResourceKey("tiles/small.png");
    /** Key of the first image packed with the second: 12 by 8 pixels. */
    private static final ResourceKey PACK_A = new ResourceKey("tiles/pack-a.png");
    /** Key of the second image packed with the first: 12 by 8 pixels. */
    private static final ResourceKey PACK_B = new ResourceKey("tiles/pack-b.png");
    /** Key of an image one pixel wider than the tileset: 13 by 8 pixels. */
    private static final ResourceKey WIDER = new ResourceKey("tiles/wider.png");
    /** Key of an image one pixel taller than the tileset: 12 by 9 pixels. */
    private static final ResourceKey TALLER = new ResourceKey("tiles/taller.png");
    /** Page size that packs two images of the tileset size one above the other. */
    private static final int NARROW_PAGE = 20;
    /** Id of the tileset sheet. */
    private static final ResourceKey TILES = new ResourceKey("tiles/ground.tsj");
    /** Id of the tileset sheet drawn from a packed image. */
    private static final ResourceKey PACKED_TILES = new ResourceKey("tiles/packed.tsj");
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
    /** Width of the map in pixels. */
    private static final int MAP_WIDTH = WIDTH * TILE;
    /** Height of the map in pixels. */
    private static final int MAP_HEIGHT = HEIGHT * TILE;
    /** Side of a chunk in tiles. */
    private static final int CHUNK = 3;
    /** Number of chunks of the map. */
    private static final int CHUNKS = 12;
    /** Width of the view in pixels. */
    private static final int VIEW_WIDTH = 24;
    /** Height of the view in pixels. */
    private static final int VIEW_HEIGHT = 16;
    /** Lines of the line palette: the height of the view. */
    private static final int LINES = VIEW_HEIGHT;
    /** Step of the animations, in seconds. */
    private static final double STEP = 0.05;
    /** The source colors of the palette: three opaque colors that appear in the tileset. */
    private static final int[] SOURCES =
    {
        0xFFC01010, 0xFF10C010, 0xFF1010C0
    };
    /** Replacement rows of the palette, one row of three colors each, all different. */
    private static final int[] ROWS =
    {
        0xFFF0F000, 0xFF00F0F0, 0xFFF000F0, 0xFF804020, 0xFF208040, 0xFF402080, 0xFFE0E0E0, 0xFF303030, 0xFF909000,
        0xFF009090, 0xFF900090, 0xFFA0A0A0
    };
    /** Scroll positions of the frames compared, in map pixels from the bottom left corner. */
    private static final int[][] POSITIONS =
    {
        {
            0, 0
        },
        {
            5, 3
        },
        {
            16, 12
        },
        {
            11, 7
        },
        {
            3, 13
        }
    };
    /** Bytes tolerated for the allocation measurement itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Frames of the allocation measurement. */
    private static final int FRAMES = 1000;

    /** The render backend, which keeps the pixels of the textures. */
    private RecordingBackend backend;
    /** The texture store of the backend. */
    private TextureStore textures;
    /** The image cache. */
    private ImageCache cache;
    /** The sheet group. */
    private SheetGroup group;
    /** The palette: three source colors, four replacement rows. */
    private RasterPalette palette;
    /** The index map of the tileset image. */
    private IndexMap indexMap;
    /** The line palette, resolved from a program with several bands. */
    private LinePalette linePalette;
    /** The map: empty cells, the eight orientations and two animated tiles. */
    private TileMap map;
    /** The command buffer of the frame. */
    private CommandBuffer commands;
    /** The raster of the view. */
    private TileRaster raster;

    /**
     * Creates the test.
     */
    TileMapRasterTest()
    {
        super();
    }

    /**
     * Creates the pixels of the tileset: source colors, translucent source colors, other colors and a few transparent
     * pixels.
     *
     * @return The pixels.
     */
    private static int[] pixels()
    {
        final int[] pixels = new int[IMAGE_WIDTH * IMAGE_HEIGHT];
        for (int i = 0; i < pixels.length; i++)
        {
            if (i % 3 == 0)
            {
                pixels[i] = SOURCES[i / 3 % SOURCES.length];
            }
            else if (i % 11 == 2)
            {
                pixels[i] = 0x80000000 | SOURCES[1] & 0xFFFFFF;
            }
            else if (i < IMAGE_WIDTH && i % 7 == 1)
            {
                pixels[i] = 0;
            }
            else
            {
                pixels[i] = 0xFF000000 | (i + 1) * 0x010203;
            }
        }
        return pixels;
    }

    /**
     * Creates a palette of the three source colors.
     *
     * @param rows The number of replacement rows, from one to four.
     * @return The palette.
     */
    private static RasterPalette palette(int rows)
    {
        final PixelBuffer pixels = new PixelBuffer(SOURCES.length, 1 + rows);
        final int[] argb = new int[SOURCES.length * (1 + rows)];
        System.arraycopy(SOURCES, 0, argb, 0, SOURCES.length);
        System.arraycopy(ROWS, 0, argb, SOURCES.length, SOURCES.length * rows);
        pixels.setPixels(argb);
        return RasterPalette.of(pixels);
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
     * Fills a map of the size of the test maps: empty cells and the eight orientations.
     *
     * @param target The map.
     */
    private static void fill(TileMap target)
    {
        for (int ty = 0; ty < HEIGHT; ty++)
        {
            for (int tx = 0; tx < WIDTH; tx++)
            {
                if ((tx + ty) % 7 != 3)
                {
                    target.set(tx, ty, tile(tx, ty), (tx * 3 + ty) % TileOrientation.COUNT);
                }
            }
        }
    }

    /**
     * Prepares a tileset mixing source colors and other colors, its normal map, a map with empty cells, the eight
     * orientations and two animated tiles, a palette, a line palette resolved from a program of several bands, the
     * index map of the tileset and a command buffer.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(IMAGE_WIDTH, IMAGE_HEIGHT, pixels()).write());
        provider.put(NORMAL, PngWriter.rgba(IMAGE_WIDTH, IMAGE_HEIGHT, pixels()).write());
        provider.put(SMALL, PngWriter.rgba(TILE, TILE, new int[TILE * TILE]).write());
        provider.put(WIDER, PngWriter.rgba(IMAGE_WIDTH + 1, IMAGE_HEIGHT, new int[(IMAGE_WIDTH + 1) * IMAGE_HEIGHT])
                .write());
        provider.put(TALLER, PngWriter.rgba(IMAGE_WIDTH, IMAGE_HEIGHT + 1, new int[IMAGE_WIDTH * (IMAGE_HEIGHT + 1)])
                .write());
        provider.put(PACK_A, PngWriter.rgba(IMAGE_WIDTH, IMAGE_HEIGHT, pixels()).write());
        provider.put(PACK_B, PngWriter.rgba(IMAGE_WIDTH, IMAGE_HEIGHT, pixels()).write());
        backend = new RecordingBackend();
        textures = backend.getTextureStore();
        cache = new ImageCache(new Resources(provider), backend);
        group = new SheetGroup(cache);
        group.add(TILES, IMAGE, new SheetGrid(TILE, TILE));
        map = new TileMap(group, TILES, WIDTH, HEIGHT);
        fill(map);
        map.getTileset().setAnimation(1, new Animation(new int[]
        {
            1, 2, 5
        }, 0.1, AnimationLoop.LOOP));
        map.getTileset().setAnimation(4, new Animation(new int[]
        {
            4, 0, 3
        }, 0.1, AnimationLoop.LOOP));
        palette = palette(4);
        indexMap = cache.bakeIndexMap(map.getTileset().getSheet().getImage(), palette);
        linePalette = line(palette, LINES);
        commands = new CommandBuffer(VIEW_WIDTH, VIEW_HEIGHT, 1);
        raster = new TileRaster(backend, VIEW_WIDTH, VIEW_HEIGHT);
    }

    /**
     * Creates a line palette resolved from a program of bands of three lines, each of its four rows.
     *
     * @param source The palette.
     * @param lines The number of lines.
     * @return The line palette.
     */
    private LinePalette line(RasterPalette source, int lines)
    {
        final LinePalette created = new LinePalette(backend, source, lines);
        final LineProgram program = new LineProgram(lines);
        program.bands(1, 3, 1, source.getRowCount());
        created.resolve(program);
        return created;
    }

    /**
     * Returns the texture of the tileset image.
     *
     * @return The handle.
     */
    private int tilesetTexture()
    {
        return map.getTileset().getSheet().getImage().getTexture();
    }

    /**
     * Renders the whole map with the chunks into the buffer.
     *
     * @param chunks The chunks.
     */
    private void renderWhole(TileMapChunks chunks)
    {
        commands.clear();
        chunks.render(commands, 0, 0, MAP_WIDTH, MAP_HEIGHT);
    }

    /**
     * Reads the entries of the buffer.
     *
     * @return The entries, copies, in order.
     */
    private List<RenderCommand> entries()
    {
        final List<RenderCommand> list = new ArrayList<>();
        for (int rank = 0; rank < commands.size(); rank++)
        {
            final RenderCommand command = new RenderCommand();
            commands.read(rank, command);
            list.add(command);
        }
        return list;
    }

    /**
     * Returns the entries of the buffer that are not drawn from the tileset image: the chunks.
     *
     * @return The entries of the chunks.
     */
    private List<RenderCommand> chunkEntries()
    {
        final List<RenderCommand> list = new ArrayList<>();
        for (final RenderCommand command : entries())
        {
            if (command.getTexture() != tilesetTexture())
            {
                list.add(command);
            }
        }
        return list;
    }

    /**
     * Without a raster, the entries of the tiles and of the chunks carry none, and the getters answer {@code null}.
     */
    @Test
    void testNoneByDefault()
    {
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, CHUNKS);

        map.render(commands, 0, 0, VIEW_WIDTH, VIEW_HEIGHT);
        for (final RenderCommand command : entries())
        {
            assertEquals(CommandBuffer.NO_RASTER, command.getIndexMap());
            assertEquals(CommandBuffer.NO_RASTER, command.getLinePalette());
        }
        commands.clear();
        chunks.render(commands, 0, 0, VIEW_WIDTH, VIEW_HEIGHT);

        assertNull(map.getIndexMap());
        assertNull(map.getLinePalette());
        assertTrue(commands.size() > 0);
        for (final RenderCommand command : entries())
        {
            assertEquals(CommandBuffer.NO_RASTER, command.getIndexMap());
            assertEquals(CommandBuffer.NO_RASTER, command.getLinePalette());
        }
    }

    /**
     * Every tile entry carries the raster, the oriented cells and the animated cells included, and a raster set to
     * {@code null} is removed.
     */
    @Test
    void testTiles()
    {
        map.setRaster(indexMap, linePalette);
        map.render(commands, 0, 0, MAP_WIDTH, MAP_HEIGHT);

        assertSame(indexMap, map.getIndexMap());
        assertSame(linePalette, map.getLinePalette());
        assertTrue(commands.size() > 0);
        boolean oriented = false;
        for (final RenderCommand command : entries())
        {
            assertEquals(indexMap.getHandle(), command.getIndexMap());
            assertEquals(linePalette.getHandle(), command.getLinePalette());
            oriented |= command.getRotation() != 0.0F || command.getScaleX() != 1.0F || command.getScaleY() != 1.0F;
        }
        assertTrue(oriented);
        map.setRaster(null, null);
        commands.clear();
        map.render(commands, 0, 0, MAP_WIDTH, MAP_HEIGHT);
        assertNull(map.getIndexMap());
        assertNull(map.getLinePalette());
        for (final RenderCommand command : entries())
        {
            assertEquals(CommandBuffer.NO_RASTER, command.getIndexMap());
            assertEquals(CommandBuffer.NO_RASTER, command.getLinePalette());
        }
    }

    /**
     * An animated cell is drawn with the raster, as its current frame.
     */
    @Test
    void testAnimatedCell()
    {
        final TileMap single = new TileMap(group, TILES, 1, 1);
        single.set(0, 0, 1);
        single.setRaster(indexMap, linePalette);
        single.update(0.1);

        single.render(commands, 0, 0, TILE, TILE);

        assertEquals(1, commands.size());
        final RenderCommand command = entries().get(0);
        assertEquals(indexMap.getHandle(), command.getIndexMap());
        assertEquals(linePalette.getHandle(), command.getLinePalette());
        assertEquals(TILE, command.getSourceX());
        assertEquals(0, command.getSourceY());
    }

    /**
     * Only one {@code null} is refused, and nothing is changed.
     */
    @Test
    void testOneNull()
    {
        map.setRaster(indexMap, linePalette);

        assertThrows(IllegalArgumentException.class, () -> map.setRaster(indexMap, null));
        assertThrows(IllegalArgumentException.class, () -> map.setRaster(null, linePalette));

        assertSame(indexMap, map.getIndexMap());
        assertSame(linePalette, map.getLinePalette());
        final TileMap other = new TileMap(group, TILES, 1, 1);
        assertThrows(IllegalArgumentException.class, () -> other.setRaster(indexMap, null));
        assertNull(other.getIndexMap());
        assertNull(other.getLinePalette());
    }

    /**
     * An index map of another size, and one of another number of colors than the line palette, are refused, and
     * nothing is changed.
     */
    @Test
    void testSizeAndColorsMismatch()
    {
        final IndexMap small = cache.bakeIndexMap(cache.load(SMALL), palette);
        final RasterPalette two = new PaletteOfTwo().palette;
        final LinePalette narrow = new LinePalette(backend, two, LINES);
        map.setRaster(indexMap, linePalette);

        assertThrows(IllegalArgumentException.class, () -> map.setRaster(small, linePalette));
        assertThrows(IllegalArgumentException.class, () -> map.setRaster(indexMap, narrow));

        assertSame(indexMap, map.getIndexMap());
        assertSame(linePalette, map.getLinePalette());
        final TileMap other = new TileMap(group, TILES, 1, 1);
        assertThrows(IllegalArgumentException.class, () -> other.setRaster(small, linePalette));
        assertNull(other.getIndexMap());
        assertNull(other.getLinePalette());
    }

    /**
     * An index map at another place of its texture than the tileset image is refused, a packed index map against an
     * unpacked tileset or the reverse, and nothing is changed.
     */
    @Test
    void testPlaceMismatch()
    {
        final ImageAtlas atlas = cache.pack(List.of(PACK_A, PACK_B));
        final ResourceKey shiftedKey = atlas.get(PACK_A).getTextureX() != 0 || atlas.get(PACK_A).getTextureY() != 0
                                                                                                                    ? PACK_A
                                                                                                                    : PACK_B;
        final Image shifted = atlas.get(shiftedKey);
        assertTrue(shifted.getTextureX() != 0 || shifted.getTextureY() != 0);
        final IndexMap packed = cache.bakeIndexMap(shifted, palette);
        group.add(PACKED_TILES, shiftedKey, new SheetGrid(TILE, TILE));
        final TileMap inAtlas = new TileMap(group, PACKED_TILES, 1, 1);
        inAtlas.setRaster(packed, linePalette);
        map.setRaster(indexMap, linePalette);

        assertThrows(IllegalArgumentException.class, () -> map.setRaster(packed, linePalette));
        assertThrows(IllegalArgumentException.class, () -> inAtlas.setRaster(indexMap, linePalette));

        assertSame(indexMap, map.getIndexMap());
        assertSame(packed, inAtlas.getIndexMap());
        assertSame(linePalette, inAtlas.getLinePalette());
        inAtlas.set(0, 0, 0);
        inAtlas.render(commands, 0, 0, TILE, TILE);
        assertEquals(packed.getHandle(), entries().get(0).getIndexMap());
    }

    /**
     * A released index map and a closed line palette are refused, and nothing is changed.
     */
    @Test
    void testReleasedWhenSet()
    {
        final IndexMap released = cache.bakeIndexMap(map.getTileset().getSheet().getImage(), palette);
        final LinePalette closed = line(palette, LINES);
        map.setRaster(indexMap, linePalette);
        released.release();
        closed.close();

        assertThrows(IllegalStateException.class, () -> map.setRaster(released, linePalette));
        assertThrows(IllegalStateException.class, () -> map.setRaster(indexMap, closed));

        assertSame(indexMap, map.getIndexMap());
        assertSame(linePalette, map.getLinePalette());
    }

    /**
     * A closed map refuses its raster, the getters and the setter.
     */
    @Test
    void testClosedMap()
    {
        map.setRaster(indexMap, linePalette);
        map.close();

        assertThrows(IllegalStateException.class, () -> map.getIndexMap());
        assertThrows(IllegalStateException.class, () -> map.getLinePalette());
        assertThrows(IllegalStateException.class, () -> map.setRaster(indexMap, linePalette));
        assertThrows(IllegalStateException.class, () -> map.setRaster(null, null));
        assertFalse(indexMap.isReleased());
        assertFalse(linePalette.isClosed());
    }

    /**
     * A line palette closed after it was set stops the rendering of the tiles and of the chunks, and nothing is
     * added.
     */
    @Test
    void testLinePaletteClosedAfterSet()
    {
        final LinePalette own = line(palette, LINES);
        map.setRaster(indexMap, own);
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, CHUNKS);
        chunks.render(commands, 0, 0, VIEW_WIDTH, VIEW_HEIGHT);
        final int baked = chunks.getBakedCount();
        commands.clear();
        own.close();

        assertThrows(IllegalStateException.class, () -> map.render(commands, 0, 0, VIEW_WIDTH, VIEW_HEIGHT));
        assertEquals(0, commands.size());
        assertThrows(IllegalStateException.class, () -> chunks.render(commands, 0, 0, VIEW_WIDTH, VIEW_HEIGHT));
        assertEquals(0, commands.size());
        assertEquals(baked, chunks.getBakedCount());
    }

    /**
     * An index map released after it was set stops the rendering of the tiles, and the baking of the chunks, and
     * nothing is added.
     */
    @Test
    void testIndexMapReleasedAfterSet()
    {
        final IndexMap own = cache.bakeIndexMap(map.getTileset().getSheet().getImage(), palette);
        map.setRaster(own, linePalette);
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, CHUNKS);
        own.release();

        assertThrows(IllegalStateException.class, () -> map.render(commands, 0, 0, VIEW_WIDTH, VIEW_HEIGHT));
        assertEquals(0, commands.size());
        assertThrows(IllegalStateException.class, () -> chunks.render(commands, 0, 0, VIEW_WIDTH, VIEW_HEIGHT));
        assertEquals(0, commands.size());
    }

    /**
     * Each baked chunk has an index-map resource of its size at the origin with the colors of the palette, carried by
     * its command with the line palette of the map; the chunks of the right and top edges are smaller.
     */
    @Test
    void testChunkIndexMaps()
    {
        map.setRaster(indexMap, linePalette);
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, CHUNKS);

        renderWhole(chunks);

        final List<RenderCommand> baked = chunkEntries();
        assertEquals(chunks.getBakedCount(), baked.size());
        final Set<Integer> widths = new HashSet<>();
        final Set<Integer> heights = new HashSet<>();
        for (final RenderCommand command : baked)
        {
            final RecordedIndexMap recorded = backend.getIndexMap(command.getIndexMap());
            assertNotNull(recorded);
            assertEquals(new RecordedIndexMap(0, 0, command.getSourceWidth(), command.getSourceHeight(), 3), recorded);
            assertEquals(backend.getTextureWidth(command.getTexture()), recorded.width());
            assertEquals(backend.getTextureHeight(command.getTexture()), recorded.height());
            assertEquals(linePalette.getHandle(), command.getLinePalette());
            assertNotEquals(indexMap.getHandle(), command.getIndexMap());
            widths.add(Integer.valueOf(recorded.width()));
            heights.add(Integer.valueOf(recorded.height()));
        }
        assertEquals(Set.of(Integer.valueOf(CHUNK * TILE), Integer.valueOf(TILE)), widths);
        assertEquals(Set.of(Integer.valueOf(CHUNK * TILE), Integer.valueOf(TILE)), heights);
    }

    /**
     * The index-map chunk holds the slots of the cells, turned as the cells are: a cell of a single orientation gives
     * the slots of its tile read as the chunk pixels are.
     */
    @Test
    void testChunkSlotsOfAnUnturnedCell()
    {
        final TileMap single = new TileMap(group, TILES, 1, 1);
        single.set(0, 0, 2);
        single.setRaster(indexMap, linePalette);
        final TileMapChunks chunks = TileMapChunks.create(single, textures, 1, 1);

        chunks.render(commands, 0, 0, TILE, TILE);

        final byte[] slots = backend.getSlots(entries().get(0).getIndexMap());
        assertEquals(TILE * TILE, slots.length);
        for (int y = 0; y < TILE; y++)
        {
            for (int x = 0; x < TILE; x++)
            {
                assertEquals(indexMap.getSlot(2 * TILE + x, y), slots[y * TILE + x] & 0xFF);
            }
        }
    }

    /**
     * The picture of the chunks is the picture of the tiles, with the palette per line applied, at several scroll
     * positions, animated cells following their frames; the raster changes the pixels.
     */
    @Test
    void testChunksAgainstTiles()
    {
        map.setRaster(indexMap, linePalette);
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, CHUNKS);
        int changed = 0;

        for (final int[] position : POSITIONS)
        {
            map.update(STEP);
            commands.clear();
            map.render(commands, position[0], position[1], VIEW_WIDTH, VIEW_HEIGHT);
            final int[] tiles = raster.drawRastered(commands);
            final int[] plain = raster.draw(commands, false);
            commands.clear();
            chunks.render(commands, position[0], position[1], VIEW_WIDTH, VIEW_HEIGHT);
            final int[] baked = raster.drawRastered(commands);

            assertArrayEquals(tiles, baked, "At " + Arrays.toString(position));
            assertFalse(Arrays.equals(plain, tiles));
            changed += differences(plain, tiles);
        }
        assertTrue(changed > 0);
        assertTrue(chunks.getBakedCount() > 0);
    }

    /**
     * A line palette of fewer lines than the frame repeats its last line below it, in the tiles and in the chunks
     * alike.
     */
    @Test
    void testChunksAgainstTilesWithFewLines()
    {
        final LinePalette few = line(palette, LINES - 6);
        map.setRaster(indexMap, few);
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, CHUNKS);

        commands.clear();
        map.render(commands, 5, 3, VIEW_WIDTH, VIEW_HEIGHT);
        final int[] tiles = raster.drawRastered(commands);
        final int[] plain = raster.draw(commands, false);
        commands.clear();
        chunks.render(commands, 5, 3, VIEW_WIDTH, VIEW_HEIGHT);
        final int[] baked = raster.drawRastered(commands);

        assertArrayEquals(tiles, baked);
        assertTrue(differences(plain, tiles) > 0);
        final int[] colors = backend.getLineColors(few.getHandle());
        final Set<Integer> last = new HashSet<>();
        for (int c = 0; c < palette.getColorCount(); c++)
        {
            last.add(Integer.valueOf(colors[(LINES - 7) * palette.getColorCount() + c] & 0xFFFFFF));
        }
        for (int y = LINES - 7; y < VIEW_HEIGHT; y++)
        {
            for (int x = 0; x < VIEW_WIDTH; x++)
            {
                final int pixel = tiles[y * VIEW_WIDTH + x];
                if (pixel != plain[y * VIEW_WIDTH + x])
                {
                    assertTrue(last.contains(Integer.valueOf(pixel & 0xFFFFFF)), "Pixel " + x + ", " + y);
                }
            }
        }
    }

    /**
     * The colors follow the line of the frame, not the tile: every pixel the raster changed has a color of the line
     * palette on its own line, and the colors of the lines differ.
     */
    @Test
    void testColorsFollowTheFrameLine()
    {
        map.setRaster(indexMap, linePalette);
        final int[] colors = backend.getLineColors(linePalette.getHandle());
        final int count = palette.getColorCount();
        final Set<Integer> seen = new HashSet<>();

        for (final int[] position : POSITIONS)
        {
            commands.clear();
            map.render(commands, position[0], position[1], VIEW_WIDTH, VIEW_HEIGHT);
            final int[] tiles = raster.drawRastered(commands);
            final int[] plain = raster.draw(commands, false);
            for (int y = 0; y < VIEW_HEIGHT; y++)
            {
                for (int x = 0; x < VIEW_WIDTH; x++)
                {
                    final int pixel = tiles[y * VIEW_WIDTH + x];
                    if (pixel != plain[y * VIEW_WIDTH + x])
                    {
                        assertTrue(contains(colors, y * count, count, pixel & 0xFFFFFF),
                                   "Pixel " + x + ", " + y + " at " + Arrays.toString(position));
                        assertEquals(plain[y * VIEW_WIDTH + x] & 0xFF000000, pixel & 0xFF000000);
                        seen.add(Integer.valueOf(y * 1000 + (pixel & 0xFFFFFF)));
                    }
                }
            }
        }
        assertTrue(seen.size() > count);
        assertFalse(contains(colors, 0, count, 0xF0F000));
        assertTrue(contains(colors, 1 * count, count, 0xF0F000));
    }

    /**
     * Counts the pixels that differ between two pictures.
     *
     * @param first The first picture.
     * @param second The second picture.
     * @return The number of pixels that differ.
     */
    private static int differences(int[] first, int[] second)
    {
        int count = 0;
        for (int i = 0; i < first.length; i++)
        {
            if (first[i] != second[i])
            {
                count++;
            }
        }
        return count;
    }

    /**
     * Tells whether a color is among the colors of a line.
     *
     * @param colors The colors of the line palette.
     * @param from The first color of the line.
     * @param count The number of colors of a line.
     * @param rgb The color, {@code 0xRRGGBB}.
     * @return {@code true} if the line holds it.
     */
    private static boolean contains(int[] colors, int from, int count, int rgb)
    {
        boolean found = false;
        for (int i = from; i < from + count; i++)
        {
            found |= (colors[i] & 0xFFFFFF) == rgb;
        }
        return found;
    }

    /**
     * The index-map chunk is released with its chunk: when a cell changes and the chunk is baked again, when the chunk
     * is dropped for another, and when the chunks are closed; the raster does not change the number of chunks baked.
     */
    @Test
    void testRelease()
    {
        final TileMapChunks plain = TileMapChunks.create(map, textures, CHUNK, 1);
        plain.render(commands, 0, 0, TILE, TILE);
        final int bakedWithout = plain.getBakedCount();
        map.setRaster(indexMap, linePalette);
        commands.clear();
        plain.render(commands, 0, 0, TILE, TILE);
        final RenderCommand first = chunkEntries().get(0);
        assertEquals(bakedWithout, plain.getBakedCount());
        assertNotNull(backend.getIndexMap(first.getIndexMap()));

        map.set(0, 0, (map.get(0, 0) + 1) % TILE_COUNT);
        commands.clear();
        plain.render(commands, 0, 0, TILE, TILE);
        final RenderCommand second = chunkEntries().get(0);
        assertNull(backend.getIndexMap(first.getIndexMap()));
        assertNotNull(backend.getIndexMap(second.getIndexMap()));
        assertNotEquals(first.getIndexMap(), second.getIndexMap());

        commands.clear();
        plain.render(commands, MAP_WIDTH - TILE, MAP_HEIGHT - TILE, TILE, TILE);
        final RenderCommand third = chunkEntries().get(0);
        assertNull(backend.getIndexMap(second.getIndexMap()));
        assertNotNull(backend.getIndexMap(third.getIndexMap()));
        assertEquals(bakedWithout, plain.getBakedCount());

        plain.close();
        assertNull(backend.getIndexMap(third.getIndexMap()));
        assertFalse(backend.isAlive(third.getTexture()));
        assertFalse(indexMap.isReleased());
        assertNotNull(backend.getIndexMap(indexMap.getHandle()));
    }

    /**
     * Another index map bakes every baked chunk again at the next frame, the second bake of the same image included.
     */
    @Test
    void testIndexMapChanged()
    {
        map.setRaster(indexMap, linePalette);
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, CHUNKS);
        renderWhole(chunks);
        final List<RenderCommand> before = chunkEntries();
        final int baked = chunks.getBakedCount();
        final IndexMap again = cache.bakeIndexMap(map.getTileset().getSheet().getImage(), palette);

        map.setRaster(again, linePalette);
        renderWhole(chunks);

        final List<RenderCommand> after = chunkEntries();
        assertEquals(baked, chunks.getBakedCount());
        assertEquals(before.size(), after.size());
        for (int i = 0; i < before.size(); i++)
        {
            assertNull(backend.getIndexMap(before.get(i).getIndexMap()));
            assertNotNull(backend.getIndexMap(after.get(i).getIndexMap()));
            assertFalse(backend.isAlive(before.get(i).getTexture()));
            assertTrue(backend.isAlive(after.get(i).getTexture()));
            assertEquals(linePalette.getHandle(), after.get(i).getLinePalette());
        }
    }

    /**
     * The same index map with another line palette bakes nothing: only the line palette of the commands changes.
     */
    @Test
    void testLinePaletteChanged()
    {
        map.setRaster(indexMap, linePalette);
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, CHUNKS);
        renderWhole(chunks);
        final List<RenderCommand> before = chunkEntries();
        final LinePalette other = line(palette, LINES);

        map.setRaster(indexMap, other);
        renderWhole(chunks);

        final List<RenderCommand> after = chunkEntries();
        assertEquals(before.size(), after.size());
        assertNotEquals(linePalette.getHandle(), other.getHandle());
        for (int i = 0; i < before.size(); i++)
        {
            assertEquals(before.get(i).getTexture(), after.get(i).getTexture());
            assertEquals(before.get(i).getIndexMap(), after.get(i).getIndexMap());
            assertEquals(other.getHandle(), after.get(i).getLinePalette());
        }
    }

    /**
     * No raster bakes the chunks again without an index-map chunk, and the commands carry no raster.
     */
    @Test
    void testRasterRemoved()
    {
        map.setRaster(indexMap, linePalette);
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, CHUNKS);
        renderWhole(chunks);
        final List<RenderCommand> before = chunkEntries();

        map.setRaster(null, null);
        renderWhole(chunks);

        final List<RenderCommand> after = chunkEntries();
        assertEquals(before.size(), after.size());
        for (int i = 0; i < before.size(); i++)
        {
            assertNull(backend.getIndexMap(before.get(i).getIndexMap()));
            assertFalse(backend.isAlive(before.get(i).getTexture()));
            assertEquals(CommandBuffer.NO_RASTER, after.get(i).getIndexMap());
            assertEquals(CommandBuffer.NO_RASTER, after.get(i).getLinePalette());
        }
    }

    /**
     * A released index map stops the baking before any texture is created, and the chunks stay usable.
     */
    @Test
    void testReleasedIndexMap()
    {
        final IndexMap own = cache.bakeIndexMap(map.getTileset().getSheet().getImage(), palette);
        map.setRaster(own, linePalette);
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, CHUNKS);
        own.release();
        final int before = textures.create(1, 1, new int[1]);

        assertThrows(IllegalStateException.class, () -> chunks.render(commands, 0, 0, VIEW_WIDTH, VIEW_HEIGHT));

        assertEquals(before + 1, textures.create(1, 1, new int[1]));
        assertEquals(0, chunks.getBakedCount());
        assertEquals(0, commands.size());
        map.setRaster(null, null);
        chunks.render(commands, 0, 0, VIEW_WIDTH, VIEW_HEIGHT);
        assertTrue(chunks.getBakedCount() > 0);
    }

    /**
     * A chunk beyond the limit is drawn tile by tile, and its entries carry the raster of the map.
     */
    @Test
    void testChunkBeyondTheLimit()
    {
        map.setRaster(indexMap, linePalette);
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, 1);

        renderWhole(chunks);

        assertEquals(1, chunks.getBakedCount());
        int tiles = 0;
        for (final RenderCommand command : entries())
        {
            assertEquals(linePalette.getHandle(), command.getLinePalette());
            if (command.getTexture() == tilesetTexture())
            {
                assertEquals(indexMap.getHandle(), command.getIndexMap());
                tiles++;
            }
            else
            {
                assertNotEquals(indexMap.getHandle(), command.getIndexMap());
                assertNotNull(backend.getIndexMap(command.getIndexMap()));
            }
        }
        assertTrue(tiles > 0);
        assertEquals(1, chunkEntries().size());
    }

    /**
     * A normal map and a raster together bake both chunks, and the command carries both.
     */
    @Test
    void testNormalMapAndRaster()
    {
        final Image normal = cache.load(NORMAL);
        map.setNormalMap(normal);
        map.setRaster(indexMap, linePalette);
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, CHUNKS);

        renderWhole(chunks);

        final List<RenderCommand> baked = chunkEntries();
        assertEquals(chunks.getBakedCount(), baked.size());
        for (final RenderCommand command : baked)
        {
            assertNotEquals(CommandBuffer.NO_NORMAL_MAP, command.getNormalMap());
            assertNotEquals(normal.getTexture(), command.getNormalMap());
            assertTrue(backend.isAlive(command.getNormalMap()));
            assertNotNull(backend.getIndexMap(command.getIndexMap()));
            assertEquals(linePalette.getHandle(), command.getLinePalette());
        }
    }

    /**
     * Frames over chunks already baked with a raster allocate nothing, measured in steady state.
     */
    @Test
    void testBakedFramesAllocateNothing()
    {
        map.setRaster(indexMap, linePalette);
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
        for (int frame = 0; frame < FRAMES; frame++)
        {
            commands.clear();
            chunks.render(commands, frame % 20, frame % 13, VIEW_WIDTH, VIEW_HEIGHT);
            total += commands.size();
        }
        return total;
    }

    /**
     * A palette of two source colors, for the line palette that does not match the index map.
     */
    private static final class PaletteOfTwo
    {
        /** The palette. */
        private final RasterPalette palette;

        /**
         * Creates the palette.
         */
        PaletteOfTwo()
        {
            super();

            final PixelBuffer pixels = new PixelBuffer(2, 2);
            pixels.setPixels(new int[]
            {
                SOURCES[0], SOURCES[1], ROWS[0], ROWS[1]
            });
            palette = RasterPalette.of(pixels);
        }
    }

    /**
     * Creates a map whose tileset is drawn from a packed image.
     *
     * @param key The key of the packed image, in the cache.
     * @return The map, of the size of the test maps.
     */
    private TileMap packedMap(ResourceKey key)
    {
        group.add(PACKED_TILES, key, new SheetGrid(TILE, TILE));
        return new TileMap(group, PACKED_TILES, WIDTH, HEIGHT);
    }

    /**
     * An index map that differs from the tileset image by its width only is refused, and nothing is changed.
     */
    @Test
    void testWidthOnlyMismatch()
    {
        final IndexMap wider = cache.bakeIndexMap(cache.load(WIDER), palette);
        map.setRaster(indexMap, linePalette);

        assertEquals(IMAGE_HEIGHT, wider.getHeight());
        assertThrows(IllegalArgumentException.class, () -> map.setRaster(wider, linePalette));

        assertSame(indexMap, map.getIndexMap());
        assertSame(linePalette, map.getLinePalette());
    }

    /**
     * An index map that differs from the tileset image by its height only is refused, and nothing is changed.
     */
    @Test
    void testHeightOnlyMismatch()
    {
        final IndexMap taller = cache.bakeIndexMap(cache.load(TALLER), palette);
        map.setRaster(indexMap, linePalette);

        assertEquals(IMAGE_WIDTH, taller.getWidth());
        assertThrows(IllegalArgumentException.class, () -> map.setRaster(taller, linePalette));

        assertSame(indexMap, map.getIndexMap());
        assertSame(linePalette, map.getLinePalette());
    }

    /**
     * An index map that differs from the packed tileset image by its left edge only is refused, and nothing is
     * changed.
     */
    @Test
    void testTextureXOnlyMismatch()
    {
        final ImageAtlas atlas = cache.pack(List.of(PACK_A, PACK_B));
        final Image first = atlas.get(PACK_A);
        final Image second = atlas.get(PACK_B);
        final IndexMap other = cache.bakeIndexMap(second, palette);
        final IndexMap own = cache.bakeIndexMap(first, palette);
        final TileMap packed = packedMap(PACK_A);
        packed.setRaster(own, linePalette);

        assertNotEquals(first.getTextureX(), second.getTextureX());
        assertEquals(first.getTextureY(), second.getTextureY());
        assertThrows(IllegalArgumentException.class, () -> packed.setRaster(other, linePalette));

        assertSame(own, packed.getIndexMap());
        assertSame(linePalette, packed.getLinePalette());
    }

    /**
     * An index map that differs from the packed tileset image by its top edge only is refused, and nothing is
     * changed.
     */
    @Test
    void testTextureYOnlyMismatch()
    {
        final ImageAtlas atlas = cache.pack(List.of(PACK_A, PACK_B), NARROW_PAGE);
        final Image first = atlas.get(PACK_A);
        final Image second = atlas.get(PACK_B);
        final IndexMap other = cache.bakeIndexMap(second, palette);
        final IndexMap own = cache.bakeIndexMap(first, palette);
        final TileMap packed = packedMap(PACK_A);
        packed.setRaster(own, linePalette);

        assertEquals(first.getTextureX(), second.getTextureX());
        assertNotEquals(first.getTextureY(), second.getTextureY());
        assertThrows(IllegalArgumentException.class, () -> packed.setRaster(other, linePalette));

        assertSame(own, packed.getIndexMap());
        assertSame(linePalette, packed.getLinePalette());
    }

    /**
     * The picture of the chunks of a map whose tileset is packed in an atlas at a non-zero place is the picture of its
     * tiles, with the palette per line applied, at two scroll positions.
     */
    @Test
    void testChunksAgainstTilesOfPackedTileset()
    {
        final ImageAtlas atlas = cache.pack(List.of(PACK_A, PACK_B));
        final ResourceKey key = atlas.get(PACK_A).getTextureX() != 0 || atlas.get(PACK_A).getTextureY() != 0
                                                                                                              ? PACK_A
                                                                                                              : PACK_B;
        final Image image = atlas.get(key);
        assertTrue(image.getTextureX() != 0 || image.getTextureY() != 0);
        final TileMap packed = packedMap(key);
        fill(packed);
        packed.setRaster(cache.bakeIndexMap(image, palette), linePalette);
        final TileMapChunks chunks = TileMapChunks.create(packed, textures, CHUNK, CHUNKS);
        int changed = 0;

        for (final int[] position : new int[][]
        {
            POSITIONS[1], POSITIONS[2]
        })
        {
            commands.clear();
            packed.render(commands, position[0], position[1], VIEW_WIDTH, VIEW_HEIGHT);
            final int[] tiles = raster.drawRastered(commands);
            final int[] plain = raster.draw(commands, false);
            commands.clear();
            chunks.render(commands, position[0], position[1], VIEW_WIDTH, VIEW_HEIGHT);
            final int[] baked = raster.drawRastered(commands);

            assertArrayEquals(tiles, baked, "At " + Arrays.toString(position));
            changed += differences(plain, tiles);
        }
        assertTrue(changed > 0);
        assertTrue(chunks.getBakedCount() > 0);
    }

    /**
     * Renders the whole map into the buffer, then adds the rendering of a released index map and checks that it
     * throws and leaves the buffer as it was, for the chunks and for the map.
     *
     * @param chunks The chunks, baked or not.
     */
    private void assertRenderRefusedAfterRelease(TileMapChunks chunks)
    {
        final int size = commands.size();

        assertThrows(IllegalStateException.class, () -> chunks.render(commands, 0, 0, MAP_WIDTH, MAP_HEIGHT));
        assertEquals(size, commands.size());
        assertThrows(IllegalStateException.class, () -> map.render(commands, 0, 0, MAP_WIDTH, MAP_HEIGHT));
        assertEquals(size, commands.size());
    }

    /**
     * An index map released after the chunks were baked stops the rendering of the chunks, with animated cells in the
     * map, and of the tiles; nothing is added, and both render again once the raster is removed.
     */
    @Test
    void testIndexMapReleasedAfterBake()
    {
        map.setRaster(indexMap, linePalette);
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, CHUNKS);
        renderWhole(chunks);
        final int size = commands.size();
        final int baked = chunks.getBakedCount();
        assertTrue(map.getTileset().isAnimated(1));
        assertTrue(size > 0);
        indexMap.release();

        assertRenderRefusedAfterRelease(chunks);

        assertEquals(baked, chunks.getBakedCount());
        map.setRaster(null, null);
        commands.clear();
        chunks.render(commands, 0, 0, MAP_WIDTH, MAP_HEIGHT);
        assertTrue(commands.size() > 0);
        commands.clear();
        map.render(commands, 0, 0, MAP_WIDTH, MAP_HEIGHT);
        assertTrue(commands.size() > 0);
    }

    /**
     * An index map released after the chunks were baked stops the rendering of a chunk beyond the limit, drawn tile by
     * tile, as well.
     */
    @Test
    void testIndexMapReleasedAfterBakeBeyondTheLimit()
    {
        map.setRaster(indexMap, linePalette);
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, 1);
        renderWhole(chunks);
        assertEquals(1, chunks.getBakedCount());
        assertTrue(entries().size() > chunkEntries().size());
        indexMap.release();

        assertRenderRefusedAfterRelease(chunks);

        assertEquals(1, chunks.getBakedCount());
    }

    /**
     * A chunk whose non-empty cells are all animated, with a released index map, throws and creates no texture.
     */
    @Test
    void testReleasedIndexMapOfAnimatedChunk()
    {
        final TileMap single = new TileMap(group, TILES, 1, 1);
        single.getTileset().setAnimation(1, new Animation(new int[]
        {
            1, 2, 5
        }, 0.1, AnimationLoop.LOOP));
        single.set(0, 0, 1);
        final IndexMap own = cache.bakeIndexMap(single.getTileset().getSheet().getImage(), palette);
        single.setRaster(own, linePalette);
        final TileMapChunks chunks = TileMapChunks.create(single, textures, 1, 1);
        own.release();
        final int before = textures.create(1, 1, new int[1]);

        assertThrows(IllegalStateException.class, () -> chunks.render(commands, 0, 0, TILE, TILE));

        assertEquals(before + 1, textures.create(1, 1, new int[1]));
        assertEquals(0, chunks.getBakedCount());
        assertEquals(0, commands.size());
    }

    /**
     * A bake stopped by a released normal map leaves its chunk to bake: each frame that shows it throws and never
     * draws a texture that is not alive, and the chunk is baked and drawn once the map has no normal map.
     */
    @Test
    void testReleasedNormalMapLeavesTheChunkToBake()
    {
        final Image first = cache.load(NORMAL);
        map.setNormalMap(first);
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, CHUNKS);
        renderWhole(chunks);
        final Image second = cache.load(NORMAL);
        map.setNormalMap(second);
        second.release();

        for (int frame = 0; frame < 3; frame++)
        {
            commands.clear();
            assertThrows(IllegalStateException.class, () -> chunks.render(commands, 0, 0, MAP_WIDTH, MAP_HEIGHT));
            for (final RenderCommand command : entries())
            {
                assertNotEquals(0, command.getTexture());
                assertTrue(backend.isAlive(command.getTexture()));
            }
        }
        map.setNormalMap(null);
        renderWhole(chunks);

        assertTrue(chunkEntries().size() > 0);
        for (final RenderCommand command : chunkEntries())
        {
            assertTrue(backend.isAlive(command.getTexture()));
            assertEquals(CommandBuffer.NO_NORMAL_MAP, command.getNormalMap());
        }
        assertTrue(chunks.getBakedCount() > 0);
    }
}
