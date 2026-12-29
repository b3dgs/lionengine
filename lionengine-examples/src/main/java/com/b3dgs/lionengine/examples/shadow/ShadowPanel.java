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
package com.b3dgs.lionengine.examples.shadow;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Occluder;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.render.Viewport;

/**
 * The shadow of a crate, sharp then soft, side by side in one picture that a program can check: the same on every
 * renderer (ADR-0603, REQ-SPRITE-023).
 *
 * @since 11.0.0
 */
public final class ShadowPanel
{
    /** Width of the panel in pixels. */
    public static final int WIDTH = 112;
    /** Height of the panel in pixels. */
    public static final int HEIGHT = 40;

    /** Width of one shadow in pixels. */
    private static final int SIDE = WIDTH / 2;
    /** Width of the floor of one shadow. */
    private static final float FLOOR_WIDTH = 56.0F;
    /** Height of the floor, the one of the panel. */
    private static final float FLOOR_HEIGHT = 40.0F;
    /** Horizontal place of the light. */
    private static final float LIGHT = 6.0F;
    /** Vertical place of the light, in the middle. */
    private static final float LIGHT_ROW = 20.0F;
    /** Radius of the light in pixels. */
    private static final float RADIUS = 80.0F;
    /** Half length of the source of the soft shadow. */
    private static final float SIZE = 8.0F;
    /** Left side of the crate. */
    private static final float CRATE = 20.0F;
    /** Side of the crate. */
    private static final float CRATE_SIDE = 8.0F;
    /** Top side of the crate. */
    private static final float TOP = 16.0F;
    /** Column in the middle of the crate. */
    private static final int INSIDE = 24;
    /** Column behind the crate where the shadows are checked. */
    private static final int BEHIND = 44;
    /** Row of the soft border, out of the sharp shadow. */
    private static final int BESIDE = 6;
    /** Color where no light goes. */
    private static final int AMBIENT = 0x202020;
    /** Color of the light. */
    private static final int LIGHT_COLOR = 0xFFFFFF;
    /** Color of the floor. */
    private static final int FLOOR = 0xFFC0C0C0;
    /** Color of the crate. */
    private static final int WOOD = 0xFFC09060;
    /** Color of the floor in the shadow. */
    private static final int DARK = 0x181818;
    /** Largest difference of a channel for the same color. */
    private static final int TOLERANCE = 3;
    /** Mask of a channel. */
    private static final int CHANNEL = 0xFF;

    /** The texture store of the backend. */
    private final TextureStore textures;
    /** The white texel. */
    private final int white;
    /** The crate. */
    private final Occluder shape = Occluder.rectangle(0.0, 0.0, CRATE_SIDE, CRATE_SIDE);

    /**
     * Creates the panel.
     *
     * @param backend The render backend.
     */
    public ShadowPanel(RenderBackend backend)
    {
        super();

        textures = backend.getTextureStore();
        white = textures.create(1, 1, new int[]
        {
            -1
        });
    }

    /**
     * Draws the panel. Its lights run after the layer {@code 0} and change its own pixels only.
     *
     * @param commands The command buffer of the frame, whose viewport is reset.
     * @param x The left side of the panel in the frame.
     * @param y The top side of the panel in the frame.
     */
    public void render(CommandBuffer commands, int x, int y)
    {
        render(commands, x, y, 0.0F);
        render(commands, x + SIDE, y, SIZE);
        commands.resetViewport();
    }

    /**
     * Draws one shadow.
     *
     * @param commands The command buffer of the frame.
     * @param x The left side in the frame.
     * @param y The top side in the frame.
     * @param size The half length of the source of the light.
     */
    private void render(CommandBuffer commands, int x, int y, float size)
    {
        commands.setViewport(new Viewport(x, y, SIDE, HEIGHT));
        commands.add(white, 0, 0, 1, 1).scale(FLOOR_WIDTH, FLOOR_HEIGHT).tint(FLOOR);
        commands.add(white, 0, 0, 1, 1)
                .position(CRATE, TOP)
                .scale(CRATE_SIDE, CRATE_SIDE)
                .tint(WOOD);
        commands.lighting(0, AMBIENT);
        commands.light(LIGHT, LIGHT_ROW, RADIUS, LIGHT_COLOR, 1.0F).lightSize(size);
        commands.occluder(shape, CRATE, TOP);
    }

    /**
     * Checks the panel in a frame.
     *
     * @param frame The pixels of the logical frame.
     * @param width The width of the frame in pixels.
     * @param x The left side of the panel in the frame.
     * @param y The top side of the panel in the frame.
     * @return What is not as expected, empty when all is.
     */
    public static String check(int[] frame, int width, int x, int y)
    {
        final StringBuilder errors = new StringBuilder();
        final int middle = (y + HEIGHT / 2) * width + x + BEHIND;
        check(errors, "sharp shadow", isDark(frame[middle]), frame[middle]);
        final int edge = middle - HEIGHT / 2 * width;
        check(errors, "floor lit beside it", !isDark(frame[edge]), frame[edge]);
        final int wood = middle - BEHIND + INSIDE;
        check(errors, "crate lit", !isDark(frame[wood]), frame[wood]);

        // Just out of the sharp shadow, the soft one already hides a part of the light.
        final int beside = edge + BESIDE * width;
        final int sharp = frame[beside];
        final int soft = frame[beside + SIDE];
        check(errors, "sharp border", !isDark(sharp), sharp);
        check(errors, "soft border", !isDark(soft) && (sharp & CHANNEL) - (soft & CHANNEL) > CRATE_SIDE, soft);
        return errors.toString();
    }

    /**
     * Tells whether a pixel gets no light.
     *
     * @param color The color.
     * @return {@code true} if it has the color of the floor in the shadow.
     */
    private static boolean isDark(int color)
    {
        return Math.abs((color & CHANNEL) - (DARK & CHANNEL)) <= TOLERANCE;
    }

    /**
     * Notes what is not as expected.
     *
     * @param errors What is not as expected, completed.
     * @param name What is checked.
     * @param valid {@code true} if it is as expected.
     * @param value The value found.
     */
    private static void check(StringBuilder errors, String name, boolean valid, int value)
    {
        if (!valid)
        {
            errors.append(name).append(": ").append(Integer.toHexString(value)).append("; ");
        }
    }

    /**
     * Releases the texture.
     */
    public void close()
    {
        textures.release(white);
    }
}
