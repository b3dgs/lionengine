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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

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
 * Tests of the drawing of oriented cells: the tiles drawn by {@link TileMap#render(CommandBuffer, int, int, int, int)}
 * give the picture of Tiled's flips, the chunks of {@link TileMapChunks} give the picture of the tiles, and their
 * normals within one unit of the encoding, for the eight orientations; a change of the orientation alone bakes its
 * chunk again; nothing is allocated (REQ-MAP-012, REQ-MAP-005, REQ-SPRITE-017, ADR-0158, ADR-0223, ADR-0229,
 * ADR-0230).
 *
 * <p>
 * The pictures are drawn as the AWT backend draws (ADR-0223, decision 8): each pixel center of the view is taken back
 * through the transform of an entry to the nearest texel of its source, and the normals are decoded, turned by the
 * flips and the rotation of the entry, and encoded again.
 * </p>
 */
final class TileMapOrientationRenderTest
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
    /** Half of a pixel. */
    private static final double HALF = 0.5;
    /** Largest value of a color component. */
    private static final int COMPONENT = 255;
    /** Half of the encoding range of a normal component. */
    private static final double ENCODING = 127.5;
    /** Bytes tolerated for the allocation measurement itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /** The render backend, which keeps the pixels of the textures. */
    private RecordingBackend backend;
    /** The texture store of the backend. */
    private TextureStore textures;
    /** The image cache. */
    private ImageCache cache;
    /** The map: every cell filled. */
    private TileMap map;
    /** The command buffer of the frame. */
    private CommandBuffer commands;

    /**
     * Creates the test.
     */
    TileMapOrientationRenderTest()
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
     * Prepares a tileset whose pixels all differ, its normal map, a map and a command buffer.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(IMAGE_WIDTH, IMAGE_HEIGHT, pixels(1)).write());
        provider.put(NORMAL, PngWriter.rgba(IMAGE_WIDTH, IMAGE_HEIGHT, pixels(37)).write());
        backend = new RecordingBackend();
        textures = backend.getTextureStore();
        cache = new ImageCache(new Resources(provider), backend);
        final SheetGroup group = new SheetGroup(cache);
        group.add(TILES, IMAGE, new SheetGrid(TILE, TILE));
        map = new TileMap(group, TILES, WIDTH, HEIGHT);
        commands = new CommandBuffer(VIEW_WIDTH, VIEW_HEIGHT, 1);
    }

    /**
     * Fills every cell of the map with the same orientation.
     *
     * @param orientation The orientation.
     */
    private void fill(int orientation)
    {
        for (int ty = 0; ty < HEIGHT; ty++)
        {
            for (int tx = 0; tx < WIDTH; tx++)
            {
                map.set(tx, ty, tile(tx, ty), orientation);
            }
        }
    }

    /**
     * Returns the cosine of a rotation of a multiple of 90 degrees, exact.
     *
     * @param degrees The rotation.
     * @return The cosine, {@code -1}, {@code 0} or {@code 1}.
     */
    private static int cos(float degrees)
    {
        return (int) Math.round(Math.cos(Math.toRadians(degrees)));
    }

    /**
     * Returns the sine of a rotation of a multiple of 90 degrees, exact.
     *
     * @param degrees The rotation.
     * @return The sine, {@code -1}, {@code 0} or {@code 1}.
     */
    private static int sin(float degrees)
    {
        return (int) Math.round(Math.sin(Math.toRadians(degrees)));
    }

    /**
     * Draws the colors or the normals of the commands of the buffer into a picture of the view: each pixel center
     * taken back through the transform of an entry (rotations of a multiple of 90 degrees), the nearest texel of its
     * source read when its color is not transparent; a normal turned with the entry.
     *
     * @param normals {@code true} to draw the normals, {@code false} for the colors.
     * @return The picture, row-major from the top.
     */
    private int[] draw(boolean normals)
    {
        final int[] picture = new int[VIEW_WIDTH * VIEW_HEIGHT];
        final RenderCommand command = new RenderCommand();
        for (int rank = 0; rank < commands.size(); rank++)
        {
            commands.read(rank, command);
            for (int y = 0; y < VIEW_HEIGHT; y++)
            {
                for (int x = 0; x < VIEW_WIDTH; x++)
                {
                    drawPixel(command, normals, picture, x, y);
                }
            }
        }
        return picture;
    }

    /**
     * Draws one pixel of the view for an entry, if the entry covers it.
     *
     * @param command The entry.
     * @param normals {@code true} to draw the normals, {@code false} for the colors.
     * @param picture The picture.
     * @param x The horizontal pixel of the view.
     * @param y The vertical pixel of the view, from the top.
     */
    private void drawPixel(RenderCommand command, boolean normals, int[] picture, int x, int y)
    {
        final int cos = cos(command.getRotation());
        final int sin = sin(command.getRotation());
        final double dx = x + HALF - command.getX();
        final double dy = y + HALF - command.getY();
        // The inverse rotation, Y down, counter-clockwise on screen, then the inverse scale, about the pivot.
        final double u = (dx * cos - dy * sin) / command.getScaleX() + command.getPivotX();
        final double v = (dx * sin + dy * cos) / command.getScaleY() + command.getPivotY();
        final int texelX = (int) Math.floor(u);
        final int texelY = (int) Math.floor(v);
        if (texelX >= 0 && texelX < command.getSourceWidth() && texelY >= 0 && texelY < command.getSourceHeight())
        {
            final int stride = backend.getTextureWidth(command.getTexture());
            final int index = (command.getSourceY() + texelY) * stride + command.getSourceX() + texelX;
            final int color = backend.getPixels(command.getTexture())[index];
            if (color >>> 24 != 0)
            {
                if (normals)
                {
                    final int normal = backend.getPixels(command.getNormalMap())[index];
                    picture[y * VIEW_WIDTH + x] = turn(normal, command, cos, sin);
                }
                else
                {
                    picture[y * VIEW_WIDTH + x] = color;
                }
            }
        }
    }

    /**
     * Turns an encoded normal with an entry as a backend does (ADR-0223, decision 6): decoded and normalized, flipped
     * by the signs of the scale and rotated on screen, encoded again, rounding half up.
     *
     * @param normal The normal, {@code 0xAARRGGBB}, red to the right, green up, blue toward the viewer.
     * @param command The entry.
     * @param cos The cosine of its rotation.
     * @param sin The sine of its rotation.
     * @return The normal of the frame, opaque.
     */
    private static int turn(int normal, RenderCommand command, int cos, int sin)
    {
        double nx = decode(normal >> 16);
        double ny = decode(normal >> 8);
        double nz = decode(normal);
        final double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
        nx /= length;
        ny /= length;
        nz /= length;
        // To the screen, Y down: (nx, -ny), flipped by the scale, rotated counter-clockwise on screen, back to Y up.
        final double sx = Math.signum(command.getScaleX()) * nx;
        final double sy = -Math.signum(command.getScaleY()) * ny;
        final double rx = sx * cos + sy * sin;
        final double ry = -sx * sin + sy * cos;
        return 0xFF000000 | encode(rx) << 16 | encode(-ry) << 8 | encode(nz);
    }

    /**
     * Decodes a component of a normal.
     *
     * @param value The value, its low byte read.
     * @return The component, in {@code [-1, 1]}.
     */
    private static double decode(int value)
    {
        return 2.0 * (value & COMPONENT) / COMPONENT - 1.0;
    }

    /**
     * Encodes a component of a normal, rounding half up.
     *
     * @param component The component, in {@code [-1, 1]}.
     * @return The value, in {@code [0, 255]}.
     */
    private static int encode(double component)
    {
        return (int) Math.floor((component + 1.0) * ENCODING + HALF);
    }

    /**
     * Draws the view with the map, tile by tile.
     *
     * @param x The left edge of the view, in map pixels.
     * @param y The bottom edge of the view, in map pixels.
     * @param normals {@code true} to draw the normals, {@code false} for the colors.
     * @return The picture.
     */
    private int[] drawTiles(int x, int y, boolean normals)
    {
        commands.clear();
        map.render(commands, x, y, VIEW_WIDTH, VIEW_HEIGHT);
        return draw(normals);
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
        return draw(normals);
    }

    /**
     * Draws the view as Tiled defines the flips: each pixel of a tile moved by the diagonal flip (x and y swapped),
     * then the horizontal flip, then the vertical one, written forward from the source, independently of the map code.
     *
     * @param x The left edge of the view, in map pixels.
     * @param y The bottom edge of the view, in map pixels.
     * @return The picture.
     */
    private int[] drawTiled(int x, int y)
    {
        final int[] picture = new int[VIEW_WIDTH * VIEW_HEIGHT];
        final Image image = map.getTileset().getSheet().getImage();
        for (int ty = 0; ty < HEIGHT; ty++)
        {
            for (int tx = 0; tx < WIDTH; tx++)
            {
                final int orientation = map.getOrientation(tx, ty);
                final int left = tx * TILE - x;
                final int top = y + VIEW_HEIGHT - (ty + 1) * TILE;
                final int tile = map.get(tx, ty);
                for (int sv = 0; sv < TILE; sv++)
                {
                    for (int su = 0; su < TILE; su++)
                    {
                        final int[] moved = move(su, sv, orientation);
                        final int px = left + moved[0];
                        final int py = top + moved[1];
                        final int color = image.getPixel(map.getTileset().getSheet().getCellX(tile) + su,
                                                         map.getTileset().getSheet().getCellY(tile) + sv);
                        if (px >= 0 && px < VIEW_WIDTH && py >= 0 && py < VIEW_HEIGHT && color >>> 24 != 0)
                        {
                            picture[py * VIEW_WIDTH + px] = color;
                        }
                    }
                }
            }
        }
        return picture;
    }

    /**
     * Moves a pixel of a tile by Tiled's flips, forward.
     *
     * @param su The horizontal pixel of the source tile.
     * @param sv The vertical pixel of the source tile, from the top.
     * @param orientation The orientation.
     * @return The pixel of the drawn tile, {@code x} then {@code y}.
     */
    private static int[] move(int su, int sv, int orientation)
    {
        int a = su;
        int b = sv;
        if ((orientation & TileOrientation.FLIP_DIAGONAL) != 0)
        {
            a = sv;
            b = su;
        }
        if ((orientation & TileOrientation.FLIP_HORIZONTAL) != 0)
        {
            a = TILE - 1 - a;
        }
        if ((orientation & TileOrientation.FLIP_VERTICAL) != 0)
        {
            b = TILE - 1 - b;
        }
        return new int[]
        {
            a, b
        };
    }

    /**
     * The tiles of each orientation give the picture of Tiled's flips, and the chunks the picture of the tiles, the
     * view across the edges of the map.
     *
     * @param orientation The orientation of every cell.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        0, 1, 2, 3, 4, 5, 6, 7
    })
    void testSamePicture(int orientation)
    {
        fill(orientation);
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, CHUNKS);

        for (final int[] view : new int[][]
        {
            {
                0, 0
            },
            {
                5, 3
            },
            {
                -7, -5
            },
            {
                30, 20
            }
        })
        {
            final int[] tiled = drawTiled(view[0], view[1]);
            assertArrayEquals(tiled, drawTiles(view[0], view[1], false));
            assertArrayEquals(tiled, drawChunks(chunks, view[0], view[1], false));
        }
    }

    /**
     * Cells of mixed orientations give the same picture by the tiles and by the chunks, and Tiled's.
     *
     * @param x The left edge of the view, in map pixels.
     * @param y The bottom edge of the view, in map pixels.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, 0", "1, 1", "11, 7", "16, 12", "-3, 2"
    })
    void testMixedOrientations(int x, int y)
    {
        for (int ty = 0; ty < HEIGHT; ty++)
        {
            for (int tx = 0; tx < WIDTH; tx++)
            {
                map.set(tx, ty, tile(tx, ty), (tx * 3 + ty) % TileOrientation.COUNT);
            }
        }
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, CHUNKS);

        final int[] tiled = drawTiled(x, y);
        assertArrayEquals(tiled, drawTiles(x, y, false));
        assertArrayEquals(tiled, drawChunks(chunks, x, y, false));
    }

    /**
     * The normals drawn through the chunks are those drawn tile by tile, within one unit of the encoding per
     * component, for each orientation.
     *
     * @param orientation The orientation of every cell.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        0, 1, 2, 3, 4, 5, 6, 7
    })
    void testChunkNormals(int orientation)
    {
        fill(orientation);
        map.setNormalMap(cache.load(NORMAL));
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, CHUNKS);

        final int[] tiles = drawTiles(5, 3, true);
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
     * A normal is turned by the bits of the orientation, in their order, its alpha and blue kept: the horizontal flip
     * negates the red component, the vertical flip the green one, the diagonal flip swaps them and negates both.
     *
     * @param orientation The orientation.
     * @param expected The turned normal of {@code 0x80102030}.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, 0x80102030", "1, 0x80EF2030", "2, 0x8010DF30", "3, 0x80EFDF30", "4, 0x80DFEF30", "5, 0x8020EF30",
        "6, 0x80DF1030", "7, 0x80201030"
    })
    void testTurnNormal(int orientation, String expected)
    {
        assertEquals(Integer.parseUnsignedInt(expected.substring(2), 16),
                     TileMapChunks.turnNormal(0x80102030, orientation));
    }

    /**
     * A change of the orientation alone marks its chunk, baked again at the next frame that shows it.
     */
    @Test
    void testOrientationChangeBakesAgain()
    {
        fill(TileOrientation.NONE);
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, CHUNKS);
        final int[] before = drawChunks(chunks, 0, 0, false);

        map.set(1, 1, tile(1, 1), TileOrientation.ROTATE_90);
        final int[] after = drawChunks(chunks, 0, 0, false);

        assertFalse(Arrays.equals(before, after));
        assertArrayEquals(drawTiled(0, 0), after);
        assertNotEquals(TileOrientation.NONE, map.getOrientation(1, 1));
    }

    /**
     * Setting and reading orientations, rendering oriented cells tile by tile and drawing baked chunks of oriented
     * cells allocate nothing, measured in steady state by {@link AllocationMeasure}.
     */
    @Test
    void testAllocatesNothing()
    {
        fill(TileOrientation.ROTATE_270);
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK, CHUNKS);
        final long[] total = new long[1];
        frames(chunks);

        final long allocated = AllocationMeasure.steadyState(() -> total[0] = frames(chunks), ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(total[0] > 0L);
    }

    /**
     * Sets and reads orientations, then renders frames tile by tile and by baked chunks, scrolling over the map.
     *
     * @param chunks The chunks.
     * @return The sum of the orientations read and of the commands added.
     */
    private long frames(TileMapChunks chunks)
    {
        long total = 0L;
        for (int frame = 0; frame < 1000; frame++)
        {
            final int tx = frame % WIDTH;
            final int ty = HEIGHT - 1;
            map.set(tx, ty, tile(tx, ty), frame % TileOrientation.COUNT);
            total += map.getOrientation(tx, ty);
            map.set(tx, ty, tile(tx, ty), TileOrientation.ROTATE_270);
            commands.clear();
            map.render(commands, frame % 20, frame % 13, VIEW_WIDTH, VIEW_HEIGHT);
            total += commands.size();
            commands.clear();
            chunks.render(commands, frame % 20, 0, VIEW_WIDTH, VIEW_HEIGHT - TILE);
            total += commands.size();
        }
        return total;
    }
}
