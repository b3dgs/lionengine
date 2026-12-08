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

import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;

import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.LineTable;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.WrapMode;

/**
 * Entries drawn through a line table on the AWT renderer: a loop over the pixels of the logical frame, one read of
 * the texture per pixel (ADR-0256, ADR-0259, REQ-FLOOR-002, REQ-FLOOR-003).
 *
 * <p>
 * The entry covers its line width from the left edge of its position and one row of pixels per line of its table from
 * its top edge, both rounded down, inside its viewport. The pixel {@code x} of the line {@code r} shows the column
 * {@code floor((start + x * step) / LineTable.ONE)} of the row of the source rectangle the line names, computed in
 * {@code long}, taken modulo the width of the rectangle or kept inside it by the wrap mode of the entry; a line whose
 * row is outside the rectangle draws nothing, and a texel of the rectangle outside the texture is transparent.
 * </p>
 *
 * <p>
 * An entry without tint, at full opacity, in the {@link BlendMode#NORMAL} mode is drawn in whole numbers: an opaque
 * texel is written, a transparent one skipped, a translucent one laid over the frame. When it is repeated and its
 * source rectangle lies inside its texture it takes the direct loop: its walk goes by the step nearest to zero that
 * shows the same columns, forward or backward, and is cut where it passes an end of the source rectangle, so that
 * each part costs one addition and one shift per pixel; a walk that passes an end every few pixels is not cut, and
 * pays one comparison per pixel instead of one division per part. Every other entry takes the general loop, which
 * finds the column of each pixel by the wrap mode, and combines the texel by the formulas of ADR-0196 in
 * {@code double} when the entry is tinted, faded or blended. In a frame with normals (ADR-0209), a pixel a
 * {@link BlendMode#NORMAL} entry covers at half its opacity or more loses the normal of the entries under it, as
 * under any entry without normal map, in every loop. Nothing is allocated. Runtime thread only.
 * </p>
 */
final class AwtLines
{
    /** Largest value of a channel. */
    private static final double CHANNEL_MAX = 255.0;
    /** Half a unit, to round a channel. */
    private static final double HALF = 0.5;
    /** Half the largest value of a channel: the alpha times the opacity from which an entry covers a normal. */
    private static final double HALF_MAX = 127.5;
    /** Mask of a channel. */
    private static final int CHANNEL = 0xFF;
    /** Bits of a channel. */
    private static final int CHANNEL_BITS = 8;
    /** Shift of the alpha of a pixel. */
    private static final int ALPHA_SHIFT = 24;
    /** Smallest opaque texel, the texels compared as unsigned values: one test tells an opaque texel. */
    private static final int OPAQUE = 0xFF000000;
    /** Mask of the colors of a pixel. */
    private static final int RGB = 0xFFFFFF;
    /** Number of color channels. */
    private static final int CHANNELS = 3;
    /** Bits of the fraction of a position: {@link LineTable#ONE} is one pixel. */
    private static final int FRACTION_BITS = Integer.numberOfTrailingZeros(LineTable.ONE);
    /** Alpha from which a texel of an entry at full opacity covers a normal: half, rounded up. */
    private static final int COVERING = 128;
    /** Pixels of a part of a walk under which the walk is not cut: a comparison per pixel then costs less. */
    private static final int SHORT_PART = 32;

    /**
     * Returns the number of pixels a walk draws before it passes an end of its source rectangle.
     *
     * @param walked The position of the first pixel, inside the source rectangle.
     * @param advance The step from a pixel to the next, forward or backward.
     * @param limit The position after the last one of the source rectangle.
     * @param count The number of pixels left, the answer for a walk that does not move.
     * @return The number of pixels, at least {@code 1}.
     */
    private static long room(long walked, long advance, long limit, int count)
    {
        final long room;
        if (advance > 0)
        {
            room = (limit - walked + advance - 1) / advance;
        }
        else if (advance < 0)
        {
            room = walked / -advance + 1;
        }
        else
        {
            room = count;
        }
        return room;
    }

    /** Logical frame width in pixels. */
    private final int width;
    /** Logical frame height in pixels. */
    private final int height;
    /** Tint of the entry read, by channel from blue to red, in {@code [0, 255]}. */
    private final double[] tint = new double[CHANNELS];
    /** Pixels of the logical frame, taken from its image at the first entry. */
    private int[] frame;
    /** Normals of the frame the entry read covers, {@code null} when it covers none. */
    private int[] normals;
    /** Pixels of the texture of the entry read. */
    private int[] texels;
    /** Width of the texture of the entry read. */
    private int textureWidth;
    /** Height of the texture of the entry read. */
    private int textureHeight;
    /** Left edge of the source rectangle of the entry read. */
    private int sourceX;
    /** Width of the source rectangle of the entry read. */
    private int sourceWidth;
    /** Whether the entry read repeats its source rectangle. */
    private boolean repeated;
    /** Whether the entry read is drawn as its texels are: no tint, full opacity, over the frame. */
    private boolean plain;
    /** Whether the entry read takes the direct loop. */
    private boolean direct;
    /** Opacity of the entry read: the alpha of its tint times its alpha. */
    private double opacity;
    /** Blend mode of the entry read. */
    private BlendMode mode;

    /**
     * Creates the drawing of a logical frame.
     *
     * @param width The logical frame width in pixels.
     * @param height The logical frame height in pixels.
     */
    AwtLines(int width, int height)
    {
        this.width = width;
        this.height = height;
    }

    /**
     * Draws an entry given a line table.
     *
     * @param command The entry, whose texture is alive.
     * @param textures The textures.
     * @param image The image of the logical frame.
     * @param covered The normals of the frame the entry covers, {@code null} when it covers none.
     */
    void draw(RenderCommand command, AwtTextures textures, BufferedImage image, int[] covered)
    {
        if (frame == null)
        {
            frame = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
        }
        read(command, textures);
        normals = covered;
        final LineTable table = command.getLineTable();
        final int viewportX = command.getViewportX();
        final int viewportY = command.getViewportY();
        final long left = (long) viewportX + (int) Math.floor(command.getX());
        final long top = (long) viewportY + (int) Math.floor(command.getY());
        final long first = Math.max(left, Math.max(viewportX, 0));
        final long end = Math.min(left + command.getLineWidth(),
                                  Math.min((long) viewportX + command.getViewportWidth(), width));
        final long clipTop = Math.max(viewportY, 0);
        final long clipBottom = Math.min((long) viewportY + command.getViewportHeight(), height);
        final int from = Math.clamp(clipTop - top, 0, table.getLineCount());
        final int to = Math.clamp(clipBottom - top, 0, table.getLineCount());
        if (first < end)
        {
            final int count = (int) (end - first);
            final long skipped = first - left;
            for (int line = from; line < to; line++)
            {
                final int row = table.getSourceRow(line);
                if (row >= 0 && row < command.getSourceHeight())
                {
                    final int step = table.getStep(line);
                    final int target = (int) (top + line) * width + (int) first;
                    drawLine(target, count, command.getSourceY() + row, table.getStart(line) + skipped * step, step);
                }
            }
        }
        texels = null;
        normals = null;
    }

    /**
     * Reads the fields of an entry.
     *
     * @param command The entry.
     * @param textures The textures.
     */
    private void read(RenderCommand command, AwtTextures textures)
    {
        final int texture = command.getTexture();
        texels = textures.getPixels(texture);
        textureWidth = textures.getWidth(texture);
        textureHeight = textures.getHeight(texture);
        sourceX = command.getSourceX();
        sourceWidth = command.getSourceWidth();
        repeated = command.getLineWrap() == WrapMode.REPEAT;
        mode = command.getBlend();
        final int color = command.getTint();
        opacity = (color >>> ALPHA_SHIFT) / CHANNEL_MAX * command.getAlpha();
        for (int channel = 0; channel < CHANNELS; channel++)
        {
            tint[channel] = color >> channel * CHANNEL_BITS & CHANNEL;
        }
        final boolean untinted = color == CommandBuffer.NO_TINT && Float.compare(command.getAlpha(), 1.0F) == 0;
        plain = untinted && mode == BlendMode.NORMAL;
        final boolean inside = sourceX >= 0 && sourceX + (long) sourceWidth <= textureWidth;
        direct = plain && repeated && inside;
    }

    /**
     * Draws the pixels of one line.
     *
     * @param target The index of its first pixel in the frame.
     * @param count The number of pixels.
     * @param textureRow The row of the texture the line shows.
     * @param position The position of its first pixel in the source rectangle.
     * @param step The step from a pixel to the next.
     */
    private void drawLine(int target, int count, int textureRow, long position, int step)
    {
        if (textureRow >= 0 && textureRow < textureHeight)
        {
            final int base = textureRow * textureWidth + sourceX;
            if (direct)
            {
                drawDirect(target, count, base, position, step);
            }
            else
            {
                drawGeneral(target, count, base, position, step);
            }
        }
    }

    /**
     * Draws a line of an entry repeated and drawn as its texels are. The walk goes by the step nearest to zero that
     * shows the same columns: a step of the width of the source rectangle less a texel is a walk backward by one
     * texel.
     *
     * @param target The index of its first pixel in the frame.
     * @param count The number of pixels.
     * @param base The index of the first texel of its source row.
     * @param position The position of its first pixel in the source rectangle.
     * @param step The step from a pixel to the next.
     */
    private void drawDirect(int target, int count, int base, long position, int step)
    {
        final long limit = (long) sourceWidth << FRACTION_BITS;
        final long walked = Math.floorMod(position, limit);
        long advance = step % limit;
        if (advance > limit / 2)
        {
            advance -= limit;
        }
        else if (advance < -(limit / 2))
        {
            advance += limit;
        }
        if (Math.abs(advance) * SHORT_PART > limit)
        {
            drawShort(target, count, base, walked, Math.floorMod(advance, limit));
        }
        else
        {
            drawLong(target, count, base, walked, advance);
        }
    }

    /**
     * Draws a line whose walk passes an end of the source rectangle every few pixels: kept inside it by one
     * comparison per pixel.
     *
     * @param target The index of its first pixel in the frame.
     * @param count The number of pixels.
     * @param base The index of the first texel of its source row.
     * @param position The position of its first pixel, inside the source rectangle.
     * @param advance The step from a pixel to the next, forward, under the width of the source rectangle.
     */
    private void drawShort(int target, int count, int base, long position, long advance)
    {
        final int[] pixels = frame;
        final int[] source = texels;
        final boolean covering = normals != null;
        final long limit = (long) sourceWidth << FRACTION_BITS;
        long walked = position;
        for (int i = target; i < target + count; i++)
        {
            final int color = source[base + (int) (walked >> FRACTION_BITS)];
            walked += advance;
            if (walked >= limit)
            {
                walked -= limit;
            }
            if (covering)
            {
                drawTexel(i, color);
            }
            else if (Integer.compareUnsigned(color, OPAQUE) >= 0)
            {
                pixels[i] = color & RGB;
            }
            else if (color >>> ALPHA_SHIFT != 0)
            {
                pixels[i] = AwtRaster.over(pixels[i], color, color >>> ALPHA_SHIFT);
            }
        }
    }

    /**
     * Draws a line whose walk stays many pixels inside the source rectangle: cut where it passes an end, so that
     * each part is walked by one addition and one shift per pixel.
     *
     * @param target The index of its first pixel in the frame.
     * @param count The number of pixels.
     * @param base The index of the first texel of its source row.
     * @param position The position of its first pixel, inside the source rectangle.
     * @param advance The step from a pixel to the next, forward or backward.
     */
    private void drawLong(int target, int count, int base, long position, long advance)
    {
        final long limit = (long) sourceWidth << FRACTION_BITS;
        long walked = position;
        int drawn = 0;
        while (drawn < count)
        {
            final int part = (int) Math.min((long) count - drawn, room(walked, advance, limit, count));
            if (normals == null)
            {
                drawPart(target + drawn, part, base, walked, advance);
            }
            else
            {
                coverPart(target + drawn, part, base, walked, advance);
            }
            drawn += part;
            walked += part * advance;
            if (walked >= limit)
            {
                walked -= limit;
            }
            else if (walked < 0)
            {
                walked += limit;
            }
        }
    }

    /**
     * Draws a part of a line whose walk stays inside the source rectangle: an opaque texel written, a transparent one
     * skipped, a translucent one laid over the frame.
     *
     * @param target The index of its first pixel in the frame.
     * @param count The number of pixels.
     * @param base The index of the first texel of its source row.
     * @param position The position of its first pixel in the source rectangle, inside it.
     * @param advance The step from a pixel to the next, forward or backward.
     */
    private void drawPart(int target, int count, int base, long position, long advance)
    {
        final int[] pixels = frame;
        final int[] source = texels;
        long walked = position;
        for (int i = target; i < target + count; i++)
        {
            final int color = source[base + (int) (walked >> FRACTION_BITS)];
            walked += advance;
            if (Integer.compareUnsigned(color, OPAQUE) >= 0)
            {
                pixels[i] = color & RGB;
            }
            else if (color >>> ALPHA_SHIFT != 0)
            {
                pixels[i] = AwtRaster.over(pixels[i], color, color >>> ALPHA_SHIFT);
            }
        }
    }

    /**
     * Draws a part of a line as {@link #drawPart(int, int, int, long, long)}, in a frame with normals: a texel of at
     * least half the opacity also covers the normal under it.
     *
     * @param target The index of its first pixel in the frame.
     * @param count The number of pixels.
     * @param base The index of the first texel of its source row.
     * @param position The position of its first pixel in the source rectangle, inside it.
     * @param advance The step from a pixel to the next, forward or backward.
     */
    private void coverPart(int target, int count, int base, long position, long advance)
    {
        final int[] pixels = frame;
        final int[] covered = normals;
        final int[] source = texels;
        long walked = position;
        for (int i = target; i < target + count; i++)
        {
            final int color = source[base + (int) (walked >> FRACTION_BITS)];
            final int alpha = color >>> ALPHA_SHIFT;
            walked += advance;
            if (alpha == CHANNEL)
            {
                pixels[i] = color & RGB;
            }
            else if (alpha != 0)
            {
                pixels[i] = AwtRaster.over(pixels[i], color, alpha);
            }
            if (alpha >= COVERING)
            {
                covered[i] = AwtNormals.NONE;
            }
        }
    }

    /**
     * Draws a line of any entry: the column of each pixel by the wrap mode, a texel outside the texture left out, the
     * color by the formulas of the entry.
     *
     * @param target The index of its first pixel in the frame.
     * @param count The number of pixels.
     * @param base The index of the first texel of its source row.
     * @param position The position of its first pixel in the source rectangle.
     * @param step The step from a pixel to the next.
     */
    private void drawGeneral(int target, int count, int base, long position, int step)
    {
        long walked = position;
        for (int i = 0; i < count; i++)
        {
            final long whole = walked >> FRACTION_BITS;
            final int column = repeated ? (int) Math.floorMod(whole, (long) sourceWidth)
                                        : (int) Math.clamp(whole, 0L, sourceWidth - 1L);
            final int x = sourceX + column;
            if (x >= 0 && x < textureWidth)
            {
                drawTexel(target + i, texels[base + column]);
            }
            walked += step;
        }
    }

    /**
     * Draws a texel: written, skipped or laid over the frame in whole numbers for an entry drawn as its texels are,
     * which covers the normal under it from half the opacity; combined by the formulas otherwise.
     *
     * @param target The index of the pixel in the frame.
     * @param color The texel.
     */
    private void drawTexel(int target, int color)
    {
        final int alpha = color >>> ALPHA_SHIFT;
        if (!plain)
        {
            drawPixel(target, color);
        }
        else if (alpha != 0)
        {
            frame[target] = alpha == CHANNEL ? color & RGB : AwtRaster.over(frame[target], color, alpha);
            if (normals != null && alpha >= COVERING)
            {
                normals[target] = AwtNormals.NONE;
            }
        }
    }

    /**
     * Combines a texel with a pixel of the frame by the tint, the opacity and the blend mode of the entry read
     * (ADR-0196), and covers the normal under it.
     *
     * @param target The index of the pixel in the frame.
     * @param color The texel.
     */
    private void drawPixel(int target, int color)
    {
        final double alpha = (color >>> ALPHA_SHIFT) / CHANNEL_MAX * opacity;
        if (alpha > 0.0)
        {
            final int pixel = frame[target];
            int result = 0;
            for (int channel = 0; channel < CHANNELS; channel++)
            {
                final int shift = channel * CHANNEL_BITS;
                final double tinted = (color >> shift & CHANNEL) * tint[channel] / CHANNEL_MAX;
                result |= (int) (blend(pixel >> shift & CHANNEL, tinted, alpha) + HALF) << shift;
            }
            frame[target] = result & RGB;
            if (normals != null && (color >>> ALPHA_SHIFT) * opacity >= HALF_MAX)
            {
                normals[target] = AwtNormals.NONE;
            }
        }
    }

    /**
     * Combines a channel of a source with a channel of the frame by the blend mode of the entry read (ADR-0196).
     *
     * @param target The channel of the frame, in {@code [0, 255]}.
     * @param source The channel of the source times its tint, in {@code [0, 255]}.
     * @param alpha The opacity of the source, in {@code [0, 1]}.
     * @return The channel of the frame, in {@code [0, 255]}, not rounded.
     */
    private double blend(double target, double source, double alpha)
    {
        return switch (mode)
        {
            case ADDITIVE -> Math.min(CHANNEL_MAX, target + source * alpha);
            case MULTIPLY -> target * (1.0 - alpha + alpha * source / CHANNEL_MAX);
            default -> source * alpha + target * (1.0 - alpha);
        };
    }
}
