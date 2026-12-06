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

import java.awt.Canvas;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.awt.image.Raster;
import java.util.List;

import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.render.FrameSource;
import com.b3dgs.lionengine.render.OutputFilter;

/**
 * Frame capture of the AWT renderer (ADR-0199, REQ-FE-004, REQ-DISPLAY-010).
 *
 * <p>
 * {@link FrameSource#LOGICAL} copies the image of the logical frame. {@link FrameSource#SURFACE} draws the last
 * logical frame again, as the last present drew it on the canvas: the same bars, presentation geometry, effective
 * chain and filters, into an image of the surface size of the last present; the frame shown was handed to the buffer
 * strategy and cannot be read back. That image is made for the graphics configuration of the canvas, the kind of
 * image its buffers are, or in memory ({@link BufferedImage#TYPE_INT_RGB}) when the canvas has none (never shown,
 * headless); it is kept, with its graphics, while its size and configuration stay the same, so a capture allocates
 * nothing after the first one. The frame count does not reach a CPU filter (ADR-0131), so the second drawing gives the
 * pixels of the first. The pixels are written opaque, {@code 0xAARRGGBB}, row-major from the top-left corner. Thread:
 * the runtime thread.
 * </p>
 */
final class AwtCapture
{
    /** Opaque alpha. */
    private static final int OPAQUE = 0xFF000000;
    /** Message of a capture before the first present. */
    private static final String ERROR_NOT_PRESENTED = "No frame presented to capture";

    /**
     * Makes pixels opaque.
     *
     * @param pixels The pixels.
     * @param count The number of pixels.
     */
    private static void opaque(int[] pixels, int count)
    {
        for (int i = 0; i < count; i++)
        {
            pixels[i] |= OPAQUE;
        }
    }

    /**
     * Tells whether the pixels of an image are integers in the {@code 0xRRGGBB} order, copied as they are.
     *
     * @param image The image.
     * @return {@code true} for {@link BufferedImage#TYPE_INT_RGB} and {@link BufferedImage#TYPE_INT_ARGB}.
     */
    private static boolean isPacked(BufferedImage image)
    {
        final int type = image.getType();
        return type == BufferedImage.TYPE_INT_RGB || type == BufferedImage.TYPE_INT_ARGB;
    }

    /** Canvas of the surface, for its graphics configuration. */
    private final Canvas canvas;
    /** Filters drawing the logical frame into the geometry. */
    private final AwtFilters filters;
    /** Color of the bars. */
    private final Color bars;
    /** Identity transform, to draw in device pixels. */
    private final AffineTransform identity = new AffineTransform();
    /** Logical frame width in pixels. */
    private final int logicalWidth;
    /** Logical frame height in pixels. */
    private final int logicalHeight;
    /** Geometry of the last present, {@code null} before the first one. */
    private PresentationGeometry geometry;
    /** Effective chain of the last present. */
    private List<OutputFilter> chain;
    /** Surface width of the last present, in device pixels. */
    private int surfaceWidth;
    /** Surface height of the last present, in device pixels. */
    private int surfaceHeight;
    /** Configuration {@link #surface} was made for, {@code null} for an image in memory. */
    private GraphicsConfiguration configuration;
    /** Image the surface is drawn into again, {@code null} before the first surface capture. */
    private BufferedImage surface;
    /** Graphics of {@link #surface}. */
    private Graphics2D graphics;
    /** Pixel of {@link #surface} read by its raster, for an image that is not packed. */
    private Object pixel;

    /**
     * Creates the capture of a renderer.
     *
     * @param canvas The canvas of the surface.
     * @param filters The filters of the renderer.
     * @param bars The color of the surface outside the presented frame.
     * @param logicalWidth The logical frame width in pixels.
     * @param logicalHeight The logical frame height in pixels.
     */
    AwtCapture(Canvas canvas, AwtFilters filters, Color bars, int logicalWidth, int logicalHeight)
    {
        this.canvas = canvas;
        this.filters = filters;
        this.bars = bars;
        this.logicalWidth = logicalWidth;
        this.logicalHeight = logicalHeight;
    }

    /**
     * Keeps what a present drew the surface with.
     *
     * @param presentation The presentation geometry.
     * @param effective The effective chain.
     * @param width The surface width in device pixels.
     * @param height The surface height in device pixels.
     */
    void presented(PresentationGeometry presentation, List<OutputFilter> effective, int width, int height)
    {
        geometry = presentation;
        chain = effective;
        surfaceWidth = width;
        surfaceHeight = height;
    }

    /**
     * Captures the frame presented last.
     *
     * @param source The source.
     * @param target The array of the pixels.
     * @param frame The image of the logical frame.
     * @throws IllegalArgumentException If {@code source} or {@code target} is {@code null}, or {@code target} is
     *             shorter than the source.
     * @throws IllegalStateException If no frame was presented yet.
     */
    void capture(FrameSource source, int[] target, BufferedImage frame)
    {
        if (source == null || target == null)
        {
            throw new IllegalArgumentException("Source and target must not be null");
        }
        if (geometry == null)
        {
            throw new IllegalStateException(ERROR_NOT_PRESENTED);
        }
        final boolean logical = source == FrameSource.LOGICAL;
        final int width = logical ? logicalWidth : surfaceWidth;
        final int height = logical ? logicalHeight : surfaceHeight;
        final int count = width * height;
        if (target.length < count)
        {
            throw new IllegalArgumentException("Target of " + target.length + " values for " + width + 'x' + height);
        }
        if (logical)
        {
            frame.getRaster().getDataElements(0, 0, width, height, target);
            opaque(target, count);
        }
        else if (count > 0)
        {
            draw(frame);
            read(target);
        }
    }

    /**
     * Draws the logical frame again into the image of the surface, made or remade first if needed.
     *
     * @param frame The image of the logical frame.
     */
    private void draw(BufferedImage frame)
    {
        final GraphicsConfiguration current = canvas.getGraphicsConfiguration();
        final boolean same = surface != null
                             && configuration == current
                             && surface.getWidth() == surfaceWidth
                             && surface.getHeight() == surfaceHeight;
        if (!same)
        {
            if (graphics != null)
            {
                graphics.dispose();
            }
            configuration = current;
            if (current == null)
            {
                surface = new BufferedImage(surfaceWidth, surfaceHeight, BufferedImage.TYPE_INT_RGB);
            }
            else
            {
                surface = current.createCompatibleImage(surfaceWidth, surfaceHeight);
            }
            graphics = surface.createGraphics();
            pixel = null;
        }
        graphics.setTransform(identity);
        graphics.setColor(bars);
        graphics.fillRect(0, 0, surfaceWidth, surfaceHeight);
        filters.draw(graphics, frame, geometry, chain);
    }

    /**
     * Reads the image of the surface into the target, opaque.
     *
     * @param target The array of the pixels, long enough.
     */
    private void read(int[] target)
    {
        final Raster raster = surface.getRaster();
        if (isPacked(surface))
        {
            raster.getDataElements(0, 0, surfaceWidth, surfaceHeight, target);
            opaque(target, surfaceWidth * surfaceHeight);
        }
        else
        {
            for (int y = 0; y < surfaceHeight; y++)
            {
                for (int x = 0; x < surfaceWidth; x++)
                {
                    pixel = raster.getDataElements(x, y, pixel);
                    target[y * surfaceWidth + x] = OPAQUE | surface.getColorModel().getRGB(pixel);
                }
            }
        }
    }
}
