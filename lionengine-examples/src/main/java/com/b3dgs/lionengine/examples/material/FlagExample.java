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
 * Flag that waves in the wind: its picture is drawn on a {@link Mesh} whose vertices move (REQ-DOC-001,
 * REQ-SPRITE-021, ADR-0582).
 *
 * <p>
 * The mesh is a grid over the picture, in the pixels of the picture: the vertices of the left side, on the pole, never
 * move, the others follow a sine that grows to the right, and their color darkens the folds. The buffer copies the mesh
 * when the entry is added, so that one mesh can draw several flags of a frame. Moving the vertices allocates nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class FlagExample
{
    /** Width of the picture in pixels. */
    public static final int WIDTH = 48;
    /** Height of the picture in pixels. */
    public static final int HEIGHT = 30;
    /** Columns of cells of the mesh. */
    public static final int COLUMNS = 12;

    /** Largest move of the right side in pixels. */
    private static final double MOVE = 4.0;
    /** Radians of the wave from the pole to the right side. */
    private static final double LENGTH = 7.0;
    /** Radians the wave advances by second. */
    private static final double SPEED = 6.0;
    /** Opacity of the vertices. */
    private static final int OPAQUE = 0xFF000000;
    /** One step of gray. */
    private static final int GRAY = 0x010101;
    /** Mean light of the folds. */
    private static final int LIGHT = 215;
    /** Largest change of the light in a fold. */
    private static final int FOLD = 40;
    /** Colors of the bands. */
    private static final int[] BANDS =
    {
        0xFF2060C0, 0xFFF0F0F0, 0xFFD03030
    };

    /** Texture store of the backend. */
    private final TextureStore textures;
    /** Texture of the picture, owned by the example. */
    private final int picture;
    /** Mesh the picture is drawn on. */
    private final Mesh mesh = Mesh.grid(COLUMNS, 1, WIDTH, HEIGHT);
    /** Phase of the wave in radians. */
    private double phase;

    /**
     * Creates the flag.
     *
     * @param textures The texture store of the backend.
     */
    public FlagExample(TextureStore textures)
    {
        super();
        this.textures = textures;
        final int[] pixels = new int[WIDTH * HEIGHT];
        for (int i = 0; i < pixels.length; i++)
        {
            pixels[i] = BANDS[i % WIDTH * BANDS.length / WIDTH];
        }
        picture = textures.create(WIDTH, HEIGHT, pixels);
        update(0.0);
    }

    /**
     * Waves the flag.
     *
     * @param seconds The seconds of the step.
     */
    public void update(double seconds)
    {
        phase += SPEED * seconds;
        for (int column = 0; column <= COLUMNS; column++)
        {
            final double part = (double) column / COLUMNS;
            final double angle = LENGTH * part - phase;
            final double offset = MOVE * part * Math.sin(angle);
            final int color = OPAQUE | (int) (LIGHT + FOLD * part * Math.cos(angle)) * GRAY;
            final int below = column + COLUMNS + 1;
            mesh.setPosition(column, part * WIDTH, offset);
            mesh.setPosition(below, part * WIDTH, HEIGHT + offset);
            mesh.setColor(column, color);
            mesh.setColor(below, color);
        }
    }

    /**
     * Draws the flag.
     *
     * @param commands The command buffer of the frame.
     * @param x The horizontal position of the top of the pole in pixels.
     * @param y The vertical position of the top of the pole in pixels.
     */
    public void render(CommandBuffer commands, float x, float y)
    {
        commands.add(picture, 0, 0, WIDTH, HEIGHT).position(x, y).mesh(mesh, WrapMode.CLAMP);
    }

    /**
     * Releases the texture.
     */
    public void close()
    {
        textures.release(picture);
    }
}
