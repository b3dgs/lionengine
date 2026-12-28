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
package com.b3dgs.lionengine.scenery;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.IndexMap;
import com.b3dgs.lionengine.graphics.LinePalette;
import com.b3dgs.lionengine.graphics.RasterPalette;
import com.b3dgs.lionengine.graphics.Sprite;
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
 * ({@code CameraView.getPixelX} and {@code getPixelY}). The top-left corner of the image is drawn at
 * {@code x = offsetX - scrollX * factorX + driftX} and {@code y = offsetY + scrollY * factorY - driftY}, each rounded
 * down to a whole pixel, Y down on screen: a factor of {@code 0} keeps the layer still, {@code 1} moves it with the
 * world, {@code 0.5} at half the speed. The drift is the distance accumulated by {@link #update(double)} at the drift
 * speed, in pixels per second (X to the right, Y up), for clouds moving by themselves. On an axis that repeats, the
 * image is drawn as many times as needed side by side to cover the frame; on the other axis, once.
 * </p>
 *
 * <p>
 * Defaults: factors {@code 1}, offset {@code (0, 0)}, no drift, repeated on X only, layer {@code 0}. The layer refers
 * to its image and does not own it: the caller keeps it loaded while the layer draws and releases it. Rendering adds
 * commands only and allocates nothing once the buffer fits the frame. Runtime thread only, in the render phase for
 * {@link #render(CommandBuffer, double, double, int, int)}; {@link #update(double)} with the frame time keeps the
 * drift moving during a pause, with the step time stops it.
 * </p>
 *
 * <p>
 * <b>By depth.</b> {@link #render(CommandBuffer, Projection, double)} draws the layer at a distance from the camera of
 * a {@link Projection}, in meters, X to the right and Y up: on both axes it follows that camera by the factor
 * {@code f = projection.getScaleAtDistance(distance)}, the scale of a sprite at that distance, in place of the factors
 * of {@link #setFactor(double, double)} and of the bands. Its top-left corner is at
 * {@code x = offsetX + (vanishingX - frameWidth / 2) - cameraX * pixelsPerUnit * f + driftX} and
 * {@code y = offsetY + (vanishingY - frameHeight / 2) + cameraY * pixelsPerUnit * f - driftY}, each rounded down to a
 * whole pixel: with the camera at the world origin and the vanishing point at the center of the frame, the layer is
 * where its offset puts it; it follows the vanishing point; and it moves with the sprites of a {@link DepthLayer} that
 * are as far as it is. The image keeps its size, repeats and drifts as above, over the frame of the projection.
 * </p>
 *
 * <p>
 * <b>With a palette per line.</b> {@link #setRaster(IndexMap, LinePalette)} recolors the image line by line of the
 * frame, as a sprite is, in both renderings: a background whose colors change with the hour (REQ-RASTER-010,
 * ADR-0505).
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
    /** Sprite of the image, which is never drawn: it checks and holds the raster of the layer as a sprite does. */
    private final Sprite raster;
    /** Part of the horizontal scroll followed. */
    private double factorX = 1.0;
    /** Part of the vertical scroll followed. */
    private double factorY = 1.0;
    /** Horizontal position of the image at no scroll, in pixels. */
    private double offsetX;
    /** Vertical position of the image at no scroll, in pixels, Y down. */
    private double offsetY;
    /** Horizontal drift speed, in pixels per second. */
    private double driftX;
    /** Vertical drift speed, in pixels per second, Y up. */
    private double driftY;
    /** Horizontal distance drifted, in pixels. */
    private double movedX;
    /** Vertical distance drifted, in pixels, Y up. */
    private double movedY;
    /** {@code true} to repeat on X. */
    private boolean repeatX = true;
    /** {@code true} to repeat on Y. */
    private boolean repeatY;
    /** Render layer. */
    private int layer;
    /** Rows of each band of the image, from its top; empty for none. */
    private int[] bandLines = new int[0];
    /** Part of the horizontal scroll each band follows. */
    private double[] bandFactors = new double[0];
    /** Tint of the commands, {@code 0xAARRGGBB}. */
    private int tint = CommandBuffer.NO_TINT;
    /** Area the repeated image covers in the rendering that runs. */
    private final CoveredArea area = new CoveredArea();
    /** Opacity of the commands, in {@code [0, 1]}. */
    private float alpha = 1.0F;

    /**
     * Creates a layer over an image.
     *
     * @param image The image, kept loaded by the caller.
     * @throws IllegalArgumentException If the image is {@code null}.
     * @throws IllegalStateException If the image is released.
     */
    public ParallaxLayer(Image image)
    {
        Checks.notNull(image, "Image");
        this.image = image;
        raster = new Sprite(image);
    }

    /**
     * Returns the image of the layer, to bake its index map for {@link #setRaster(IndexMap, LinePalette)}.
     *
     * @return The image given to the constructor, still owned by who loaded it: the caller of this method does not
     *         release it.
     */
    public Image getImage()
    {
        return image;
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
        Checks.finite(x, y, "Factor");
        factorX = x;
        factorY = y;
    }

    /**
     * Returns the part of the horizontal scroll the layer follows.
     *
     * @return The part, {@code 1} by default.
     */
    public double getFactorX()
    {
        return factorX;
    }

    /**
     * Returns the part of the vertical scroll the layer follows.
     *
     * @return The part, {@code 1} by default.
     */
    public double getFactorY()
    {
        return factorY;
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
        Checks.finite(x, y, "Offset");
        offsetX = x;
        offsetY = y;
    }

    /**
     * Returns the left edge of the image at no scroll and no drift.
     *
     * @return The position, in pixels, {@code 0} by default.
     */
    public double getOffsetX()
    {
        return offsetX;
    }

    /**
     * Returns the top edge of the image at no scroll and no drift.
     *
     * @return The position, in pixels, Y down, {@code 0} by default.
     */
    public double getOffsetY()
    {
        return offsetY;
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
        Checks.finite(x, y, "Drift");
        driftX = x;
        driftY = y;
    }

    /**
     * Returns the horizontal drift speed, not the distance drifted.
     *
     * @return The speed, in pixels per second, positive to the right, {@code 0} by default.
     */
    public double getDriftX()
    {
        return driftX;
    }

    /**
     * Returns the vertical drift speed, not the distance drifted.
     *
     * @return The speed, in pixels per second, positive up, {@code 0} by default.
     */
    public double getDriftY()
    {
        return driftY;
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
     * Tells whether the image repeats on X.
     *
     * @return {@code true} to repeat side by side, the default.
     */
    public boolean isRepeatX()
    {
        return repeatX;
    }

    /**
     * Tells whether the image repeats on Y.
     *
     * @return {@code true} to repeat one above the other; {@code false} by default.
     */
    public boolean isRepeatY()
    {
        return repeatY;
    }

    /**
     * Sets the bands of the image: it is cut into horizontal bands from its top, each following its own part of the
     * horizontal scroll in {@link #render(CommandBuffer, double, double, int, int)}, so that the near rows of one
     * image move faster than the far ones; the rows under the last band follow the horizontal factor of the layer
     * (ADR-0461). The bands follow the vertical factor, the offset and the drift of the layer. The rendering for a
     * projection ignores them.
     *
     * <p>
     * The values are copied into the arrays of the layer, which are replaced only when the number of bands changes,
     * so that as many bands allocate nothing.
     * </p>
     *
     * @param lines The rows of each band, each positive (never {@code null}); empty for none.
     * @param factors The part of the horizontal scroll each band follows, as many as the bands, each finite (never
     *            {@code null}): {@code 0} still, {@code 1} with the world.
     * @throws IllegalArgumentException If an array is {@code null}, there are not as many factors as bands, a band has
     *             no row or a factor is not finite; nothing is changed.
     */
    public void setBands(int[] lines, double[] factors)
    {
        checkBands(lines, factors);
        if (bandLines.length != lines.length)
        {
            bandLines = new int[lines.length];
            bandFactors = new double[lines.length];
        }
        System.arraycopy(lines, 0, bandLines, 0, lines.length);
        System.arraycopy(factors, 0, bandFactors, 0, lines.length);
    }

    /**
     * Returns the number of bands the image is cut into.
     *
     * @return The number of bands, {@code 0} by default.
     */
    public int getBandCount()
    {
        return bandLines.length;
    }

    /**
     * Returns the rows of a band of the image.
     *
     * @param band The band, from the top of the image, in {@code [0, getBandCount())}.
     * @return The number of rows, positive.
     * @throws IndexOutOfBoundsException If there is no such band.
     */
    public int getBandLines(int band)
    {
        return bandLines[band];
    }

    /**
     * Returns the part of the horizontal scroll a band of the image follows.
     *
     * @param band The band, from the top of the image, in {@code [0, getBandCount())}.
     * @return The part.
     * @throws IndexOutOfBoundsException If there is no such band.
     */
    public double getBandFactor(int band)
    {
        return bandFactors[band];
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
     * Advances the drift.
     *
     * @param seconds The elapsed time, in seconds, finite and at least {@code 0}.
     * @throws IllegalArgumentException If the time is negative or not finite.
     */
    public void update(double seconds)
    {
        Checks.notNegative(seconds, "Elapsed time");
        movedX = wrap(movedX + driftX * seconds, image.getWidth());
        movedY = wrap(movedY + driftY * seconds, image.getHeight());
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
     * @throws IllegalStateException If the image or the raster is released; nothing is drawn.
     */
    public void render(CommandBuffer commands, double scrollX, double scrollY, int width, int height)
    {
        render(commands, scrollX, scrollY, width, height, 0, 0);
    }

    /**
     * Draws the layer over the frame and a margin around it, for a view that is turned: its corners show places outside
     * the frame (ADR-0557, REQ-CAM-012). The image is where
     * {@link #render(CommandBuffer, double, double, int, int)} puts it, repeated further on the axes that repeat; the
     * margins are those of the view of the camera ({@code CameraView.getMarginX()} and {@code getMarginY()}),
     * {@code 0} when it is not turned.
     *
     * @param commands The render commands of the frame.
     * @param scrollX The left edge of the view, in pixels, finite.
     * @param scrollY The bottom edge of the view, in pixels, Y up, finite.
     * @param width The width of the frame, in pixels, positive.
     * @param height The height of the frame, in pixels, positive.
     * @param marginX The pixels also covered on the left and on the right of the frame, zero or positive.
     * @param marginY The pixels also covered over and under the frame, zero or positive.
     * @throws IllegalArgumentException If the commands are {@code null}, a scroll is not finite, a size not positive or
     *             a margin negative.
     * @throws IllegalStateException If the image or the raster is released; nothing is drawn.
     */
    public void render(CommandBuffer commands,
                       double scrollX,
                       double scrollY,
                       int width,
                       int height,
                       int marginX,
                       int marginY)
    {
        checkFrame(commands, scrollX, scrollY, width, height);
        area.set(width, height, marginX, marginY);
        final int top = (int) Math.floor(offsetY + scrollY * factorY - movedY);
        final int imageHeight = image.getHeight();
        int row = 0;
        for (int i = 0; i < bandLines.length && row < imageHeight; i++)
        {
            final int end = Math.min(imageHeight, row + bandLines[i]);
            draw(commands, getLeft(scrollX, bandFactors[i]), top, row, end);
            row = end;
        }
        if (row < imageHeight)
        {
            draw(commands, getLeft(scrollX, factorX), top, row, imageHeight);
        }
    }

    /**
     * Draws the layer at a distance, for the camera of a projection: its parallax is the scale the projection gives to
     * that distance, on both axes, and it follows the vanishing point. The factors and the bands are not used.
     *
     * @param commands The render commands of the frame.
     * @param projection The projection, its camera set for the frame.
     * @param distance The distance of the layer from the camera of the projection, in meters, positive and finite: the
     *            farther, the less the layer moves when the camera does.
     * @throws IllegalArgumentException If an argument is {@code null} or the distance is not positive and finite;
     *             nothing is drawn.
     * @throws IllegalStateException If the image or the raster is released; nothing is drawn.
     */
    public void render(CommandBuffer commands, Projection projection, double distance)
    {
        Checks.notNull(commands, NAME_COMMANDS);
        Checks.notNull(projection, "Projection");
        Checks.positive(distance, "Distance");
        final int width = projection.getFrameWidth();
        final int height = projection.getFrameHeight();
        // The order of the projection: the offset of a point, times its scale, times the pixels per unit.
        final double follow = projection.getScaleAtDistance(distance);
        final double pixels = projection.getPixelsPerUnit();
        final double centerX = projection.getVanishingX() - width * HALF;
        final double centerY = projection.getVanishingY() - height * HALF;
        final int left = (int) Math.floor(offsetX + centerX - projection.getCameraX() * follow * pixels + movedX);
        final int top = (int) Math.floor(offsetY + centerY + projection.getCameraY() * follow * pixels - movedY);
        area.set(width, height, 0, 0);
        draw(commands, left, top, 0, image.getHeight());
    }

    /**
     * Sets the tint of the commands of the layer, multiplied with the colors and the opacity of the image: the color of
     * the hour for a layer of a background ({@link ThemeView#getTintColor(String)}), its opacity by the alpha of the
     * tint. A new definition of the background keeps it.
     *
     * @param argb The tint, packed {@code 0xAARRGGBB}; {@link CommandBuffer#NO_TINT} for none.
     */
    public void setTint(int argb)
    {
        tint = argb;
    }

    /**
     * Returns the tint of the commands of the layer.
     *
     * @return The tint, {@code 0xAARRGGBB}, {@link CommandBuffer#NO_TINT} by default.
     */
    public int getTint()
    {
        return tint;
    }

    /**
     * Sets the raster of the commands of the layer, with the meaning of
     * {@link Sprite#setRaster(IndexMap, LinePalette)}: each pixel whose color is a source color of the palette takes
     * the color the line palette holds for the line of the frame it is drawn on, whatever the scroll, the band and
     * the copy; then the tint applies. The index map is the one of {@link #getImage()}
     * ({@link ImageCache#bakeIndexMap(Image, RasterPalette)}). The palette of a theme, a fade or a cycle that changes
     * the same source colors ({@link ThemeView#getLinePalette()}) gives the layer the colors of the hour. The layer
     * releases nothing, and a new definition of the background keeps the raster.
     *
     * @param indexMap The index map, or {@code null} with a {@code null} line palette for no raster.
     * @param linePalette The line palette, or {@code null} with a {@code null} index map for no raster.
     * @throws IllegalArgumentException If only one of the two is {@code null}, if the index map is not of the size of
     *             the image or not at its place in its texture, or if it does not have as many colors as the line
     *             palette; nothing is changed.
     * @throws IllegalStateException If the image or the index map is released or the line palette is closed; nothing
     *             is changed.
     */
    public void setRaster(IndexMap indexMap, LinePalette linePalette)
    {
        raster.setRaster(indexMap, linePalette);
    }

    /**
     * Returns the index map of the raster.
     *
     * @return The index map, owned by the code that baked it, or {@code null} for none, the default.
     */
    public IndexMap getIndexMap()
    {
        return raster.getIndexMap();
    }

    /**
     * Returns the line palette of the raster.
     *
     * @return The line palette, owned by the code that created it, or {@code null} for none, the default.
     */
    public LinePalette getLinePalette()
    {
        return raster.getLinePalette();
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
        return (int) Math.floor(offsetX - scrollX * factor + movedX);
    }

    /**
     * Adds the commands of rows of the image from a position, repeated over the frame on the axes that repeat.
     *
     * @param commands The render commands of the frame.
     * @param left The horizontal position of the image, in pixels.
     * @param top The vertical position of the top edge of the image, in pixels, Y down.
     * @param fromRow The first row of the image drawn.
     * @param toRow The row after the last one drawn, after {@code fromRow}.
     */
    private void draw(CommandBuffer commands, int left, int top, int fromRow, int toRow)
    {
        final int imageWidth = image.getWidth();
        final int imageHeight = image.getHeight();
        final IndexMap indexMap = raster.getIndexMap();
        final int slots = indexMap == null ? CommandBuffer.NO_RASTER : indexMap.getHandle();
        final int colors = indexMap == null ? CommandBuffer.NO_RASTER : raster.getLinePalette().getHandle();
        final int rows = toRow - fromRow;
        final int firstX = first(repeatX, left, imageWidth, area.left);
        final int lastX = repeatX ? area.right : left + 1;
        final int firstY = first(repeatY, top, imageHeight, area.top);
        final int lastY = repeatY ? area.bottom : top + 1;
        for (int y = firstY; y < lastY; y += imageHeight)
        {
            final int rowY = y + fromRow;
            for (int x = firstX; x < lastX; x += imageWidth)
            {
                image.draw(commands, 0, fromRow, imageWidth, rows)
                     .position((float) x, (float) rowY)
                     .layer(layer)
                     .tint(tint)
                     .alpha(alpha)
                     .raster(slots, colors);
            }
        }
    }

    /**
     * Checks the bands of an image.
     *
     * @param lines The rows of each band.
     * @param factors The part of the horizontal scroll each band follows.
     * @throws IllegalArgumentException If they are refused.
     */
    private static void checkBands(int[] lines, double[] factors)
    {
        Checks.notNull(lines, "Lines");
        Checks.notNull(factors, "Factors");
        if (lines.length != factors.length)
        {
            throw new IllegalArgumentException("Bands: " + lines.length + " with factors: " + factors.length);
        }
        for (int i = 0; i < lines.length; i++)
        {
            if (lines[i] < 1 || !Double.isFinite(factors[i]))
            {
                throw new IllegalArgumentException("Band " + i + " refused: " + lines[i] + SEPARATOR + factors[i]);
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
        Checks.notNull(commands, NAME_COMMANDS);
        Checks.finite(scrollX, scrollY, "Scroll");
        Checks.positive(width, height, "Frame size");
    }

    /**
     * Returns the first position of the image on an axis: for a repeated image, the copy covering the area from
     * its edge.
     *
     * @param repeat {@code true} if the image repeats on the axis.
     * @param position A position of the image, in pixels.
     * @param size The size of the image, in pixels.
     * @param edge The left or the top edge of the area covered, in pixels.
     * @return The position, at or before the edge and less than one image from it when repeated.
     */
    private static int first(boolean repeat, int position, int size, int edge)
    {
        if (!repeat)
        {
            return position;
        }
        final int rest = Math.floorMod(position - edge, size);
        return rest > 0 ? edge + rest - size : edge;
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
}
