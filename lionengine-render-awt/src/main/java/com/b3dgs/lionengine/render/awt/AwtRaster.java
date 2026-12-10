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

import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;

import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;

/**
 * Rasters of the AWT renderer: an entry with an index map and a line palette is drawn by a loop over the pixels of the
 * logical frame, in place of its Java2D drawing (ADR-0245, REQ-RASTER-001, REQ-RASTER-005).
 *
 * <p>
 * At a pixel of the frame line {@code y} drawn from a texel whose slot {@code s} in the index map is at least
 * {@code 1}, the red, green and blue of the texel are replaced by the color {@code s - 1} of the line
 * {@code min(y, lines - 1)} of the line palette; a texel of slot {@code 0}, or outside the rectangle of the index map,
 * keeps its colors. The alpha of the texel is kept, then the tint, the alpha and the blend mode of the entry apply by
 * the formulas of ADR-0196, each channel rounded half up. The pixels are the ones the entry covers inside its viewport:
 * those whose center maps into its source rectangle inside its texture, as {@link AwtSampler} maps them.
 * </p>
 *
 * <p>
 * Fast path: an entry that is not rotated, with a scale of {@code 1} or {@code -1} on each axis (mirrored or flipped),
 * without tint, at full opacity and in the {@link BlendMode#NORMAL} mode, whose source rectangle lies inside its index
 * map. Each row of the entry is walked with a whole step: one read of the texel, one of its slot and one of the line
 * palette per pixel, the place of the line in the palette computed once per row; an opaque texel is written, a
 * transparent one skipped and a translucent one laid over the frame. The highest byte of a pixel written is not
 * defined, as for every pixel of the frame, whose image has no alpha. General path, slower: every other entry maps
 * each pixel center through the inverse of its transform and combines it in {@code double}. On both paths an entry
 * that is only translated is first placed on the whole pixel nearest to its translation, a half going up, as Java2D
 * places it without raster.
 * </p>
 *
 * <p>
 * The pixels of the frame are those of its image, read and written directly: the array is taken from the image at the
 * first entry with a raster, after which Java2D no longer accelerates that image as a source. A frame allocates
 * nothing. Runtime thread only.
 * </p>
 */
final class AwtRaster
{
    /** Maximum value of a color channel. */
    private static final double CHANNEL_MAX = 255.0;
    /** Half a unit, to round half up. */
    private static final double HALF = 0.5;
    /** Mask of a color channel, and of a byte read as an unsigned value. */
    private static final int CHANNEL = 0xFF;
    /** Bits of a color channel. */
    private static final int CHANNEL_BITS = 8;
    /** Shift of the red channel, the highest color channel. */
    private static final int RED_SHIFT = 16;
    /** Shift of the alpha channel. */
    private static final int ALPHA_SHIFT = 24;
    /** Mask of the color channels of a pixel. */
    private static final int RGB = 0xFFFFFF;
    /** Color channels of a pixel. */
    private static final int CHANNELS = 3;
    /** Twice the maximum value of a channel: the divisor of a product rounded half up. */
    private static final int DOUBLE_MAX = 510;
    /** Largest translation of an entry drawn by the fast path, in pixels: far beyond any frame, within an int. */
    private static final double NEAR = 1.0e9;

    /**
     * Lays a translucent color over a frame pixel: each channel {@code s * a + d * (1 - a)}, rounded half up.
     *
     * @param target The frame pixel.
     * @param source The color.
     * @param alpha The opacity of the color, in {@code [0, 255]}.
     * @return The frame pixel.
     */
    static int over(int target, int source, int alpha)
    {
        final int kept = CHANNEL - alpha;
        int result = 0;
        for (int shift = 0; shift <= RED_SHIFT; shift += CHANNEL_BITS)
        {
            final int sum = (source >> shift & CHANNEL) * alpha + (target >> shift & CHANNEL) * kept;
            result |= (sum * 2 + CHANNEL) / DOUBLE_MAX << shift;
        }
        return result;
    }

    /** Mapping of the pixels to the texels of the entry drawn. */
    private final AwtSampler sampler = new AwtSampler();
    /** Transform of an entry that is only translated, on whole pixels. */
    private final AffineTransform snapped = new AffineTransform();
    /** Tint of the entry drawn, per channel from blue to red, in {@code [0, 255]}. */
    private final double[] tint = new double[CHANNELS];
    /** Logical frame width in pixels. */
    private final int width;
    /** Logical frame height in pixels. */
    private final int height;
    /** Pixels of the logical frame, {@code null} until the first entry with a raster. */
    private int[] frame;
    /** Pixels of the texture of the entry drawn. */
    private int[] texels;
    /** Width of the texture of the entry drawn. */
    private int textureWidth;
    /** First column of the source rectangle of the entry drawn inside its texture. */
    private int sourceLeft;
    /** Column after the last one of the source rectangle of the entry drawn inside its texture. */
    private int sourceRight;
    /** First row of the source rectangle of the entry drawn inside its texture. */
    private int sourceTop;
    /** Row after the last one of the source rectangle of the entry drawn inside its texture. */
    private int sourceBottom;
    /** Slots of the index map of the entry drawn. */
    private byte[] slots;
    /** Left edge of the rectangle of the index map, in texture pixels. */
    private int mapX;
    /** Top edge of the rectangle of the index map, in texture pixels. */
    private int mapY;
    /** Width of the rectangle of the index map. */
    private int mapWidth;
    /** Height of the rectangle of the index map. */
    private int mapHeight;
    /** Colors of the line palette of the entry drawn, line by line. */
    private int[] palette;
    /** Number of colors per line of the palette. */
    private int colors;
    /** Last line of the palette. */
    private int lastLine;
    /** Step of a texel index from a row of the entry drawn to the next: the texture width, negative when flipped. */
    private int texelStep;
    /** Step of a slot index from a row of the entry drawn to the next: the map width, negative when flipped. */
    private int slotStep;
    /** Tint alpha times alpha of the entry drawn, in {@code [0, 1]}. */
    private double opacity;
    /** Blend mode of the entry drawn. */
    private BlendMode mode;

    /**
     * Creates the rasters of a logical frame.
     *
     * @param width The logical frame width in pixels.
     * @param height The logical frame height in pixels.
     */
    AwtRaster(int width, int height)
    {
        this.width = width;
        this.height = height;
    }

    /**
     * Draws an entry with its raster, if it has one that applies: an index map and a line palette alive, of the same
     * number of colors.
     *
     * @param command The entry, its texture alive.
     * @param transform The transform of its colors, from its source rectangle to the frame.
     * @param textures The textures.
     * @param image The image of the logical frame, {@link BufferedImage#TYPE_INT_RGB}.
     * @return {@code true} if the entry was drawn here, {@code false} if it has no raster that applies and is left to
     *         be drawn without one.
     */
    boolean draw(RenderCommand command, AffineTransform transform, AwtTextures textures, BufferedImage image)
    {
        final int indexMap = command.getIndexMap();
        final int linePalette = command.getLinePalette();
        final boolean applies = textures.isIndexMap(indexMap)
                                && textures.isLinePalette(linePalette)
                                && textures.getColors(indexMap) == textures.getColors(linePalette);
        if (applies)
        {
            if (frame == null)
            {
                frame = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
            }
            read(command, textures);
            drawEntry(command, place(command, transform), textures.getHeight(command.getTexture()));
            texels = null;
            slots = null;
            palette = null;
        }
        return applies;
    }

    /**
     * Returns the transform the pixels of an entry are mapped with. An entry that is only translated, not rotated and
     * of scale {@code 1} on both axes, is placed as Java2D places it without raster: on the whole pixel nearest to
     * its translation, a half going up, so that it covers the same pixels with and without raster at any position.
     *
     * @param command The entry.
     * @param transform The transform of its colors, from its source rectangle to the frame.
     * @return The transform to map its pixels with: the one given, or its translation on whole pixels.
     */
    private AffineTransform place(RenderCommand command, AffineTransform transform)
    {
        AffineTransform placed = transform;
        if (isUnit(command) && command.getScaleX() > 0.0F && command.getScaleY() > 0.0F)
        {
            snapped.setToTranslation(Math.floor(transform.getTranslateX() + HALF),
                                     Math.floor(transform.getTranslateY() + HALF));
            placed = snapped;
        }
        return placed;
    }

    /**
     * Draws the entry read, by the fast path when it allows it.
     *
     * @param command The entry.
     * @param transform The transform of its colors, from its source rectangle to the frame.
     * @param textureHeight The height of its texture.
     */
    private void drawEntry(RenderCommand command, AffineTransform transform, int textureHeight)
    {
        final double translateX = transform.getTranslateX();
        final double translateY = transform.getTranslateY();
        if (isPlain(command) && isUnit(command) && isCovered() && isNear(translateX, translateY))
        {
            drawRows(command, translateX, translateY);
        }
        else if (sampler.prepare(command, transform, textureWidth, textureHeight, width, height))
        {
            drawPixels(command);
        }
    }

    /**
     * Reads the resources of an entry.
     *
     * @param command The entry, its texture, its index map and its line palette alive.
     * @param textures The textures.
     */
    private void read(RenderCommand command, AwtTextures textures)
    {
        final int texture = command.getTexture();
        texels = textures.getPixels(texture);
        textureWidth = textures.getWidth(texture);
        sourceLeft = Math.max(command.getSourceX(), 0);
        sourceRight = Math.min(command.getSourceX() + command.getSourceWidth(), textureWidth);
        sourceTop = Math.max(command.getSourceY(), 0);
        sourceBottom = Math.min(command.getSourceY() + command.getSourceHeight(), textures.getHeight(texture));
        final int indexMap = command.getIndexMap();
        slots = textures.getSlots(indexMap);
        mapX = textures.getOriginX(indexMap);
        mapY = textures.getOriginY(indexMap);
        mapWidth = textures.getWidth(indexMap);
        mapHeight = textures.getHeight(indexMap);
        final int linePalette = command.getLinePalette();
        palette = textures.getPixels(linePalette);
        colors = textures.getColors(linePalette);
        lastLine = textures.getHeight(linePalette) - 1;
    }

    /**
     * Tells whether an entry is drawn as its texels are: without tint, at full opacity, over the frame.
     *
     * @param command The entry.
     * @return {@code true} if it is.
     */
    private static boolean isPlain(RenderCommand command)
    {
        return command.getTint() == CommandBuffer.NO_TINT
               && Float.compare(command.getAlpha(), 1.0F) == 0
               && command.getBlend() == BlendMode.NORMAL;
    }

    /**
     * Tells whether an entry is drawn texel for pixel: not rotated, with a scale of {@code 1} or {@code -1} on each
     * axis once multiplied by the zoom of its viewport (ADR-0351).
     *
     * @param command The entry.
     * @return {@code true} if it is.
     */
    private static boolean isUnit(RenderCommand command)
    {
        final double zoom = command.getViewportZoom();
        return Float.compare(Math.abs(command.getRotation()), 0.0F) == 0
               && Double.compare(Math.abs(command.getScaleX() * zoom), 1.0) == 0
               && Double.compare(Math.abs(command.getScaleY() * zoom), 1.0) == 0;
    }

    /**
     * Tells whether the source rectangle of the entry read inside its texture lies inside the rectangle of its index
     * map.
     *
     * @return {@code true} if every texel the entry draws has a slot.
     */
    private boolean isCovered()
    {
        final boolean columns = sourceLeft >= mapX && sourceRight <= mapX + mapWidth;
        return columns && sourceTop >= mapY && sourceBottom <= mapY + mapHeight;
    }

    /**
     * Tells whether the place of an entry on the frame is a number whole steps can be computed from.
     *
     * @param translateX The horizontal translation of its transform.
     * @param translateY The vertical translation of its transform.
     * @return {@code true} if both are within {@link #NEAR} pixels of the frame; {@code false} beyond, and for a
     *         translation that is not a number.
     */
    private static boolean isNear(double translateX, double translateY)
    {
        return Math.abs(translateX) <= NEAR && Math.abs(translateY) <= NEAR;
    }

    /**
     * Returns the texel the pixel {@code 0} shows along an axis, for an entry drawn texel for pixel: the pixel
     * {@code i} then shows this texel plus {@code i}, or minus {@code i} for a mirrored or flipped entry, whatever the
     * fraction of its position, since the center of each pixel is mapped.
     *
     * @param source The edge of the source rectangle of the entry along the axis.
     * @param translate The translation of its transform along the axis.
     * @param ascending {@code true} if the texels follow the pixels, {@code false} if they go against them.
     * @return The texel in the texture, maybe outside the source rectangle.
     */
    private static long base(int source, double translate, boolean ascending)
    {
        return source + (long) Math.floor(ascending ? HALF - translate : translate - HALF);
    }

    /**
     * Returns the first pixel that shows a texel of a range, along an axis walked with a whole step.
     *
     * @param base The texel the pixel {@code 0} shows.
     * @param low The first texel of the range.
     * @param high The texel after the last one of the range.
     * @param ascending {@code true} if the texels follow the pixels, {@code false} if they go against them.
     * @param clipStart The first pixel that may be drawn.
     * @param clipEnd The pixel after the last one that may be drawn, after {@code clipStart}.
     * @return The first pixel, in {@code [clipStart, clipEnd]}.
     */
    private static int first(long base, int low, int high, boolean ascending, int clipStart, int clipEnd)
    {
        return Math.clamp(ascending ? low - base : base - high + 1, clipStart, clipEnd);
    }

    /**
     * Returns the pixel after the last one that shows a texel of a range, along an axis walked with a whole step.
     *
     * @param base The texel the pixel {@code 0} shows.
     * @param low The first texel of the range.
     * @param high The texel after the last one of the range.
     * @param ascending {@code true} if the texels follow the pixels, {@code false} if they go against them.
     * @param clipStart The first pixel that may be drawn.
     * @param clipEnd The pixel after the last one that may be drawn, after {@code clipStart}.
     * @return The pixel after the last one, in {@code [clipStart, clipEnd]}.
     */
    private static int end(long base, int low, int high, boolean ascending, int clipStart, int clipEnd)
    {
        return Math.clamp(ascending ? high - base : base - low + 1, clipStart, clipEnd);
    }

    /**
     * Draws the entry read row by row, walking its texels with whole steps: the fast path. The texel of a pixel is
     * the texel of the pixel {@code 0} plus or minus its column and its row, so that the place of the entry is
     * computed once and nothing but additions per row.
     *
     * @param command The entry, drawn texel for pixel.
     * @param translateX The horizontal translation of its transform.
     * @param translateY The vertical translation of its transform.
     */
    private void drawRows(RenderCommand command, double translateX, double translateY)
    {
        final int clipLeft = Math.max(command.getViewportX(), 0);
        final int clipRight = (int) Math.min((long) command.getViewportX() + command.getViewportWidth(), width);
        final int clipTop = Math.max(command.getViewportY(), 0);
        final int clipBottom = (int) Math.min((long) command.getViewportY() + command.getViewportHeight(), height);
        if (clipLeft < clipRight && clipTop < clipBottom)
        {
            final boolean forward = command.getScaleX() > 0.0F;
            final boolean down = command.getScaleY() > 0.0F;
            final long columnBase = base(command.getSourceX(), translateX, forward);
            final long rowBase = base(command.getSourceY(), translateY, down);
            final int left = first(columnBase, sourceLeft, sourceRight, forward, clipLeft, clipRight);
            final int count = end(columnBase, sourceLeft, sourceRight, forward, clipLeft, clipRight) - left;
            final int top = first(rowBase, sourceTop, sourceBottom, down, clipTop, clipBottom);
            final int bottom = end(rowBase, sourceTop, sourceBottom, down, clipTop, clipBottom);
            final int column = (int) (forward ? columnBase + left : columnBase - left);
            final int row = (int) (down ? rowBase + top : rowBase - top);
            texelStep = down ? textureWidth : -textureWidth;
            slotStep = down ? mapWidth : -mapWidth;
            if (forward)
            {
                drawForward(top, bottom, left, count, row * textureWidth + column, slot(row, column));
            }
            else
            {
                drawBackward(top, bottom, left, count, row * textureWidth + column, slot(row, column));
            }
        }
    }

    /**
     * Returns the index of the slot of a texel in the index map of the entry read.
     *
     * @param row The row of the texel in the texture.
     * @param column The column of the texel in the texture.
     * @return The index of its slot.
     */
    private int slot(int row, int column)
    {
        return (row - mapY) * mapWidth + column - mapX;
    }

    /**
     * Draws the rows of the entry read, its texel columns following its pixel columns. In a row, every index but the
     * one of the palette grows by one per pixel, so that the range checks of the arrays are made once per row; from a
     * row to the next, each index moves by the whole step set for the entry.
     *
     * @param top The first frame line.
     * @param bottom The frame line after the last one; nothing is drawn when it is not after {@code top}.
     * @param left The column of the first pixel of each row.
     * @param count The number of pixels of each row; nothing is drawn when it is not positive.
     * @param firstTexel The index of the first texel of the first row in the texture.
     * @param firstSlot The index of the slot of that texel in the index map.
     */
    private void drawForward(int top, int bottom, int left, int count, int firstTexel, int firstSlot)
    {
        final int[] source = texels;
        final byte[] map = slots;
        final int[] table = palette;
        final int[] pixels = frame;
        int texel = firstTexel;
        int slot = firstSlot;
        int target = top * width + left;
        for (int line = top; line < bottom; line++)
        {
            final int base = Math.min(line, lastLine) * colors - 1;
            for (int i = 0; i < count; i++)
            {
                final int color = source[texel + i];
                final int alpha = color >>> ALPHA_SHIFT;
                if (alpha == CHANNEL)
                {
                    final int index = map[slot + i] & CHANNEL;
                    pixels[target + i] = index == 0 ? color : table[base + index];
                }
                else if (alpha != 0)
                {
                    final int index = map[slot + i] & CHANNEL;
                    pixels[target + i] = over(pixels[target + i], index == 0 ? color : table[base + index], alpha);
                }
            }
            texel += texelStep;
            slot += slotStep;
            target += width;
        }
    }

    /**
     * Draws the rows of the entry read, its texel columns going against its pixel columns: a mirrored entry.
     *
     * @param top The first frame line.
     * @param bottom The frame line after the last one; nothing is drawn when it is not after {@code top}.
     * @param left The column of the first pixel of each row.
     * @param count The number of pixels of each row; nothing is drawn when it is not positive.
     * @param firstTexel The index of the first texel of the first row in the texture, the last one of its row of
     *            texels.
     * @param firstSlot The index of the slot of that texel in the index map.
     */
    private void drawBackward(int top, int bottom, int left, int count, int firstTexel, int firstSlot)
    {
        final int[] source = texels;
        final byte[] map = slots;
        final int[] table = palette;
        final int[] pixels = frame;
        int texel = firstTexel;
        int slot = firstSlot;
        int target = top * width + left;
        for (int line = top; line < bottom; line++)
        {
            final int base = Math.min(line, lastLine) * colors - 1;
            for (int i = 0; i < count; i++)
            {
                final int color = source[texel - i];
                final int alpha = color >>> ALPHA_SHIFT;
                if (alpha == CHANNEL)
                {
                    final int index = map[slot - i] & CHANNEL;
                    pixels[target + i] = index == 0 ? color : table[base + index];
                }
                else if (alpha != 0)
                {
                    final int index = map[slot - i] & CHANNEL;
                    pixels[target + i] = over(pixels[target + i], index == 0 ? color : table[base + index], alpha);
                }
            }
            texel += texelStep;
            slot += slotStep;
            target += width;
        }
    }

    /**
     * Draws the entry read pixel by pixel through the inverse of its transform, with its tint, its opacity and its
     * blend mode: the general path.
     *
     * @param command The entry.
     */
    private void drawPixels(RenderCommand command)
    {
        final int argb = command.getTint();
        for (int channel = 0; channel < CHANNELS; channel++)
        {
            tint[channel] = argb >> channel * CHANNEL_BITS & CHANNEL;
        }
        opacity = (argb >>> ALPHA_SHIFT) / CHANNEL_MAX * command.getAlpha();
        mode = command.getBlend();
        for (int line = sampler.getStartY(); line < sampler.getEndY(); line++)
        {
            final int base = Math.min(line, lastLine) * colors - 1;
            for (int column = sampler.getStartX(); column < sampler.getEndX(); column++)
            {
                if (sampler.locate(column, line))
                {
                    drawPixel(line * width + column, sampler.getTexelX(), sampler.getTexelY(), base);
                }
            }
        }
    }

    /**
     * Combines a texel of the entry read with a frame pixel.
     *
     * @param target The index of the pixel in the frame.
     * @param x The column of the texel in the texture.
     * @param y The row of the texel in the texture.
     * @param base The index before the first color of the line of the pixel in the palette.
     */
    private void drawPixel(int target, int x, int y, int base)
    {
        final int color = texels[y * textureWidth + x];
        final double alpha = (color >>> ALPHA_SHIFT) / CHANNEL_MAX * opacity;
        if (alpha > 0.0)
        {
            final int column = x - mapX;
            final int row = y - mapY;
            final boolean mapped = column >= 0 && column < mapWidth && row >= 0 && row < mapHeight;
            final int index = mapped ? slots[row * mapWidth + column] & CHANNEL : 0;
            final int source = index == 0 ? color : palette[base + index];
            final int pixel = frame[target];
            int result = 0;
            for (int channel = 0; channel < CHANNELS; channel++)
            {
                final int shift = channel * CHANNEL_BITS;
                final double tinted = (source >> shift & CHANNEL) * tint[channel] / CHANNEL_MAX;
                result |= (int) (blend(pixel >> shift & CHANNEL, tinted, alpha) + HALF) << shift;
            }
            frame[target] = result & RGB;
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
