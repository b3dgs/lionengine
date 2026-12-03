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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.render.FilterKind;
import com.b3dgs.lionengine.render.OutputFilter;

/**
 * Golden images of the scaling filters of {@link AwtPresenter}, drawn headless on an off-screen image
 * (REQ-FILTER-004, ADR-0063, ADR-0169).
 */
final class AwtPresenterTest
{
    /** Logical frame width. */
    private static final int WIDTH = 2;
    /** Logical frame height. */
    private static final int HEIGHT = 2;
    /** First color, without alpha as in the logical frame. */
    private static final int A = 0x000000;
    /** Second color. */
    private static final int B = 0xFFFFFF;
    /** Bytes tolerated for the allocation measurement itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Color of the surface around the geometry. */
    private static final int AROUND = 0x8040C0;
    /** Width of the frame of the hqx tests. */
    private static final int HQ_WIDTH = 4;
    /** Height of the frame of the hqx tests. */
    private static final int HQ_HEIGHT = 3;
    /** Frame of the hqx tests: white, black and a red diagonal, without alpha as in the logical frame. */
    private static final int[] HQ_FRAME =
    {
        0x000000, 0xFFFFFF, 0xFFFFFF, 0xC04020,
        0xFFFFFF, 0xFFFFFF, 0xC04020, 0x000000,
        0xFFFFFF, 0xC04020, 0x000000, 0x000000
    };
    /** Image of {@link #HQ_FRAME} by {@code hq2x_32} of hqx (the reference C code). */
    private static final int[] HQ2X =
    {
        0x000000, 0x000000, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xEFCFC7, 0xC04020, 0xC04020,
        0x000000, 0x1F1F1F, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xCF6F57, 0xC04020, 0xC04020,
        0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xDF9F8F, 0xC04020, 0x903018, 0x301008,
        0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xDF9F8F, 0xC04020, 0x602010, 0x000000, 0x000000,
        0xFFFFFF, 0xFFFFFF, 0xEFCFC7, 0xC04020, 0x903018, 0x000000, 0x000000, 0x000000,
        0xFFFFFF, 0xFFFFFF, 0xCF6F57, 0xC04020, 0x301008, 0x000000, 0x000000, 0x000000
    };
    /** Image of {@link #HQ_FRAME} by {@code hq3x_32} of hqx (the reference C code). */
    private static final int[] HQ3X =
    {
        0x000000, 0x000000, 0x000000, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF,
        0xFFFFFF, 0xFFFFFF, 0xEFCFC7, 0xC04020, 0xC04020, 0xC04020,
        0x000000, 0x000000, 0x000000, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF,
        0xFFFFFF, 0xFFFFFF, 0xCF6F57, 0xC04020, 0xC04020, 0xC04020,
        0x000000, 0x000000, 0x7F7F7F, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF,
        0xFFFFFF, 0xEFCFC7, 0xC04020, 0xC04020, 0xC04020, 0xC04020,
        0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF,
        0xF7E7E3, 0xC7573B, 0xC04020, 0xC04020, 0x903018, 0x301008,
        0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xF7E7E3,
        0xC7573B, 0xC04020, 0xA8381C, 0x301008, 0x000000, 0x000000,
        0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xF7E7E3, 0xC7573B,
        0xC04020, 0xA8381C, 0x180804, 0x000000, 0x000000, 0x000000,
        0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xCF6F57, 0xC04020,
        0xC04020, 0x301008, 0x000000, 0x000000, 0x000000, 0x000000,
        0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xEFCFC7, 0xC04020, 0xC04020,
        0x903018, 0x000000, 0x000000, 0x000000, 0x000000, 0x000000,
        0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xCF6F57, 0xC04020, 0xC04020,
        0x301008, 0x000000, 0x000000, 0x000000, 0x000000, 0x000000
    };

    /**
     * Creates the checkerboard logical frame {@code A B / B A}.
     *
     * @return The frame.
     */
    private static BufferedImage frame()
    {
        final BufferedImage frame = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        frame.setRGB(0, 0, A);
        frame.setRGB(1, 0, B);
        frame.setRGB(0, 1, B);
        frame.setRGB(1, 1, A);
        return frame;
    }

    /**
     * Asserts that an image is the expected one.
     *
     * @param expected The expected pixels, without alpha, row by row.
     * @param image The image.
     * @param scale The scale of the image relative to the hqx frame.
     */
    private static void assertImage(int[] expected, BufferedImage image, int scale)
    {
        assertEquals(scale * HQ_WIDTH, image.getWidth());
        for (int y = 0; y < image.getHeight(); y++)
        {
            for (int x = 0; x < image.getWidth(); x++)
            {
                assertEquals(expected[y * image.getWidth() + x], image.getRGB(x, y) & 0xFFFFFF, x + "," + y);
            }
        }
    }

    /**
     * Draws the frame of the hqx tests on a new image with a scaling filter.
     *
     * @param scale The integer scale on both axes.
     * @param filter The scaling filter.
     * @return The image.
     */
    private static BufferedImage drawHqx(int scale, OutputFilter filter)
    {
        final BufferedImage frame = new BufferedImage(HQ_WIDTH, HQ_HEIGHT, BufferedImage.TYPE_INT_RGB);
        frame.setRGB(0, 0, HQ_WIDTH, HQ_HEIGHT, HQ_FRAME, 0, HQ_WIDTH);
        final BufferedImage image = new BufferedImage(scale * HQ_WIDTH, scale * HQ_HEIGHT, BufferedImage.TYPE_INT_RGB);
        final Graphics2D drawn = image.createGraphics();
        new AwtPresenter(HQ_WIDTH, HQ_HEIGHT).draw(drawn,
                                                   frame,
                                                   new PresentationGeometry(0,
                                                                            0,
                                                                            scale * HQ_WIDTH,
                                                                            scale * HQ_HEIGHT,
                                                                            scale,
                                                                            scale),
                                                   filter);
        drawn.dispose();
        return image;
    }

    /** Presenter of the test. */
    private final AwtPresenter presenter = new AwtPresenter(WIDTH, HEIGHT);
    /** Surface of the test. */
    private BufferedImage surface;
    /** Graphics of the surface. */
    private Graphics2D graphics;

    /**
     * Draws the checkerboard on a new surface with a scaling filter.
     *
     * @param scale The integer scale on both axes.
     * @param filter The scaling filter.
     */
    private void draw(int scale, OutputFilter filter)
    {
        surface = new BufferedImage(WIDTH * scale, HEIGHT * scale, BufferedImage.TYPE_INT_RGB);
        graphics = surface.createGraphics();
        presenter.draw(graphics,
                       frame(),
                       new PresentationGeometry(0, 0, WIDTH * scale, HEIGHT * scale, scale, scale),
                       filter);
    }

    /**
     * Returns a pixel of the surface, without alpha.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     * @return The color.
     */
    private int pixel(int x, int y)
    {
        return surface.getRGB(x, y) & 0xFFFFFF;
    }

    /**
     * Releases the graphics.
     */
    @AfterEach
    void dispose()
    {
        if (graphics != null)
        {
            graphics.dispose();
        }
    }

    /**
     * The scaling filter of a chain is its first filter if it scales, {@code NONE} otherwise.
     */
    @Test
    void testScalingFilter()
    {
        assertEquals(OutputFilter.NONE, AwtPresenter.getScalingFilter(List.of()));
        assertEquals(OutputFilter.NONE, AwtPresenter.getScalingFilter(List.of(OutputFilter.CRT)));
        assertEquals(OutputFilter.BILINEAR,
                     AwtPresenter.getScalingFilter(List.of(OutputFilter.BILINEAR, OutputFilter.CRT)));
        assertEquals(FilterKind.SCALING, AwtPresenter.getScalingFilter(List.of(OutputFilter.HQ2X)).kind());
    }

    /**
     * {@code NONE} repeats each pixel: blocks of one color.
     */
    @Test
    void testNone()
    {
        draw(4, OutputFilter.NONE);

        assertEquals(A, pixel(0, 0));
        assertEquals(A, pixel(3, 3));
        assertEquals(B, pixel(4, 0));
        assertEquals(B, pixel(3, 4));
        assertEquals(A, pixel(7, 7));
    }

    /**
     * Bilinear interpolation mixes the colors near the edges of the source pixels.
     */
    @Test
    void testBilinear()
    {
        draw(4, OutputFilter.BILINEAR);

        final int edge = pixel(3, 1) & 0xFF;
        assertTrue(edge > 0 && edge < 0xFF, () -> Integer.toHexString(pixel(3, 1)));
        assertEquals(pixel(3, 1), pixel(4, 6));
    }

    /**
     * Bilinear interpolation clamps to the edges of the frame, as a texture clamped to its edge: each corner of the
     * geometry has the color of the corner pixel of the frame. Nothing is drawn outside the geometry, and the clip of
     * the graphics is set back.
     */
    @Test
    void testBilinearEdges()
    {
        surface = new BufferedImage(WIDTH * 4 + 6, HEIGHT * 4 + 4, BufferedImage.TYPE_INT_RGB);
        graphics = surface.createGraphics();
        graphics.setColor(new Color(AROUND));
        graphics.fillRect(0, 0, surface.getWidth(), surface.getHeight());
        presenter.draw(graphics,
                       frame(),
                       new PresentationGeometry(3, 2, WIDTH * 4, HEIGHT * 4, 4.0, 4.0),
                       OutputFilter.BILINEAR);

        assertNull(graphics.getClip());
        assertEquals(A, pixel(3, 2));
        assertEquals(B, pixel(3 + WIDTH * 4 - 1, 2));
        assertEquals(B, pixel(3, 2 + HEIGHT * 4 - 1));
        assertEquals(A, pixel(3 + WIDTH * 4 - 1, 2 + HEIGHT * 4 - 1));
        for (int y = 0; y < surface.getHeight(); y++)
        {
            for (int x = 0; x < surface.getWidth(); x++)
            {
                final boolean inside = x >= 3 && x < 3 + WIDTH * 4 && y >= 2 && y < 2 + HEIGHT * 4;
                if (!inside)
                {
                    assertEquals(AROUND, pixel(x, y), x + "," + y);
                }
            }
        }
    }

    /**
     * Bilinear interpolation keeps a clip set on the graphics: it draws inside both the clip and the geometry, and sets
     * the clip back.
     */
    @Test
    void testBilinearKeepsClip()
    {
        surface = new BufferedImage(WIDTH * 4, HEIGHT * 4, BufferedImage.TYPE_INT_RGB);
        graphics = surface.createGraphics();
        graphics.setColor(new Color(AROUND));
        graphics.fillRect(0, 0, surface.getWidth(), surface.getHeight());
        final Rectangle clip = new Rectangle(0, 0, WIDTH * 2, HEIGHT * 4);
        graphics.setClip(clip);
        presenter.draw(graphics,
                       frame(),
                       new PresentationGeometry(0, 0, WIDTH * 4, HEIGHT * 4, 4.0, 4.0),
                       OutputFilter.BILINEAR);

        assertEquals(clip, graphics.getClip());
        assertEquals(A, pixel(0, 0));
        assertEquals(AROUND, pixel(WIDTH * 2, 0));
        assertEquals(AROUND, pixel(WIDTH * 4 - 1, HEIGHT * 4 - 1));
    }

    /**
     * {@code HQ2X} at a scale of 2 is the image of {@code hq2x_32} of hqx for the frame, pixel for pixel.
     */
    @Test
    void testHq2x()
    {
        assertImage(HQ2X, drawHqx(2, OutputFilter.HQ2X), 2);
    }

    /**
     * {@code HQ3X} at a scale of 3 is the image of {@code hq3x_32} of hqx for the frame, pixel for pixel.
     */
    @Test
    void testHq3x()
    {
        assertImage(HQ3X, drawHqx(3, OutputFilter.HQ3X), 3);
    }

    /**
     * {@code HQ3X} at a scale of 2 is drawn as {@code HQ2X}; {@code HQ2X} at a scale of 4 is its image of a scale of 2
     * sampled nearest-neighbor, each pixel repeated twice on each axis.
     */
    @Test
    void testHqxScales()
    {
        assertImage(HQ2X, drawHqx(2, OutputFilter.HQ3X), 2);
        final BufferedImage four = drawHqx(4, OutputFilter.HQ2X);
        final int[] expected = new int[HQ2X.length * 4];
        for (int i = 0; i < expected.length; i++)
        {
            final int x = i % (4 * HQ_WIDTH);
            final int y = i / (4 * HQ_WIDTH);
            expected[i] = HQ2X[y / 2 * 2 * HQ_WIDTH + x / 2];
        }
        assertImage(expected, four, 4);
    }

    /**
     * Below a scale of 2, {@code HQ2X} is drawn as {@code NONE}.
     */
    @Test
    void testHq2xBelowTwo()
    {
        surface = new BufferedImage(3, 3, BufferedImage.TYPE_INT_RGB);
        graphics = surface.createGraphics();
        presenter.draw(graphics, frame(), new PresentationGeometry(0, 0, 3, 3, 1.5, 1.5), OutputFilter.HQ2X);
        final BufferedImage none = new BufferedImage(3, 3, BufferedImage.TYPE_INT_RGB);
        final Graphics2D other = none.createGraphics();
        presenter.draw(other, frame(), new PresentationGeometry(0, 0, 3, 3, 1.5, 1.5), OutputFilter.NONE);
        other.dispose();

        for (int y = 0; y < 3; y++)
        {
            for (int x = 0; x < 3; x++)
            {
                assertEquals(none.getRGB(x, y), surface.getRGB(x, y), x + "," + y);
            }
        }
    }

    /**
     * Once the enlarged buffers exist, an {@code HQ2X} or {@code HQ3X} frame allocates nothing in the presenter: the
     * pixels are copied into the arrays it keeps, measured in steady state by {@link AllocationMeasure}.
     */
    @Test
    void testHqxAllocatesNothing()
    {
        final AwtPresenter large = new AwtPresenter(64, 48);
        final BufferedImage frame = new BufferedImage(64, 48, BufferedImage.TYPE_INT_RGB);
        surface = new BufferedImage(192, 144, BufferedImage.TYPE_INT_RGB);
        graphics = surface.createGraphics();
        final PresentationGeometry doubled = new PresentationGeometry(0, 0, 128, 96, 2.0, 2.0);
        final PresentationGeometry tripled = new PresentationGeometry(0, 0, 192, 144, 3.0, 3.0);
        for (int i = 0; i < 20; i++)
        {
            large.draw(graphics, frame, doubled, OutputFilter.HQ2X);
            large.draw(graphics, frame, tripled, OutputFilter.HQ3X);
        }

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            drawMany(large, frame, doubled, OutputFilter.HQ2X);
            drawMany(large, frame, tripled, OutputFilter.HQ3X);
        }, 10 * ALLOCATION_TOLERANCE);

        assertTrue(allocated < 10 * ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }

    /**
     * Once the bordered frame exists, a {@code BILINEAR} frame allocates no buffer in the presenter: the pixels are
     * copied into the image and arrays it keeps, measured in steady state by {@link AllocationMeasure}.
     */
    @Test
    void testBilinearAllocatesNothing()
    {
        final AwtPresenter large = new AwtPresenter(64, 48);
        final BufferedImage frame = new BufferedImage(64, 48, BufferedImage.TYPE_INT_RGB);
        surface = new BufferedImage(128, 96, BufferedImage.TYPE_INT_RGB);
        graphics = surface.createGraphics();
        final PresentationGeometry geometry = new PresentationGeometry(0, 0, 128, 96, 2.0, 2.0);
        for (int i = 0; i < 20; i++)
        {
            large.draw(graphics, frame, geometry, OutputFilter.BILINEAR);
        }

        final long allocated = AllocationMeasure.steadyState(() -> drawMany(large,
                                                                            frame,
                                                                            geometry,
                                                                            OutputFilter.BILINEAR),
                                                             10 * ALLOCATION_TOLERANCE);

        assertTrue(allocated < 10 * ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }

    /**
     * Draws a frame ten times with a scaling filter.
     *
     * @param presenter The presenter.
     * @param frame The frame.
     * @param geometry The presentation geometry.
     * @param filter The scaling filter.
     */
    private void drawMany(AwtPresenter presenter,
                          BufferedImage frame,
                          PresentationGeometry geometry,
                          OutputFilter filter)
    {
        for (int i = 0; i < 10; i++)
        {
            presenter.draw(graphics, frame, geometry, filter);
        }
    }
}
