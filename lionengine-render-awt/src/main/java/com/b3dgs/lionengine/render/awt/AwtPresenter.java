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

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.awt.image.WritableRaster;
import java.util.List;

import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.render.FilterKind;
import com.b3dgs.lionengine.render.Hqx;
import com.b3dgs.lionengine.render.OutputFilter;

/**
 * Draws the logical frame into the presentation geometry with the scaling filter of the effective chain (ADR-0006,
 * ADR-0062, ADR-0169, REQ-FILTER-004).
 *
 * <p>
 * {@link OutputFilter#NONE} samples nearest-neighbor and {@link OutputFilter#BILINEAR} interpolates, both with Java2D.
 * {@link OutputFilter#HQ2X} and {@link OutputFilter#HQ3X} are drawn by {@link Hqx} at the scale
 * {@link Hqx#scaleOf(OutputFilter, double, double)} gives: the frame is enlarged two or three times into a buffer kept
 * here, then sampled nearest-neighbor to the geometry; below a scale of 2 it is drawn as {@code NONE}. The buffers
 * are created at the first frame that needs them and reused, so a frame allocates no buffer. Thread: the runtime
 * thread.
 * </p>
 *
 * <p>
 * {@code BILINEAR} draws a copy of the frame bordered by its edge pixels, clipped to the geometry: an interpolated
 * sample beyond an edge of the frame reads that edge, as a texture clamped to its edge does in {@code render-opengl},
 * whatever the Java2D pipeline. The XRender pipeline of Java2D on Linux uploads an image into a scratch surface it
 * keeps at the largest size drawn so far, and reads the texels beyond the right and bottom edges of the image from
 * what an earlier, larger image left there: drawn without the border, the last column and the last row of the
 * geometry would mix the frame with those stale pixels.
 * </p>
 */
final class AwtPresenter
{

    /**
     * Returns the scaling filter of an effective chain.
     *
     * @param chain The effective chain, filters the backend implements.
     * @return Its first filter if it scales, {@link OutputFilter#NONE} otherwise.
     */
    static OutputFilter getScalingFilter(List<OutputFilter> chain)
    {
        if (!chain.isEmpty() && chain.get(0).kind() == FilterKind.SCALING)
        {
            return chain.get(0);
        }
        return OutputFilter.NONE;
    }

    /** The scalers of {@code HQ2X} and {@code HQ3X}, by scale minus {@value Hqx#MIN_SCALE}, owned by the filters. */
    private final Hqx[] scalers;
    /** Pixels of the enlarged frames, by scale minus {@value Hqx#MIN_SCALE}, each {@code null} until its first use. */
    private final int[][] targets;
    /** Enlarged frames, by scale minus {@value Hqx#MIN_SCALE}, each {@code null} until its first use. */
    private final BufferedImage[] enlarged;
    /** Transform of the bordered frame into the geometry, reused. */
    private final AffineTransform transform = new AffineTransform();
    /** Logical frame width in pixels. */
    private final int width;
    /** Logical frame height in pixels. */
    private final int height;
    /** Pixels of the logical frame, {@code null} until the first hqx or {@code BILINEAR} frame. */
    private int[] source;
    /** Frame bordered by its edge pixels, one on each side, {@code null} until the first {@code BILINEAR} frame. */
    private BufferedImage bordered;
    /** Pixels of a column of the bordered frame, {@code null} until the first {@code BILINEAR} frame. */
    private int[] column;
    /** Pixels of a row of the bordered frame, {@code null} until the first {@code BILINEAR} frame. */
    private int[] row;

    /**
     * Creates the presenter of a logical frame.
     *
     * @param width The logical frame width in pixels.
     * @param height The logical frame height in pixels.
     * @param scalers The scalers of {@code HQ2X} then {@code HQ3X}, shared and never modified here: {@code null}
     *            elements while these filters are not supported, and so never drawn.
     */
    AwtPresenter(int width, int height, Hqx[] scalers)
    {
        this.width = width;
        this.height = height;
        this.scalers = scalers;
        targets = new int[scalers.length][];
        enlarged = new BufferedImage[scalers.length];
    }

    /**
     * Draws the logical frame into the geometry.
     *
     * @param graphics The graphics of the surface, in device pixels.
     * @param frame The logical frame, {@link BufferedImage#TYPE_INT_RGB} of the logical size.
     * @param geometry The presentation geometry.
     * @param filter The scaling filter: {@link OutputFilter#NONE}, {@link OutputFilter#BILINEAR},
     *            {@link OutputFilter#HQ2X} or {@link OutputFilter#HQ3X}.
     */
    void draw(Graphics2D graphics, BufferedImage frame, PresentationGeometry geometry, OutputFilter filter)
    {
        if (OutputFilter.BILINEAR.equals(filter))
        {
            drawBordered(graphics, frame, geometry);
        }
        else
        {
            BufferedImage image = frame;
            final int scale = Hqx.scaleOf(filter, geometry.scaleX(), geometry.scaleY());
            if (scale > 0)
            {
                image = getEnlarged(frame, scale);
            }
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                                      RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            graphics.drawImage(image,
                               geometry.x(),
                               geometry.y(),
                               geometry.x() + geometry.width(),
                               geometry.y() + geometry.height(),
                               0,
                               0,
                               image.getWidth(),
                               image.getHeight(),
                               null);
        }
    }

    /**
     * Draws the logical frame into the geometry with bilinear interpolation, from the frame bordered by its edge pixels
     * and clipped to the geometry; the clip of the graphics is set back afterwards. The frame is scaled as when drawn
     * alone into the geometry: the border only falls outside it.
     *
     * @param graphics The graphics of the surface, in device pixels.
     * @param frame The logical frame.
     * @param geometry The presentation geometry.
     */
    private void drawBordered(Graphics2D graphics, BufferedImage frame, PresentationGeometry geometry)
    {
        final BufferedImage image = getBordered(frame);
        transform.setToTranslation(geometry.x(), geometry.y());
        transform.scale(geometry.width() / (double) width, geometry.height() / (double) height);
        transform.translate(-1.0, -1.0);
        final Shape clip = graphics.getClip();
        graphics.clipRect(geometry.x(), geometry.y(), geometry.width(), geometry.height());
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        graphics.drawImage(image, transform, null);
        graphics.setClip(clip);
    }

    /**
     * Returns the array of the logical frame pixels, created at the first use.
     *
     * @return The array, of the logical frame size.
     */
    private int[] getSource()
    {
        if (source == null)
        {
            source = new int[width * height];
        }
        return source;
    }

    /**
     * Copies the logical frame into the bordered frame, then repeats its edge pixels on the border of one pixel: the
     * first and last columns, then the first and last rows with the corners.
     *
     * @param frame The logical frame.
     * @return The bordered frame, reused.
     */
    private BufferedImage getBordered(BufferedImage frame)
    {
        if (bordered == null)
        {
            bordered = new BufferedImage(width + 2, height + 2, BufferedImage.TYPE_INT_RGB);
            column = new int[height];
            row = new int[width + 2];
        }
        final int[] pixels = getSource();
        frame.getRaster().getDataElements(0, 0, width, height, pixels);
        final WritableRaster raster = bordered.getRaster();
        raster.setDataElements(1, 1, width, height, pixels);
        raster.getDataElements(1, 1, 1, height, column);
        raster.setDataElements(0, 1, 1, height, column);
        raster.getDataElements(width, 1, 1, height, column);
        raster.setDataElements(width + 1, 1, 1, height, column);
        raster.getDataElements(0, 1, width + 2, 1, row);
        raster.setDataElements(0, 0, width + 2, 1, row);
        raster.getDataElements(0, height, width + 2, 1, row);
        raster.setDataElements(0, height + 1, width + 2, 1, row);
        return bordered;
    }

    /**
     * Enlarges the logical frame with {@link Hqx}.
     *
     * @param frame The logical frame.
     * @param scale The scale of hqx, {@value Hqx#MIN_SCALE} or {@value Hqx#MAX_SCALE}.
     * @return The enlarged frame, reused.
     */
    private BufferedImage getEnlarged(BufferedImage frame, int scale)
    {
        final int index = scale - Hqx.MIN_SCALE;
        final int targetWidth = scale * width;
        final int targetHeight = scale * height;
        if (enlarged[index] == null)
        {
            targets[index] = new int[targetWidth * targetHeight];
            enlarged[index] = new BufferedImage(targetWidth, targetHeight, BufferedImage.TYPE_INT_RGB);
        }
        final int[] pixels = getSource();
        frame.getRaster().getDataElements(0, 0, width, height, pixels);
        scalers[index].apply(pixels, width, height, targets[index], targetWidth, targetHeight);
        enlarged[index].getRaster().setDataElements(0, 0, targetWidth, targetHeight, targets[index]);
        return enlarged[index];
    }
}
