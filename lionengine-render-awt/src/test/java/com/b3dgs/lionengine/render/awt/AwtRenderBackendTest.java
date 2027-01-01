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
package com.b3dgs.lionengine.render.awt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Canvas;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.ManualLoopDriver;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.EffectiveResult;
import com.b3dgs.lionengine.platform.LogicalSize;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.awt.AwtSurface;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.FilterKind;
import com.b3dgs.lionengine.render.FrameSource;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.TestHqxRules;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;

/**
 * Test of what {@link AwtRenderBackend} draws on the logical frame, headless (REQ-SPRITE-010).
 */
final class AwtRenderBackendTest
{
    /** Logical frame width. */
    private static final int WIDTH = 64;
    /** Logical frame height. */
    private static final int HEIGHT = 48;
    /** Opaque black. */
    private static final int BLACK = 0xFF000000;
    /** Opaque red. */
    private static final int RED = 0xFFFF0000;
    /** Opaque green. */
    private static final int GREEN = 0xFF00FF00;
    /** Opaque white. */
    private static final int WHITE = 0xFFFFFFFF;

    /**
     * Creates pixels of one color.
     *
     * @param width The width.
     * @param height The height.
     * @param argb The color.
     * @return The pixels.
     */
    private static int[] fill(int width, int height, int argb)
    {
        final int[] pixels = new int[width * height];
        Arrays.fill(pixels, argb);
        return pixels;
    }

    /**
     * Creates pixels whose left half is red and right half green.
     *
     * @param width The width, even.
     * @param height The height.
     * @return The pixels.
     */
    private static int[] halves(int width, int height)
    {
        final int[] pixels = new int[width * height];
        for (int i = 0; i < pixels.length; i++)
        {
            pixels[i] = i % width < width / 2 ? RED : GREEN;
        }
        return pixels;
    }

    /** Backend of the test. */
    private final AwtRenderBackend backend = new AwtRenderBackend(AwtRenderFixtures.platform(WIDTH, HEIGHT));
    /** Textures of the backend. */
    private final TextureStore textures = backend.getTextureStore();
    /** Commands of the test. */
    private final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 4);
    /** Pixels of the logical frame captured. */
    private final int[] frame = new int[WIDTH * HEIGHT];

    /**
     * Captures the logical frame presented last and returns one of its pixels.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     * @return The pixel, opaque.
     */
    private int pixel(int x, int y)
    {
        backend.capture(FrameSource.LOGICAL, frame);
        return frame[y * WIDTH + x];
    }

    /**
     * Asserts that a pixel is near a color, each channel within one unit.
     *
     * @param expected The expected color.
     * @param x The horizontal position.
     * @param y The vertical position.
     */
    private void assertNear(int expected, int x, int y)
    {
        final int actual = pixel(x, y);
        for (int shift = 0; shift < 32; shift += 8)
        {
            final int difference = ((expected >>> shift) & 0xFF) - ((actual >>> shift) & 0xFF);
            assertTrue(Math.abs(difference) <= 1, Integer.toHexString(actual));
        }
    }

    /**
     * A switch of the logical frame size of the platform is followed at the next present: the frame, its capture and
     * the filters take the new size, the parameters of the CRT are kept, and the frame presented last stays the one
     * captured until then (ADR-0451, REQ-DISPLAY-012).
     */
    @Test
    void testLogicalSizeSwitch()
    {
        final DisplayRequest crt = new DisplayRequest(ScreenMode.WINDOWED,
                                                      null,
                                                      null,
                                                      ScalingPolicy.FIT,
                                                      List.of(OutputFilter.CRT));
        final HeadlessPlatform platform = new HeadlessPlatform(WIDTH, HEIGHT, crt, AwtRenderFixtures.SINK);
        final Canvas canvas = new Canvas();
        platform.setCapability(AwtSurface.class, () -> canvas);
        final AwtRenderBackend switching = new AwtRenderBackend(platform);
        platform.attach(switching);
        switching.setParameter(OutputFilter.CRT, "scanline", 0.5F);
        final TextureStore store = switching.getTextureStore();
        final int green = store.create(2, 2, fill(2, 2, GREEN));
        final CommandBuffer large = new CommandBuffer(WIDTH, HEIGHT, 1);
        large.add(green, 0, 0, 2, 2).position((float) (WIDTH - 2), (float) (HEIGHT - 2));
        switching.present(large);

        final LogicalSize half = new LogicalSize(WIDTH / 2, HEIGHT / 2);
        assertEquals(half, platform.setLogicalSize(half));
        final int[] before = new int[WIDTH * HEIGHT];
        switching.capture(FrameSource.LOGICAL, before);
        assertEquals(GREEN, before[before.length - 1]);

        final CommandBuffer small = new CommandBuffer(half.width(), half.height(), 1);
        small.add(green, 0, 0, 2, 2).position((float) (half.width() - 2), (float) (half.height() - 2));
        switching.present(small);
        final int[] after = new int[half.width() * half.height() + 1];
        after[after.length - 1] = WHITE;
        switching.capture(FrameSource.LOGICAL, after);
        assertEquals(GREEN, after[after.length - 2]);
        assertEquals(BLACK, after[0]);
        assertEquals(WHITE, after[after.length - 1]);
        final int[] surface = new int[WIDTH * HEIGHT];
        switching.capture(FrameSource.SURFACE, surface);
        assertEquals(0.5F, switching.getParameter(OutputFilter.CRT, "scanline"), 0.0F);

        assertEquals(new LogicalSize(WIDTH, HEIGHT), platform.setLogicalSize(new LogicalSize(WIDTH, HEIGHT)));
        switching.present(large);
        switching.capture(FrameSource.LOGICAL, before);
        assertEquals(GREEN, before[before.length - 1]);
        assertEquals(BLACK, before[after.length - 2]);
    }

    /**
     * The platform must have an AWT surface; the scaling filters {@code NONE} and bilinear are supported,
     * {@code HQ2X} and {@code HQ3X} once their rules are registered (ADR-0567), no post or custom filter (ADR-0063);
     * the buffer must not be {@code null}.
     */
    @Test
    void testArguments()
    {
        final HeadlessPlatform platform = new HeadlessPlatform(WIDTH,
                                                               HEIGHT,
                                                               AwtRenderFixtures.REQUEST,
                                                               AwtRenderFixtures.SINK);

        assertThrows(IllegalArgumentException.class, () -> new AwtRenderBackend(null));
        assertThrows(IllegalArgumentException.class, () -> new AwtRenderBackend(platform));
        assertTrue(backend.isSupported(OutputFilter.NONE));
        assertTrue(backend.isSupported(OutputFilter.BILINEAR));
        assertFalse(backend.isSupported(OutputFilter.HQ2X));
        assertFalse(backend.isSupported(OutputFilter.HQ3X));
        backend.registerHqx(new TestHqxRules());
        assertTrue(backend.isSupported(OutputFilter.HQ2X));
        assertTrue(backend.isSupported(OutputFilter.HQ3X));
        assertTrue(backend.isSupported(OutputFilter.CRT));
        assertFalse(backend.isSupported(new OutputFilter("game:sharp", FilterKind.SCALING)));
        assertThrows(IllegalArgumentException.class, () -> backend.isSupported(null));
        assertThrows(IllegalArgumentException.class, () -> backend.present(null));
    }

    /**
     * Attached to a platform, the backend keeps {@code HQ2X} (drawn by hqx) and the CRT post filter, with no
     * reason (ADR-0062, ADR-0063, ADR-0127).
     */
    @Test
    void testFiltersOnPlatform()
    {
        final HeadlessPlatform platform = AwtRenderFixtures.platform(WIDTH, HEIGHT);
        final AwtRenderBackend filtering = new AwtRenderBackend(platform);
        filtering.registerHqx(new TestHqxRules());
        platform.attach(filtering);
        final InboxSpy inbox = new InboxSpy();
        platform.start(new ManualLoopDriver(), inbox);

        platform.apply(new DisplayRequest(ScreenMode.WINDOWED,
                                          null,
                                          null,
                                          ScalingPolicy.INTEGER,
                                          List.of(OutputFilter.HQ2X, OutputFilter.CRT)));
        platform.iterate();

        final EffectiveResult result = platform.getEffectiveResult();
        assertEquals(List.of(OutputFilter.HQ2X, OutputFilter.CRT), result.effective().filters());
        assertFalse(result.degraded());
        assertEquals("", result.reason());
    }

    /**
     * An entry draws its source rectangle at its position; each frame starts black.
     */
    @Test
    void testPosition()
    {
        final int texture = textures.create(4, 2, halves(4, 2));
        commands.add(texture, 1, 0, 2, 2).position(10.0F, 20.0F);

        backend.present(commands);

        assertEquals(BLACK, pixel(9, 20));
        assertEquals(RED, pixel(10, 20));
        assertEquals(GREEN, pixel(11, 21));
        assertEquals(BLACK, pixel(12, 20));
        assertEquals(BLACK, pixel(10, 22));

        commands.clear();
        backend.present(commands);

        assertEquals(BLACK, pixel(10, 20));
    }

    /**
     * Higher layers are drawn over lower ones, whatever the submission order.
     */
    @Test
    void testLayers()
    {
        commands.add(textures.create(2, 2, fill(2, 2, GREEN)), 0, 0, 2, 2).layer(1);
        commands.add(textures.create(2, 2, fill(2, 2, RED)), 0, 0, 2, 2);

        backend.present(commands);

        assertEquals(GREEN, pixel(0, 0));
    }

    /**
     * A CPU backend counts one draw call per entry whose texture is alive (ADR-0215).
     */
    @Test
    void testDrawCalls()
    {
        final int texture = textures.create(2, 2, fill(2, 2, GREEN));
        commands.add(texture, 0, 0, 2, 2);
        commands.add(texture, 0, 0, 2, 2).position(4.0F, 0.0F);
        commands.add(textures.create(2, 2, fill(2, 2, RED)), 0, 0, 2, 2).layer(1);
        final int released = textures.create(1, 1, fill(1, 1, RED));
        textures.release(released);
        commands.add(released, 0, 0, 1, 1);

        backend.present(commands);

        assertEquals(3, backend.getDrawCalls());
    }

    /**
     * An entry is offset by its viewport and clipped to it.
     */
    @Test
    void testViewport()
    {
        final int texture = textures.create(16, 16, fill(16, 16, RED));
        commands.setViewport(new Viewport(8, 8, 4, 4));
        commands.add(texture, 0, 0, 16, 16);
        commands.resetViewport();
        commands.add(texture, 0, 0, 1, 1).position(30.0F, 30.0F);

        backend.present(commands);

        assertEquals(BLACK, pixel(7, 7));
        assertEquals(RED, pixel(8, 8));
        assertEquals(RED, pixel(11, 11));
        assertEquals(BLACK, pixel(12, 12));
        assertEquals(RED, pixel(30, 30));
    }

    /**
     * Scales stretch the entry from its pivot; a negative scale mirrors it; the pivot is drawn at the position.
     */
    @Test
    void testScaleMirrorAndPivot()
    {
        final int texture = textures.create(2, 1, halves(2, 1));
        commands.add(texture, 0, 0, 2, 1).position(4.0F, 4.0F).scale(3.0F, 2.0F);
        commands.add(texture, 0, 0, 2, 1).position(20.0F, 0.0F).scale(-1.0F, 1.0F);
        commands.add(texture, 0, 0, 2, 1).position(30.0F, 30.0F).pivot(1.0F, 1.0F);

        backend.present(commands);

        assertEquals(RED, pixel(4, 4));
        assertEquals(RED, pixel(6, 5));
        assertEquals(GREEN, pixel(7, 5));
        assertEquals(GREEN, pixel(9, 5));
        assertEquals(BLACK, pixel(10, 4));
        assertEquals(BLACK, pixel(4, 6));
        assertEquals(GREEN, pixel(18, 0));
        assertEquals(RED, pixel(19, 0));
        assertEquals(BLACK, pixel(20, 0));
        assertEquals(RED, pixel(29, 29));
        assertEquals(GREEN, pixel(30, 29));
        assertEquals(BLACK, pixel(30, 30));
    }

    /**
     * A rotation of 90 degrees turns the entry counter-clockwise on screen around its pivot.
     */
    @Test
    void testRotation()
    {
        commands.add(textures.create(4, 2, halves(4, 2)), 0, 0, 4, 2).position(20.0F, 20.0F).rotation(90.0F);

        backend.present(commands);

        assertEquals(RED, pixel(20, 19));
        assertEquals(RED, pixel(21, 18));
        assertEquals(GREEN, pixel(20, 17));
        assertEquals(GREEN, pixel(21, 16));
        assertEquals(BLACK, pixel(20, 20));
        assertEquals(BLACK, pixel(22, 18));
    }

    /**
     * An entry is scaled, then rotated, then translated, about its pivot: a 4 by 2 entry stretched to 8 by 2 then
     * turned by 90 degrees stands 2 pixels wide and 8 pixels high above its pivot; scaled after the rotation, it would
     * be 4 pixels wide and 4 pixels high.
     */
    @Test
    void testCompositionOrder()
    {
        commands.add(textures.create(4, 2, halves(4, 2)), 0, 0, 4, 2)
                .position(20.0F, 20.0F)
                .scale(2.0F, 1.0F)
                .rotation(90.0F);

        backend.present(commands);

        assertEquals(RED, pixel(20, 19));
        assertEquals(RED, pixel(21, 16));
        assertEquals(GREEN, pixel(21, 15));
        assertEquals(GREEN, pixel(20, 12));
        assertEquals(BLACK, pixel(20, 11));
        assertEquals(BLACK, pixel(22, 18));
        assertEquals(BLACK, pixel(23, 17));
    }

    /**
     * The tint multiplies the colors and the opacity; the alpha multiplies the opacity.
     */
    @Test
    void testTintAndAlpha()
    {
        final int texture = textures.create(2, 2, fill(2, 2, WHITE));
        commands.add(texture, 0, 0, 1, 1).tint(GREEN);
        commands.add(texture, 0, 0, 1, 1).position(1.0F, 0.0F).alpha(0.5F);
        commands.add(texture, 0, 0, 1, 1).position(2.0F, 0.0F).tint(0x80FFFFFF);
        commands.add(texture, 0, 0, 1, 1).position(3.0F, 0.0F).tint(0x80FF0000).alpha(0.5F);
        commands.add(texture, 0, 0, 1, 1).position(4.0F, 0.0F).tint(0xFF0000FF);

        backend.present(commands);

        assertEquals(GREEN, pixel(0, 0));
        assertNear(0xFF808080, 1, 0);
        assertNear(0xFF808080, 2, 0);
        assertNear(0xFF400000, 3, 0);
        assertEquals(0xFF0000FF, pixel(4, 0));
    }

    /**
     * Parity of the two paths of a color transform (ADR-0056): an entry tinted and faded per frame draws, over black,
     * the same pixels within one unit as the same texture baked on the CPU with the formula of {@code graphics}
     * ({@code c × t / 255} on each channel, the opacity multiplied by the alpha, rounded half up) and drawn without
     * tint.
     */
    @Test
    void testColorParity()
    {
        final int[] colors =
        {
            0xFFC08040, 0xFF20E0A0, 0x80FFFFFF, 0xC0102030
        };
        final int tint = 0xC0FF8040;
        final float alpha = 0.75F;
        for (int i = 0; i < colors.length; i++)
        {
            commands.add(textures.create(1, 1, fill(1, 1, colors[i])), 0, 0, 1, 1)
                    .position((float) i, 0.0F)
                    .tint(tint)
                    .alpha(alpha);
            commands.add(textures.create(1, 1, fill(1, 1, baked(colors[i], tint, alpha))), 0, 0, 1, 1)
                    .position((float) i, 1.0F);
        }

        backend.present(commands);

        for (int i = 0; i < colors.length; i++)
        {
            assertNear(pixel(i, 1), i, 0);
        }
    }

    /**
     * Bakes a tint and an alpha into a pixel, with the CPU formula of {@code graphics} (ADR-0056).
     *
     * @param argb The pixel.
     * @param tint The tint.
     * @param alpha The alpha.
     * @return The baked pixel.
     */
    private static int baked(int argb, int tint, float alpha)
    {
        int result = 0;
        for (int shift = 0; shift < 24; shift += 8)
        {
            final int value = (int) (((argb >>> shift) & 0xFF) * ((tint >>> shift) & 0xFF) / 255.0 + 0.5);
            result |= value << shift;
        }
        final int opacity = (int) ((argb >>> 24) * ((tint >>> 24) / 255.0) * alpha + 0.5);
        return result | opacity << 24;
    }

    /**
     * A tinted source rectangle partly outside its texture draws its inside part at the right place; outside it, it
     * draws nothing.
     */
    @Test
    void testTintedOutsideTexture()
    {
        final int texture = textures.create(2, 2, fill(2, 2, WHITE));
        commands.add(texture, -1, -1, 4, 4).position(10.0F, 10.0F).tint(RED);
        commands.add(texture, 5, 5, 2, 2).position(20.0F, 20.0F).tint(RED);

        backend.present(commands);

        assertEquals(BLACK, pixel(10, 10));
        assertEquals(RED, pixel(11, 11));
        assertEquals(RED, pixel(12, 12));
        assertEquals(BLACK, pixel(13, 13));
        assertEquals(BLACK, pixel(20, 20));
    }

    /**
     * Textures are uploaded once, at prepare or first use; a released texture draws nothing; handles are never
     * reused, beyond the initial slots.
     */
    @Test
    void testTextures()
    {
        final AwtTextures store = (AwtTextures) textures;
        final int[] pixels = fill(1, 1, RED);
        final int first = store.create(1, 1, pixels);
        store.prepare(first);
        assertSame(store.getImage(first), store.getImage(first));

        int last = first;
        for (int i = 0; i < 40; i++)
        {
            final int handle = store.create(1, 1, pixels);
            assertTrue(handle > last);
            last = handle;
        }
        assertTrue(store.isAlive(last));
        assertNotSame(store.getImage(first), store.getImage(last));
        assertFalse(store.isAlive(0));
        assertFalse(store.isAlive(last + 1));

        commands.add(first, 0, 0, 1, 1);
        store.release(first);
        backend.present(commands);

        assertFalse(store.isAlive(first));
        assertEquals(BLACK, pixel(0, 0));
    }

    /**
     * A texture, a texture to draw into, an index map and a line palette take the place of a released one without
     * anything left of it, and the released handles stay dead (ADR-0641).
     */
    @Test
    void testSlotsGivenAgain()
    {
        final AwtTextures store = (AwtTextures) textures;
        final int[] pixels = fill(1, 1, RED);
        final int target = store.createTarget(2, 2);
        store.setDrawn(target);
        store.release(target);

        final int texture = store.create(1, 1, pixels);
        assertFalse(store.isTarget(texture));
        assertFalse(store.isDrawn(texture));
        assertSame(pixels, store.getPixels(texture));
        store.prepare(texture);
        store.release(texture);

        final int indexMap = store.createIndexMap(3, 4, 1, 1, 1, new byte[1]);
        assertTrue(store.isIndexMap(indexMap));
        assertFalse(store.isAlive(indexMap));
        assertEquals(3, store.getOriginX(indexMap));
        store.release(indexMap);

        final int palette = store.createLinePalette(1, 1, pixels);
        assertTrue(store.isLinePalette(palette));
        assertFalse(store.isIndexMap(palette));
        store.release(palette);

        final int last = store.create(1, 1, fill(1, 1, GREEN));
        store.release(target);
        store.release(texture);
        store.release(indexMap);
        store.release(palette);
        assertTrue(store.isAlive(last));
        assertFalse(store.isAlive(texture));
        commands.add(texture, 0, 0, 1, 1);
        backend.present(commands);
        assertEquals(BLACK, pixel(0, 0));
    }
}
