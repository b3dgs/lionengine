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
package com.b3dgs.lionengine.examples.render;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;

import com.b3dgs.lionengine.graphics.FrameComparison;
import com.b3dgs.lionengine.graphics.FrameDifference;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.PngDecoder;
import com.b3dgs.lionengine.graphics.PngEncoder;

/**
 * Compares a frame with a reference picture, ignoring a score, and writes where they differ (REQ-FE-005, REQ-FE-004,
 * ADR-0199, ADR-0432). A game remade from an older one checks that a screen looks like the original.
 *
 * <p>
 * The frame is the {@code int[]} a capture gives ({@code backend.capture(FrameSource.LOGICAL, pixels)}, packed
 * {@code 0xAARRGGBB}); here it is drawn by {@link #draw(int)}, so that the example needs no display. The reference is
 * a {@link PixelBuffer} the caller reads with {@link PngDecoder} (here it goes through a PNG, as a file of the project
 * would). A {@link FrameComparison} holds the tolerance of each channel and the share of different pixels accepted;
 * its {@code compare} gives a {@link FrameDifference} (passed or not, the counts, the largest differences, the box of
 * the different pixels), and {@code difference} the picture of the differences: red where the frames differ, blue under
 * the mask, the reference at a quarter of its brightness elsewhere. The mask is a {@link PixelBuffer} of the size of
 * the reference: a pixel of alpha {@code 0} is not compared. Pictures of another size do not pass, with no exception.
 * </p>
 *
 * @since 11.0.0
 */
public final class FrameComparisonExample
{
    /** The width of the frame. */
    public static final int WIDTH = 32;
    /** The height of the frame. */
    public static final int HEIGHT = 16;
    /** The width of the score, at the top-left. */
    public static final int SCORE_WIDTH = 8;
    /** The height of the score. */
    public static final int SCORE_HEIGHT = 4;

    /** Opaque black, and the alpha of an opaque mask pixel. */
    private static final int OPAQUE = 0xFF000000;
    /** The color of the sky. */
    private static final int SKY = 0xFF4080C0;
    /** The color of the ground. */
    private static final int GROUND = 0xFF60A040;
    /** The color of the score, by point. */
    private static final int SCORE_STEP = 0x00101010;
    /** The first row of the ground. */
    private static final int GROUND_ROW = 12;

    /**
     * Private constructor.
     */
    private FrameComparisonExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Draws a frame: a sky, a ground and a score at the top-left, a block whose color follows the score.
     *
     * @param score The score, from {@code 0}.
     * @return The pixels, packed {@code 0xAARRGGBB}, row-major.
     */
    public static int[] draw(int score)
    {
        final int[] pixels = new int[WIDTH * HEIGHT];
        for (int y = 0; y < HEIGHT; y++)
        {
            for (int x = 0; x < WIDTH; x++)
            {
                final int color;
                if (x < SCORE_WIDTH && y < SCORE_HEIGHT)
                {
                    color = OPAQUE + SCORE_STEP * score;
                }
                else if (y >= GROUND_ROW)
                {
                    color = GROUND;
                }
                else
                {
                    color = SKY;
                }
                pixels[y * WIDTH + x] = color;
            }
        }
        return pixels;
    }

    /**
     * Reads a frame back as a reference: encoded as a PNG then decoded, as a reference file of the project is.
     *
     * @param pixels The pixels of the frame.
     * @return The reference.
     */
    public static PixelBuffer reference(int[] pixels)
    {
        try
        {
            final PixelBuffer picture = new PixelBuffer(WIDTH, HEIGHT);
            picture.setPixels(pixels);
            final ByteArrayOutputStream png = new ByteArrayOutputStream();
            new PngEncoder().encode(picture, png);
            return new PngDecoder().decode(new ByteArrayInputStream(png.toByteArray()));
        }
        catch (final IOException exception)
        {
            throw new UncheckedIOException(exception);
        }
    }

    /**
     * Creates the mask of the score: transparent over it, opaque elsewhere.
     *
     * @return The mask, of the size of the frame.
     */
    public static PixelBuffer createScoreMask()
    {
        final PixelBuffer mask = new PixelBuffer(WIDTH, HEIGHT);
        for (int y = 0; y < HEIGHT; y++)
        {
            for (int x = 0; x < WIDTH; x++)
            {
                mask.setPixel(x, y, x < SCORE_WIDTH && y < SCORE_HEIGHT ? 0x00000000 : OPAQUE);
            }
        }
        return mask;
    }

    /**
     * Compares a frame with a reference, exactly, outside a mask.
     *
     * @param frame The pixels of the frame, as the capture gives them.
     * @param reference The reference.
     * @param mask The mask, {@code null} to compare every pixel.
     * @return The result.
     */
    public static FrameDifference check(int[] frame, PixelBuffer reference, PixelBuffer mask)
    {
        // #region frame-comparison
        final FrameComparison comparison = new FrameComparison();
        return comparison.compare(frame, WIDTH, HEIGHT, reference, mask);
        // #endregion frame-comparison
    }

    /**
     * Writes the picture of the differences as a PNG file.
     *
     * @param frame The pixels of the frame.
     * @param reference The reference.
     * @param mask The mask, {@code null} to compare every pixel.
     * @param output Where the PNG is written (not closed).
     * @throws IOException If it cannot be written.
     */
    public static void writeDifference(int[] frame, PixelBuffer reference, PixelBuffer mask, OutputStream output)
        throws IOException
    {
        // #region frame-difference
        final PixelBuffer picture = new FrameComparison().difference(frame, WIDTH, HEIGHT, reference, mask);
        new PngEncoder().encode(picture, output);
        // #endregion frame-difference
    }
}
