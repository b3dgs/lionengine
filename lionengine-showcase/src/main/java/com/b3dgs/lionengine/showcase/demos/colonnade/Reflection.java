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
package com.b3dgs.lionengine.showcase.demos.colonnade;

import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Mesh;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.WrapMode;
import com.b3dgs.lionengine.showcase.demos.DemoKit;

/**
 * The reflection of the night in the wet ground of the walk (REQ-SPRITE-021, REQ-SPRITE-022, ADR-0599).
 *
 * <p>
 * The world seen in a flat ground is the world seen by a camera as far under the ground as the walker is above it,
 * turned over at the horizon. The scene draws that second view into a texture, with {@link #getCommands()} and
 * {@link #draw()}; {@link #render(CommandBuffer, Projection)} then shows its part above the horizon upside down under
 * it, on a grid whose rows slide sideways as ripples do and fade toward the walker. The ripples lie on the ground: they
 * come with the walk and grow as they come near.
 * </p>
 */
final class Reflection
{
    /** Render layer of the reflection, above the scenery and under the objects. */
    static final int LAYER = 3;
    /** Rows of the grid, from the horizon to the bottom of the frame. */
    static final int ROWS = 60;

    /** Entries of the second view at first, enough for the scenery and the objects. */
    private static final int CAPACITY = 160;
    /** Opacity of the reflection at the horizon, on 255. */
    private static final double FAR_ALPHA = 150.0;
    /** Opacity lost by the reflection down to the bottom of the frame, on 255. */
    private static final double FADE = 95.0;
    /** Reach of a ripple at the bottom of the frame, in pixels. */
    private static final double RIPPLE = 3.5;
    /** Ripples on each meter of the ground. */
    private static final double RIPPLES = 0.45;
    /** Ripples on each meter of a second wave, which breaks the evenness of the first. */
    private static final double CROSS = 1.13;
    /** Share of the second wave. */
    private static final double CROSS_SHARE = 0.4;
    /** Place of the opacity in a color. */
    private static final int ALPHA_SHIFT = 24;
    /** A white that keeps the colors of the picture. */
    private static final int WHITE = 0xFFFFFF;

    /** The renderer, which draws the second view. */
    private final RenderBackend renderer;
    /** The texture of the second view. */
    private final int texture;
    /** The commands of the second view. */
    private final CommandBuffer commands = new CommandBuffer(DemoKit.WIDTH, DemoKit.HEIGHT, CAPACITY);
    /** The rows of the ground, from the horizon down. */
    private final Mesh water = new Mesh(2 * (ROWS + 1), 2 * ROWS);

    /**
     * Creates the reflection.
     *
     * @param renderer The renderer of the demo.
     */
    Reflection(RenderBackend renderer)
    {
        super();

        this.renderer = renderer;
        texture = renderer.getTextureStore().createTarget(DemoKit.WIDTH, DemoKit.HEIGHT);
    }

    /**
     * Returns the commands of the view from under the ground.
     *
     * @return The commands, to be cleared then filled at each frame before {@link #draw()}.
     */
    CommandBuffer getCommands()
    {
        return commands;
    }

    /**
     * Returns the texture the second view is drawn into.
     *
     * @return Its handle.
     */
    int getTexture()
    {
        return texture;
    }

    /**
     * Draws the second view into its texture, before the frame is presented.
     */
    void draw()
    {
        renderer.draw(texture, commands);
    }

    /**
     * Draws the reflection on the ground.
     *
     * @param frame The render commands of the frame.
     * @param projection The projection, its camera where the walker is.
     */
    void render(CommandBuffer frame, Projection projection)
    {
        final double horizon = projection.getVanishingY();
        final double ground = DemoKit.HEIGHT - horizon;
        // The depth of a row is this value over its distance under the horizon
        final double depth = projection.getCameraY() * projection.getPixelsPerUnit() * projection.getReferenceDepth();
        water.clear();
        for (int row = 0; row <= ROWS; row++)
        {
            final double part = (double) row / ROWS;
            final double down = ground * part;
            final double z = projection.getCameraZ() + depth / Math.max(1.0, down);
            final double wave = Wave.at(z * RIPPLES) + CROSS_SHARE * Wave.at(z * CROSS);
            final double shift = wave * RIPPLE * part;
            final int color = (int) (FAR_ALPHA - FADE * part) << ALPHA_SHIFT | WHITE;
            addRow(horizon, down, shift, color);
        }
        frame.add(texture, 0, 0, DemoKit.WIDTH, DemoKit.HEIGHT).mesh(water, WrapMode.CLAMP).layer(LAYER);
    }

    /**
     * Adds a row of the ground, and joins it to the previous one.
     *
     * @param horizon The row of the horizon, in pixels.
     * @param down The distance of the row under the horizon, in pixels.
     * @param shift The place of the ripple there, in pixels.
     * @param color The color of the row.
     */
    private void addRow(double horizon, double down, double shift, int color)
    {
        final int left = water.addVertex(0.0, horizon + down, shift, horizon - down);
        final int right = water.addVertex(DemoKit.WIDTH, horizon + down, DemoKit.WIDTH + shift, horizon - down);
        water.setColor(left, color);
        water.setColor(right, color);
        if (left > 0)
        {
            water.addTriangle(left - 2, right - 2, right);
            water.addTriangle(left - 2, right, left);
        }
    }

    /**
     * Releases the texture.
     */
    void release()
    {
        renderer.getTextureStore().release(texture);
    }
}
