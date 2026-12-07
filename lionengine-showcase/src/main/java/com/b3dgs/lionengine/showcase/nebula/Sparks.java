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
package com.b3dgs.lionengine.showcase.nebula;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.camera.ViewTransform;
import com.b3dgs.lionengine.graphics.ParticleDefinition;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The additive sparks thrown where a bolt hits a foe: one burst of particles at the place of each hit, drawn over the
 * foes, in the space of the camera (REQ-PART-001 to REQ-PART-004, ADR-0211).
 *
 * <p>
 * The look of the sparks is the definition file {@value #FILE}, read once with {@link ParticleLoader}; the emitter is
 * a fixed pool drawn from a random source of its own, so the sparks never change the waves of the flight. The emitter
 * is advanced with the update steps, so the sparks slow down in the slow motion of a hit and stop in a pause. Runtime
 * thread only.
 * </p>
 */
final class Sparks
{
    /** Definition file of the sparks. */
    static final ResourceKey FILE = new ResourceKey("particles/hit.json");
    /** Layer of the sparks, above the explosions. */
    static final int LAYER = 8;
    /** Particles alive at once at most. */
    static final int CAPACITY = 256;
    /** Particles thrown by a hit. */
    static final int PER_HIT = 10;

    /** Seed of the sparks. */
    private static final long SEED = 0x5AFEL;

    /** The emitter. */
    private final ParticleEmitter emitter;

    /**
     * Loads the definition and creates the sparks.
     *
     * @param resources The resources of the game.
     * @param textures The textures of the render backend.
     * @return The sparks.
     */
    static Sparks create(Resources resources, TextureStore textures)
    {
        return new Sparks(resources, textures);
    }

    /**
     * Loads the definition and creates the emitter.
     *
     * @param resources The resources of the game.
     * @param textures The textures of the render backend.
     */
    private Sparks(Resources resources, TextureStore textures)
    {
        final ParticleDefinition definition = ParticleLoader.load(resources, FILE);
        emitter = new ParticleEmitter(definition, CAPACITY, new RandomSource(SEED), textures);
        emitter.setLayer(LAYER);
    }

    /**
     * Removes every spark, before a flight.
     */
    void reset()
    {
        emitter.clear();
    }

    /**
     * Throws the sparks of the hits of a step, then advances the particles by the step.
     *
     * @param stage The flight, just updated.
     * @param seconds The time of the step, in seconds.
     */
    void update(Stage stage, double seconds)
    {
        for (int i = 0; i < stage.getHitCount(); i++)
        {
            emitter.setPosition(stage.getHitX(i), stage.getHitY(i));
            emitter.burst(PER_HIT);
        }
        emitter.update(seconds);
    }

    /**
     * Adds the sparks to the render commands.
     *
     * @param commands The render commands of the frame.
     * @param transform The view transform of the frame.
     * @param alpha The interpolation between the last two steps.
     */
    void render(CommandBuffer commands, ViewTransform transform, double alpha)
    {
        emitter.render(commands, transform.scale(), transform.offsetX(), transform.offsetY(), alpha);
    }

    /**
     * Returns the number of sparks alive, for the tests.
     *
     * @return The particles alive.
     */
    int getCount()
    {
        return emitter.getCount();
    }

    /**
     * Releases the emitter and its texture.
     */
    void release()
    {
        emitter.close();
    }
}
