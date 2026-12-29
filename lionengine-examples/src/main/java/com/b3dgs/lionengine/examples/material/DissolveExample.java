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

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Material;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.TextureStore;

/**
 * Two orbs of the same image, one of which dissolves once hit (REQ-DOC-001, REQ-SPRITE-020, ADR-0581).
 *
 * <p>
 * The {@link DissolveShader} is registered once on the backend. The orb that dissolves has a {@link Material} of its
 * own, which holds the amount: the other one is drawn as any sprite. A renderer that cannot run the shader draws both
 * plain, so the game removes the orb at the end of the time, not at the end of the effect.
 * </p>
 *
 * <p>
 * The amount changes in the update step, so that the effect stops with the pause of the game; rendering allocates
 * nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class DissolveExample
{
    /** Side of an orb in pixels. */
    public static final int SIDE = 24;
    /** Seconds the orb takes to dissolve. */
    public static final double DURATION = 1.5;

    /** Horizontal position of the center of the first orb in pixels. */
    private static final double FIRST_X = 20.0;
    /** Horizontal position of the center of the second orb in pixels. */
    private static final double SECOND_X = 60.0;
    /** Vertical position of the centers in pixels. */
    private static final double CENTER_Y = 20.0;
    /** Mix of the hash of a position into a noise. */
    private static final int MIX = 0x9E3779B1;
    /** Shift that mixes the upper bits of the hash into the lower ones. */
    private static final int HALF_BITS = 15;
    /** Shift of the bits of the hash read. */
    private static final int BITS = 24;
    /** Opaque black. */
    private static final int OPAQUE = 0xFF000000;
    /** One step of gray. */
    private static final int GRAY = 0x010101;
    /** Color of an orb at its edge. */
    private static final int EDGE = 0xFF3050A0;
    /** Color of an orb at its center. */
    private static final int CENTER = 0xFF90C0FF;
    /** Part of the radius that has the color of the center. */
    private static final double LIT = 0.6;

    /** Texture store of the backend. */
    private final TextureStore textures;
    /** Texture of the noise, owned by the example. */
    private final int noise;
    /** Image of the orbs. */
    private final Image image;
    /** Material of the orb that dissolves. */
    private final Material material;
    /** Orb that stays. */
    private final Sprite whole;
    /** Orb that dissolves. */
    private final Sprite hit;
    /** Seconds since the hit. */
    private double elapsed;

    /**
     * Creates the orbs, and registers the shader on the backend.
     *
     * @param backend The render backend, which has not the shader yet.
     * @param cache The image cache of the backend.
     */
    public DissolveExample(RenderBackend backend, ImageCache cache)
    {
        super();
        final DissolveShader shader = new DissolveShader();
        backend.registerShader(shader);
        // Compiled now, not at the first hit.
        backend.prepareShader(shader);
        textures = backend.getTextureStore();
        noise = textures.create(DissolveShader.NOISE_SIDE, DissolveShader.NOISE_SIDE, createNoise());
        material = new Material(shader);
        material.setDetail(noise);
        image = cache.add(DissolveShader.FILE, "orb", createOrb());
        whole = createSprite(FIRST_X);
        hit = createSprite(SECOND_X);
        hit.setMaterial(material);
    }

    /**
     * Creates an orb.
     *
     * @param x The horizontal position of its center in pixels.
     * @return The orb.
     */
    private Sprite createSprite(double x)
    {
        final Sprite sprite = new Sprite(image);
        sprite.setPosition(x, CENTER_Y);
        return sprite;
    }

    /**
     * Draws the noise: each gray level comes from the hash of its position.
     *
     * @return The pixels.
     */
    private static int[] createNoise()
    {
        final int[] pixels = new int[DissolveShader.NOISE_SIDE * DissolveShader.NOISE_SIDE];
        for (int i = 0; i < pixels.length; i++)
        {
            final int hash = (i + 1) * MIX;
            pixels[i] = OPAQUE | ((hash ^ hash >>> HALF_BITS) * MIX >>> BITS) * GRAY;
        }
        return pixels;
    }

    /**
     * Draws the image of an orb.
     *
     * @return The pixels.
     */
    private static PixelBuffer createOrb()
    {
        final PixelBuffer pixels = new PixelBuffer(SIDE, SIDE);
        final double radius = SIDE / 2.0;
        for (int y = 0; y < SIDE; y++)
        {
            for (int x = 0; x < SIDE; x++)
            {
                final double distance = Math.hypot(x + 0.5 - radius, y + 0.5 - radius) / radius;
                if (distance < 1.0)
                {
                    pixels.setPixel(x, y, distance < LIT ? CENTER : EDGE);
                }
            }
        }
        return pixels;
    }

    /**
     * Updates the effect.
     *
     * @param seconds The seconds of the step.
     */
    public void update(double seconds)
    {
        elapsed = Math.min(DURATION, elapsed + seconds);
        material.setValue(DissolveShader.AMOUNT.name(), (float) (elapsed / DURATION));
    }

    /**
     * Tells whether the orb is gone.
     *
     * @return {@code true} at the end of the time.
     */
    public boolean isGone()
    {
        return Double.compare(elapsed, DURATION) >= 0;
    }

    /**
     * Draws the orbs.
     *
     * @param commands The command buffer of the frame.
     */
    public void render(CommandBuffer commands)
    {
        whole.render(commands);
        if (!isGone())
        {
            hit.render(commands);
        }
    }

    /**
     * Releases the image and the texture.
     */
    public void close()
    {
        image.release();
        textures.release(noise);
    }
}
