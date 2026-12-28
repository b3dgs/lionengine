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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Canvas;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsDevice;
import java.awt.Rectangle;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.awt.image.ColorModel;
import java.awt.image.DirectColorModel;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.ManualLoopDriver;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.WindowSize;
import com.b3dgs.lionengine.platform.awt.AwtSurface;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.FrameSource;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.TestHqxRules;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;

/**
 * The {@link FrameSource#SURFACE} capture of {@link AwtRenderBackend}, headless: the canvas is never shown, so the
 * surface is drawn again into an image in memory, with the bars, the geometry and the filters of the last present; its
 * pixels are the golden images of {@link AwtPresenterTest} and of {@link AwtCrtTest} (ADR-0199, REQ-FE-004,
 * REQ-FILTER-004).
 */
final class AwtCaptureTest
{
    /** Margin of the window around the geometry, in device pixels, on each side. */
    private static final int MARGIN = 1;
    /** Logical frame width of the CRT checks. */
    private static final int CRT_WIDTH = 32;
    /** Logical frame height of the CRT checks. */
    private static final int CRT_HEIGHT = 24;
    /** Uniform color of the CRT checks. */
    private static final int CRT_COLOR = 0xFFC08040;
    /** Opaque black, the color of the bars. */
    private static final int BLACK = 0xFF000000;
    /** Opaque alpha. */
    private static final int OPAQUE = 0xFF000000;
    /** Bytes tolerated for the allocation measurement itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /**
     * Presents a logical frame through a chain, in a window larger than the scaled frame by {@link #MARGIN} on each
     * side, at an integer scale.
     *
     * @param width The logical frame width.
     * @param height The logical frame height.
     * @param scale The scale of the frame in the window.
     * @param chain The requested chain.
     * @param pixels The pixels of the logical frame, opaque.
     * @return The backend, after the present.
     */
    private static Presented present(int width, int height, int scale, List<OutputFilter> chain, int[] pixels)
    {
        return present(new Canvas(), width, height, scale, chain, pixels);
    }

    /**
     * Presents a logical frame through a chain on a canvas, in a window larger than the scaled frame by
     * {@link #MARGIN} on each side, at an integer scale.
     *
     * @param canvas The canvas of the surface.
     * @param width The logical frame width.
     * @param height The logical frame height.
     * @param scale The scale of the frame in the window.
     * @param chain The requested chain.
     * @param pixels The pixels of the logical frame, opaque.
     * @return The backend, after the present.
     */
    private static Presented present(Canvas canvas,
                                     int width,
                                     int height,
                                     int scale,
                                     List<OutputFilter> chain,
                                     int[] pixels)
    {
        final DisplayRequest request = new DisplayRequest(ScreenMode.WINDOWED,
                                                          null,
                                                          new WindowSize(width * scale + 2 * MARGIN,
                                                                         height * scale + 2 * MARGIN),
                                                          ScalingPolicy.INTEGER,
                                                          chain);
        final HeadlessPlatform platform = new HeadlessPlatform(width, height, request, AwtRenderFixtures.SINK);
        platform.setCapability(AwtSurface.class, () -> canvas);
        final AwtRenderBackend backend = new AwtRenderBackend(platform);
        backend.registerHqx(new TestHqxRules());
        platform.attach(backend);
        platform.start(new ManualLoopDriver(), new InboxSpy());
        platform.apply(request);
        platform.iterate();
        assertFalse(platform.getEffectiveResult().degraded());
        final CommandBuffer commands = new CommandBuffer(width, height, 1);
        commands.add(backend.getTextureStore().create(width, height, pixels), 0, 0, width, height);
        backend.present(commands);
        return new Presented(backend, platform, commands);
    }

    /**
     * Returns opaque pixels.
     *
     * @param rgb The pixels, without alpha.
     * @return The pixels, opaque.
     */
    private static int[] opaque(int[] rgb)
    {
        final int[] argb = new int[rgb.length];
        for (int i = 0; i < rgb.length; i++)
        {
            argb[i] = OPAQUE | rgb[i];
        }
        return argb;
    }

    /**
     * Checks a capture of the surface: black outside the geometry, the expected image inside it.
     *
     * @param expected The expected pixels inside the geometry, without alpha, row by row.
     * @param presented The presented frame.
     */
    private static void assertSurface(int[] expected, Presented presented)
    {
        final HeadlessPlatform platform = presented.platform();
        final PresentationGeometry geometry = platform.getPresentationGeometry();
        final int width = platform.getSurfaceWidth();
        final int height = platform.getSurfaceHeight();
        assertEquals(MARGIN, geometry.x());
        assertEquals(MARGIN, geometry.y());
        assertEquals(expected.length, geometry.width() * geometry.height());
        final int[] surface = new int[width * height];
        presented.backend().capture(FrameSource.SURFACE, surface);
        for (int y = 0; y < height; y++)
        {
            for (int x = 0; x < width; x++)
            {
                final int gx = x - geometry.x();
                final int gy = y - geometry.y();
                final boolean inside = gx >= 0 && gx < geometry.width() && gy >= 0 && gy < geometry.height();
                final int pixel = surface[y * width + x];
                if (inside)
                {
                    assertEquals(OPAQUE | expected[gy * geometry.width() + gx], pixel, x + "," + y);
                }
                else
                {
                    assertEquals(BLACK, pixel, x + "," + y);
                }
            }
        }
    }

    /**
     * Returns the hqx frame of {@link AwtPresenterTest} sampled nearest-neighbor at a scale.
     *
     * @param scale The scale.
     * @return The pixels, without alpha.
     */
    private static int[] nearest(int scale)
    {
        final int width = AwtPresenterTest.HQ_WIDTH * scale;
        final int[] pixels = new int[AwtPresenterTest.HQ_FRAME.length * scale * scale];
        for (int i = 0; i < pixels.length; i++)
        {
            pixels[i] = AwtPresenterTest.HQ_FRAME[i / width / scale * AwtPresenterTest.HQ_WIDTH + i % width / scale];
        }
        return pixels;
    }

    /**
     * Returns a uniform image.
     *
     * @param color The color.
     * @param count The number of pixels.
     * @return The pixels.
     */
    private static int[] fill(int color, int count)
    {
        final int[] pixels = new int[count];
        Arrays.fill(pixels, color);
        return pixels;
    }

    /**
     * Presents the hqx frame of {@link AwtPresenterTest} with a scaling filter.
     *
     * @param scale The scale.
     * @param filter The scaling filter.
     * @return The presented frame.
     */
    private static Presented presentHqx(int scale, OutputFilter filter)
    {
        return present(AwtPresenterTest.HQ_WIDTH,
                       AwtPresenterTest.HQ_HEIGHT,
                       scale,
                       List.of(filter),
                       opaque(AwtPresenterTest.HQ_FRAME));
    }

    /**
     * {@code NONE} repeats each pixel of the frame, inside black bars.
     */
    @Test
    void testNone()
    {
        assertSurface(nearest(3), presentHqx(3, OutputFilter.NONE));
    }

    /**
     * {@code HQ2X} at a scale of 2 is the image {@code Hqx} gives, inside black bars.
     */
    @Test
    void testHq2x()
    {
        assertSurface(AwtPresenterTest.HQ2X, presentHqx(2, OutputFilter.HQ2X));
    }

    /**
     * {@code HQ3X} at a scale of 3 is the image {@code Hqx} gives, inside black bars.
     */
    @Test
    void testHq3x()
    {
        assertSurface(AwtPresenterTest.HQ3X, presentHqx(3, OutputFilter.HQ3X));
    }

    /**
     * {@code BILINEAR} is the image the presenter draws into the geometry, inside black bars: each corner of the
     * geometry has the color of the corner pixel of the frame, and the colors are mixed between them.
     */
    @Test
    void testBilinear()
    {
        final int scale = 4;
        final int width = AwtPresenterTest.HQ_WIDTH * scale;
        final int height = AwtPresenterTest.HQ_HEIGHT * scale;
        final BufferedImage frame = new BufferedImage(AwtPresenterTest.HQ_WIDTH,
                                                      AwtPresenterTest.HQ_HEIGHT,
                                                      BufferedImage.TYPE_INT_RGB);
        frame.setRGB(0,
                     0,
                     AwtPresenterTest.HQ_WIDTH,
                     AwtPresenterTest.HQ_HEIGHT,
                     AwtPresenterTest.HQ_FRAME,
                     0,
                     AwtPresenterTest.HQ_WIDTH);
        final BufferedImage drawn = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        final Graphics2D graphics = drawn.createGraphics();
        new AwtPresenter(AwtPresenterTest.HQ_WIDTH, AwtPresenterTest.HQ_HEIGHT, AwtPresenterTest.SCALERS).draw(graphics,
                                                                                    frame,
                                                                                    new PresentationGeometry(0,
                                                                                                             0,
                                                                                                             width,
                                                                                                             height,
                                                                                                             scale,
                                                                                                             scale),
                                                                                    OutputFilter.BILINEAR);
        graphics.dispose();
        final int[] expected = new int[width * height];
        drawn.getRaster().getDataElements(0, 0, width, height, expected);

        assertSurface(expected, presentHqx(scale, OutputFilter.BILINEAR));
        assertEquals(AwtPresenterTest.HQ_FRAME[0], expected[0]);
        assertEquals(AwtPresenterTest.HQ_FRAME[AwtPresenterTest.HQ_FRAME.length - 1], expected[expected.length - 1]);
        final int mixed = expected[scale + width] & 0xFF;
        assertTrue(mixed > 0 && mixed < 0xFF, () -> Integer.toHexString(mixed));
    }

    /**
     * The standard CRT, at its defaults and tuned, is the image of {@link AwtCrt} on the scaled frame, which
     * {@link AwtCrtTest} checks against the formulas, inside black bars.
     */
    @Test
    void testCrt()
    {
        final int width = CRT_WIDTH * 2;
        final int height = CRT_HEIGHT * 2;
        final Presented presented = present(CRT_WIDTH,
                                            CRT_HEIGHT,
                                            2,
                                            List.of(OutputFilter.CRT),
                                            fill(CRT_COLOR, CRT_WIDTH * CRT_HEIGHT));
        final AwtCrt crt = new AwtCrt(CRT_HEIGHT);
        final int[] expected = new int[width * height];
        crt.apply(fill(CRT_COLOR, width * height), width, height, expected, width, height);
        for (int i = 0; i < expected.length; i++)
        {
            expected[i] &= 0xFFFFFF;
        }
        assertSurface(expected, presented);

        final float[] tuned =
        {
            0.6F, 0.5F, 0.2F, 0.5F
        };
        final List<FilterParameter> parameters = FilterParameter.standard(OutputFilter.CRT);
        for (int i = 0; i < tuned.length; i++)
        {
            presented.backend().setParameter(OutputFilter.CRT, parameters.get(i).name(), tuned[i]);
            crt.setParameter(parameters.get(i).name(), tuned[i]);
        }
        presented.backend().present(presented.commands());
        crt.apply(fill(CRT_COLOR, width * height), width, height, expected, width, height);
        for (int i = 0; i < expected.length; i++)
        {
            expected[i] &= 0xFFFFFF;
        }
        assertSurface(expected, presented);
    }

    /**
     * On a canvas whose graphics configuration makes images of 16 bits per pixel, the surface is drawn into such an
     * image and its pixels are read through its color model, opaque.
     */
    @Test
    void testConfiguration()
    {
        final int[] frame =
        {
            0xFFFF0000, 0xFF00FF00, 0xFF0000FF, 0xFFFFFFFF,
            0xFFFFFFFF, 0xFF0000FF, 0xFF00FF00, 0xFFFF0000
        };

        final Presented presented = present(new ShortCanvas(), 4, 2, 2, List.of(OutputFilter.NONE), frame);

        final int[] expected = new int[frame.length * 4];
        for (int i = 0; i < expected.length; i++)
        {
            expected[i] = frame[i / 8 / 2 * 4 + i % 8 / 2] & 0xFFFFFF;
        }
        assertSurface(expected, presented);
    }

    /**
     * A capture of the logical frame is its pixels, opaque, whatever the chain.
     */
    @Test
    void testLogical()
    {
        final Presented presented = presentHqx(2, OutputFilter.HQ2X);
        final int[] logical = new int[AwtPresenterTest.HQ_FRAME.length];

        presented.backend().capture(FrameSource.LOGICAL, logical);

        assertArrayEquals(opaque(AwtPresenterTest.HQ_FRAME), logical);
    }

    /**
     * Once a source was captured at a size, a capture allocates nothing: the surface image and its graphics are kept,
     * measured in steady state by {@link AllocationMeasure}, for each scaling filter and the CRT.
     */
    @Test
    void testSecondCaptureAllocatesNothing()
    {
        for (final OutputFilter filter : List.of(OutputFilter.NONE,
                                                 OutputFilter.BILINEAR,
                                                 OutputFilter.HQ2X,
                                                 OutputFilter.CRT))
        {
            final Presented presented = present(CRT_WIDTH,
                                                CRT_HEIGHT,
                                                3,
                                                List.of(filter),
                                                fill(CRT_COLOR, CRT_WIDTH * CRT_HEIGHT));
            final HeadlessPlatform platform = presented.platform();
            final int[] logical = new int[CRT_WIDTH * CRT_HEIGHT];
            final int[] surface = new int[platform.getSurfaceWidth() * platform.getSurfaceHeight()];
            final AwtRenderBackend backend = presented.backend();
            backend.capture(FrameSource.LOGICAL, logical);
            backend.capture(FrameSource.SURFACE, surface);

            final long allocated = AllocationMeasure.steadyState(() ->
            {
                for (int i = 0; i < 10; i++)
                {
                    backend.capture(FrameSource.LOGICAL, logical);
                    backend.capture(FrameSource.SURFACE, surface);
                }
            }, 10 * ALLOCATION_TOLERANCE);

            assertTrue(allocated < 10 * ALLOCATION_TOLERANCE, () -> filter + ", allocated bytes: " + allocated);
        }
    }

    /**
     * Graphics configuration making images of 16 bits per pixel, red, green and blue of 5, 6 and 5 bits.
     */
    private static final class ShortConfiguration extends GraphicsConfiguration
    {
        /** Color model of the images. */
        private final ColorModel model = new DirectColorModel(16, 0xF800, 0x07E0, 0x001F);

        @Override
        public GraphicsDevice getDevice()
        {
            return null;
        }

        @Override
        public ColorModel getColorModel()
        {
            return model;
        }

        @Override
        public ColorModel getColorModel(int transparency)
        {
            return model;
        }

        @Override
        public AffineTransform getDefaultTransform()
        {
            return new AffineTransform();
        }

        @Override
        public AffineTransform getNormalizingTransform()
        {
            return new AffineTransform();
        }

        @Override
        public Rectangle getBounds()
        {
            return new Rectangle(0, 0, 1, 1);
        }
    }

    /**
     * Canvas never shown, of the graphics configuration {@link ShortConfiguration}. Not meant to be serialized: no
     * {@code serialVersionUID} is declared (Sonar S4926).
     */
    @SuppressWarnings("serial")
    private static final class ShortCanvas extends Canvas
    {
        /** Configuration of the canvas. */
        private final transient GraphicsConfiguration configuration = new ShortConfiguration();

        @Override
        public GraphicsConfiguration getGraphicsConfiguration()
        {
            return configuration;
        }
    }

    /**
     * A presented frame of the tests.
     *
     * @param backend The backend.
     * @param platform The platform.
     * @param commands The commands presented.
     */
    private record Presented(AwtRenderBackend backend, HeadlessPlatform platform, CommandBuffer commands)
    {
        // Values only.
    }
}
