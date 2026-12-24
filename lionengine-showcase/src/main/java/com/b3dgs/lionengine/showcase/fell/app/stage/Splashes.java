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
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The splashes of the rain on the ground of the moor: one where each drop lands, at the depth of its rain.
 */
final class Splashes
{
    /** The particle file. */
    private static final ResourceKey FILE = new ResourceKey("stage/splash.json");
    /** Most splashes at once of each rain, from the farthest to the nearest: the drops that land beyond make none. */
    private static final int[] CAPACITIES =
    {
        80, 36, 16
    };
    /** Half the height of a splash, in meters: it stands on the ground. */
    private static final double MIDDLE = 0.066;

    /** The splashes of each rain, from the farthest to the nearest. */
    private final ParticleEmitter[] emitters = new ParticleEmitter[CAPACITIES.length];

    /**
     * Loads the splashes.
     *
     * @param resources The resources of the game.
     * @param sheet The pictures of a splash, in their order.
     */
    Splashes(Resources resources, SpriteSheet sheet)
    {
        super();

        final ParticleLoader loader = new ParticleLoader(resources);
        for (int i = 0; i < emitters.length; i++)
        {
            emitters[i] = new ParticleEmitter(loader.load(FILE), CAPACITIES[i], new RandomSource(i), sheet);
        }
    }

    /**
     * Clears the ground.
     */
    void clear()
    {
        for (final ParticleEmitter emitter : emitters)
        {
            emitter.clear();
        }
    }

    /**
     * Advances the splashes of a rain by a step, and adds one for each drop that landed during it.
     *
     * @param step The step, in seconds.
     * @param depth The depth of the rain among the three.
     * @param rain The rain, updated.
     */
    void update(double step, int depth, ParticleEmitter rain)
    {
        final ParticleEmitter emitter = emitters[depth];
        emitter.update(step);
        final int count = rain.getLandingCount();
        for (int i = 0; i < count; i++)
        {
            emitter.setPosition(rain.getLandingX(i), rain.getLandingY(i) + MIDDLE);
            emitter.burst(1);
        }
    }

    /**
     * Draws the splashes, the far ones first.
     *
     * @param commands The render commands.
     * @param projection The projection.
     * @param layer The layer.
     * @param tint The light on them.
     */
    void render(CommandBuffer commands, Projection projection, int layer, int tint)
    {
        for (int i = 0; i < emitters.length; i++)
        {
            emitters[i].setLayer(layer);
            emitters[i].setTint(tint);
            Fall.render(commands, projection, emitters[i], Falling.getRain(i).getZ(), 1.0);
        }
    }

    /**
     * Releases the emitters.
     */
    void release()
    {
        for (final ParticleEmitter emitter : emitters)
        {
            emitter.close();
        }
    }
}
