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
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Contract suite of the rotated views of a {@link RenderBackend} (ADR-0557, REQ-SPRITE-019).
 *
 * <p>
 * Published in the {@code render-api} test JAR: every backend that draws pixels binds it by extending this class and
 * creating a backend ready to present frames of {@link #WIDTH} by {@link #HEIGHT} pixels. The suite checks, through the
 * capture of the logical frame, that the entries under a rotated view ({@link CommandBuffer#setViewport(Viewport,
 * double)}) turn about the center of the viewport by the opposite angle, positions and shapes alike, after the zoom;
 * that a grid of tiles covers the viewport without a gap, each pixel taking the tile that covers its center; that an
 * entry turned as its view is drawn upright; that the clip stays the rectangle of the viewport; that the entries added
 * after {@link CommandBuffer#resetViewport()} are not turned; that the lights of a lighting turn too, and that the
 * normals turn with their entry. A binding over a fake graphics library, which draws no pixel, returns {@code false}
 * from {@link #isDrawn()}: the checks of the pixels are then skipped.
 * </p>
 *
 * @since 11.0.0
 */
public abstract class RotationBackendContract
{
    /** Logical frame width of the suite. */
    protected static final int WIDTH = 320;
    /** Logical frame height of the suite. */
    protected static final int HEIGHT = 240;
    /** Mask of the color channels of a pixel. */
    private static final int RGB = 0xFFFFFF;
    /** Color of the frame under the rotated entries, which a seam or a pixel outside the viewport shows. */
    private static final int MARK = 0xFF00FF00;
    /** First color of the tiles. */
    private static final int RED = 0xFFFF0000;
    /** Second color of the tiles. */
    private static final int BLUE = 0xFF0000FF;
    /** Color of the third entry of the checks. */
    private static final int WHITE = 0xFFFFFFFF;
    /** Side of a tile, in texels. */
    private static final int TILE = 16;
    /** Tiles drawn on each side of the center of the viewport, enough for its corners at the lowest zoom. */
    private static final int REACH = 20;
    /** Left edge of the viewport of the tile grid, in logical-frame pixels. */
    private static final int GRID_X = 3;
    /** Top edge of the viewport of the tile grid, in logical-frame pixels. */
    private static final int GRID_Y = 5;
    /** Distance in tiles from an edge under which the center of a pixel may take either tile. */
    private static final double EDGE = 1.0E-3;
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
     * Adds the color under the rotated entries: the whole frame, not rotated.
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
     * Tells whether a coordinate counted in tiles is close to the edge between two tiles.
     *
     * @param tiles The coordinate.
     * @return {@code true} if it is.
     */
    private static boolean isEdge(double tiles)
    {
        return Math.abs(tiles - Math.rint(tiles)) < EDGE;
    }

    /**
     * A grid of tiles under a rotated and zoomed view covers the viewport without a gap: each pixel takes the color of
     * the tile whose turned square holds its center, the background showing nowhere inside and everywhere outside
     * (ADR-0557, REQ-SPRITE-019).
     *
     * @param rotation The rotation of the view, in degrees.
     * @param zoom The zoom of the viewport.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, 1", "17, 1", "30, 1.25", "45, 1", "90, 1", "133.7, 2", "180, 0.75", "270, 1.5", "-61.3, 0.8", "720, 1"
    })
    void testTileGrid(double rotation, float zoom)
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
        commands.setViewport(new Viewport(GRID_X, GRID_Y, width, height, zoom), rotation);
        final int middleX = (int) (width / (2.0F * zoom * TILE));
        final int middleY = (int) (height / (2.0F * zoom * TILE));
        for (int row = middleY - REACH; row <= middleY + REACH; row++)
        {
            for (int column = middleX - REACH; column <= middleX + REACH; column++)
            {
                commands.add(tiles, Math.floorMod(column + row, 2) * TILE, 0, TILE, TILE)
                        .position((float) column * TILE, (float) row * TILE);
            }
        }

        final int[] frame = presentAndRead(backend, commands);

        final double cos = Math.cos(Math.toRadians(rotation));
        final double sin = Math.sin(Math.toRadians(rotation));
        for (int y = 0; y < HEIGHT; y++)
        {
            for (int x = 0; x < WIDTH; x++)
            {
                final boolean inside = x >= GRID_X && x < GRID_X + width && y >= GRID_Y && y < GRID_Y + height;
                if (inside)
                {
                    // From the frame back to the plane of the entries: turned counter-clockwise on screen, Y down.
                    final double dx = x + 0.5 - WIDTH / 2.0;
                    final double dy = y + 0.5 - HEIGHT / 2.0;
                    final double column = (cos * dx + sin * dy + width / 2.0) / (TILE * (double) zoom);
                    final double row = (cos * dy - sin * dx + height / 2.0) / (TILE * (double) zoom);
                    assertTile(column, row, frame, x, y);
                }
                else
                {
                    assertPixel(MARK, frame, x, y);
                }
            }
        }
    }

    /**
     * Checks the tile a pixel shows.
     *
     * @param column The column of its center, in tiles.
     * @param row The row of its center, in tiles.
     * @param frame The frame.
     * @param x The column of the pixel.
     * @param y The row of the pixel.
     */
    private static void assertTile(double column, double row, int[] frame, int x, int y)
    {
        if (isEdge(column) || isEdge(row))
        {
            final int actual = frame[y * WIDTH + x] & RGB;
            assertTrue(actual == (RED & RGB) || actual == (BLUE & RGB),
                       () -> "Seam at " + x + "," + y + ": " + Integer.toHexString(actual));
        }
        else
        {
            final int tile = (int) Math.floor(column) + (int) Math.floor(row);
            assertPixel(Math.floorMod(tile, 2) == 0 ? RED : BLUE, frame, x, y);
        }
    }

    /**
     * A view turned a quarter counter-clockwise shows what is at its right at the bottom, turned a quarter clockwise; the
     * entry turned as the view is drawn upright, and the entry added after the reset keeps its place (ADR-0557).
     */
    @Test
    void testQuarter()
    {
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        background(store, commands, MARK);
        final int pair = store.create(2, 1, new int[]
        {
            RED, BLUE
        });
        commands.setViewport(new Viewport(100, 100, 100, 100), 90.0);
        commands.add(pair, 0, 0, 2, 1).position(80.0F, 50.0F).scale(4.0F, 8.0F);
        commands.add(pair, 0, 0, 2, 1).position(50.0F, 50.0F).scale(4.0F, 8.0F).rotation(90.0F);
        commands.resetViewport();
        commands.add(texture(store, WHITE), 0, 0, 1, 1).position(80.0F, 50.0F).scale(4.0F, 4.0F);

        final int[] frame = presentAndRead(backend, commands);

        // The entry at 30 pixels on the right of the center is 30 pixels under it, its columns going down.
        assertPixel(RED, frame, 149, 180);
        assertPixel(RED, frame, 142, 183);
        assertPixel(BLUE, frame, 149, 184);
        assertPixel(BLUE, frame, 142, 187);
        assertPixel(MARK, frame, 150, 183);
        assertPixel(MARK, frame, 141, 183);
        assertPixel(MARK, frame, 146, 179);
        assertPixel(MARK, frame, 146, 188);
        assertPixel(RED, frame, 150, 150);
        assertPixel(BLUE, frame, 157, 157);
        assertPixel(MARK, frame, 149, 150);
        assertPixel(MARK, frame, 158, 150);
        assertPixel(MARK, frame, 150, 158);
        assertPixel(WHITE, frame, 80, 50);
        assertPixel(WHITE, frame, 83, 53);
        assertPixel(MARK, frame, 84, 50);
    }

    /**
     * A light turns about the center of the viewport with the view, with its radius (ADR-0209, ADR-0557).
     */
    @Test
    void testLights()
    {
        final RenderBackend backend = createBackend();
        final int[] turned = presentLight(backend, 90.0, 80.5F, 50.5F);
        final int[] placed = presentLight(backend, 0.0, 49.5F, 80.5F);

        assertLit(placed, turned);
        assertNotEquals(0, turned[180 * WIDTH + 149] & RGB, "The light is not where the view turns it");
        assertEquals(0, turned[150 * WIDTH + 180] & RGB, "The light is still where it was");
    }

    /**
     * The normals of an entry turn with it: a map whose normals point right, seen by a view turned a quarter
     * counter-clockwise, is lit as one whose entry is turned a quarter clockwise (ADR-0209, ADR-0557).
     */
    @Test
    void testNormals()
    {
        final RenderBackend backend = createBackend();
        final int[] turned = presentNormals(backend, 90.0, 0.0F);
        final int[] entry = presentNormals(backend, 0.0, -90.0F);

        assertLit(entry, turned);
        assertNotEquals(turned[130 * WIDTH + 150] & RGB, turned[170 * WIDTH + 150] & RGB, "Normals without effect");
    }

    /**
     * Draws a light over a white frame.
     *
     * @param backend The backend.
     * @param rotation The rotation of the view, in degrees.
     * @param x The horizontal position of the light in the viewport.
     * @param y The vertical position of the light in the viewport.
     * @return The frame.
     */
    private int[] presentLight(RenderBackend backend, double rotation, float x, float y)
    {
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        background(backend.getTextureStore(), commands, WHITE);
        commands.setViewport(new Viewport(100, 100, 100, 100), rotation);
        commands.lighting(0, 0x000000);
        commands.light(x, y, 12.0F, 0xFFFFFF, 1.0F);
        return presentAndRead(backend, commands);
    }

    /**
     * Draws a square with a normal map pointing right, centered in the viewport, lit from the center.
     *
     * @param backend The backend.
     * @param rotation The rotation of the view, in degrees.
     * @param entry The rotation of the square, in degrees.
     * @return The frame.
     */
    private int[] presentNormals(RenderBackend backend, double rotation, float entry)
    {
        final TextureStore store = backend.getTextureStore();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        commands.setViewport(new Viewport(100, 100, 100, 100), rotation);
        commands.add(texture(store, WHITE), 0, 0, 1, 1)
                .position(50.0F, 50.0F)
                .pivot(0.5F, 0.5F)
                .scale(80.0F, 80.0F)
                .rotation(entry)
                .normalMap(texture(store, 0xFFFF8080));
        commands.lighting(0, 0x000000);
        commands.light(50.0F, 50.0F, 60.0F, 0xFFFFFF, 1.0F);
        return presentAndRead(backend, commands);
    }

    /**
     * Checks that two lit frames are the same: exactly on a CPU backend, within {@value #GPU_LIGHT_TOLERANCE} per
     * channel on a GPU backend.
     *
     * @param expected The expected frame.
     * @param actual The frame.
     */
    private void assertLit(int[] expected, int[] actual)
    {
        final int tolerance = isGpu() ? GPU_LIGHT_TOLERANCE : 1;
        for (int i = 0; i < expected.length; i++)
        {
            for (int shift = 0; shift < 24; shift += 8)
            {
                final int pixel = i;
                final int difference = Math.abs((expected[i] >> shift & 0xFF) - (actual[i] >> shift & 0xFF));
                assertTrue(difference <= tolerance,
                           () -> pixel % WIDTH + "," + pixel / WIDTH + ": " + Integer.toHexString(actual[pixel])
                                 + " not " + Integer.toHexString(expected[pixel]));
            }
        }
    }
}
