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
package com.b3dgs.lionengine.showcase.hollow;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The blood of a blow, the bone shards of a struck skeleton and the splinters of a broken barrel, thrown as particles
 * where the rules tell a {@link Splashes splash} (REQ-PART-001 to REQ-PART-004, ADR-0211).
 *
 * <p>
 * Each kind is an emitter of its own, built from its definition file of the folder {@code particles}: {@code
 * blood.json}, {@code bones.json} and {@code wood.json}. The emitters are fixed pools drawn from a random source of
 * their own, so the particles never change the hunt, and are advanced with the update steps: a pause stops them.
 * Runtime thread only.
 * </p>
 */
final class Gore
{
    /** Definition files, by kind of splash. */
    static final ResourceKey[] FILES =
    {
        new ResourceKey("particles/blood.json"),
        new ResourceKey("particles/bones.json"),
        new ResourceKey("particles/wood.json")
    };
    /** Particles alive at once at most, by kind of splash. */
    static final int CAPACITY = 128;
    /** Particles thrown by a splash, by kind of splash. */
    static final int[] PER_SPLASH =
    {
        14, 10, 12
    };

    /** Seed of the particles. */
    private static final long SEED = 0x6071L;

    /**
     * Loads the definitions and creates the emitters.
     *
     * @param resources The resources of the game.
     * @param speck The sheet of one white pixel the particles are drawn with, packed with the images of the game.
     * @return The gore.
     */
    static Gore create(Resources resources, SpriteSheet speck)
    {
        final ParticleEmitter[] made = new ParticleEmitter[Splashes.KINDS];
        final RandomSource random = new RandomSource(SEED);
        for (int i = 0; i < made.length; i++)
        {
            made[i] = new ParticleEmitter(ParticleLoader.load(resources, FILES[i]), CAPACITY, random, speck);
            made[i].setLayer(View.EFFECT_LAYER);
        }
        return new Gore(made);
    }

    /** The emitter of each kind of splash. */
    private final ParticleEmitter[] emitters;

    /**
     * Creates the gore.
     *
     * @param emitters The emitter of each kind of splash.
     */
    private Gore(ParticleEmitter[] emitters)
    {
        this.emitters = emitters;
    }

    /**
     * Removes every particle, before a hunt.
     */
    void reset()
    {
        for (final ParticleEmitter emitter : emitters)
        {
            emitter.clear();
        }
    }

    /**
     * Throws the particles of the splashes of a step, then advances every particle by the step.
     *
     * @param splashes The splashes of the step.
     * @param seconds The time of the step, in seconds.
     */
    void update(Splashes splashes, double seconds)
    {
        for (int i = 0; i < splashes.getCount(); i++)
        {
            final ParticleEmitter emitter = emitters[splashes.getType(i)];
            emitter.setPosition(splashes.getX(i), splashes.getY(i));
            emitter.burst(PER_SPLASH[splashes.getType(i)]);
        }
        for (final ParticleEmitter emitter : emitters)
        {
            emitter.update(seconds);
        }
    }

    /**
     * Adds the particles to the render commands.
     *
     * @param commands The render commands of the frame.
     * @param scale The pixels per meter of the frame.
     * @param offsetX The horizontal pixel of the world origin.
     * @param offsetY The vertical pixel of the world origin, from the top of the frame.
     * @param alpha The interpolation between the last two steps.
     */
    void render(CommandBuffer commands, double scale, double offsetX, double offsetY, double alpha)
    {
        for (final ParticleEmitter emitter : emitters)
        {
            emitter.render(commands, scale, offsetX, offsetY, alpha);
        }
    }

    /**
     * Returns the number of particles alive, for the tests.
     *
     * @return The particles alive, all kinds together.
     */
    int getCount()
    {
        int count = 0;
        for (final ParticleEmitter emitter : emitters)
        {
            count += emitter.getCount();
        }
        return count;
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
