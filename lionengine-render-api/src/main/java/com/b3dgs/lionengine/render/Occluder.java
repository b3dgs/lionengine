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

import java.util.Arrays;

import com.b3dgs.lionengine.Checks;

/**
 * Shape that stops the light: the edges behind which the lights of a lighting stage cast a shadow (ADR-0603,
 * REQ-SPRITE-023).
 *
 * <p>
 * The places are pixels from a point of the game, Y down, as those of a {@link Mesh}:
 * {@link CommandBuffer#occluder(Occluder, float, float)} puts that point somewhere on the frame, and
 * {@link CommandBuffer#occluder(Occluder, float, float, float)} turns the shape about it. A shape holds three kinds of
 * edges, mixed as needed:
 * </p>
 * <ul>
 * <li>{@link #addOutline(double...)}: a solid, such as a crate or a character. It is lit itself, and its shadow starts
 * behind it. It casts none for a light placed inside it, such as a torch carried by a character;</li>
 * <li>{@link #addLine(double, double, double, double)}: a thin wall, which stops the light from both sides, wherever it
 * comes from;</li>
 * <li>{@link #addFace(double, double, double, double)}: one side of a solid too large or too irregular to be one
 * outline, such as the ground of a level. It stops the light that leaves the solid.</li>
 * </ul>
 *
 * <p>
 * A buffer refers to the shape until its next {@link CommandBuffer#clear()}: two shapes in a frame are two instances,
 * and a shape changes before the entries of a frame are given or after the present. The same instance is placed many
 * times. Nothing is allocated once the capacity fits. Not thread-safe: runtime thread, with the buffer.
 * </p>
 *
 * @since 11.0.0
 */
public final class Occluder
{
    /** Outline of an edge that stops the light from both sides. */
    static final int LINE = -1;
    /** Outline of an edge that is one side of a solid. */
    static final int FACE = -2;
    /** Values of a point. */
    private static final int PAIR = 2;
    /** Values of the smallest outline: three points. */
    private static final int MIN_OUTLINE = 3 * PAIR;
    /** Initial number of edges. */
    private static final int CAPACITY = 8;
    /** Growth factor of the arrays. */
    private static final int GROWTH = 2;
    /** Name of a place, for the message of a refusal. */
    private static final String NAME_PLACE = "Position";

    /** Horizontal starts of the edges. */
    private float[] startsX = new float[CAPACITY];
    /** Vertical starts of the edges. */
    private float[] startsY = new float[CAPACITY];
    /** Horizontal ends of the edges. */
    private float[] endsX = new float[CAPACITY];
    /** Vertical ends of the edges. */
    private float[] endsY = new float[CAPACITY];
    /** Outline of each edge, {@link #LINE} or {@link #FACE}. */
    private int[] outlines = new int[CAPACITY];
    /** Number of edges. */
    private int size;
    /** Number of outlines. */
    private int outlineCount;

    /**
     * Creates a solid rectangle.
     *
     * @param x The left edge in pixels (finite).
     * @param y The top edge in pixels (finite).
     * @param width The width in pixels (finite and positive).
     * @param height The height in pixels (finite and positive).
     * @return The shape.
     * @throws IllegalArgumentException If a value is out of range.
     */
    public static Occluder rectangle(double x, double y, double width, double height)
    {
        Checks.positive(width, "Width");
        Checks.positive(height, "Height");

        final Occluder occluder = new Occluder();
        occluder.addOutline(x, y, x + width, y, x + width, y + height, x, y + height);
        return occluder;
    }

    /**
     * Creates an empty shape, which stops no light.
     */
    public Occluder()
    {
        super();
    }

    /**
     * Removes every edge. The capacity is kept.
     */
    public void clear()
    {
        size = 0;
        outlineCount = 0;
    }

    /**
     * Adds a solid, closed from its last point to its first one. The points follow its border, in any order of turning;
     * the solid may be concave, and its border does not cross itself.
     *
     * @param points The horizontal then the vertical place of each point, in pixels (finite, at least three points).
     * @throws IllegalArgumentException If a value is out of range, or one is missing; nothing is added.
     */
    public void addOutline(double... points)
    {
        if (points == null || points.length < MIN_OUTLINE || points.length % PAIR != 0)
        {
            throw new IllegalArgumentException("Outline of less than three points, or with half a point");
        }
        double area = 0.0;
        for (int i = 0; i < points.length; i += PAIR)
        {
            Checks.finite(points[i], points[i + 1], NAME_PLACE);
            final int next = (i + PAIR) % points.length;
            area += points[i] * points[next + 1] - points[next] * points[i + 1];
        }
        for (int i = 0; i < points.length; i += PAIR)
        {
            final int next = (i + PAIR) % points.length;
            // Every edge keeps the solid on its right, as a face does.
            final int from = area < 0.0 ? next : i;
            final int to = area < 0.0 ? i : next;
            add(outlineCount, points[from], points[from + 1], points[to], points[to + 1]);
        }
        outlineCount++;
    }

    /**
     * Adds a thin wall, which stops the light from both sides.
     *
     * @param startX The horizontal place of its first end in pixels (finite).
     * @param startY The vertical place of its first end in pixels (finite).
     * @param endX The horizontal place of its other end in pixels (finite).
     * @param endY The vertical place of its other end in pixels (finite).
     * @throws IllegalArgumentException If a value is not finite; nothing is added.
     */
    public void addLine(double startX, double startY, double endX, double endY)
    {
        check(startX, startY, endX, endY);
        add(LINE, startX, startY, endX, endY);
    }

    /**
     * Adds one side of a solid, which stops the light that leaves the solid through it and lets in the light that
     * enters. The solid is on the right of the side, seen on the screen by someone who walks from its start to its end:
     * the top of the ground goes from left to right.
     *
     * @param startX The horizontal place of its start in pixels (finite).
     * @param startY The vertical place of its start in pixels (finite).
     * @param endX The horizontal place of its end in pixels (finite).
     * @param endY The vertical place of its end in pixels (finite).
     * @throws IllegalArgumentException If a value is not finite; nothing is added.
     */
    public void addFace(double startX, double startY, double endX, double endY)
    {
        check(startX, startY, endX, endY);
        add(FACE, startX, startY, endX, endY);
    }

    /**
     * Returns the number of edges.
     *
     * @return The number of edges, those of the outlines included.
     */
    public int getEdgeCount()
    {
        return size;
    }

    /**
     * Returns the horizontal place of the start of an edge.
     *
     * @param edge The edge, in the order added.
     * @return The place in pixels.
     * @throws IndexOutOfBoundsException If the edge does not exist.
     */
    public float getStartX(int edge)
    {
        check(edge);
        return startsX[edge];
    }

    /**
     * Returns the vertical place of the start of an edge.
     *
     * @param edge The edge, in the order added.
     * @return The place in pixels.
     * @throws IndexOutOfBoundsException If the edge does not exist.
     */
    public float getStartY(int edge)
    {
        check(edge);
        return startsY[edge];
    }

    /**
     * Returns the horizontal place of the end of an edge.
     *
     * @param edge The edge, in the order added.
     * @return The place in pixels.
     * @throws IndexOutOfBoundsException If the edge does not exist.
     */
    public float getEndX(int edge)
    {
        check(edge);
        return endsX[edge];
    }

    /**
     * Returns the vertical place of the end of an edge.
     *
     * @param edge The edge, in the order added.
     * @return The place in pixels.
     * @throws IndexOutOfBoundsException If the edge does not exist.
     */
    public float getEndY(int edge)
    {
        check(edge);
        return endsY[edge];
    }

    /**
     * Returns the outline of an edge.
     *
     * @param edge The edge.
     * @return The index of its outline, {@link #LINE} or {@link #FACE}.
     */
    int getOutline(int edge)
    {
        return outlines[edge];
    }

    /**
     * Tells whether a point is inside an outline.
     *
     * @param first The first edge of the outline.
     * @param x The horizontal place of the point.
     * @param y The vertical place of the point.
     * @return {@code true} if it is inside.
     */
    boolean isInside(int first, double x, double y)
    {
        boolean inside = false;
        for (int edge = first; edge < size && outlines[edge] == outlines[first]; edge++)
        {
            final double startY = startsY[edge];
            final double endY = endsY[edge];
            if (startY > y != endY > y)
            {
                final double part = (y - startY) / (endY - startY);
                inside ^= x < startsX[edge] + part * ((double) endsX[edge] - startsX[edge]);
            }
        }
        return inside;
    }

    /**
     * Adds an edge, growing the arrays when full.
     *
     * @param outline The index of its outline, {@link #LINE} or {@link #FACE}.
     * @param startX The horizontal start.
     * @param startY The vertical start.
     * @param endX The horizontal end.
     * @param endY The vertical end.
     */
    private void add(int outline, double startX, double startY, double endX, double endY)
    {
        if (size == outlines.length)
        {
            final int capacity = size * GROWTH;
            startsX = Arrays.copyOf(startsX, capacity);
            startsY = Arrays.copyOf(startsY, capacity);
            endsX = Arrays.copyOf(endsX, capacity);
            endsY = Arrays.copyOf(endsY, capacity);
            outlines = Arrays.copyOf(outlines, capacity);
        }
        startsX[size] = (float) startX;
        startsY[size] = (float) startY;
        endsX[size] = (float) endX;
        endsY[size] = (float) endY;
        outlines[size] = outline;
        size++;
    }

    /**
     * Checks the ends of an edge.
     *
     * @param startX The horizontal start.
     * @param startY The vertical start.
     * @param endX The horizontal end.
     * @param endY The vertical end.
     * @throws IllegalArgumentException If a value is not finite.
     */
    private static void check(double startX, double startY, double endX, double endY)
    {
        Checks.finite(startX, startY, NAME_PLACE);
        Checks.finite(endX, endY, NAME_PLACE);
    }

    /**
     * Checks that an edge exists.
     *
     * @param edge The index of the edge.
     * @throws IndexOutOfBoundsException If it does not exist.
     */
    private void check(int edge)
    {
        if (edge < 0 || edge >= size)
        {
            throw new IndexOutOfBoundsException("Edge " + edge + " outside [0, " + size + ')');
        }
    }
}
