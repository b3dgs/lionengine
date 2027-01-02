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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

/**
 * Contract suite of the sampling of the textures of a {@link RenderBackend} that has smooth ones: what a smooth texture
 * mixes, what it never mixes, and where it reads the nearest texel as a sharp one (ADR-0643, REQ-SPRITE-025).
 *
 * <p>
 * Published in the {@code render-api} test JAR: a backend binds it by extending this class and creating a backend ready
 * to present frames of {@link #WIDTH} by {@link #HEIGHT} pixels. The pixels are read through the capture of the logical
 * frame, within {@value #TOLERANCE} per channel where colors are mixed, since a graphics card mixes them with weights of
 * its own precision. A binding over a fake graphics library, which draws no pixel, returns {@code false} from
 * {@link #isDrawn()}: the checks of the pixels are then skipped.
 * </p>
 *
 * @since 11.0.0
 */
public abstract class SamplingBackendContract
{
    /** Logical frame width of the suite. */
    protected static final int WIDTH = 320;
    /** Logical frame height of the suite. */
    protected static final int HEIGHT = 240;
    /** Width of the pictures drawn, in pixels of the frame. */
    private static final int SIDE = 64;
    /** Largest difference per channel of a mixed color. */
    private static final int TOLERANCE = 3;
    /** Color of the frame under the entries. */
    private static final int MARK = 0xFF204060;
    /** Opaque red. */
    private static final int RED = 0xFFFF0000;
    /** Opaque green. */
    private static final int GREEN = 0xFF00FF00;
    /** Opaque blue. */
    private static final int BLUE = 0xFF0000FF;
    /** Opaque white. */
    private static final int WHITE = 0xFFFFFFFF;
    /** Opaque black. */
    private static final int BLACK = 0xFF000000;
    /** Mean of {@link #BLACK} and {@link #WHITE}. */
    private static final int GREY = 0xFF808080;
    /** Mask of the color without its alpha. */
    private static final int RGB = 0xFFFFFF;

    /**
     * Mixes two colors channel by channel.
     *
     * @param first The first color.
     * @param second The second color.
     * @param part The part of the second one, limited to {@code [0.0, 1.0]}.
     * @return The color.
     */
    private static int mix(int first, int second, double part)
    {
        final double weight = Math.clamp(part, 0.0, 1.0);
        int result = 0;
        for (int shift = 0; shift < 32; shift += 8)
        {
            final double from = first >> shift & 0xFF;
            final double to = second >> shift & 0xFF;
            result |= (int) (from + (to - from) * weight + 0.5) << shift;
        }
        return result;
    }

    /**
     * Creates a buffer that starts with the color {@link #MARK} on the whole frame.
     *
     * @param store The textures of the backend.
     * @return The buffer.
     */
    private static CommandBuffer commands(TextureStore store)
    {
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 8);
        commands.add(store.create(1, 1, row(MARK)), 0, 0, 1, 1).scale(WIDTH, HEIGHT);
        return commands;
    }

    /**
     * Returns the pixels of a texture of one row.
     *
     * @param argb The colors.
     * @return The same.
     */
    private static int[] row(int... argb)
    {
        return argb;
    }

    /**
     * Returns the pixels of a square texture of vertical stripes of one pixel, black and white.
     *
     * @param side The width and the height.
     * @return The pixels.
     */
    private static int[] stripes(int side)
    {
        final int[] pixels = new int[side * side];
        for (int i = 0; i < pixels.length; i++)
        {
            pixels[i] = i % side % 2 == 0 ? BLACK : WHITE;
        }
        return pixels;
    }

    /**
     * Checks the color of a pixel within the tolerance.
     *
     * @param expected The expected color.
     * @param frame The frame.
     * @param x The column of the pixel.
     * @param y The row of the pixel.
     */
    private static void assertPixel(int expected, int[] frame, int x, int y)
    {
        final int actual = frame[y * WIDTH + x];
        for (int shift = 0; shift < 24; shift += 8)
        {
            final int difference = (expected >> shift & 0xFF) - (actual >> shift & 0xFF);
            assertTrue(Math.abs(difference) <= TOLERANCE,
                       () -> x + "," + y + ": " + Integer.toHexString(actual) + " for " + Integer.toHexString(expected));
        }
    }

    /**
     * Checks a row where two texels enlarged 32 times are mixed: each one pure up to its center.
     *
     * @param frame The frame.
     * @param y The row.
     */
    private static void assertMixed(int[] frame, int y)
    {
        for (int x = 0; x < SIDE; x++)
        {
            assertPixel(mix(RED, BLUE, (x + 0.5) / 32.0 - 0.5), frame, x, y);
        }
    }

    /**
     * Checks a row where two texels enlarged 32 times keep their edge.
     *
     * @param frame The frame.
     * @param y The row.
     * @param right The color of the second texel.
     */
    private static void assertSharp(int[] frame, int y, int right)
    {
        for (int x = 0; x < SIDE; x++)
        {
            final int color = x < 32 ? RED : right;
            assertEquals(Integer.toHexString(color & RGB), Integer.toHexString(frame[y * WIDTH + x] & RGB), "Pixel " + x);
        }
    }

    /**
     * Creates a backend ready to present frames of {@link #WIDTH} by {@link #HEIGHT} pixels on a surface of the same size,
     * without output filter.
     *
     * @return The backend.
     */
    protected abstract RenderBackend createBackend();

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
     * @return The frame.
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
     * A texture is sharp unless it asks to be smooth; a smooth one mixes its texels when enlarged, each way.
     */
    @Test
    void testEnlarged()
    {
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final int usual = store.create(2, 1, row(RED, BLUE));
        final int sharp = store.create(2, 1, row(RED, BLUE), TextureSampling.SHARP);
        final int smooth = store.create(2, 1, row(RED, BLUE), TextureSampling.SMOOTH);
        final int column = store.create(1, 2, row(RED, BLUE), TextureSampling.SMOOTH);
        final CommandBuffer commands = commands(store);
        commands.add(usual, 0, 0, 2, 1).scale(32.0F, 8.0F);
        commands.add(sharp, 0, 0, 2, 1).position(0.0F, 8.0F).scale(32.0F, 8.0F);
        commands.add(smooth, 0, 0, 2, 1).position(0.0F, 16.0F).scale(32.0F, 8.0F);
        commands.add(column, 0, 0, 1, 2).position(8.0F, 32.0F).scale(8.0F, 16.0F);

        final int[] frame = presentAndRead(backend, commands);

        assertSharp(frame, 0, BLUE);
        assertSharp(frame, 12, BLUE);
        assertMixed(frame, 16);
        assertMixed(frame, 23);
        assertPixel(MARK, frame, 20, 24);
        for (int y = 32; y < SIDE; y++)
        {
            assertPixel(mix(RED, BLUE, (y - 31.5) / 16.0 - 0.5), frame, 12, y);
        }
    }

    /**
     * A smooth texture drawn at its size on whole pixels shows its own texels, and flipped ones at their place.
     */
    @Test
    void testOwnSize()
    {
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final int[] pixels = new int[8 * 8];
        for (int i = 0; i < pixels.length; i++)
        {
            pixels[i] = BLACK | i * 0x030201;
        }
        final int texture = store.create(8, 8, pixels, TextureSampling.SMOOTH);
        final CommandBuffer commands = commands(store);
        commands.add(texture, 0, 0, 8, 8).position(4.0F, 5.0F);
        commands.add(texture, 0, 0, 8, 8).position(28.0F, 5.0F).scale(-1.0F, 1.0F);

        final int[] frame = presentAndRead(backend, commands);

        for (int i = 0; i < pixels.length; i++)
        {
            assertPixel(pixels[i], frame, 4 + i % 8, 5 + i / 8);
            assertPixel(pixels[i], frame, 27 - i % 8, 5 + i / 8);
        }
        assertPixel(MARK, frame, 3, 5);
        assertPixel(MARK, frame, 12, 5);
    }

    /**
     * The color of a transparent texel is never mixed: no dark line surrounds a picture, whatever its tint, its opacity
     * and its blend mode.
     */
    @Test
    void testTransparent()
    {
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final int texture = store.create(2, 1, row(WHITE, 0x00000000), TextureSampling.SMOOTH);
        final CommandBuffer commands = commands(store);
        commands.add(texture, 0, 0, 2, 1).scale(32.0F, 8.0F);
        commands.add(texture, 0, 0, 2, 1).position(0.0F, 8.0F).scale(32.0F, 8.0F).alpha(0.5F).tint(RED);
        commands.add(texture, 0, 0, 2, 1).position(0.0F, 16.0F).scale(32.0F, 8.0F).blend(BlendMode.ADDITIVE);

        final int[] frame = presentAndRead(backend, commands);

        for (int x = 0; x < SIDE; x++)
        {
            final double part = Math.clamp((x + 0.5) / 32.0 - 0.5, 0.0, 1.0);
            assertPixel(mix(WHITE, MARK, part), frame, x, 4);
            assertPixel(mix(mix(RED, MARK, 0.5), MARK, part), frame, x, 12);
            final int added = mix(WHITE, BLACK, part);
            assertPixel(Math.min(0xFF, (added & 0xFF) + 0x20) << 16
                        | Math.min(0xFF, (added & 0xFF) + 0x40) << 8
                        | Math.min(0xFF, (added & 0xFF) + 0x60),
                        frame,
                        x,
                        20);
        }
    }

    /**
     * An entry never mixes the texels around its source rectangle, which are those of other pictures in a page.
     */
    @Test
    void testRectangle()
    {
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final int page = store.create(4, 1, row(GREEN, RED, BLUE, WHITE), TextureSampling.SMOOTH);
        final CommandBuffer commands = commands(store);
        commands.add(page, 1, 0, 2, 1).scale(32.0F, 8.0F);
        commands.add(page, 1, 0, 1, 1).position(0.0F, 8.0F).scale(SIDE, 8.0F);

        final int[] frame = presentAndRead(backend, commands);

        assertMixed(frame, 4);
        for (int x = 0; x < SIDE; x++)
        {
            assertPixel(RED, frame, x, 12);
        }
    }

    /**
     * A smooth texture drawn much smaller shows the mean of its texels, where a sharp one shows some of them; a size
     * that is not a power of two is mixed at least.
     */
    @Test
    void testReduced()
    {
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final int sharp = store.create(SIDE, SIDE, stripes(SIDE));
        final int smooth = store.create(SIDE, SIDE, stripes(SIDE), TextureSampling.SMOOTH);
        final int odd = store.create(60, 60, stripes(60), TextureSampling.SMOOTH);
        final CommandBuffer commands = commands(store);
        commands.add(sharp, 0, 0, SIDE, SIDE).scale(0.25F, 0.25F);
        commands.add(smooth, 0, 0, SIDE, SIDE).position(16.0F, 0.0F).scale(0.25F, 0.25F);
        commands.add(smooth, 0, 0, SIDE, SIDE).position(0.0F, 16.0F).scale(0.375F, 0.375F);
        commands.add(odd, 0, 0, 60, 60).position(32.0F, 32.0F).scale(0.5F, 0.5F);

        final int[] frame = presentAndRead(backend, commands);

        for (int x = 0; x < 16; x++)
        {
            final int color = frame[8 * WIDTH + x] & RGB;
            assertTrue(color == 0 || color == RGB, Integer.toHexString(color));
            assertPixel(GREY, frame, 16 + x, 8);
        }
        for (int x = 0; x < 24; x++)
        {
            final int color = frame[30 * WIDTH + x] & 0xFF;
            assertTrue(Math.abs(color - 0x80) < 0x40, Integer.toHexString(color));
        }
        for (int x = 32; x < 62; x++)
        {
            assertPixel(GREY, frame, x, 48);
        }
    }

    /**
     * The texture of a viewport that zooms out is reduced as the one of a scaled entry.
     */
    @Test
    void testViewport()
    {
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final int smooth = store.create(SIDE, SIDE, stripes(SIDE), TextureSampling.SMOOTH);
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        commands.setViewport(new Viewport(0, 0, SIDE, SIDE, 0.25F));
        commands.add(smooth, 0, 0, SIDE, SIDE);
        commands.resetViewport();

        final int[] frame = presentAndRead(backend, commands);

        int greys = 0;
        for (final int color : frame)
        {
            if (Math.abs((color & 0xFF) - 0x80) <= TOLERANCE)
            {
                greys++;
            }
        }
        assertEquals(256, greys);
    }

    /**
     * A texture that commands are drawn into can be smooth: it mixes, and its reduced copies follow each drawing.
     */
    @Test
    void testTarget()
    {
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final int pair = store.create(2, 1, row(RED, BLUE));
        final int target = store.createTarget(2, 1, TextureSampling.SMOOTH);
        final CommandBuffer drawing = new CommandBuffer(2, 1, 1);
        drawing.add(pair, 0, 0, 2, 1);
        backend.draw(target, drawing);
        final int large = store.createTarget(SIDE, SIDE, TextureSampling.SMOOTH);
        final CommandBuffer picture = new CommandBuffer(SIDE, SIDE, 1);
        picture.add(pair, 0, 0, 1, 1).scale(SIDE, SIDE);
        backend.draw(large, picture);
        final CommandBuffer commands = commands(store);
        commands.add(target, 0, 0, 2, 1).scale(32.0F, 8.0F);
        commands.add(large, 0, 0, SIDE, SIDE).position(0.0F, 16.0F).scale(0.25F, 0.25F);

        final int[] frame = presentAndRead(backend, commands);

        assertMixed(frame, 4);
        assertPixel(RED, frame, 8, 24);

        picture.clear();
        picture.add(store.create(SIDE, SIDE, stripes(SIDE)), 0, 0, SIDE, SIDE).alpha(0.5F);
        backend.draw(large, picture);
        final int[] again = presentAndRead(backend, commands);
        assertPixel(mix(MARK, GREY, 0.5), again, 8, 24);
    }

    /**
     * An entry with a raster, and an entry with a line table, take the nearest texel of a smooth texture: a slot is
     * never mixed with its neighbor.
     */
    @Test
    void testNearest()
    {
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final int smooth = store.create(2, 1, row(RED, BLUE), TextureSampling.SMOOTH);
        final int map = store.createIndexMap(0, 0, 2, 1, 1, new byte[]
        {
            0, 1
        });
        final int[] palette = new int[HEIGHT];
        Arrays.fill(palette, GREEN & RGB);
        final int lines = store.createLinePalette(1, HEIGHT, palette);
        final LineTable table = new LineTable(8);
        for (int line = 0; line < 8; line++)
        {
            table.set(line, 0, 0, LineTable.ONE / 32);
        }
        final CommandBuffer commands = commands(store);
        commands.add(smooth, 0, 0, 2, 1).scale(32.0F, 8.0F).raster(map, lines);
        commands.add(smooth, 0, 0, 2, 1).position(0.0F, 8.0F).lines(table, SIDE, WrapMode.CLAMP);
        commands.add(smooth, 0, 0, 2, 1).position(0.0F, 16.0F).scale(32.0F, 8.0F);

        final int[] frame = presentAndRead(backend, commands);

        assertSharp(frame, 4, GREEN);
        assertSharp(frame, 12, BLUE);
        assertMixed(frame, 20);
    }

    /**
     * A mesh over a smooth texture is mixed too, repeated or not, without the texels around its picture.
     */
    @Test
    void testMesh()
    {
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final int page = store.create(4, 1, row(GREEN, RED, BLUE, WHITE), TextureSampling.SMOOTH);
        final CommandBuffer commands = commands(store);
        commands.add(page, 1, 0, 2, 1).scale(32.0F, 8.0F).mesh(Mesh.grid(1, 1, 2, 1), WrapMode.CLAMP);
        commands.add(page, 1, 0, 2, 1)
                .position(0.0F, 8.0F)
                .scale(16.0F, 8.0F)
                .mesh(Mesh.grid(1, 1, 4, 1), WrapMode.REPEAT);

        final int[] frame = presentAndRead(backend, commands);

        assertMixed(frame, 4);
        for (int x = 0; x < SIDE; x++)
        {
            assertPixel(mix(RED, BLUE, (x % 32 + 0.5) / 16.0 - 0.5), frame, x, 12);
        }
    }

    /**
     * The light of an entry is the same whatever the sampling of a picture and of a normal map of one color, and a
     * smooth normal map turns its normals from a texel to the next.
     */
    @Test
    void testNormalMap()
    {
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final int left = 0xFF2080DA;
        final int right = 0xFFE080DA;
        final CommandBuffer commands = commands(store);
        for (int i = 0; i < 2; i++)
        {
            final TextureSampling sampling = i == 0 ? TextureSampling.SHARP : TextureSampling.SMOOTH;
            commands.add(store.create(1, 1, row(GREY), sampling), 0, 0, 1, 1)
                    .position(0.0F, i * 8.0F)
                    .scale(SIDE, 8.0F)
                    .normalMap(store.create(1, 1, row(left), sampling));
            commands.add(store.create(2, 1, row(GREY, GREY), sampling), 0, 0, 2, 1)
                    .position(0.0F, 32.0F + i * 8.0F)
                    .scale(32.0F, 8.0F)
                    .normalMap(store.create(2, 1, row(left, right), sampling));
        }
        commands.lighting(0, 0xFF202020);
        commands.light(8.0F, 8.0F, 400.0F, WHITE, 0.5F);
        commands.light(8.0F, 40.0F, 400.0F, WHITE, 0.5F);

        final int[] frame = presentAndRead(backend, commands);

        for (int x = 0; x < SIDE; x++)
        {
            assertPixel(frame[7 * WIDTH + x], frame, x, 8);
        }
        assertPixel(frame[39 * WIDTH], frame, 0, 40);
        assertPixel(frame[39 * WIDTH + 63], frame, 63, 40);
        assertNotEquals(frame[39 * WIDTH + 30] & RGB, frame[40 * WIDTH + 30] & RGB);
        int largest = 0;
        for (int x = 1; x < SIDE; x++)
        {
            largest = Math.max(largest, Math.abs((frame[40 * WIDTH + x] & 0xFF) - (frame[40 * WIDTH + x - 1] & 0xFF)));
        }
        final int jump = Math.abs((frame[39 * WIDTH + 32] & 0xFF) - (frame[39 * WIDTH + 31] & 0xFF));
        final int step = largest;
        assertTrue(step * 2 < jump, () -> step + " for " + jump);
    }

    /**
     * A smooth texture made from a source is a texture as any other, and no sampling is refused, without a texture.
     */
    @Test
    void testCreate()
    {
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final int texture = store.createFrom(2, 1, new PixelSource()
        {
            @Override
            public int[] getPixels()
            {
                return row(RED, BLUE);
            }

            @Override
            public void dropPixels()
            {
                // Nothing to drop.
            }
        }, TextureSampling.SMOOTH);
        store.prepare(texture);
        final int[] one = row(RED);
        final PixelSource none = null;
        assertThrows(IllegalArgumentException.class, () -> store.create(1, 1, one, null));
        assertThrows(IllegalArgumentException.class, () -> store.createTarget(1, 1, null));
        assertThrows(IllegalArgumentException.class, () -> store.create(0, 1, one, TextureSampling.SMOOTH));
        assertThrows(IllegalArgumentException.class, () -> store.createFrom(1, 1, none, TextureSampling.SMOOTH));
        assertThrows(IllegalArgumentException.class, () -> store.createTarget(1, 0, TextureSampling.SMOOTH));
        final CommandBuffer commands = commands(store);
        commands.add(texture, 0, 0, 2, 1).scale(32.0F, 8.0F);
        backend.present(commands);
        final int next = store.create(1, 1, one);
        store.release(texture);
        store.release(next);
        assertThrows(IllegalArgumentException.class, () -> store.prepare(texture));
    }
}
