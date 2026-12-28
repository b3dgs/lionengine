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
package com.b3dgs.lionengine.render;

import com.b3dgs.lionengine.Checks;

/**
 * Drawn primitives: lines, rectangles, circles and polygons written into a {@link CommandBuffer} as entries of a
 * texture of one white pixel, tinted with a color (ADR-0197, REQ-SPRITE-015).
 *
 * <p>
 * Coordinates and sizes are logical-frame pixels, relative to the viewport of the buffer at the time of the call
 * (the entries follow {@link CommandBuffer#setViewport(Viewport)} like any other). The pixel {@code (i, j)} covers
 * the square from {@code (i, j)} to {@code (i + 1, j + 1)}, and a shape covers the pixels whose center
 * {@code (i + 0.5, j + 0.5)} is inside it:
 * </p>
 * <ul>
 * <li>a filled rectangle of {@code (x, y, width, height)} covers the centers in {@code [x, x + width)} by
 * {@code [y, y + height)}, so a rectangle with whole coordinates covers exactly {@code width} by {@code height}
 * pixels;</li>
 * <li>a rectangle outline covers the pixels of the filled rectangle that the filled rectangle inset by the line width
 * on each side does not cover: the border lies inside the rectangle;</li>
 * <li>a filled circle covers the centers at a distance less than its radius from its center; a circle outline covers
 * those of the filled circle that the filled circle of the radius minus the line width does not cover;</li>
 * <li>a filled polygon covers the centers inside it by the even-odd rule, whatever its direction, convex or not: a part
 * its edges go around twice, such as the heart of a five-pointed star, is a hole; two polygons that share an edge
 * neither overlap nor leave a gap; a polygon outline covers those of the filled polygon closer to one of its edges
 * than the line width: as for a rectangle, the border lies inside;</li>
 * <li>a line covers the centers inside the rectangle of the line width centered on the segment between its two
 * points, with flat ends (no cap): a horizontal or vertical line is that rectangle, covered as a filled rectangle,
 * with its left and top edges in and its right and bottom edges out.</li>
 * </ul>
 *
 * <p>
 * Rectangles, circles, polygons and horizontal or vertical lines are decided here, on the CPU, and written as entries
 * of whole pixels: a rectangle is one entry, an outline four bands that do not overlap, a circle one entry per row of
 * pixels (two for an outline row with a hole), a polygon one entry per run of pixels in a row, so every render backend
 * covers the same pixels, and each pixel is drawn once, a translucent color never doubling. Any other line is one
 * entry rotated about its first point and covered by the backend: a pixel whose center lies on its edge may be covered
 * by one backend and not by another. There is no anti-aliasing.
 * </p>
 *
 * <p>
 * The style applies to the shapes drawn after it is set: the color ({@code 0xAARRGGBB}, opaque white by default, its
 * alpha the opacity), the line width of lines and outlines ({@code 1} by default), the layer ({@code 0}) and the blend
 * mode ({@link BlendMode#NORMAL}) of the entries. The color is applied as the tint of each entry. A shape of no area (a
 * size, a radius or a length not positive) adds no entry.
 * </p>
 *
 * <p>
 * The object owns its texture, created in the store given and released by {@link #close()}. Drawing allocates nothing
 * (the buffer grows only when full). Runtime thread only; not thread-safe.
 * </p>
 *
 * @since 11.0.0
 */
public final class Shapes implements AutoCloseable
{
    /** Opaque white: the pixel of the texture and the default color. */
    public static final int WHITE = 0xFFFFFFFF;

    /** Half of a pixel: the offset of a pixel center from its corner. */
    private static final double HALF = 0.5;
    /** Pivot of a line across its width: its middle, on the segment. */
    private static final float MIDDLE = 0.5F;
    /** Message of a use after the close. */
    private static final String ERROR_CLOSED = "Shapes are closed";
    /** Separator of the values of a message. */
    private static final String SEPARATOR = ", ";

    /**
     * Returns the first pixel whose center is at or after an edge: with this function, the pixels of an axis whose
     * center lies in {@code [start, end)} are those from {@code covered(start)} included to {@code covered(end)}
     * excluded.
     *
     * @param edge The edge, in pixels.
     * @return The pixel.
     */
    static int covered(double edge)
    {
        return (int) Math.ceil(edge - HALF);
    }

    /**
     * Returns the center of a pixel along an axis.
     *
     * @param pixel The pixel.
     * @return The position of its center, in pixels.
     */
    static double center(int pixel)
    {
        return pixel + HALF;
    }

    /**
     * Returns the first pixel whose center is after an edge, strictly.
     *
     * @param edge The edge, in pixels.
     * @return The pixel.
     */
    private static int after(double edge)
    {
        return (int) Math.floor(edge - HALF) + 1;
    }

    /**
     * Checks that four values are finite.
     *
     * @param a The first value.
     * @param b The second value.
     * @param c The third value.
     * @param d The fourth value.
     * @throws IllegalArgumentException If one is not finite.
     */
    private static void checkFinite(float a, float b, float c, float d)
    {
        final boolean finite = Float.isFinite(a) && Float.isFinite(b) && Float.isFinite(c) && Float.isFinite(d);
        if (!finite)
        {
            throw new IllegalArgumentException("Value not finite among "
                                               + a
                                               + SEPARATOR
                                               + b
                                               + SEPARATOR
                                               + c
                                               + SEPARATOR
                                               + d);
        }
    }

    /** Texture store. */
    private final TextureStore textures;
    /** Texture of one white pixel. */
    private final int texture;
    /** Rows of the polygon drawn. */
    private final PolygonRows rows = new PolygonRows();
    /** Color of the shapes, {@code 0xAARRGGBB}. */
    private int color = WHITE;
    /** Line width of lines and outlines, in pixels. */
    private float width = 1.0F;
    /** Layer of the entries. */
    private int layer;
    /** Blend mode of the entries. */
    private BlendMode blend = BlendMode.NORMAL;
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates the shapes, with the default style, and their texture.
     *
     * @param textures The texture store of the render backend (never {@code null}).
     * @throws IllegalArgumentException If the store is {@code null}.
     */
    public Shapes(TextureStore textures)
    {
        super();

        Checks.notNull(textures, "Texture store");
        this.textures = textures;
        texture = textures.create(1, 1, new int[]
        {
            WHITE
        });
    }

    /**
     * Sets the color of the shapes drawn from now on.
     *
     * @param argb The color, packed {@code 0xAARRGGBB}; its alpha is the opacity of the shapes.
     * @return These shapes.
     */
    public Shapes color(int argb)
    {
        color = argb;
        return this;
    }

    /**
     * Sets the line width of the lines and outlines drawn from now on.
     *
     * @param pixels The width in pixels, finite and positive.
     * @return These shapes.
     * @throws IllegalArgumentException If the width is not finite and positive; nothing is changed.
     */
    public Shapes width(float pixels)
    {
        Checks.positive(pixels, "Width");
        width = pixels;
        return this;
    }

    /**
     * Sets the layer of the shapes drawn from now on.
     *
     * @param value The layer of their entries.
     * @return These shapes.
     */
    public Shapes layer(int value)
    {
        layer = value;
        return this;
    }

    /**
     * Sets the blend mode of the shapes drawn from now on.
     *
     * @param mode The blend mode of their entries (never {@code null}).
     * @return These shapes.
     * @throws IllegalArgumentException If {@code mode} is {@code null}; nothing is changed.
     */
    public Shapes blend(BlendMode mode)
    {
        Checks.notNull(mode, "Blend mode");
        blend = mode;
        return this;
    }

    /**
     * Returns the color of the shapes.
     *
     * @return The color, packed {@code 0xAARRGGBB}.
     */
    public int getColor()
    {
        return color;
    }

    /**
     * Returns the line width of lines and outlines.
     *
     * @return The width in pixels.
     */
    public float getWidth()
    {
        return width;
    }

    /**
     * Returns the layer of the shapes.
     *
     * @return The layer.
     */
    public int getLayer()
    {
        return layer;
    }

    /**
     * Returns the blend mode of the shapes.
     *
     * @return The blend mode.
     */
    public BlendMode getBlend()
    {
        return blend;
    }

    /**
     * Returns the texture of the shapes, the one white pixel their entries draw.
     *
     * @return The texture handle, released by {@link #close()}.
     */
    public int getTexture()
    {
        return texture;
    }

    /**
     * Draws a line between two points, of the line width, with flat ends: one entry.
     *
     * @param commands The render commands (never {@code null}).
     * @param x1 The horizontal position of the first point.
     * @param y1 The vertical position of the first point.
     * @param x2 The horizontal position of the second point.
     * @param y2 The vertical position of the second point.
     * @throws IllegalArgumentException If the commands are {@code null} or a coordinate is not finite.
     * @throws IllegalStateException If the shapes are closed.
     */
    public void line(CommandBuffer commands, float x1, float y1, float x2, float y2)
    {
        check(commands);
        checkFinite(x1, y1, x2, y2);
        final double half = width / 2.0;
        final double dx = (double) x2 - x1;
        final double dy = (double) y2 - y1;
        if (Double.compare(Math.abs(dy), 0.0) == 0)
        {
            span(commands,
                 covered(Math.min(x1, x2)),
                 covered(y1 - half),
                 covered(Math.max(x1, x2)),
                 covered(y1 + half));
        }
        else if (Double.compare(Math.abs(dx), 0.0) == 0)
        {
            span(commands,
                 covered(x1 - half),
                 covered(Math.min(y1, y2)),
                 covered(x1 + half),
                 covered(Math.max(y1, y2)));
        }
        else
        {
            style(commands.add(texture, 0, 0, 1, 1)
                          .position(x1, y1)
                          .pivot(0.0F, MIDDLE)
                          .scale((float) Math.hypot(dx, dy), width)
                          .rotation((float) Math.toDegrees(Math.atan2(-dy, dx))));
        }
    }

    /**
     * Draws a filled rectangle: one entry, whose other fields are set on the buffer returned, such as an opacity apart
     * from the color: {@code shapes.fillRectangle(commands, x, y, width, height).alpha(0.5F)}.
     *
     * <p>
     * A rectangle that covers no pixel (a size not positive, or too small to hold the center of a pixel) adds no entry:
     * a field set on the buffer returned then changes the entry before it, if any. Set no field on a rectangle that may
     * be empty, such as a gauge at zero.
     * </p>
     *
     * @param commands The render commands (never {@code null}).
     * @param x The left edge.
     * @param y The top edge.
     * @param rectangleWidth The width.
     * @param rectangleHeight The height.
     * @return The commands given, to set the other fields of the entry added.
     * @throws IllegalArgumentException If the commands are {@code null} or a value is not finite.
     * @throws IllegalStateException If the shapes are closed.
     */
    public CommandBuffer fillRectangle(CommandBuffer commands,
                                       float x,
                                       float y,
                                       float rectangleWidth,
                                       float rectangleHeight)
    {
        check(commands);
        checkFinite(x, y, rectangleWidth, rectangleHeight);
        span(commands,
             covered(x),
             covered(y),
             covered((double) x + rectangleWidth),
             covered((double) y + rectangleHeight));
        return commands;
    }

    /**
     * Draws the outline of a rectangle, of the line width, inside the rectangle: at most four entries, the top and
     * bottom bands across the whole width, the left and right bands between them.
     *
     * @param commands The render commands (never {@code null}).
     * @param x The left edge.
     * @param y The top edge.
     * @param rectangleWidth The width.
     * @param rectangleHeight The height.
     * @throws IllegalArgumentException If the commands are {@code null} or a value is not finite.
     * @throws IllegalStateException If the shapes are closed.
     */
    public void rectangle(CommandBuffer commands, float x, float y, float rectangleWidth, float rectangleHeight)
    {
        check(commands);
        checkFinite(x, y, rectangleWidth, rectangleHeight);
        final double right = (double) x + rectangleWidth;
        final double bottom = (double) y + rectangleHeight;
        final int left = covered(x);
        final int top = covered(y);
        final int end = covered(right);
        final int last = covered(bottom);
        final int innerLeft = covered((double) x + width);
        final int innerTop = covered((double) y + width);
        final int innerEnd = covered(right - width);
        final int innerLast = covered(bottom - width);
        if (innerEnd <= innerLeft || innerLast <= innerTop)
        {
            span(commands, left, top, end, last);
        }
        else
        {
            span(commands, left, top, end, innerTop);
            span(commands, left, innerLast, end, last);
            span(commands, left, innerTop, innerLeft, innerLast);
            span(commands, innerEnd, innerTop, end, innerLast);
        }
    }

    /**
     * Draws a filled circle: one entry per row of pixels it covers.
     *
     * @param commands The render commands (never {@code null}).
     * @param x The horizontal position of the center.
     * @param y The vertical position of the center.
     * @param radius The radius.
     * @throws IllegalArgumentException If the commands are {@code null} or a value is not finite.
     * @throws IllegalStateException If the shapes are closed.
     */
    public void fillCircle(CommandBuffer commands, float x, float y, float radius)
    {
        check(commands);
        checkFinite(x, y, radius, 0.0F);
        circle(commands, x, y, radius, 0.0);
    }

    /**
     * Draws the outline of a circle, of the line width, inside the circle: one or two entries per row of pixels it
     * covers.
     *
     * @param commands The render commands (never {@code null}).
     * @param x The horizontal position of the center.
     * @param y The vertical position of the center.
     * @param radius The outer radius.
     * @throws IllegalArgumentException If the commands are {@code null} or a value is not finite.
     * @throws IllegalStateException If the shapes are closed.
     */
    public void circle(CommandBuffer commands, float x, float y, float radius)
    {
        check(commands);
        checkFinite(x, y, radius, 0.0F);
        circle(commands, x, y, radius, (double) radius - width);
    }

    /**
     * Draws a filled polygon: one entry per run of pixels it covers in a row, so one per row for a convex polygon.
     *
     * <p>
     * The polygon is closed: its last point is joined to the first, which is not repeated. Fewer than three points
     * cover nothing. The array is read during the call and not kept: a game that draws a moving polygon writes its
     * points in the same array at each frame, so that nothing allocates. The rows outside the frame are entries too:
     * cut a polygon much larger than the frame to it.
     * </p>
     *
     * @param commands The render commands (never {@code null}).
     * @param points The points, {@code x} then {@code y} each, in the order of the edges (never {@code null}).
     * @throws IllegalArgumentException If the commands or the points are {@code null}, the number of values is odd, or
     *             a value is not finite; nothing is added.
     * @throws IllegalStateException If the shapes are closed.
     */
    public void fillPolygon(CommandBuffer commands, float... points)
    {
        check(commands);
        drawPolygon(commands, points, 0.0F);
    }

    /**
     * Draws the outline of a polygon, of the line width, inside the polygon: one entry per run of pixels it covers in a
     * row. The points are those of {@link #fillPolygon(CommandBuffer, float...)}.
     *
     * @param commands The render commands (never {@code null}).
     * @param points The points, {@code x} then {@code y} each, in the order of the edges (never {@code null}).
     * @throws IllegalArgumentException If the commands or the points are {@code null}, the number of values is odd, or
     *             a value is not finite; nothing is added.
     * @throws IllegalStateException If the shapes are closed.
     */
    public void polygon(CommandBuffer commands, float... points)
    {
        check(commands);
        drawPolygon(commands, points, width);
    }

    /**
     * Releases the texture. Idempotent; the shapes cannot draw afterwards.
     */
    @Override
    public void close()
    {
        if (!closed)
        {
            closed = true;
            textures.release(texture);
        }
    }

    /**
     * Draws the pixels of a circle that a smaller concentric circle does not cover, row by row.
     *
     * @param commands The render commands.
     * @param x The horizontal position of the center.
     * @param y The vertical position of the center.
     * @param radius The outer radius.
     * @param inner The inner radius, not positive for a filled circle.
     */
    private void circle(CommandBuffer commands, double x, double y, double radius, double inner)
    {
        if (radius > 0.0)
        {
            final int end = covered(y + radius);
            for (int row = after(y - radius); row < end; row++)
            {
                final double dy = row + HALF - y;
                final double outer = Math.sqrt(Math.max(0.0, radius * radius - dy * dy));
                final int left = after(x - outer);
                final int right = covered(x + outer);
                final double hole = inner * inner - dy * dy;
                if (inner > 0.0 && hole > 0.0)
                {
                    final double half = Math.sqrt(hole);
                    span(commands, left, row, after(x - half), row + 1);
                    span(commands, covered(x + half), row, right, row + 1);
                }
                else
                {
                    span(commands, left, row, right, row + 1);
                }
            }
        }
    }

    /**
     * Draws the pixels of a polygon, or of its border, row by row.
     *
     * @param commands The render commands.
     * @param points The points.
     * @param border The width of the border in pixels, {@code 0} for a filled polygon.
     * @throws IllegalArgumentException If the points are refused.
     */
    private void drawPolygon(CommandBuffer commands, float[] points, float border)
    {
        rows.read(points);
        final int end = covered(rows.getBottom());
        for (int row = covered(rows.getTop()); row < end; row++)
        {
            final int count = border > 0.0F ? rows.outline(row, border) : rows.fill(row);
            for (int i = 0; i < count; i += 2)
            {
                span(commands, rows.getSpan(i), row, rows.getSpan(i + 1), row + 1);
            }
        }
        rows.clear();
    }

    /**
     * Adds the entry of a rectangle of whole pixels, unless it is empty.
     *
     * @param commands The render commands.
     * @param left The first column.
     * @param top The first row.
     * @param end The column after the last one.
     * @param last The row after the last one.
     */
    private void span(CommandBuffer commands, int left, int top, int end, int last)
    {
        if (end > left && last > top)
        {
            final int spanWidth = end - left;
            final int spanHeight = last - top;
            style(commands.add(texture, 0, 0, 1, 1)
                          .position((float) left, (float) top)
                          .scale((float) spanWidth, (float) spanHeight));
        }
    }

    /**
     * Sets the color, the layer and the blend mode of the last entry.
     *
     * @param commands The render commands, after the entry was added.
     */
    private void style(CommandBuffer commands)
    {
        commands.tint(color).layer(layer).blend(blend);
    }

    /**
     * Checks that the shapes can draw into commands.
     *
     * @param commands The render commands.
     * @throws IllegalArgumentException If the commands are {@code null}.
     * @throws IllegalStateException If the shapes are closed.
     */
    private void check(CommandBuffer commands)
    {
        if (closed)
        {
            throw new IllegalStateException(ERROR_CLOSED);
        }
        Checks.notNull(commands, "Commands");
    }
}
