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

import com.b3dgs.lionengine.render.CpuShader;
import com.b3dgs.lionengine.render.EntryTriangles;
import com.b3dgs.lionengine.render.Mesh;
import com.b3dgs.lionengine.render.RenderCommand;

/**
 * Drawing of the triangles of an entry (ADR-0581, ADR-0582). A pixel is drawn when its center is inside a triangle; on
 * a shared side it belongs to one of the two, so that a mesh has neither hole nor pixel drawn twice.
 */
final class AwtTriangles
{
    /** Steps of a position inside a pixel, those of the graphics cards. */
    private static final int STEPS = 256;
    /** Farthest position drawn, in pixels, for the products to fit a {@code long}. */
    private static final double FARTHEST = 1 << 21;
    /** Largest value of a channel. */
    private static final int CHANNEL = 0xFF;
    /** Bits of a channel. */
    private static final int CHANNEL_BITS = 8;
    /** Channels of a color. */
    private static final int CHANNELS = 4;
    /** Shift of the alpha. */
    private static final int ALPHA_SHIFT = 24;
    /** White without transparency. */
    private static final int WHITE = 0xFFFFFFFF;
    /** To round. */
    private static final double HALF = 0.5;
    /** Rank of the third corner. */
    private static final int THIRD = 2;

    /** Triangles of the entry. */
    private final EntryTriangles triangles = new EntryTriangles();
    /** Picture of the entry. */
    private final AwtShaderInput input = new AwtShaderInput();
    /** Vertices of the triangle, turning clockwise. */
    private final int[] vertices = new int[Mesh.CORNERS];
    /** Horizontal positions of its corners, in steps. */
    private final long[] cornersX = new long[Mesh.CORNERS];
    /** Vertical positions of its corners, in steps. */
    private final long[] cornersY = new long[Mesh.CORNERS];
    /** Distances of the pixel to the side opposite each corner, times the length of the side. */
    private final long[] distances = new long[Mesh.CORNERS];
    /** Same at the first pixel of the row. */
    private final long[] starts = new long[Mesh.CORNERS];
    /** Change of the distances from a pixel to the one at its right. */
    private final long[] stepsX = new long[Mesh.CORNERS];
    /** Change of the distances from a row to the one below. */
    private final long[] stepsY = new long[Mesh.CORNERS];
    /** Left side of the area drawn, included. */
    private int clipLeft;
    /** Top side of the area drawn, included. */
    private int clipTop;
    /** Right side of the area drawn, excluded. */
    private int clipRight;
    /** Bottom side of the area drawn, excluded. */
    private int clipBottom;
    /** Whether the corners of the triangle have the same color. */
    private boolean plain;

    /**
     * Creates the drawing.
     */
    AwtTriangles()
    {
        super();
    }

    /**
     * Draws an entry inside its viewport.
     *
     * @param command The entry, its texture alive.
     * @param textures The textures.
     * @param shader The shader that colors it, {@code null} for none.
     * @param output What is done of each pixel.
     * @param pixels The pixels of the picture drawn on.
     * @param width The width of this picture in pixels.
     * @param height The height of this picture in pixels.
     */
    void draw(RenderCommand command,
              AwtTextures textures,
              CpuShader shader,
              AwtShapeOutput output,
              int[] pixels,
              int width,
              int height)
    {
        final int texture = command.getTexture();
        clipLeft = command.getClipLeft(width);
        clipTop = command.getClipTop(height);
        clipRight = command.getClipRight(width);
        clipBottom = command.getClipBottom(height);
        triangles.read(command, textures.getWidth(texture), textures.getHeight(texture));
        input.read(command, textures, shader);
        for (int triangle = 0; triangle < triangles.getTriangleCount(); triangle++)
        {
            final long area = prepare(triangle);
            if (area > 0)
            {
                fill(area, output, pixels, width);
            }
        }
    }

    /**
     * Reads the corners of a triangle and orders them clockwise.
     *
     * @param triangle The rank of the triangle.
     * @return Twice its area in square steps, {@code 0} when nothing is drawn.
     */
    private long prepare(int triangle)
    {
        for (int corner = 0; corner < Mesh.CORNERS; corner++)
        {
            read(corner, triangles.getVertex(triangle, corner));
        }
        long area = side(0, 1, cornersX[THIRD], cornersY[THIRD]);
        if (area < 0)
        {
            final int second = vertices[1];
            read(1, vertices[THIRD]);
            read(THIRD, second);
            area = -area;
        }
        final int color = triangles.getColor(vertices[0]);
        plain = color == triangles.getColor(vertices[1]) && color == triangles.getColor(vertices[THIRD]);
        return area;
    }

    /**
     * Reads a corner.
     *
     * @param corner The rank of the corner in the triangle.
     * @param vertex The vertex.
     */
    private void read(int corner, int vertex)
    {
        vertices[corner] = vertex;
        cornersX[corner] = toSteps(triangles.getX(vertex));
        cornersY[corner] = toSteps(triangles.getY(vertex));
    }

    /**
     * Rounds a position to a step.
     *
     * @param position The position in pixels.
     * @return The position in steps.
     */
    private static long toSteps(float position)
    {
        return Math.round(Math.clamp(position, -FARTHEST, FARTHEST) * STEPS);
    }

    /**
     * Tells on which side of the line through two corners a point is.
     *
     * @param from The first corner.
     * @param to The second corner.
     * @param x The horizontal position of the point, in steps.
     * @param y The vertical position of the point, in steps.
     * @return A positive value on the right of the line, its distance times the length of the side.
     */
    private long side(int from, int to, long x, long y)
    {
        return (cornersX[to] - cornersX[from]) * (y - cornersY[from])
               - (cornersY[to] - cornersY[from]) * (x - cornersX[from]);
    }

    /**
     * Draws the pixels of the triangle read.
     *
     * @param area Twice its area in square steps.
     * @param output What is done of each pixel.
     * @param pixels The pixels of the picture drawn on.
     * @param width The width of this picture in pixels.
     */
    private void fill(long area, AwtShapeOutput output, int[] pixels, int width)
    {
        final int left = Math.max(clipLeft, first(cornersX));
        final int top = Math.max(clipTop, first(cornersY));
        final int right = Math.min(clipRight, last(cornersX));
        final int bottom = Math.min(clipBottom, last(cornersY));
        start(left, top);
        for (int y = top; y < bottom; y++)
        {
            System.arraycopy(starts, 0, distances, 0, Mesh.CORNERS);
            for (int x = left; x < right; x++)
            {
                if ((distances[0] | distances[1] | distances[THIRD]) >= 0)
                {
                    final int color = color(area);
                    if (color >>> ALPHA_SHIFT > 0)
                    {
                        output.write(pixels, y * width + x, color);
                    }
                }
                move(distances, stepsX);
            }
            move(starts, stepsY);
        }
    }

    /**
     * Returns the first pixel whose center can be inside.
     *
     * @param corners The positions of the corners, in steps.
     * @return The pixel.
     */
    private static int first(long... corners)
    {
        return (int) Math.floorDiv(Math.min(corners[0], Math.min(corners[1], corners[THIRD])), STEPS);
    }

    /**
     * Returns the pixel after the last one whose center can be inside.
     *
     * @param corners The positions of the corners, in steps.
     * @return The pixel.
     */
    private static int last(long... corners)
    {
        return (int) Math.floorDiv(Math.max(corners[0], Math.max(corners[1], corners[THIRD])), STEPS) + 1;
    }

    /**
     * Computes the distances at a pixel. A center on a side belongs to the triangle only for a left or top side, the
     * distances being whole numbers.
     *
     * @param x The pixel.
     * @param y The row.
     */
    private void start(int x, int y)
    {
        final long centerX = (long) x * STEPS + STEPS / 2;
        final long centerY = (long) y * STEPS + STEPS / 2;
        for (int corner = 0; corner < Mesh.CORNERS; corner++)
        {
            final int from = (corner + 1) % Mesh.CORNERS;
            final int to = (corner + 2) % Mesh.CORNERS;
            final long deltaX = cornersX[to] - cornersX[from];
            final long deltaY = cornersY[to] - cornersY[from];
            final boolean owned = deltaY < 0 || deltaY == 0 && deltaX > 0;
            starts[corner] = side(from, to, centerX, centerY) - (owned ? 0 : 1);
            stepsX[corner] = -deltaY * STEPS;
            stepsY[corner] = deltaX * STEPS;
        }
    }

    /**
     * Adds the steps to the distances.
     *
     * @param values The distances.
     * @param steps The steps.
     */
    private static void move(long[] values, long[] steps)
    {
        for (int i = 0; i < Mesh.CORNERS; i++)
        {
            values[i] += steps[i];
        }
    }

    /**
     * Returns the color of the pixel: the one of the picture or of the shader, times the one of the vertices.
     *
     * @param area Twice the area of the triangle in square steps.
     * @return The straight color.
     */
    private int color(long area)
    {
        final double second = (double) distances[1] / area;
        final double third = (double) distances[THIRD] / area;
        final int a = vertices[0];
        final int b = vertices[1];
        final int c = vertices[THIRD];
        final int color = input.shade(mix(triangles.getU(a), triangles.getU(b), triangles.getU(c), second, third),
                                      mix(triangles.getV(a), triangles.getV(b), triangles.getV(c), second, third));
        final int first = triangles.getColor(a);
        if (plain && first == WHITE || color == 0)
        {
            return color;
        }
        int result = 0;
        for (int channel = 0; channel < CHANNELS; channel++)
        {
            final int shift = channel * CHANNEL_BITS;
            final double factor = mix(first >> shift & CHANNEL,
                                      triangles.getColor(b) >> shift & CHANNEL,
                                      triangles.getColor(c) >> shift & CHANNEL,
                                      second,
                                      third);
            result |= (int) ((color >> shift & CHANNEL) * factor / CHANNEL + HALF) << shift;
        }
        return result;
    }

    /**
     * Mixes a value of the three corners.
     *
     * @param a The value of the first corner.
     * @param b The value of the second corner.
     * @param c The value of the third corner.
     * @param second The part of the second corner, from {@code 0} to {@code 1}.
     * @param third The part of the third corner, from {@code 0} to {@code 1}.
     * @return The value at the pixel.
     */
    private static double mix(double a, double b, double c, double second, double third)
    {
        return a + (b - a) * second + (c - a) * third;
    }
}
