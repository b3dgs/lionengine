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
package com.b3dgs.lionengine.examples.render;

import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.TextureStore;

/**
 * Draws a glow: an image whose light is added to the frame with the additive blend mode (REQ-DOC-001, REQ-SPRITE-014,
 * ADR-0196).
 *
 * <p>
 * The glow is a white disc whose opacity falls from its center to its edge, created from pixels. Its entry is tinted to
 * give the light its color and set to {@link BlendMode#ADDITIVE} with {@link CommandBuffer#blend(BlendMode)}: each
 * pixel of the frame under it gets the tinted color times the opacity added, so the glow brightens what it covers and
 * never darkens it, and two glows that overlap add up. A shadow or a light map is drawn the same way with
 * {@link BlendMode#MULTIPLY}, which darkens the frame by the source color. An entry without a blend mode is
 * {@link BlendMode#NORMAL}, drawn over the frame; every render backend draws the three modes, and a mode never changes
 * the drawing order.
 * </p>
 *
 * @since 11.0.0
 */
public final class GlowExample
{
    /** Logical frame width in pixels. */
    public static final int WIDTH = 160;
    /** Logical frame height in pixels. */
    public static final int HEIGHT = 120;
    /** Side of the glow image in pixels. */
    public static final int GLOW_SIDE = 32;
    /** Color of the background, packed {@code 0xAARRGGBB}: dark blue. */
    public static final int BACKGROUND = 0xFF203040;
    /** Tint of the glow, the color of its light: warm orange. */
    public static final int GLOW_TINT = 0xFFFFA040;
    /** Layer of the glow, above the background. */
    public static final int GLOW_LAYER = 1;

    /** Half of the side of the glow image in pixels: the radius of the disc, and the pivot at its center. */
    private static final int HALF_SIDE = GLOW_SIDE / 2;
    /** Largest value of a channel. */
    private static final double CHANNEL_MAX = 255.0;
    /** Initial capacity of the command buffer: the background and the glow. */
    private static final int CAPACITY = 2;
    /** Shift of the alpha channel. */
    private static final int ALPHA_SHIFT = 24;
    /** Color channels of white. */
    private static final int WHITE = 0xFFFFFF;

    /**
     * Private constructor.
     */
    private GlowExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates the pixels of the glow: white, its opacity falling from opaque at the center to transparent at the edge
     * of the disc, as the square of the distance left to the edge, and transparent outside the disc.
     *
     * @return The pixels, {@link #GLOW_SIDE} by {@link #GLOW_SIDE}, straight-alpha ARGB.
     */
    public static int[] createGlow()
    {
        final int[] pixels = new int[GLOW_SIDE * GLOW_SIDE];
        for (int y = 0; y < GLOW_SIDE; y++)
        {
            for (int x = 0; x < GLOW_SIDE; x++)
            {
                final double dx = x + 0.5 - HALF_SIDE;
                final double dy = y + 0.5 - HALF_SIDE;
                final double left = Math.max(0.0, 1.0 - Math.sqrt(dx * dx + dy * dy) / HALF_SIDE);
                final int alpha = (int) (left * left * CHANNEL_MAX + 0.5);
                pixels[y * GLOW_SIDE + x] = alpha << ALPHA_SHIFT | WHITE;
            }
        }
        return pixels;
    }

    /**
     * Draws one frame: the background over the whole frame, then the glow added over it, centered on a point; then
     * releases the textures.
     *
     * @param backend The render backend that presents the frame.
     * @param x The horizontal position of the center of the glow, in logical-frame pixels.
     * @param y The vertical position of the center of the glow, in logical-frame pixels.
     */
    public static void run(RenderBackend backend, float x, float y)
    {
        final TextureStore textures = backend.getTextureStore();
        final int background = textures.create(1, 1, new int[]
        {
            BACKGROUND
        });
        final int glow = textures.create(GLOW_SIDE, GLOW_SIDE, createGlow());
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, CAPACITY);

        commands.add(background, 0, 0, 1, 1).scale(WIDTH, HEIGHT);
        commands.add(glow, 0, 0, GLOW_SIDE, GLOW_SIDE)
                .position(x, y)
                .pivot(HALF_SIDE, HALF_SIDE)
                .tint(GLOW_TINT)
                .layer(GLOW_LAYER)
                .blend(BlendMode.ADDITIVE);
        backend.present(commands);

        textures.release(background);
        textures.release(glow);
    }
}
