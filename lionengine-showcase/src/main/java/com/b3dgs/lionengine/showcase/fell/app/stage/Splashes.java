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
package com.b3dgs.lionengine.showcase.fell.app.stage;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * The splashes of the rain on the ground of the moor. A drop falls in the plane of its rain; its splash is on the
 * ground around that plane, so that the whole moor is wet and not a line of it.
 */
final class Splashes
{
    /** Most splashes at once: the oldest gives its place. */
    private static final int CAPACITY = 128;
    /** Seconds of a splash. */
    private static final double LIFE = 0.28;
    /** Scale of the picture at the depth of the fight. */
    private static final double SCALE = 1.2;

    /** The picture. */
    private final Sprite sprite;
    /** The source of the depths. */
    private final RandomSource random = new RandomSource(CAPACITY);
    /** Place of each, in meters. */
    private final double[] xs = new double[CAPACITY];
    /** Depth of each, in meters. */
    private final double[] zs = new double[CAPACITY];
    /** Seconds left to each. */
    private final double[] lives = new double[CAPACITY];
    /** The next place to use. */
    private int next;

    /**
     * Creates the splashes.
     *
     * @param sprite The picture, its frames in the order of a splash.
     */
    Splashes(Sprite sprite)
    {
        super();

        this.sprite = sprite;
        sprite.setPivot(sprite.getWidth() / 2.0, sprite.getHeight());
    }

    /**
     * Advances the splashes by a step.
     *
     * @param step The step, in seconds.
     */
    void update(double step)
    {
        for (int i = 0; i < CAPACITY; i++)
        {
            lives[i] -= step;
        }
    }

    /**
     * Splashes where the drops of a rain landed at its last step.
     *
     * @param rain The rain.
     * @param near The nearest depth of the splashes, in meters.
     * @param far The farthest depth, in meters.
     */
    void add(ParticleEmitter rain, double near, double far)
    {
        final int count = rain.getLandingCount();
        for (int i = 0; i < count; i++)
        {
            xs[next] = rain.getLandingX(i);
            zs[next] = random.nextDouble(near, far);
            lives[next] = LIFE;
            next = (next + 1) % CAPACITY;
        }
    }

    /**
     * Draws the splashes.
     *
     * @param commands The render commands.
     * @param projection The projection of the frame.
     * @param layer Their layer.
     * @param tint The light on them.
     */
    void render(CommandBuffer commands, Projection projection, int layer, int tint)
    {
        sprite.setLayer(layer);
        sprite.setTint(tint);
        final int frames = sprite.getFrameCount();
        for (int i = 0; i < CAPACITY; i++)
        {
            if (lives[i] > 0.0)
            {
                final double scale = SCALE * projection.getScale(zs[i]);
                sprite.setFrame(Math.min(frames - 1, (int) ((1.0 - lives[i] / LIFE) * frames)));
                sprite.setScale(scale, scale);
                sprite.render(commands, projection.toScreenX(xs[i], zs[i]), projection.toScreenY(0.0, zs[i]));
            }
        }
    }
}
