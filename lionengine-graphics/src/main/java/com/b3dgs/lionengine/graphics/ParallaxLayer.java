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

import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * A background layer drawn in parallax: an image that scrolls at a fraction of the camera, repeated to fill the frame,
 * optionally drifting by itself, for skies, mountains, clouds and forests behind a scrolling game (REQ-SPRITE-012,
 * ADR-0136); or a layer placed at a distance in a world with depth, whose parallax comes from that distance
 * (REQ-DEPTH-003, ADR-0250, ADR-0252).
 *
 * <p>
 * Units: pixels of the logical frame. The scroll given to {@link #render(CommandBuffer, double, double, int, int)} is
 * the position of the view, X to the right and Y up, as the pixel rectangle of a camera gives it
 * ({@code Camera.getPixelX} and {@code getPixelY}). The top-left corner of the image is drawn at
 * {@code x = offsetX - scrollX * factorX + driftX} and {@code y = offsetY + scrollY * factorY - driftY}, each rounded
 * down to a whole pixel, Y down on screen: a factor of {@code 0} keeps the layer still, {@code 1} moves it with the
 * world, {@code 0.5} at half the speed. The drift is the distance accumulated by {@link #advance(double)} at the drift
 * speed, in pixels per second (X to the right, Y up), for clouds moving by themselves. On an axis that repeats, the
 * image is drawn as many times as needed side by side to cover the frame; on the other axis, once.
 * </p>
 *
 * <p>
 * Defaults: factors {@code 1}, offset {@code (0, 0)}, no drift, repeated on X only, layer {@code 0}. The layer refers
 * to its image and does not own it: the caller keeps it loaded while the layer draws and releases it. Rendering adds
 * commands only and allocates nothing once the buffer fits the frame. Runtime thread only, in the render phase for
 * {@link #render(CommandBuffer, double, double, int, int)}; {@link #advance(double)} with the frame time keeps the
 * drift moving during a pause, with the step time stops it.
 * </p>
 *
 * <p>
 * <b>By depth.</b> A layer given a distance with {@link #setDepth(double)} is drawn with
 * {@link #render(CommandBuffer, Projection)} for the camera of a {@link Projection}, in meters, X to the right and Y
 * up: on both axes it follows that camera by the factor {@code f = projection.getScaleAtDistance(distance)}, the scale
 * of a sprite at that distance, in place of the factors of {@link #setFactor(double, double)}. Its top-left corner is
 * at {@code x = offsetX + (vanishingX - frameWidth / 2) - cameraX * pixelsPerUnit * f + driftX} and
 * {@code y = offsetY + (vanishingY - frameHeight / 2) + cameraY * pixelsPerUnit * f - driftY}, each rounded down to a
 * whole pixel: with the camera at the world origin and the vanishing point at the center of the frame, the layer is
 * where its offset puts it; it follows the vanishing point; and it moves with the sprites of a {@link DepthLayer}
 * that are as far as it is. The image keeps its size, repeats and drifts as above, over the frame of the projection.
 * </p>
 *
 * @since 11.0.0
 */
public final class ParallaxLayer
{
    /** Separator of two values in a message. */
    private static final String SEPARATOR = ", ";
    /** Name of the commands, for an error. */
    private static final String NAME_COMMANDS = "Commands";
    /** Half of a size. */
    private static final double HALF = 0.5;

    /** The image. */
    private final Image image;
    /** Part of the horizontal scroll followed. */
    private double factorX = 1.0;
    /** Part of the vertical scroll followed. */
    private double factorY = 1.0;
    /** Horizontal position of the image at no scroll, in pixels. */
    private double offsetX;
    /** Vertical position of the image at no scroll, in pixels, Y down. */
    private double offsetY;
    /** Horizontal drift speed, in pixels per second. */
    private double driftSpeedX;
    /** Vertical drift speed, in pixels per second, Y up. */
    private double driftSpeedY;
    /** Horizontal drift, in pixels. */
    private double driftX;
    /** Vertical drift, in pixels, Y up. */
    private double driftY;
    /** {@code true} to repeat on X. */
    private boolean repeatX = true;
    /** {@code true} to repeat on Y. */
    private boolean repeatY;
    /** Render layer. */
    private int layer;
    /** Distance from the camera of a projection, in meters, {@code 0} for none. */
    private double depth;
    /** Rows of each band of the image, from its top; empty for none. */
    private int[] bandLines = new int[0];
    /** Part of the horizontal scroll each band follows. */
    private double[] bandFactors = new double[0];
    /** Opacity of the commands, in {@code [0, 1]}. */
    private float alpha = 1.0F;

    /**
     * Creates a layer over an image.
     *
     * @param image The image, kept loaded by the caller.
     * @throws IllegalArgumentException If the image is {@code null}.
     */
    public ParallaxLayer(Image image)
    {
        if (image == null)
        {
            throw new IllegalArgumentException("Image is null");
        }
        this.image = image;
    }

    /**
     * Sets the parts of the scroll the layer follows.
     *
     * @param x The part of the horizontal scroll, finite: {@code 0} still, {@code 1} with the world.
     * @param y The part of the vertical scroll, finite.
     * @throws IllegalArgumentException If a value is not finite; nothing is changed.
     */
    public void setFactor(double x, double y)
    {
        checkFinite(x, y, "Factor");
        factorX = x;
        factorY = y;
    }

    /**
     * Sets the position of the image at no scroll and no drift.
     *
     * @param x The left edge, in pixels, finite.
     * @param y The top edge, in pixels, Y down, finite.
     * @throws IllegalArgumentException If a value is not finite; nothing is changed.
     */
    public void setOffset(double x, double y)
    {
        checkFinite(x, y, "Offset");
        offsetX = x;
        offsetY = y;
    }

    /**
     * Sets the drift speed.
     *
     * @param x The horizontal speed, in pixels per second, finite, positive to the right.
     * @param y The vertical speed, in pixels per second, finite, positive up.
     * @throws IllegalArgumentException If a value is not finite; nothing is changed.
     */
    public void setDrift(double x, double y)
    {
        checkFinite(x, y, "Drift");
        driftSpeedX = x;
        driftSpeedY = y;
    }

    /**
     * Sets the axes on which the image repeats.
     *
     * @param x {@code true} to repeat side by side on X.
     * @param y {@code true} to repeat one above the other on Y.
     */
    public void setRepeat(boolean x, boolean y)
    {
        repeatX = x;
        repeatY = y;
    }

    /**
     * Sets the render layer of the commands.
     *
     * @param layer The layer.
     */
    public void setLayer(int layer)
    {
        this.layer = layer;
    }

    /**
     * Returns the render layer.
     *
     * @return The layer, {@code 0} by default.
     */
    public int getLayer()
    {
        return layer;
    }

    /**
     * Places the layer at a distance from the camera of a projection, for
     * {@link #render(CommandBuffer, Projection)}: the farther, the less it moves when the camera does. The other
     * rendering ignores it.
     *
     * @param distance The distance, in meters, positive and finite.
     * @throws IllegalArgumentException If the distance is not positive and finite; nothing is changed.
     */
    public void setDepth(double distance)
    {
        if (!(distance > 0.0 && Double.isFinite(distance)))
        {
            throw new IllegalArgumentException("Depth not positive and finite: " + distance);
        }
        depth = distance;
    }

    /**
     * Returns the distance of the layer.
     *
     * @return The distance, in meters; {@code 0} when none was set.
     */
    public double getDepth()
    {
        return depth;
    }

    /**
     * Advances the drift.
     *
     * @param seconds The elapsed time, in seconds, finite and at least {@code 0}.
     * @throws IllegalArgumentException If the time is negative or not finite.
     */
    public void advance(double seconds)
    {
        if (!Double.isFinite(seconds) || seconds < 0.0)
        {
            throw new IllegalArgumentException("Elapsed time not positive and finite: " + seconds);
        }
        driftX = wrap(driftX + driftSpeedX * seconds, image.getWidth());
        driftY = wrap(driftY + driftSpeedY * seconds, image.getHeight());
    }

    /**
     * Draws the layer.
     *
     * @param commands The render commands of the frame.
     * @param scrollX The left edge of the view, in pixels, finite.
     * @param scrollY The bottom edge of the view, in pixels, Y up, finite.
     * @param width The width of the frame, in pixels, positive.
     * @param height The height of the frame, in pixels, positive.
     * @throws IllegalArgumentException If the commands are {@code null}, a scroll is not finite or a size not positive.
     */
    public void render(CommandBuffer commands, double scrollX, double scrollY, int width, int height)
    {
        checkFrame(commands, scrollX, scrollY, width, height);
        final int top = (int) Math.floor(offsetY + scrollY * factorY - driftY);
        final int imageHeight = image.getHeight();
        int row = 0;
        for (int i = 0; i < bandLines.length && row < imageHeight; i++)
        {
            final int end = Math.min(imageHeight, row + bandLines[i]);
            draw(commands, getLeft(scrollX, bandFactors[i]), top, row, end, width, height);
            row = end;
        }
        if (row < imageHeight)
        {
            draw(commands, getLeft(scrollX, factorX), top, row, imageHeight, width, height);
        }
    }

    /**
     * Draws the layer at its distance, for the camera of a projection: its parallax is the scale the projection
     * gives to that distance, on both axes, and it follows the vanishing point.
     *
     * @param commands The render commands of the frame.
     * @param projection The projection, its camera set for the frame.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If the layer has no distance ({@link #setDepth(double)}); nothing is drawn.
     */
    public void render(CommandBuffer commands, Projection projection)
    {
        ImageCache.checkNotNull(commands, NAME_COMMANDS);
        ImageCache.checkNotNull(projection, "Projection");
        if (depth <= 0.0)
        {
            throw new IllegalStateException("Layer without depth");
        }
        final int width = projection.getFrameWidth();
        final int height = projection.getFrameHeight();
        // The order of the projection: the offset of a point, times its scale, times the pixels per unit.
        final double follow = projection.getScaleAtDistance(depth);
        final double pixels = projection.getPixelsPerUnit();
        final double centerX = projection.getVanishingX() - width * HALF;
        final double centerY = projection.getVanishingY() - height * HALF;
        final int left = (int) Math.floor(offsetX + centerX - projection.getCameraX() * follow * pixels + driftX);
        final int top = (int) Math.floor(offsetY + centerY + projection.getCameraY() * follow * pixels - driftY);
        draw(commands, left, top, 0, image.getHeight(), width, height);
    }

    /**
     * Sets the bands of the image, for a background file: the image is cut into horizontal bands from its top, each
     * following its own part of the horizontal scroll in {@link #render(CommandBuffer, double, double, int, int)}; the
     * rows under the last band follow the factor of the layer. The rendering for a projection ignores them.
     *
     * <p>
     * The values are copied into the arrays of the layer, which are replaced only when the number of bands changes,
     * so that a new definition of as many bands allocates nothing.
     * </p>
     *
     * @param lines The rows of each band, each positive; empty for none.
     * @param factors The part of the horizontal scroll each band follows, as many as the bands.
     */
    void setBands(int[] lines, double[] factors)
    {
        if (bandLines.length != lines.length)
        {
            bandLines = new int[lines.length];
            bandFactors = new double[lines.length];
        }
        System.arraycopy(lines, 0, bandLines, 0, lines.length);
        System.arraycopy(factors, 0, bandFactors, 0, lines.length);
    }

    /**
     * Sets the opacity of the commands of the layer, for the fade of a theme.
     *
     * @param value The opacity, in {@code [0, 1]}.
     */
    void setAlpha(float value)
    {
        alpha = value;
    }

    /**
     * Returns the left edge of the image at a scroll for a part of the horizontal scroll.
     *
     * @param scrollX The left edge of the view, in pixels.
     * @param factor The part of the horizontal scroll followed.
     * @return The left edge, in pixels.
     */
    private int getLeft(double scrollX, double factor)
    {
        return (int) Math.floor(offsetX - scrollX * factor + driftX);
    }

    /**
     * Adds the commands of rows of the image from a position, repeated over the frame on the axes that repeat.
     *
     * @param commands The render commands of the frame.
     * @param left The horizontal position of the image, in pixels.
     * @param top The vertical position of the top edge of the image, in pixels, Y down.
     * @param fromRow The first row of the image drawn.
     * @param toRow The row after the last one drawn, after {@code fromRow}.
     * @param width The width of the frame, in pixels.
     * @param height The height of the frame, in pixels.
     */
    private void draw(CommandBuffer commands, int left, int top, int fromRow, int toRow, int width, int height)
    {
        final int imageWidth = image.getWidth();
        final int imageHeight = image.getHeight();
        final int sourceX = image.getTextureX();
        final int sourceY = image.getTextureY() + fromRow;
        final int rows = toRow - fromRow;
        final int firstX = first(repeatX, left, imageWidth);
        final int lastX = repeatX ? width : left + 1;
        final int firstY = first(repeatY, top, imageHeight);
        final int lastY = repeatY ? height : top + 1;
        for (int y = firstY; y < lastY; y += imageHeight)
        {
            final int rowY = y + fromRow;
            for (int x = firstX; x < lastX; x += imageWidth)
            {
                commands.add(image.getTexture(), sourceX, sourceY, imageWidth, rows)
                        .position((float) x, (float) rowY)
                        .layer(layer)
                        .alpha(alpha);
            }
        }
    }

    /**
     * Checks the arguments of a rendering.
     *
     * @param commands The render commands.
     * @param scrollX The left edge of the view.
     * @param scrollY The bottom edge of the view.
     * @param width The width of the frame.
     * @param height The height of the frame.
     * @throws IllegalArgumentException If the commands are {@code null}, a scroll is not finite or a size not positive.
     */
    private static void checkFrame(CommandBuffer commands, double scrollX, double scrollY, int width, int height)
    {
        if (commands == null)
        {
            throw new IllegalArgumentException("Commands are null");
        }
        checkFinite(scrollX, scrollY, "Scroll");
        if (width < 1 || height < 1)
        {
            throw new IllegalArgumentException("Frame size not positive: " + width + SEPARATOR + height);
        }
    }

    /**
     * Returns the first position of the image on an axis: for a repeated image, the copy covering the frame from
     * {@code 0}.
     *
     * @param repeat {@code true} if the image repeats on the axis.
     * @param position A position of the image, in pixels.
     * @param size The size of the image, in pixels.
     * @return The position, at or before {@code 0} and after {@code -size} when repeated.
     */
    private static int first(boolean repeat, int position, int size)
    {
        if (!repeat)
        {
            return position;
        }
        final int rest = Math.floorMod(position, size);
        return rest > 0 ? rest - size : 0;
    }

    /**
     * Keeps a drift within one image, so that it never grows without bound.
     *
     * @param drift The drift, in pixels.
     * @param size The size of the image, in pixels.
     * @return The drift modulo the size.
     */
    private static double wrap(double drift, int size)
    {
        final double wrapped = drift % size;
        return wrapped < 0.0 ? wrapped + size : wrapped;
    }

    /**
     * Checks that two values are finite.
     *
     * @param x The first value.
     * @param y The second value.
     * @param name The name of the values, for the error.
     * @throws IllegalArgumentException If a value is not finite.
     */
    private static void checkFinite(double x, double y, String name)
    {
        if (!Double.isFinite(x) || !Double.isFinite(y))
        {
            throw new IllegalArgumentException(name + " not finite: " + x + SEPARATOR + y);
        }
    }
}
