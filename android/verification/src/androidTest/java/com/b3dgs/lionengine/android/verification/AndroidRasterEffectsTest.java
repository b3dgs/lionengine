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
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.IndexMap;
import com.b3dgs.lionengine.graphics.LinePalette;
import com.b3dgs.lionengine.graphics.LineProgram;
import com.b3dgs.lionengine.graphics.LineScroll;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.RasterPalette;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileMapChunks;
import com.b3dgs.lionengine.tilemap.TileOrientation;

/**
 * Scene of the raster effects example on the OpenGL ES 2.0 context of a device (REQ-RASTER-004, REQ-RASTER-001,
 * REQ-RASTER-002, ADR-0245, ADR-0249): the classes of {@code RasterEffectsExample} are not compiled into this
 * application, so a small scene of the same kind is built here from the engine classes, with its pixels made in code.
 * A tile map of 15 by 12 tiles with empty cells, plain cells and the eight orientations, drawn by chunks of 4 tiles,
 * takes the colors of the rows of its line palette (bands of 8 lines from the top, then the last row from the water
 * line); a hero, mirrored over the water line, has a palette of his own split at that line; a line scroll after the
 * layer of the hero shifts the lines from the water line down by whole offsets of both signs; a heads-up display of
 * the layer above is drawn unmoved and without raster, though it holds source colors of both palettes. The expected
 * frame is computed here from the same data, never read from the engine, and every pixel of the frame {@code
 * render-opengl} presents is compared with it exactly, as every texel is opaque and every position whole. The surface
 * is read back on the GL thread right after a present. The same scene ran on desktop OpenGL 2.1 (Mesa llvmpipe) when
 * the test was written.
 */
@RunWith(AndroidJUnit4.class)
public final class AndroidRasterEffectsTest
{
    /** Logical frame width, in pixels. */
    static final int WIDTH = 60;
    /** Logical frame height, in pixels: the number of lines of the line programs. */
    static final int HEIGHT = 48;
    /** Frames presented before a capture. */
    private static final int SETTLE = 4;
    /** Side of a tile, in pixels. */
    private static final int TILE = 4;
    /** Width of the map, in tiles. */
    private static final int COLUMNS = 15;
    /** Height of the map, in tiles. */
    private static final int ROWS = 12;
    /** Side of a chunk, in tiles. */
    private static final int CHUNK = 4;
    /** Number of chunks kept: the map has 4 by 3 of them. */
    private static final int CHUNKS = 12;
    /** Water line, in frame lines. */
    private static final int WATER = 30;
    /** Height of a band of the tiles from the top, in lines. */
    private static final int BAND = 8;
    /** Number of bands of the tiles: the rows {@code 1} to {@code 3} of their palette. */
    private static final int BANDS = 3;
    /** Row of the tiles under the water line: the last of their palette. */
    private static final int TILES_WATER = 4;
    /** Row of the hero under the water line: the only one of his palette. */
    private static final int HERO_WATER = 1;
    /** Layer of the tiles. */
    private static final int LAYER_TILES = 0;
    /** Layer of the hero, above the tiles. */
    private static final int LAYER_HERO = 1;
    /** Layer of the heads-up display, above the line scroll. */
    private static final int LAYER_HUD = 2;
    /** Width of the hero, in pixels. */
    private static final int HERO_WIDTH = 6;
    /** Height of the hero, in pixels. */
    private static final int HERO_HEIGHT = 8;
    /** Frame column of the middle of the hero. */
    private static final int HERO_X = 30;
    /** Frame line of the middle of the hero: four lines above the water line and four under it. */
    private static final int HERO_Y = WATER;
    /** Height of the heads-up display, in pixels: the last lines of the frame. */
    private static final int HUD_HEIGHT = 6;
    /** Color of the frame under the tiles. */
    private static final int BACKGROUND = 0xFF203040;
    /** The source colors of the palette of the tiles. */
    private static final int[] TILE_SOURCES =
    {
        0xFFC03020, 0xFF2080D0
    };
    /** Replacement rows of the palette of the tiles, one row of two colors each. */
    private static final int[][] TILE_ROWS =
    {
        {
            0xFFF0A020, 0xFF40C0F0
        },
        {
            0xFFE06080, 0xFF60A0E0
        },
        {
            0xFFA0D040, 0xFF80F0C0
        },
        {
            0xFF104060, 0xFF0A2040
        }
    };
    /** Color of the tiles that is not a source color. */
    private static final int TILE_OTHER = 0xFF70B050;
    /** The source colors of the palette of the hero. */
    private static final int[] HERO_SOURCES =
    {
        0xFFD0D010, 0xFF9030C0
    };
    /** Replacement row of the palette of the hero. */
    private static final int[] HERO_ROW =
    {
        0xFF108010, 0xFF30E0E0
    };
    /** Color of the hero that is not a source color. */
    private static final int HERO_OTHER = 0xFFE0E0E0;
    /** Color of the heads-up display that is not a source color. */
    private static final int HUD_OTHER = 0xFF505050;
    /** Colors of the pixels of a tile by index: two source colors, then the other one. */
    private static final int[] TILE_COLORS =
    {
        TILE_SOURCES[0], TILE_SOURCES[1], TILE_OTHER
    };
    /** Colors of the pixels of the hero by index: two source colors, then the other one. */
    private static final int[] HERO_COLORS =
    {
        HERO_SOURCES[0], HERO_SOURCES[1], HERO_OTHER
    };
    /** Colors of the pixels of the heads-up display by index: the source colors of both palettes, then the other one. */
    private static final int[] HUD_COLORS =
    {
        TILE_SOURCES[0], TILE_SOURCES[1], HERO_SOURCES[0], HERO_SOURCES[1], HUD_OTHER
    };
    /** Color index of each pixel of the two tiles, row by row: no two of their eight orientations look alike. */
    private static final int[][] TILE_PIXELS =
    {
        {
            0, 0, 1, 2, 2, 1, 0, 0, 1, 2, 2, 0, 0, 1, 2, 1
        },
        {
            1, 2, 0, 0, 0, 0, 2, 1, 2, 1, 1, 2, 1, 0, 0, 2
        }
    };
    /** Lines shifted by the line scroll: first line, last line excluded, and offset in pixels, positive to the right. */
    private static final int[][] SHIFTS =
    {
        {
            WATER, 34, 3
        },
        {
            34, 38, -4
        },
        {
            38, 40, 0
        },
        {
            40, 44, 6
        },
        {
            44, HEIGHT, -7
        }
    };
    /** Feature of the expected frame: the tiles take the rows of their palette. */
    private static final int TILES_RASTER = 1;
    /** Feature of the expected frame: the hero takes the row of his palette. */
    private static final int HERO_RASTER = 2;
    /** Feature of the expected frame: the line scroll shifts the lines. */
    private static final int SCROLL = 4;
    /** Every feature of the expected frame. */
    private static final int ALL = TILES_RASTER | HERO_RASTER | SCROLL;
    /** Key of the file the tileset image is decoded from. */
    private static final ResourceKey TILES_FILE = new ResourceKey("raster/tiles.raw");
    /** Id of the tileset sheet. */
    private static final ResourceKey TILES_SHEET = new ResourceKey("raster/tiles.tsj");

    /**
     * Returns the tile of a cell of the map.
     *
     * @param tx The horizontal tile coordinate, from {@code 0} on the left.
     * @param ty The vertical tile coordinate, from {@code 0} at the bottom.
     * @return The tile, {@code 0} or {@code 1}, or {@link TileMap#EMPTY}.
     */
    static int tile(int tx, int ty)
    {
        if ((tx * 7 + ty * 3) % 11 < 2)
        {
            return TileMap.EMPTY;
        }
        return (tx + ty) % 2;
    }

    /**
     * Returns the orientation of the tile of a cell of the map: every one of the eight, the upright one included.
     *
     * @param tx The horizontal tile coordinate, from {@code 0} on the left.
     * @param ty The vertical tile coordinate, from {@code 0} at the bottom.
     * @return The orientation, one of {@link TileOrientation}.
     */
    static int orientation(int tx, int ty)
    {
        return (tx * 3 + ty * 5) % TileOrientation.COUNT;
    }

    /**
     * Creates the pixels of the tileset image: the two tiles side by side.
     *
     * @return The pixels, {@code 2 * TILE} by {@code TILE}.
     */
    static int[] tilesetPixels()
    {
        final int[] argb = new int[2 * TILE * TILE];
        for (int i = 0; i < argb.length; i++)
        {
            final int x = i % (2 * TILE);
            argb[i] = TILE_COLORS[TILE_PIXELS[x / TILE][i / (2 * TILE) * TILE + x % TILE]];
        }
        return argb;
    }

    /**
     * Creates the pixels of the hero.
     *
     * @return The pixels, {@link #HERO_WIDTH} by {@link #HERO_HEIGHT}, opaque.
     */
    static int[] heroPixels()
    {
        final int[] argb = new int[HERO_WIDTH * HERO_HEIGHT];
        for (int i = 0; i < argb.length; i++)
        {
            final int x = i % HERO_WIDTH;
            final int y = i / HERO_WIDTH;
            argb[i] = HERO_COLORS[(x * 2 + y * 3 + x * y) % HERO_COLORS.length];
        }
        return argb;
    }

    /**
     * Creates the pixels of the heads-up display.
     *
     * @return The pixels, {@link #WIDTH} by {@link #HUD_HEIGHT}, opaque.
     */
    static int[] hudPixels()
    {
        final int[] argb = new int[WIDTH * HUD_HEIGHT];
        for (int i = 0; i < argb.length; i++)
        {
            argb[i] = HUD_COLORS[(i % WIDTH / 2 + i / WIDTH * 3) % HUD_COLORS.length];
        }
        return argb;
    }

    /**
     * Creates a palette: its source colors in the first row, then its replacement rows.
     *
     * @param sources The source colors.
     * @param rows The replacement rows, each of as many colors as there are source colors.
     * @return The palette.
     */
    static RasterPalette palette(int[] sources, int[]... rows)
    {
        final PixelBuffer pixels = new PixelBuffer(sources.length, 1 + rows.length);
        final int[] argb = new int[sources.length * (1 + rows.length)];
        System.arraycopy(sources, 0, argb, 0, sources.length);
        for (int row = 0; row < rows.length; row++)
        {
            System.arraycopy(rows[row], 0, argb, (row + 1) * sources.length, sources.length);
        }
        pixels.setPixels(argb);
        return RasterPalette.of(pixels);
    }

    /**
     * Creates the pixel buffer of an image made in code.
     *
     * @param width The width in pixels.
     * @param height The height in pixels.
     * @param argb The pixels.
     * @return The buffer.
     */
    static PixelBuffer buffer(int width, int height, int[] argb)
    {
        final PixelBuffer pixels = new PixelBuffer(width, height);
        pixels.setPixels(argb);
        return pixels;
    }

    /**
     * Creates the image cache of the scene: the tileset image is decoded by a stand-in decoder from a file of one
     * byte, as a sheet group loads its image from a resource; the other images are added from their pixels.
     *
     * @param textures The texture store of the renderer.
     * @return The cache.
     * @throws IOException If the file cannot be written.
     */
    static ImageCache createCache(TextureStore textures) throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(TILES_FILE))
        {
            output.write(0);
        }
        final ImageCache cache = new ImageCache(new Resources(memory), textures);
        cache.setDecoder("raw", input -> buffer(2 * TILE, TILE, tilesetPixels()));
        return cache;
    }

    /**
     * Fills the frame: the background, the tiles by chunks, the hero, the line scroll, then the heads-up display. The
     * images, the palettes and the map stay alive for the life of the test process.
     *
     * @param textures The texture store.
     * @param commands The commands.
     */
    static void fill(TextureStore textures, CommandBuffer commands)
    {
        final int background = textures.create(1, 1, new int[]
        {
            BACKGROUND
        });
        commands.add(background, 0, 0, 1, 1).scale((float) WIDTH, (float) HEIGHT);
        try
        {
            final ImageCache cache = createCache(textures);
            fillTiles(cache, textures, commands);
            fillHero(cache, textures, commands);
            fillScroll(commands);
            fillHud(cache, commands);
        }
        catch (final IOException exception)
        {
            throw new IllegalStateException(exception);
        }
    }

    /**
     * Fills the line scroll, run after the layer of the hero: the lines from the water line down shifted by whole
     * offsets of both signs.
     *
     * @param commands The commands.
     */
    private static void fillScroll(CommandBuffer commands)
    {
        final LineScroll scroll = new LineScroll(HEIGHT);
        for (final int[] shift : SHIFTS)
        {
            scroll.fill(shift[0], shift[1], shift[2]);
        }
        scroll.render(commands, LAYER_HERO);
    }

    /**
     * Fills the command of the heads-up display: the last lines of the frame, at a layer above the line scroll,
     * without raster.
     *
     * @param cache The image cache.
     * @param commands The commands.
     */
    private static void fillHud(ImageCache cache, CommandBuffer commands)
    {
        final Image image = cache.add(new ResourceKey("raster/hud"),
                                      "pixels",
                                      buffer(WIDTH, HUD_HEIGHT, hudPixels()));
        final Sprite hud = new Sprite(image);
        hud.setLayer(LAYER_HUD);
        hud.setPosition(WIDTH / 2.0, HEIGHT - HUD_HEIGHT / 2.0);
        hud.render(commands);
    }

    /**
     * Fills the commands of the tiles: the map drawn by chunks, with the palette of the tiles by bands of lines from
     * the top, then its last row from the water line.
     *
     * @param cache The image cache.
     * @param textures The texture store.
     * @param commands The commands.
     */
    private static void fillTiles(ImageCache cache, TextureStore textures, CommandBuffer commands)
    {
        final SheetGroup sheets = new SheetGroup(cache);
        sheets.add(TILES_SHEET, TILES_FILE, new SheetGrid(TILE, TILE));
        final TileMap map = new TileMap(sheets, TILES_SHEET, COLUMNS, ROWS);
        for (int ty = 0; ty < ROWS; ty++)
        {
            for (int tx = 0; tx < COLUMNS; tx++)
            {
                final int tile = tile(tx, ty);
                map.set(tx, ty, tile, tile == TileMap.EMPTY ? TileOrientation.NONE : orientation(tx, ty));
            }
        }
        map.setLayer(LAYER_TILES);
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, CHUNKS);
        final RasterPalette palette = palette(TILE_SOURCES, TILE_ROWS);
        final IndexMap indexMap = cache.bakeIndexMap(map.getTileset().getSheet().getImage(), palette);
        final LinePalette linePalette = new LinePalette(textures, palette, HEIGHT);
        final LineProgram program = new LineProgram(HEIGHT);
        program.bands(0, BAND, 1, BANDS);
        program.split(WATER, TILES_WATER);
        linePalette.resolve(program);
        map.setRaster(indexMap, linePalette);
        chunks.render(commands, 0, 0, WIDTH, HEIGHT);
    }

    /**
     * Fills the command of the hero: mirrored, over the water line, with the palette of his own split at that line.
     *
     * @param cache The image cache.
     * @param textures The texture store.
     * @param commands The commands.
     */
    private static void fillHero(ImageCache cache, TextureStore textures, CommandBuffer commands)
    {
        final Image image = cache.add(new ResourceKey("raster/hero"),
                                      "pixels",
                                      buffer(HERO_WIDTH, HERO_HEIGHT, heroPixels()));
        final RasterPalette palette = palette(HERO_SOURCES, HERO_ROW);
        final IndexMap indexMap = cache.bakeIndexMap(image, palette);
        final LinePalette linePalette = new LinePalette(textures, palette, HEIGHT);
        final LineProgram program = new LineProgram(HEIGHT);
        program.split(WATER, HERO_WATER);
        linePalette.resolve(program);
        final Sprite hero = new Sprite(image);
        hero.setLayer(LAYER_HERO);
        hero.setRaster(indexMap, linePalette);
        hero.setScale(-1.0, 1.0);
        hero.render(commands, HERO_X, HERO_Y);
    }

    /**
     * Returns the colors of a tile as a cell of an orientation shows them: the diagonal flip first, then the
     * horizontal one, then the vertical one (ADR-0229).
     *
     * @param tile The tile, {@code 0} or {@code 1}.
     * @param turn The orientation, one of {@link TileOrientation}.
     * @return The colors of the {@link #TILE} by {@link #TILE} pixels shown, row by row.
     */
    static int[] turned(int tile, int turn)
    {
        final int[] shown = new int[TILE * TILE];
        for (int v = 0; v < TILE; v++)
        {
            for (int u = 0; u < TILE; u++)
            {
                final int a = (turn & TileOrientation.FLIP_HORIZONTAL) != 0 ? TILE - 1 - u : u;
                final int b = (turn & TileOrientation.FLIP_VERTICAL) != 0 ? TILE - 1 - v : v;
                final boolean diagonal = (turn & TileOrientation.FLIP_DIAGONAL) != 0;
                shown[v * TILE + u] = TILE_COLORS[TILE_PIXELS[tile][(diagonal ? a : b) * TILE + (diagonal ? b : a)]];
            }
        }
        return shown;
    }

    /**
     * Returns a color after the replacement row of its line: its own color on the row {@code 0} and when it is not a
     * source color, the color of its source on the row otherwise.
     *
     * @param color The color.
     * @param sources The source colors.
     * @param rows The replacement rows.
     * @param row The row of the line, {@code 0} for none, {@code 1} for the first replacement row.
     * @return The color.
     */
    static int recolored(int color, int[] sources, int[][] rows, int row)
    {
        int result = color;
        for (int source = 0; source < sources.length && row > 0; source++)
        {
            if (sources[source] == color)
            {
                result = rows[row - 1][source];
            }
        }
        return result;
    }

    /**
     * Returns the row the tiles take on a frame line: the bands of the top, no row between them and the water line,
     * the last row from the water line down.
     *
     * @param line The frame line.
     * @return The row, {@code 0} for none.
     */
    static int tileRow(int line)
    {
        if (line >= WATER)
        {
            return TILES_WATER;
        }
        return line < BAND * BANDS ? 1 + line / BAND : 0;
    }

    /**
     * Computes the expected frame: the background where no tile, the tiles turned by their orientation and recolored
     * by the row of their line, the hero mirrored over them with his own row, the lines from the water line down
     * shifted, each pixel {@code x} showing the pixel {@code clamp(x - offset, 0, WIDTH - 1)} of the frame before the
     * stage, then the heads-up display unchanged.
     *
     * @param features The features of the frame: {@link #TILES_RASTER}, {@link #HERO_RASTER} and {@link #SCROLL}
     *            combined, the others being drawn as their own colors and no line shifted.
     * @return The colors of the frame pixels, opaque, by row.
     */
    static int[] expected(int features)
    {
        final int[] frame = new int[WIDTH * HEIGHT];
        Arrays.fill(frame, BACKGROUND);
        final int[][][] shown = new int[2][TileOrientation.COUNT][];
        for (int tile = 0; tile < shown.length; tile++)
        {
            for (int turn = 0; turn < TileOrientation.COUNT; turn++)
            {
                shown[tile][turn] = turned(tile, turn);
            }
        }
        for (int i = 0; i < frame.length; i++)
        {
            final int x = i % WIDTH;
            final int y = i / WIDTH;
            final int tile = tile(x / TILE, ROWS - 1 - y / TILE);
            if (tile != TileMap.EMPTY)
            {
                final int color = shown[tile][orientation(x / TILE, ROWS - 1 - y / TILE)][y % TILE * TILE + x % TILE];
                frame[i] = (features & TILES_RASTER) != 0 ? recolored(color, TILE_SOURCES, TILE_ROWS, tileRow(y))
                                                          : color;
            }
        }
        final int[] hero = heroPixels();
        for (int i = 0; i < hero.length; i++)
        {
            final int x = HERO_X - HERO_WIDTH / 2 + HERO_WIDTH - 1 - i % HERO_WIDTH;
            final int y = HERO_Y - HERO_HEIGHT / 2 + i / HERO_WIDTH;
            final int row = y >= WATER && (features & HERO_RASTER) != 0 ? HERO_WATER : 0;
            frame[y * WIDTH + x] = recolored(hero[i], HERO_SOURCES, new int[][]
            {
                HERO_ROW
            }, row);
        }
        if ((features & SCROLL) != 0)
        {
            final int[] before = frame.clone();
            for (final int[] shift : SHIFTS)
            {
                for (int y = shift[0]; y < shift[1]; y++)
                {
                    for (int x = 0; x < WIDTH; x++)
                    {
                        frame[y * WIDTH + x] = before[y * WIDTH + Math.max(0, Math.min(x - shift[2], WIDTH - 1))];
                    }
                }
            }
        }
        System.arraycopy(hudPixels(), 0, frame, (HEIGHT - HUD_HEIGHT) * WIDTH, WIDTH * HUD_HEIGHT);
        return frame;
    }

    /**
     * Counts the pixels where two frames differ.
     *
     * @param first The first frame.
     * @param second The second frame.
     * @return The number of pixels with another color.
     */
    static int differences(int[] first, int[] second)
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
     * Measures what the expected frame holds, so that it cannot pass without the effects: the pixels recolored by the
     * palette of the tiles, by the palette of the hero, shifted by the line scroll, and the pixels of the heads-up
     * display equal to a source color, which no effect changes.
     *
     * @return The four counts, in that order.
     */
    static int[] measure()
    {
        final int[] frame = expected(ALL);
        int display = 0;
        for (int i = (HEIGHT - HUD_HEIGHT) * WIDTH; i < frame.length; i++)
        {
            for (final int[] sources : new int[][]
            {
                TILE_SOURCES, HERO_SOURCES
            })
            {
                for (final int source : sources)
                {
                    display += frame[i] == source ? 1 : 0;
                }
            }
        }
        return new int[]
        {
            differences(frame, expected(ALL & ~TILES_RASTER)), differences(frame, expected(ALL & ~HERO_RASTER)),
            differences(frame, expected(ALL & ~SCROLL)), display
        };
    }

    /**
     * Counts the cells of the map by kind: the empty ones, the upright ones and each orientation but the upright one.
     *
     * @return The number of empty cells, then the number of non-empty cells of each of the eight orientations.
     */
    static int[] cells()
    {
        final int[] counts = new int[1 + TileOrientation.COUNT];
        for (int ty = 0; ty < ROWS; ty++)
        {
            for (int tx = 0; tx < COLUMNS; tx++)
            {
                counts[tile(tx, ty) == TileMap.EMPTY ? 0 : 1 + orientation(tx, ty)]++;
            }
        }
        return counts;
    }

    /**
     * Compares a frame with the expected colors.
     *
     * @param frame The colors of the frame pixels, by row.
     * @return The first mismatches, empty if every pixel is the expected one, exactly.
     */
    static List<String> compare(int[] frame)
    {
        final int[] wanted = expected(ALL);
        final List<String> mismatches = new ArrayList<>();
        for (int i = 0; i < frame.length && mismatches.size() < 10; i++)
        {
            if (frame[i] != wanted[i])
            {
                mismatches.add(i % WIDTH + "," + i / WIDTH + ": " + Integer.toHexString(frame[i]) + " not "
                               + Integer.toHexString(wanted[i]));
            }
        }
        return mismatches;
    }

    /**
     * Creates the test.
     */
    public AndroidRasterEffectsTest()
    {
        super();
    }

    /**
     * The expected frame holds what the scene is for: recolored pixels of both palettes, shifted lines and pixels of
     * the heads-up display equal to source colors; the map has empty cells, upright cells and every orientation,
     * and no two orientations of a tile look alike, so that a wrong turn cannot pass.
     */
    @Test
    public void testExpectedFrame()
    {
        final int[] measure = measure();
        for (final int count : measure)
        {
            assertTrue(Arrays.toString(measure), count > 0);
        }
        final int[] cells = cells();
        for (final int count : cells)
        {
            assertTrue(Arrays.toString(cells), count > 0);
        }
        for (int tile = 0; tile < 2; tile++)
        {
            for (int first = 0; first < TileOrientation.COUNT; first++)
            {
                for (int second = first + 1; second < TileOrientation.COUNT; second++)
                {
                    assertNotEquals(Arrays.toString(turned(tile, first)),
                                    Arrays.toString(turned(tile, second)));
                }
            }
        }
        assertEquals(WIDTH * HEIGHT, expected(ALL).length);
    }

    /**
     * Each pixel of the frame shows the color of the rules of the page of the raster effects: the tiles turned by
     * their orientation and recolored by the row of their line, the hero mirrored with his own row, the lines from the
     * water line down shifted, the heads-up display unchanged, all exactly (REQ-RASTER-004, REQ-RASTER-001,
     * REQ-RASTER-002).
     */
    @Test
    public void testRasterEffects()
    {
        final DisplayRequest request = new DisplayRequest(ScreenMode.FULL_WINDOW,
                                                          null,
                                                          null,
                                                          ScalingPolicy.FIT,
                                                          List.of());
        final SurfaceGame game = new SurfaceGame(WIDTH, HEIGHT, request, AndroidRasterEffectsTest::fill);
        try (ActivityScenario<GameActivity> scenario = ActivityScenario.launch(GameActivity.class))
        {
            scenario.onActivity(game::start);
            assertTrue(SurfaceGame.waitFor(() -> game.frames.get() >= SETTLE && game.surfaceWidth > 0));
            final int[] surface = game.capture();
            assertNotNull(surface);

            final PresentationGeometry geometry = game.geometry;
            final int[] frame = new int[WIDTH * HEIGHT];
            for (int i = 0; i < frame.length; i++)
            {
                final int x = geometry.x() + (int) ((i % WIDTH + 0.5) * geometry.scaleX());
                final int y = geometry.y() + (int) ((i / WIDTH + 0.5) * geometry.scaleY());
                frame[i] = surface[y * game.surfaceWidth + x];
            }
            assertEquals(List.of(), compare(frame));
        }
    }
}
