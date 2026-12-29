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
package com.b3dgs.lionengine.examples.material;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Mesh;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.render.WrapMode;

/**
 * Tiled ground in perspective, drawn as one entry: each line of the frame is a strip of a mesh with a zoom of its own,
 * and takes its colors from a line palette, which fades the tiles into the haze of the horizon (REQ-DOC-001,
 * REQ-SPRITE-021, REQ-RASTER-001, ADR-0618).
 *
 * <p>
 * Moving forward changes only the points of the picture the strips show: neither the texture nor the colors.
 * </p>
 *
 * @since 11.0.0
 */
public final class GroundExample
{
    /** Width of the ground in pixels. */
    public static final int WIDTH = 80;
    /** Height of the ground in pixels, one strip per line. */
    public static final int HEIGHT = 14;

    /** Side of the picture, two tiles by two. */
    private static final int SIDE = 16;
    /** Colors of the picture, the light and the dark tiles. */
    private static final int[] TILES =
    {
        0xFFD0B070, 0xFF704020
    };
    /** Color of the haze, on the line of the horizon. */
    private static final int HAZE = 0x90A0C0;
    /** Vertices of a strip. */
    private static final int CORNERS = 4;
    /** Lines between the eye level and the first strip. */
    private static final double NEAR = 4.0;
    /** Texels a pixel spans, one line under the eye level. */
    private static final double ZOOM = 8.0;
    /** Distance in texels, one line under the eye level. */
    private static final double DISTANCE = 64.0;
    /** Speed in texels per second. */
    private static final double SPEED = 24.0;
    /** Position of the red channel. */
    private static final int RED = 16;
    /** Bits of a channel. */
    private static final int CHANNEL_BITS = 8;
    /** Mask of a channel. */
    private static final int CHANNEL = 0xFF;

    /** Texture store. */
    private final TextureStore textures;
    /** Picture, owned by the example. */
    private final int picture;
    /** Tile of each texel, owned by the example. */
    private final int indexMap;
    /** Colors of the tiles on each line, owned by the example. */
    private final int linePalette;
    /** Strips, from the horizon down. */
    private final Mesh mesh = new Mesh(HEIGHT * CORNERS, HEIGHT * 2);
    /** Distance covered in texels, kept in the picture. */
    private double covered;

    /**
     * Creates the ground.
     *
     * @param textures The texture store of the backend.
     * @param horizon The line of the frame of its first strip, from {@code 0} at the top: a line palette holds the
     *            colors of the lines of the frame, wherever the entry is.
     */
    public GroundExample(TextureStore textures, int horizon)
    {
        super();
        this.textures = textures;
        final int[] pixels = new int[SIDE * SIDE];
        final byte[] slots = new byte[pixels.length];
        for (int i = 0; i < pixels.length; i++)
        {
            final int tile = (i % SIDE * 2 / SIDE + i / SIDE * 2 / SIDE) % 2;
            pixels[i] = TILES[tile];
            slots[i] = (byte) (tile + 1);
        }
        picture = textures.create(SIDE, SIDE, pixels);
        indexMap = textures.createIndexMap(0, 0, SIDE, SIDE, TILES.length, slots);

        final int[] colors = new int[(horizon + HEIGHT) * TILES.length];
        for (int line = 0; line < HEIGHT; line++)
        {
            for (int tile = 0; tile < TILES.length; tile++)
            {
                colors[(horizon + line) * TILES.length + tile] = fade(TILES[tile], line);
            }
            final int first = mesh.addVertex(0.0, line, 0.0, 0.0);
            mesh.addVertex(WIDTH, line, 0.0, 0.0);
            mesh.addVertex(0.0, line + 1.0, 0.0, 0.0);
            final int last = mesh.addVertex(WIDTH, line + 1.0, 0.0, 0.0);
            mesh.addTriangle(first, first + 1, last);
            mesh.addTriangle(first, last, last - 1);
        }
        linePalette = textures.createLinePalette(TILES.length, horizon + HEIGHT, colors);
        update(0.0);
    }

    /**
     * Fades a color into the haze.
     *
     * @param color The color of a tile.
     * @param line The line under the horizon.
     * @return The haze on the first line, the color after the last one.
     */
    private static int fade(int color, int line)
    {
        int faded = 0;
        for (int shift = RED; shift >= 0; shift -= CHANNEL_BITS)
        {
            final int far = HAZE >> shift & CHANNEL;
            final int near = color >> shift & CHANNEL;
            faded |= far + (near - far) * line / HEIGHT << shift;
        }
        return faded;
    }

    /**
     * Moves forward.
     *
     * @param seconds The seconds of the step.
     */
    public void update(double seconds)
    {
        covered = (covered + SPEED * seconds) % SIDE;
        for (int line = 0; line < HEIGHT; line++)
        {
            final double depth = line + NEAR;
            final double side = ZOOM / depth * WIDTH / 2.0;
            final double row = DISTANCE / depth + covered;
            for (int corner = 0; corner < CORNERS; corner++)
            {
                mesh.setPicture(line * CORNERS + corner, corner % 2 == 0 ? -side : side, row);
            }
        }
    }

    /**
     * Draws the ground, its first strip on the line given to the constructor.
     *
     * @param commands The command buffer of the frame.
     * @param x The horizontal position of its left side in pixels.
     * @param y The vertical position of its first strip in pixels, relative to the viewport.
     */
    public void render(CommandBuffer commands, float x, float y)
    {
        commands.add(picture, 0, 0, SIDE, SIDE)
                .position(x, y)
                .raster(indexMap, linePalette)
                .mesh(mesh, WrapMode.REPEAT);
    }

    /**
     * Releases the texture, its index map and its line palette.
     */
    public void close()
    {
        textures.release(picture);
        textures.release(indexMap);
        textures.release(linePalette);
    }
}
