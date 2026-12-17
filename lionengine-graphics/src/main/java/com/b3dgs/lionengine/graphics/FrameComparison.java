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
package com.b3dgs.lionengine.graphics;

/**
 * Compares a frame with a reference picture (reference-checks.md, REQ-FE-005, ADR-0432): a game remade from an older
 * one checks that a screen looks like the original, ignoring the pixels a mask hides, allowing a difference per color
 * channel and a share of different pixels.
 *
 * <p>
 * Rule: a compared pixel differs when the absolute difference of one channel exceeds the tolerance of that channel;
 * the comparison passes when the share of different pixels among the compared ones is at most the share accepted (no
 * compared pixel: passed). Pictures of different sizes never pass, with the reason in the result and no exception.
 * Pixels are {@code 0xAARRGGBB} (the layout of {@link PixelBuffer} and of the frame capture, ADR-0199).
 * </p>
 *
 * <p>
 * Cost: linear in the pixels, nothing allocated per pixel. Immutable, pure function of its inputs, on any thread.
 * </p>
 *
 * @since 11.0.0
 */
public final class FrameComparison
{
    /** The largest value of a channel and of a tolerance. */
    private static final int MAX_CHANNEL = 255;
    /** The mask of a channel. */
    private static final int CHANNEL = 0xFF;
    /** The pixel drawn for a different pixel. */
    private static final int DIFFERENT = 0xFFFF0000;
    /** The pixel drawn for a masked pixel. */
    private static final int MASKED = 0xFF0000FF;
    /** The opaque alpha. */
    private static final int OPAQUE = 0xFF000000;
    /** The name of the frame in messages. */
    private static final String FRAME = "Frame";
    /** Separator of two sizes in a message. */
    private static final String TIMES = " x ";

    /**
     * Checks a picture or an array is given.
     *
     * @param value The value.
     * @param name The name, for the message.
     * @throws IllegalArgumentException If the value is {@code null}.
     */
    private static void checkNotNull(Object value, String name)
    {
        if (value == null)
        {
            throw new IllegalArgumentException(name + " is null");
        }
    }

    /**
     * Checks a tolerance.
     *
     * @param value The tolerance.
     * @param name The channel, for the message.
     * @throws IllegalArgumentException If the tolerance is outside {@code [0, 255]}.
     */
    private static void checkTolerance(int value, String name)
    {
        if (value < 0 || value > MAX_CHANNEL)
        {
            throw new IllegalArgumentException("Tolerance of " + name + " out of [0, 255]: " + value);
        }
    }

    /**
     * Checks the inputs of a comparison.
     *
     * @param actual The pixels of the frame.
     * @param size The size of the frame.
     * @param reference The reference.
     * @param mask The mask, may be {@code null}.
     * @throws IllegalArgumentException If something is {@code null}, the size is not positive, the array is too short
     *             or the mask is not of the size of the reference.
     */
    private static void check(int[] actual, FrameDifference.Size size, PixelBuffer reference, PixelBuffer mask)
    {
        checkNotNull(actual, FRAME);
        checkNotNull(reference, "Reference");
        if (size.width() <= 0 || size.height() <= 0)
        {
            throw new IllegalArgumentException("Size not positive: " + size.width() + TIMES + size.height());
        }
        if (actual.length < (long) size.width() * size.height())
        {
            throw new IllegalArgumentException(FRAME + " shorter than " + size.width() + TIMES + size.height() + ": "
                                               + actual.length);
        }
        if (mask != null && (mask.getWidth() != reference.getWidth() || mask.getHeight() != reference.getHeight()))
        {
            throw new IllegalArgumentException("Mask not of the size of the reference: " + mask.getWidth() + TIMES
                                               + mask.getHeight());
        }
    }

    /**
     * Returns the message of a frame of another size than the reference.
     *
     * @param width The width of the frame.
     * @param height The height of the frame.
     * @param reference The reference.
     * @return The message.
     */
    private static String differsMessage(int width, int height, PixelBuffer reference)
    {
        return "Size " + width + TIMES + height + " differs from the reference " + reference.getWidth() + TIMES
               + reference.getHeight();
    }

    /**
     * Returns the reference dimmed to a quarter of its brightness, grey.
     *
     * @param pixel The pixel of the reference.
     * @return The opaque grey pixel.
     */
    private static int dim(int pixel)
    {
        final int red = pixel >>> FrameTally.RED_SHIFT & CHANNEL;
        final int green = pixel >>> FrameTally.GREEN_SHIFT & CHANNEL;
        final int blue = pixel & CHANNEL;
        final int grey = (red * 299 + green * 587 + blue * 114) / 4000;
        return OPAQUE | grey << FrameTally.RED_SHIFT | grey << FrameTally.GREEN_SHIFT | grey;
    }

    /** The tolerance of red. */
    private final int red;
    /** The tolerance of green. */
    private final int green;
    /** The tolerance of blue. */
    private final int blue;
    /** The tolerance of alpha. */
    private final int alpha;
    /** The largest share of different pixels accepted. */
    private final double maxShare;

    /**
     * Creates an exact comparison: no tolerance, no different pixel accepted.
     */
    public FrameComparison()
    {
        this(0, 0, 0, 0, 0.0);
    }

    /**
     * Creates a comparison.
     *
     * @param red The tolerance of red, in {@code [0, 255]}.
     * @param green The tolerance of green, in {@code [0, 255]}.
     * @param blue The tolerance of blue, in {@code [0, 255]}.
     * @param alpha The tolerance of alpha, in {@code [0, 255]}.
     * @param maxShare The largest share of different pixels accepted, in {@code [0, 1]}.
     * @throws IllegalArgumentException If a tolerance or the share is out of range.
     */
    public FrameComparison(int red, int green, int blue, int alpha, double maxShare)
    {
        super();

        checkTolerance(red, "red");
        checkTolerance(green, "green");
        checkTolerance(blue, "blue");
        checkTolerance(alpha, "alpha");
        if (!(maxShare >= 0.0 && maxShare <= 1.0))
        {
            throw new IllegalArgumentException("Share out of [0, 1]: " + maxShare);
        }
        this.red = red;
        this.green = green;
        this.blue = blue;
        this.alpha = alpha;
        this.maxShare = maxShare;
    }

    /**
     * Compares a frame, as the capture gives it, with a reference.
     *
     * @param actual The pixels of the frame, row-major (at least {@code width * height} values, not modified).
     * @param width The width of the frame in pixels (positive).
     * @param height The height of the frame in pixels (positive).
     * @param reference The reference, read by the caller with {@link PngDecoder}.
     * @param mask The mask of the size of the reference: a pixel of alpha {@code 0} is not compared, any other is;
     *            {@code null} to compare every pixel.
     * @return The result; pictures of different sizes do not pass.
     * @throws IllegalArgumentException If the frame or the reference is {@code null}, the size is not positive, the
     *             array is shorter than its size, or the mask is not of the size of the reference.
     */
    public FrameDifference compare(int[] actual, int width, int height, PixelBuffer reference, PixelBuffer mask)
    {
        final FrameDifference.Size size = new FrameDifference.Size(width, height);
        check(actual, size, reference, mask);
        final FrameDifference.Size expected = new FrameDifference.Size(reference.getWidth(), reference.getHeight());
        final FrameDifference result;
        if (size.equals(expected))
        {
            result = scan(actual, size, reference, mask);
        }
        else
        {
            final String reason = differsMessage(width, height, reference);
            result = new FrameDifference(false,
                                         reason,
                                         size,
                                         expected,
                                         new FrameDifference.Counts(0L, 0L, 0L),
                                         new FrameDifference.Largest(0, 0, 0, 0),
                                         new FrameDifference.Box(0, 0, 0, 0));
        }
        return result;
    }

    /**
     * Compares a picture with a reference.
     *
     * @param actual The frame (not modified).
     * @param reference The reference.
     * @param mask The mask of the size of the reference, {@code null} to compare every pixel.
     * @return The result; pictures of different sizes do not pass.
     * @throws IllegalArgumentException If the frame or the reference is {@code null}, or the mask is not of the size
     *             of the reference.
     */
    public FrameDifference compare(PixelBuffer actual, PixelBuffer reference, PixelBuffer mask)
    {
        checkNotNull(actual, FRAME);
        return compare(actual.array(), actual.getWidth(), actual.getHeight(), reference, mask);
    }

    /**
     * Draws where a frame differs from the reference: a different pixel in opaque red ({@code 0xFFFF0000}), a masked
     * pixel in opaque blue ({@code 0xFF0000FF}), an equal pixel as the reference at a quarter of its brightness, grey,
     * so that the shapes stay visible. The caller writes it with {@link PngEncoder} where it wants.
     *
     * @param actual The pixels of the frame, row-major (not modified).
     * @param width The width of the frame in pixels (positive).
     * @param height The height of the frame in pixels (positive).
     * @param reference The reference.
     * @param mask The mask of the size of the reference, {@code null} to compare every pixel.
     * @return A new picture of the size of the reference.
     * @throws IllegalArgumentException If the frame or the reference is {@code null}, the size is not positive, the
     *             array is shorter than its size, the mask is not of the size of the reference, or the frame is not of
     *             the size of the reference (use {@link #compare(int[], int, int, PixelBuffer, PixelBuffer)} to learn
     *             it).
     */
    public PixelBuffer difference(int[] actual, int width, int height, PixelBuffer reference, PixelBuffer mask)
    {
        check(actual, new FrameDifference.Size(width, height), reference, mask);
        if (width != reference.getWidth() || height != reference.getHeight())
        {
            throw new IllegalArgumentException(differsMessage(width, height, reference));
        }
        final PixelBuffer picture = new PixelBuffer(width, height);
        final int[] out = picture.array();
        final int[] ref = reference.array();
        final int[] hidden = mask == null ? null : mask.array();
        for (int i = 0; i < out.length; i++)
        {
            if (hidden != null && hidden[i] >>> FrameTally.ALPHA_SHIFT == 0)
            {
                out[i] = MASKED;
            }
            else if (differs(actual[i], ref[i]))
            {
                out[i] = DIFFERENT;
            }
            else
            {
                out[i] = dim(ref[i]);
            }
        }
        return picture;
    }

    /**
     * Returns the tolerance of red.
     *
     * @return The tolerance, in {@code [0, 255]}.
     */
    public int getRed()
    {
        return red;
    }

    /**
     * Returns the tolerance of green.
     *
     * @return The tolerance, in {@code [0, 255]}.
     */
    public int getGreen()
    {
        return green;
    }

    /**
     * Returns the tolerance of blue.
     *
     * @return The tolerance, in {@code [0, 255]}.
     */
    public int getBlue()
    {
        return blue;
    }

    /**
     * Returns the tolerance of alpha.
     *
     * @return The tolerance, in {@code [0, 255]}.
     */
    public int getAlpha()
    {
        return alpha;
    }

    /**
     * Returns the largest share of different pixels accepted.
     *
     * @return The share, in {@code [0, 1]}.
     */
    public double getMaxShare()
    {
        return maxShare;
    }

    /**
     * Tells whether two pixels differ beyond the tolerance.
     *
     * @param a The first pixel.
     * @param b The second pixel.
     * @return {@code true} if one channel differs by more than its tolerance.
     */
    private boolean differs(int a, int b)
    {
        return FrameTally.channel(a, b, FrameTally.ALPHA_SHIFT) > alpha
               || FrameTally.channel(a, b, FrameTally.RED_SHIFT) > red
               || FrameTally.channel(a, b, FrameTally.GREEN_SHIFT) > green
               || FrameTally.channel(a, b, 0) > blue;
    }

    /**
     * Compares pictures of the same size.
     *
     * @param actual The pixels of the frame.
     * @param size The size of both pictures.
     * @param reference The reference.
     * @param mask The mask, may be {@code null}.
     * @return The result.
     */
    private FrameDifference scan(int[] actual, FrameDifference.Size size, PixelBuffer reference, PixelBuffer mask)
    {
        final int width = size.width();
        final int[] ref = reference.array();
        final int[] hidden = mask == null ? null : mask.array();
        final FrameTally tally = new FrameTally();
        for (int i = 0; i < ref.length; i++)
        {
            if (hidden != null && hidden[i] >>> FrameTally.ALPHA_SHIFT == 0)
            {
                tally.masked++;
            }
            else
            {
                tally.compared++;
                final int a = actual[i];
                final int b = ref[i];
                tally.largest(a, b);
                if (differs(a, b))
                {
                    tally.addDifferent(i % width, i / width);
                }
            }
        }
        final FrameDifference.Counts counts = new FrameDifference.Counts(tally.compared,
                                                                         tally.masked,
                                                                         tally.different);
        final double share = tally.compared == 0L ? 0.0 : (double) tally.different / tally.compared;
        final boolean passed = share <= maxShare;
        final String reason;
        if (passed)
        {
            reason = "";
        }
        else
        {
            reason = tally.different + " of " + tally.compared + " compared pixels differ, share " + share
                     + " above " + maxShare;
        }
        return new FrameDifference(passed,
                                   reason,
                                   size,
                                   size,
                                   counts,
                                   new FrameDifference.Largest(tally.red, tally.green, tally.blue, tally.alpha),
                                   tally.box());
    }
}
