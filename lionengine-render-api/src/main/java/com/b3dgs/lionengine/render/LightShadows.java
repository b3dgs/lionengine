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

import com.b3dgs.lionengine.Angles;
import com.b3dgs.lionengine.Checks;

/**
 * Shadows a light of a lighting stage casts behind the occluders of the stage, one per edge that stops it: what a
 * render backend draws before it adds the light (ADR-0603, REQ-SPRITE-023).
 *
 * <p>
 * The source of a light is a segment of half length {@code s}, the size of the light, centered on it and always seen
 * from the front. At a pixel center {@code p}, an edge hides the part {@code h} of that segment that the lines from
 * {@code p} through the edge reach, the edge counted between the light and {@code p} only. The parts of the edges, each
 * rounded to {@code 1 / 255}, add up to {@code 1} at most, and what the light adds to a pixel is multiplied by
 * {@code 1} minus their sum. A size below {@value #MIN_SIZE} pixel is taken as that value: the border of the shadow is
 * then sharp.
 * </p>
 *
 * <p>
 * {@link #begin(RenderStage, int, int, int, int, int)} chooses a light, then each {@link #next()} finds the next
 * shadow: a convex polygon that holds every pixel it changes, up to {@value #MAX_POINTS} points, and the ends of its
 * edge. The places are pixels of the drawing target relative to the light, Y down, the zoom and the rotation of the
 * viewport applied. {@link #getHidden(double, double)} is the reference a shader follows: beyond the polygon it is
 * {@code 0}. A backend keeps one instance; a read allocates nothing. Not thread-safe: owned by the backend that reads
 * the frame.
 * </p>
 *
 * @since 11.0.0
 */
public final class LightShadows
{
    /** Largest number of points of the polygon of a shadow: a rectangle cut by three lines. */
    public static final int MAX_POINTS = 7;
    /** Smallest half length of the source of a light, in pixels. */
    public static final double MIN_SIZE = 0.125;
    /** Farthest depth of an edge that hides the light, as a part of the distance from the light to the pixel. */
    public static final double MAX_DEPTH = 1.0 - 1.0 / 4096.0;
    /** Smallest change of depth along an edge, so that the cut at a depth is a division by no zero. */
    private static final double MIN_RUN = 1.0E-9;
    /** Smallest square of the length of an edge that casts a shadow, in square pixels. */
    private static final double MIN_LENGTH = 1.0E-6;
    /** Width of the band kept around the polygon of a shadow in pixels, for the rounding of its borders. */
    private static final double MARGIN = 1.0;
    /** Points of a rectangle. */
    private static final int RECTANGLE = 4;
    /** No outline read yet. */
    private static final int NO_OUTLINE = Integer.MIN_VALUE;

    /** Horizontal places of the polygon. */
    private double[] pointsX = new double[MAX_POINTS + 1];
    /** Vertical places of the polygon. */
    private double[] pointsY = new double[MAX_POINTS + 1];
    /** Horizontal places of the polygon being cut. */
    private double[] cutX = new double[MAX_POINTS + 1];
    /** Vertical places of the polygon being cut. */
    private double[] cutY = new double[MAX_POINTS + 1];
    /** Number of points of the polygon. */
    private int pointCount;
    /** Stage of the light. */
    private RenderStage stage;
    /** Horizontal place of the light in the view. */
    private double lightX;
    /** Vertical place of the light in the view. */
    private double lightY;
    /** Horizontal place of the light on the target. */
    private double placedX;
    /** Vertical place of the light on the target. */
    private double placedY;
    /** Square of the radius of the light in the view. */
    private double reach;
    /** Half length of the source on the target. */
    private double size;
    /** Left edge of the pixels lit. */
    private double left;
    /** Top edge of the pixels lit. */
    private double top;
    /** Right edge of the pixels lit. */
    private double right;
    /** Bottom edge of the pixels lit. */
    private double bottom;
    /** Rank of the next occluder. */
    private int occluder;
    /** Shape read, {@code null} before the first one. */
    private Occluder shape;
    /** Index of the next edge of the shape. */
    private int edge;
    /** Outline of the last edge read. */
    private int outline;
    /** Whether the light is inside that outline. */
    private boolean inside;
    /** Cosine of the rotation of the shape. */
    private double cos;
    /** Sine of the rotation of the shape. */
    private double sin;
    /** Horizontal place of the light in the shape. */
    private double localX;
    /** Vertical place of the light in the shape. */
    private double localY;
    /** Horizontal place of the start of the edge. */
    private double startX;
    /** Vertical place of the start of the edge. */
    private double startY;
    /** Horizontal place of the end of the edge. */
    private double endX;
    /** Vertical place of the end of the edge. */
    private double endY;

    /**
     * Creates the reader, with no light chosen.
     */
    public LightShadows()
    {
        super();
    }

    /**
     * Chooses a light. The stage and the shapes of its occluders are read by {@link #next()}: they do not change before
     * the last shadow is read.
     *
     * @param lighting The lighting stage (never {@code null}).
     * @param light The light, in {@code [0, getLightCount())}.
     * @param leftEdge The first column of the target the light may change.
     * @param topEdge The first line of the target the light may change.
     * @param rightEdge The column after the last one.
     * @param bottomEdge The line after the last one.
     * @throws IllegalArgumentException If {@code lighting} is {@code null}.
     * @throws IndexOutOfBoundsException If the light does not exist.
     */
    public void begin(RenderStage lighting, int light, int leftEdge, int topEdge, int rightEdge, int bottomEdge)
    {
        Checks.notNull(lighting, "Stage");
        final double zoom = lighting.getViewportZoom();
        final double radius = lighting.getLightRadius(light);
        stage = lighting;
        lightX = lighting.getLightX(light);
        lightY = lighting.getLightY(light);
        placedX = lighting.getPlacedLightX(light);
        placedY = lighting.getPlacedLightY(light);
        reach = radius * radius;
        size = Math.max(lighting.getLightSize(light) * zoom, MIN_SIZE);
        left = leftEdge - placedX;
        top = topEdge - placedY;
        right = rightEdge - placedX;
        bottom = bottomEdge - placedY;
        occluder = lighting.isLightShadowed(light) ? 0 : lighting.getOccluderCount();
        shape = null;
        edge = 0;
    }

    /**
     * Finds the next shadow of the light.
     *
     * @return {@code true} if there is one, whose values can be read; {@code false} after the last one, and before a
     *         light was chosen.
     */
    public boolean next()
    {
        boolean found = false;
        while (!found && hasEdge())
        {
            found = isStopping() && cut();
            edge++;
        }
        return found;
    }

    /**
     * Returns the number of points of the polygon of the shadow.
     *
     * @return The number of points, from {@code 3} to {@value #MAX_POINTS}.
     */
    public int getPointCount()
    {
        return pointCount;
    }

    /**
     * Returns the horizontal place of a point of the polygon.
     *
     * @param point The point, in {@code [0, getPointCount())}.
     * @return The place in pixels of the target, relative to the light.
     */
    public double getPointX(int point)
    {
        return pointsX[point];
    }

    /**
     * Returns the vertical place of a point of the polygon.
     *
     * @param point The point, in {@code [0, getPointCount())}.
     * @return The place in pixels of the target, relative to the light, Y down.
     */
    public double getPointY(int point)
    {
        return pointsY[point];
    }

    /**
     * Returns the horizontal place of the start of the edge that casts the shadow.
     *
     * @return The place in pixels of the target, relative to the light.
     */
    public double getStartX()
    {
        return startX;
    }

    /**
     * Returns the vertical place of the start of the edge that casts the shadow.
     *
     * @return The place in pixels of the target, relative to the light, Y down.
     */
    public double getStartY()
    {
        return startY;
    }

    /**
     * Returns the horizontal place of the end of the edge that casts the shadow.
     *
     * @return The place in pixels of the target, relative to the light.
     */
    public double getEndX()
    {
        return endX;
    }

    /**
     * Returns the vertical place of the end of the edge that casts the shadow.
     *
     * @return The place in pixels of the target, relative to the light, Y down.
     */
    public double getEndY()
    {
        return endY;
    }

    /**
     * Returns the half length of the source of the light.
     *
     * @return The size in pixels of the target, at least {@value #MIN_SIZE}.
     */
    public double getSize()
    {
        return size;
    }

    /**
     * Returns the part of the source that the edge hides from a point.
     *
     * @param x The horizontal place of the point in pixels of the target, relative to the light.
     * @param y The vertical place of the point in pixels of the target, relative to the light, Y down.
     * @return The part, in {@code [0, 1]}.
     */
    public double getHidden(double x, double y)
    {
        final double span = Math.max(Math.sqrt(x * x + y * y), MIN_RUN);
        final double rayX = x / span;
        final double rayY = y / span;
        final double depth = startX * rayX + startY * rayY;
        final double side = rayX * startY - rayY * startX;
        final double slope = rayX * endY - rayY * endX - side;
        double run = endX * rayX + endY * rayY - depth;
        if (Math.abs(run) < MIN_RUN)
        {
            run = MIN_RUN;
        }
        final double far = span * MAX_DEPTH;
        final double near = Math.clamp(-depth / run, 0.0, 1.0);
        final double deep = Math.clamp((far - depth) / run, 0.0, 1.0);
        final double first = (side + slope * near) * span / (span - Math.min(depth + run * near, far));
        final double last = (side + slope * deep) * span / (span - Math.min(depth + run * deep, far));
        return Math.abs(Math.clamp(first, -size, size) - Math.clamp(last, -size, size)) / (2.0 * size);
    }

    /**
     * Moves to the shape that holds the next edge.
     *
     * @return {@code true} if there is one.
     */
    private boolean hasEdge()
    {
        while (stage != null
               && (shape == null || edge >= shape.getEdgeCount())
               && occluder < stage.getOccluderCount())
        {
            shape = stage.getOccluder(occluder);
            edge = 0;
            outline = NO_OUTLINE;
            final double rotation = stage.getOccluderRotation(occluder);
            cos = Angles.cos(rotation);
            sin = Angles.sin(rotation);
            final double dx = lightX - stage.getOccluderX(occluder);
            final double dy = lightY - stage.getOccluderY(occluder);
            localX = cos * dx - sin * dy;
            localY = sin * dx + cos * dy;
            occluder++;
        }
        return shape != null && edge < shape.getEdgeCount();
    }

    /**
     * Tells whether the edge read stops the light: near enough, and met from the side it stops the light from.
     *
     * @return {@code true} if it does.
     */
    private boolean isStopping()
    {
        final int current = shape.getOutline(edge);
        if (current >= 0 && current != outline)
        {
            inside = shape.isInside(edge, localX, localY);
        }
        outline = current;
        final double x = shape.getStartX(edge);
        final double y = shape.getStartY(edge);
        final double dx = shape.getEndX(edge) - x;
        final double dy = shape.getEndY(edge) - y;
        final double length = dx * dx + dy * dy;
        final boolean leaving = current == Occluder.LINE || dx * (localY - y) - dy * (localX - x) > 0.0;
        boolean stopping = false;
        if (leaving && length > MIN_LENGTH && (current < 0 || !inside))
        {
            final double part = Math.clamp(((localX - x) * dx + (localY - y) * dy) / length, 0.0, 1.0);
            final double awayX = x + dx * part - localX;
            final double awayY = y + dy * part - localY;
            stopping = awayX * awayX + awayY * awayY < reach;
        }
        return stopping;
    }

    /**
     * Places the edge read on the target and cuts the rectangle lit down to the pixels it may hide the light from:
     * those beyond its line, between the outer borders of the half-shadow at its two ends. A line that crosses the
     * source of the light cuts nothing.
     *
     * @return {@code true} if there are some.
     */
    private boolean cut()
    {
        final int rank = occluder - 1;
        final float x = stage.getOccluderX(rank);
        final float y = stage.getOccluderY(rank);
        final double fromX = shape.getStartX(edge);
        final double fromY = shape.getStartY(edge);
        final double toX = shape.getEndX(edge);
        final double toY = shape.getEndY(edge);
        final float viewStartX = (float) (x + cos * fromX + sin * fromY);
        final float viewStartY = (float) (y - sin * fromX + cos * fromY);
        final float viewEndX = (float) (x + cos * toX + sin * toY);
        final float viewEndY = (float) (y - sin * toX + cos * toY);
        startX = stage.viewport.placeX(viewStartX, viewStartY) - placedX;
        startY = stage.viewport.placeY(viewStartX, viewStartY) - placedY;
        endX = stage.viewport.placeX(viewEndX, viewEndY) - placedX;
        endY = stage.viewport.placeY(viewEndX, viewEndY) - placedY;

        pointCount = RECTANGLE;
        set(0, left, top);
        set(1, right, top);
        set(2, right, bottom);
        set(RECTANGLE - 1, left, bottom);
        cutBeyond();
        cutBorder(startX, startY, endX, endY);
        cutBorder(endX, endY, startX, startY);
        return pointCount > 2;
    }

    /**
     * Sets a point of the polygon.
     *
     * @param point The point.
     * @param x The horizontal place.
     * @param y The vertical place.
     */
    private void set(int point, double x, double y)
    {
        pointsX[point] = x;
        pointsY[point] = y;
    }

    /**
     * Keeps the pixels on the other side of the edge than the light.
     */
    private void cutBeyond()
    {
        final double dx = endX - startX;
        final double dy = endY - startY;
        final double length = Math.sqrt(dx * dx + dy * dy);
        final double distance = (dx * startY - dy * startX) / length;
        if (Math.abs(distance) >= size)
        {
            final double sign = Math.signum(distance);
            keep(-dy / length * sign, dx / length * sign, Math.abs(distance));
        }
    }

    /**
     * Keeps the pixels on the side of the edge of the line that goes through one of its ends and touches the source of
     * the light, the source on its other side.
     *
     * @param x The horizontal place of the end.
     * @param y The vertical place of the end.
     * @param otherX The horizontal place of the other end.
     * @param otherY The vertical place of the other end.
     */
    private void cutBorder(double x, double y, double otherX, double otherY)
    {
        final double distance = Math.sqrt(x * x + y * y);
        if (distance > size)
        {
            final double sine = size / distance;
            final double cosine = Math.sqrt(1.0 - sine * sine) * Math.signum(x * otherY - y * otherX);
            final double normalX = (x * sine - y * cosine) / distance;
            final double normalY = (y * sine + x * cosine) / distance;
            if (normalX * otherX + normalY * otherY >= size)
            {
                keep(normalX, normalY, size);
            }
        }
    }

    /**
     * Keeps the part of the polygon on one side of a line, with a band of {@value #MARGIN} pixel on the other side.
     *
     * @param normalX The horizontal part of the direction kept, of length one with the vertical one.
     * @param normalY The vertical part of the direction kept.
     * @param distance The distance from the light to the line in that direction.
     */
    private void keep(double normalX, double normalY, double distance)
    {
        final double limit = distance - MARGIN;
        int kept = 0;
        for (int point = 0; point < pointCount; point++)
        {
            final int next = (point + 1) % pointCount;
            final double from = pointsX[point] * normalX + pointsY[point] * normalY - limit;
            final double to = pointsX[next] * normalX + pointsY[next] * normalY - limit;
            if (from >= 0.0)
            {
                cutX[kept] = pointsX[point];
                cutY[kept] = pointsY[point];
                kept++;
            }
            if (from >= 0.0 != to >= 0.0)
            {
                final double part = from / (from - to);
                cutX[kept] = pointsX[point] + (pointsX[next] - pointsX[point]) * part;
                cutY[kept] = pointsY[point] + (pointsY[next] - pointsY[point]) * part;
                kept++;
            }
        }
        final double[] oldX = pointsX;
        final double[] oldY = pointsY;
        pointsX = cutX;
        pointsY = cutY;
        cutX = oldX;
        cutY = oldY;
        pointCount = kept;
    }
}
