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
package com.b3dgs.lionengine.tilemap;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Draws the entries of a command buffer into a picture of a view, as the AWT backend draws (ADR-0223, decision 8),
 * for the tests that compare the tiles of a map with its chunks: each pixel center of the view is taken back through
 * the transform of an entry to the nearest texel of its source, and the normals are decoded, turned by the flips and
 * the rotation of the entry, and encoded again.
 */
final class TileRaster
{
    /** Half of a pixel. */
    private static final double HALF = 0.5;
    /** Largest value of a color component. */
    private static final int COMPONENT = 255;
    /** Half of the encoding range of a normal component. */
    private static final double ENCODING = 127.5;

    /** The render backend, which keeps the pixels of the textures. */
    private final RecordingBackend backend;
    /** Width of the view in pixels. */
    private final int width;
    /** Height of the view in pixels. */
    private final int height;

    /**
     * Creates a raster.
     *
     * @param backend The render backend, which keeps the pixels of the textures.
     * @param width The width of the view in pixels.
     * @param height The height of the view in pixels.
     */
    TileRaster(RecordingBackend backend, int width, int height)
    {
        super();

        this.backend = backend;
        this.width = width;
        this.height = height;
    }

    /**
     * Returns the cosine of a rotation of a multiple of 90 degrees, exact.
     *
     * @param degrees The rotation.
     * @return The cosine, {@code -1}, {@code 0} or {@code 1}.
     */
    private static int cos(float degrees)
    {
        return (int) Math.round(Math.cos(Math.toRadians(degrees)));
    }

    /**
     * Returns the sine of a rotation of a multiple of 90 degrees, exact.
     *
     * @param degrees The rotation.
     * @return The sine, {@code -1}, {@code 0} or {@code 1}.
     */
    private static int sin(float degrees)
    {
        return (int) Math.round(Math.sin(Math.toRadians(degrees)));
    }

    /**
     * Turns an encoded normal with an entry as a backend does (ADR-0223, decision 6): decoded and normalized, flipped
     * by the signs of the scale and rotated on screen, encoded again, rounding half up.
     *
     * @param normal The normal, {@code 0xAARRGGBB}, red to the right, green up, blue toward the viewer.
     * @param command The entry.
     * @param cos The cosine of its rotation.
     * @param sin The sine of its rotation.
     * @return The normal of the frame, opaque.
     */
    private static int turn(int normal, RenderCommand command, int cos, int sin)
    {
        double nx = decode(normal >> 16);
        double ny = decode(normal >> 8);
        double nz = decode(normal);
        final double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
        nx /= length;
        ny /= length;
        nz /= length;
        // To the screen, Y down: (nx, -ny), flipped by the scale, rotated counter-clockwise on screen, back to Y up.
        final double sx = Math.signum(command.getScaleX()) * nx;
        final double sy = -Math.signum(command.getScaleY()) * ny;
        final double rx = sx * cos + sy * sin;
        final double ry = -sx * sin + sy * cos;
        return 0xFF000000 | encode(rx) << 16 | encode(-ry) << 8 | encode(nz);
    }

    /**
     * Decodes a component of a normal.
     *
     * @param value The value, its low byte read.
     * @return The component, in {@code [-1, 1]}.
     */
    private static double decode(int value)
    {
        return 2.0 * (value & COMPONENT) / COMPONENT - 1.0;
    }

    /**
     * Encodes a component of a normal, rounding half up.
     *
     * @param component The component, in {@code [-1, 1]}.
     * @return The value, in {@code [0, 255]}.
     */
    private static int encode(double component)
    {
        return (int) Math.floor((component + 1.0) * ENCODING + HALF);
    }

    /**
     * Draws the colors or the normals of the commands of a buffer into a picture of the view, in their order: each
     * pixel center taken back through the transform of an entry (rotations of a multiple of 90 degrees), the nearest
     * texel of its source read when its color is not transparent; a normal turned with the entry.
     *
     * @param commands The command buffer.
     * @param normals {@code true} to draw the normals, {@code false} for the colors.
     * @return The picture, row-major from the top.
     */
    int[] draw(CommandBuffer commands, boolean normals)
    {
        final int[] picture = new int[width * height];
        final RenderCommand command = new RenderCommand();
        for (int rank = 0; rank < commands.size(); rank++)
        {
            commands.read(rank, command);
            for (int y = 0; y < height; y++)
            {
                for (int x = 0; x < width; x++)
                {
                    drawPixel(command, normals, picture, x, y);
                }
            }
        }
        return picture;
    }

    /**
     * Draws one pixel of the view for an entry, if the entry covers it.
     *
     * @param command The entry.
     * @param normals {@code true} to draw the normals, {@code false} for the colors.
     * @param picture The picture.
     * @param x The horizontal pixel of the view.
     * @param y The vertical pixel of the view, from the top.
     */
    private void drawPixel(RenderCommand command, boolean normals, int[] picture, int x, int y)
    {
        final int cos = cos(command.getRotation());
        final int sin = sin(command.getRotation());
        final double dx = x + HALF - command.getX();
        final double dy = y + HALF - command.getY();
        // The inverse rotation, Y down, counter-clockwise on screen, then the inverse scale, about the pivot.
        final double u = (dx * cos - dy * sin) / command.getScaleX() + command.getPivotX();
        final double v = (dx * sin + dy * cos) / command.getScaleY() + command.getPivotY();
        final int texelX = (int) Math.floor(u);
        final int texelY = (int) Math.floor(v);
        if (texelX >= 0 && texelX < command.getSourceWidth() && texelY >= 0 && texelY < command.getSourceHeight())
        {
            final int stride = backend.getTextureWidth(command.getTexture());
            final int index = (command.getSourceY() + texelY) * stride + command.getSourceX() + texelX;
            final int color = backend.getPixels(command.getTexture())[index];
            if (color >>> 24 != 0)
            {
                if (normals)
                {
                    final int normal = backend.getPixels(command.getNormalMap())[index];
                    picture[y * width + x] = turn(normal, command, cos, sin);
                }
                else
                {
                    picture[y * width + x] = color;
                }
            }
        }
    }
}
