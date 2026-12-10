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
package com.b3dgs.lionengine.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Contract suite of the zoomed viewports of a {@link RenderBackend} (ADR-0351, REQ-SPRITE-018).
 *
 * <p>
 * Published in the {@code render-api} test JAR: every backend that draws pixels binds it by extending this class and
 * creating a backend ready to present frames of {@link #WIDTH} by {@link #HEIGHT} pixels. The suite checks, through the
 * capture of the logical frame, that the entries under a zoomed {@link Viewport} are scaled from its top-left corner,
 * positions and sizes alike, the scale of an entry included; that a grid of tiles meets without gap or overlap at the
 * zooms {@code 0.75}, {@code 1.25}, {@code 1.5} and {@code 2}, each pixel taking the tile that covers its center; that
 * a texel covers the pixels whose centers it covers; that the entries added after
 * {@link CommandBuffer#resetViewport()} are drawn at their own size; that the clip stays the rectangle of the viewport;
 * and that the lights of a lighting are zoomed, position and radius alike. A binding over a fake graphics library,
 * which draws no pixel, returns {@code false} from {@link #isDrawn()}: the checks of the pixels are then skipped.
 * </p>
 *
 * @since 11.0.0
 */
public abstract class ZoomBackendContract
{
    /** Logical frame width of the suite. */
    protected static final int WIDTH = 320;
    /** Logical frame height of the suite. */
    protected static final int HEIGHT = 240;
    /** Mask of the color channels of a pixel. */
    private static final int RGB = 0xFFFFFF;
    /** Color of the frame under the zoomed entries, which a seam or a pixel outside the viewport shows. */
    private static final int MARK = 0xFF00FF00;
    /** First color of the tiles. */
    private static final int RED = 0xFFFF0000;
    /** Second color of the tiles. */
    private static final int BLUE = 0xFF0000FF;
    /** Colors of a texture of two by two texels, in row order. */
    private static final int[] TEXELS =
    {
        0xFF102030, 0xFF405060, 0xFF708090, 0xFFA0B0C0
    };
    /** Side of a tile, in texels. */
    private static final int TILE = 16;
    /** Left edge of the viewport of the tile grid, in logical-frame pixels. */
    private static final int GRID_X = 3;
    /** Top edge of the viewport of the tile grid, in logical-frame pixels. */
    private static final int GRID_Y = 5;
    /** Color of the frame under the lighting check. */
    private static final int DESTINATION = 0xFF406080;
    /** Largest difference per channel of a lit pixel on a GPU backend (ADR-0209, the tolerance of ADR-0196). */
    private static final int GPU_LIGHT_TOLERANCE = 2;

    /**
     * Creates a backend ready to present frames of {@link #WIDTH} by {@link #HEIGHT} pixels on a surface of the same
     * size, without output filter.
     *
     * @return The backend.
     */
    protected abstract RenderBackend createBackend();

    /**
     * Tells whether the backend draws on a GPU, whose lit pixels may differ by
     * {@value #GPU_LIGHT_TOLERANCE} per channel.
     *
     * @return {@code true} for a GPU backend.
     */
    protected abstract boolean isGpu();

    /**
     * Tells whether the frames the backend captures are the pixels its render commands drew.
     *
     * @return {@code true} by default, {@code false} for a binding over a fake graphics library.
     */
    protected boolean isDrawn()
    {
        return true;
    }

    /**
     * Presents the commands and captures the logical frame drawn, skipping the rest of the test when the binding does
     * not draw pixels.
     *
     * @param backend The backend.
     * @param commands The commands.
     * @return The frame, {@link #WIDTH} times {@link #HEIGHT} values.
     */
    private int[] presentAndRead(RenderBackend backend, CommandBuffer commands)
    {
        backend.present(commands);
        Assumptions.assumeTrue(isDrawn(), "The backend does not capture the pixels it draws");
        final int[] frame = new int[WIDTH * HEIGHT];
        backend.capture(FrameSource.LOGICAL, frame);
        return frame;
    }

    /**
     * Creates a texture of one pixel.
     *
     * @param store The texture store.
     * @param argb The pixel.
     * @return The texture handle.
     */
    private static int texture(TextureStore store, int argb)
    {
        return store.create(1, 1, new int[]
        {
            argb
        });
    }

    /**
     * Adds the color under the zoomed entries: the whole frame, unzoomed.
     *
     * @param store The texture store.
     * @param commands The commands.
     * @param argb The color.
     */
    private static void background(TextureStore store, CommandBuffer commands, int argb)
    {
        commands.add(texture(store, argb), 0, 0, 1, 1).scale(WIDTH, HEIGHT);
    }

    /**
     * Checks the color of a pixel.
     *
     * @param expected The expected color.
     * @param frame The frame.
     * @param x The column of the pixel.
     * @param y The row of the pixel.
     */
    private static void assertPixel(int expected, int[] frame, int x, int y)
    {
        final int actual = frame[y * WIDTH + x] & RGB;
        assertEquals(expected & RGB, actual, () -> x + "," + y + ": " + Integer.toHexString(actual));
    }

    /**
     * Returns the color of the tile grid at the center of a pixel: the tile whose zoomed square holds the center.
     *
     * @param x The column of the pixel.
     * @param y The row of the pixel.
     * @param zoom The zoom.
     * @return The color of the tile.
     */
    private static int tileAt(int x, int y, double zoom)
    {
        final int column = (int) Math.floor((x + 0.5 - GRID_X) / (TILE * zoom));
        final int row = (int) Math.floor((y + 0.5 - GRID_Y) / (TILE * zoom));
        return (column + row) % 2 == 0 ? RED : BLUE;
    }

    /**
     * A grid of tiles under a zoomed viewport covers the viewport without gap or overlap: each pixel takes the color of
     * the tile whose zoomed square holds its center, the background showing nowhere inside and everywhere outside
     * (ADR-0351, REQ-SPRITE-018).
     *
     * @param zoom The zoom of the viewport.
     */
    @ParameterizedTest
    @ValueSource(floats =
    {
        0.75F, 1.0F, 1.25F, 1.5F, 2.0F
    })
    void testTileGrid(float zoom)
    {
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final int[] sheet = new int[2 * TILE * TILE];
        for (int i = 0; i < sheet.length; i++)
        {
            sheet[i] = i % (2 * TILE) < TILE ? RED : BLUE;
        }
        final int tiles = store.create(2 * TILE, TILE, sheet);
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        background(store, commands, MARK);
        final int width = WIDTH - 2 * GRID_X;
        final int height = HEIGHT - 2 * GRID_Y;
        commands.setViewport(new Viewport(GRID_X, GRID_Y, width, height, zoom));
        final int columns = (int) Math.ceil(width / (TILE * zoom)) + 1;
        final int rows = (int) Math.ceil(height / (TILE * zoom)) + 1;
        for (int row = 0; row < rows; row++)
        {
            for (int column = 0; column < columns; column++)
            {
                commands.add(tiles, (column + row) % 2 * TILE, 0, TILE, TILE)
                        .position((float) column * TILE, (float) row * TILE);
            }
        }

        final int[] frame = presentAndRead(backend, commands);

        for (int y = 0; y < HEIGHT; y++)
        {
            for (int x = 0; x < WIDTH; x++)
            {
                final boolean inside = x >= GRID_X && x < GRID_X + width && y >= GRID_Y && y < GRID_Y + height;
                assertPixel(inside ? tileAt(x, y, zoom) : MARK, frame, x, y);
            }
        }
    }

    /**
     * A texel covers the pixels whose centers it covers: two by two pixels at the zoom {@code 2}, three by three for an
     * entry of scale {@code 1.5} under it; the position is zoomed from the corner of the viewport (ADR-0351).
     */
    @Test
    void testTexels()
    {
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final int texture = store.create(2, 2, TEXELS.clone());
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        background(store, commands, MARK);
        commands.setViewport(new Viewport(2, 4, 100, 100, 2.0F));
        commands.add(texture, 0, 0, 2, 2).position(5.0F, 7.0F);
        commands.add(texture, 0, 0, 2, 2).position(20.0F, 7.0F).scale(1.5F, 1.5F);

        final int[] frame = presentAndRead(backend, commands);

        assertPixel(MARK, frame, 11, 18);
        assertPixel(TEXELS[0], frame, 12, 18);
        assertPixel(TEXELS[0], frame, 13, 19);
        assertPixel(TEXELS[1], frame, 14, 18);
        assertPixel(TEXELS[1], frame, 15, 19);
        assertPixel(TEXELS[2], frame, 12, 20);
        assertPixel(TEXELS[3], frame, 15, 21);
        assertPixel(MARK, frame, 16, 18);
        assertPixel(MARK, frame, 12, 22);
        assertPixel(TEXELS[0], frame, 42, 18);
        assertPixel(TEXELS[0], frame, 44, 20);
        assertPixel(TEXELS[1], frame, 45, 18);
        assertPixel(TEXELS[3], frame, 47, 23);
        assertPixel(MARK, frame, 48, 18);
        assertPixel(MARK, frame, 42, 24);
    }

    /**
     * The entries added after a reset of the viewport, a heads-up display, are drawn at their own size over the zoomed
     * world (ADR-0351).
     */
    @Test
    void testUnzoomedAfterReset()
    {
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        background(store, commands, MARK);
        commands.setViewport(new Viewport(0, 0, WIDTH, HEIGHT, 2.0F));
        commands.add(texture(store, RED), 0, 0, 1, 1).position(10.0F, 10.0F).scale(8.0F, 8.0F);
        commands.resetViewport();
        commands.add(texture(store, BLUE), 0, 0, 1, 1).position(100.0F, 10.0F).scale(8.0F, 8.0F);

        final int[] frame = presentAndRead(backend, commands);

        assertPixel(MARK, frame, 19, 20);
        assertPixel(RED, frame, 20, 20);
        assertPixel(RED, frame, 35, 35);
        assertPixel(MARK, frame, 36, 20);
        assertPixel(MARK, frame, 20, 36);
        assertPixel(MARK, frame, 99, 10);
        assertPixel(BLUE, frame, 100, 10);
        assertPixel(BLUE, frame, 107, 17);
        assertPixel(MARK, frame, 108, 10);
        assertPixel(MARK, frame, 100, 18);
    }

    /**
     * A zoom does not change the clip: an entry zoomed beyond the viewport is cut at its rectangle (ADR-0351).
     */
    @Test
    void testClip()
    {
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        background(store, commands, MARK);
        commands.setViewport(new Viewport(16, 16, 64, 48, 2.0F));
        commands.add(texture(store, RED), 0, 0, 1, 1).scale(64.0F, 64.0F);

        final int[] frame = presentAndRead(backend, commands);

        assertPixel(RED, frame, 16, 16);
        assertPixel(RED, frame, 79, 63);
        assertPixel(MARK, frame, 80, 40);
        assertPixel(MARK, frame, 40, 64);
        assertPixel(MARK, frame, 15, 40);
        assertPixel(MARK, frame, 40, 15);
    }

    /**
     * The lights of a lighting under a zoomed viewport are zoomed: a light of radius {@code 8} at the zoom {@code 2}
     * lights the pixels up to {@code 16} pixels from its zoomed center, with the falloff of an unzoomed light of radius
     * {@code 16} (ADR-0209, ADR-0351).
     */
    @Test
    void testLights()
    {
        final RenderBackend backend = createBackend();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        background(backend.getTextureStore(), commands, DESTINATION);
        commands.setViewport(new Viewport(0, 0, WIDTH, HEIGHT, 2.0F));
        commands.lighting(0, 0x000000);
        commands.light(20.25F, 20.25F, 8.0F, 0xFFFFFF, 1.0F);
        commands.resetViewport();

        final int[] frame = presentAndRead(backend, commands);

        final int[][] pixels =
        {
            {
                40, 40
            },
            {
                48, 40
            },
            {
                52, 40
            },
            {
                40, 54
            },
            {
                57, 40
            },
            {
                10, 10
            }
        };
        for (final int[] pixel : pixels)
        {
            assertLit(lit(pixel[0], pixel[1]), frame, pixel[0], pixel[1]);
        }
        assertNotEquals(0, lit(52, 40) & RGB);
        assertEquals(0, lit(57, 40));
    }

    /**
     * Returns the color of a pixel of {@link #DESTINATION} lit by a white light of radius {@code 16} at
     * {@code (40.5, 40.5)}, without ambient, by the formula of the lighting (ADR-0209).
     *
     * @param x The column of the pixel.
     * @param y The row of the pixel.
     * @return The color, {@code 0xRRGGBB}.
     */
    private static int lit(int x, int y)
    {
        final double t = Math.hypot(x + 0.5 - 40.5, y + 0.5 - 40.5) / 16.0;
        int light = 0;
        if (t < 1.0)
        {
            light = (int) Math.floor(255.0 * (1.0 - t) * (1.0 - t) + 0.5);
        }
        int color = 0;
        for (int shift = 0; shift < 24; shift += 8)
        {
            final int channel = DESTINATION >> shift & 0xFF;
            color |= (channel * Math.min(light, 255) + 127) / 255 << shift;
        }
        return color;
    }

    /**
     * Checks a lit pixel: exactly on a CPU backend, within {@value #GPU_LIGHT_TOLERANCE} per channel on a GPU backend.
     *
     * @param expected The expected color, {@code 0xRRGGBB}.
     * @param frame The frame.
     * @param x The column of the pixel.
     * @param y The row of the pixel.
     */
    private void assertLit(int expected, int[] frame, int x, int y)
    {
        final int actual = frame[y * WIDTH + x] & RGB;
        int largest = 0;
        for (int shift = 0; shift < 24; shift += 8)
        {
            largest = Math.max(largest, Math.abs((expected >> shift & 0xFF) - (actual >> shift & 0xFF)));
        }
        final int tolerance = isGpu() ? GPU_LIGHT_TOLERANCE : 0;
        assertTrue(largest <= tolerance,
                   () -> x + "," + y + ": " + Integer.toHexString(actual) + " not " + Integer.toHexString(expected));
    }
}
