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
package com.b3dgs.lionengine.showcase.nebula.app;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.nebula.Marks;
import com.b3dgs.lionengine.showcase.nebula.Phase;
import com.b3dgs.lionengine.showcase.nebula.Stage;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The particles of the flight: the sparks thrown where a bolt hits a foe, the glow the engine of the moth leaves behind
 * it, and the shards thrown where an object bursts (REQ-PART-001 to REQ-PART-004, ADR-0211).
 *
 * <p>
 * The look of each kind is a definition file read once with {@link ParticleLoader}. Each emitter is a fixed pool drawn
 * from a random source of its own, so the particles never change the waves of the flight, and is advanced with the
 * update steps, so they slow down in the slow motion of a hit and stop in a pause. Runtime thread only.
 * </p>
 */
final class Particles
{
    /** Definition file of the sparks. */
    private static final ResourceKey SPARKS = new ResourceKey("particles/hit.json");
    /** Definition file of the glow. */
    private static final ResourceKey TRAIL = new ResourceKey("particles/trail.json");
    /** Definition file of the shards. */
    private static final ResourceKey DEBRIS = new ResourceKey("particles/debris.json");
    /** Sparks alive at once at most. */
    private static final int SPARKS_CAPACITY = 256;
    /** Motes of the glow alive at once at most. */
    private static final int TRAIL_CAPACITY = 96;
    /** Shards alive at once at most. */
    private static final int DEBRIS_CAPACITY = 256;
    /** Seed of the sparks. */
    private static final long SPARKS_SEED = 0x5AFEL;
    /** Seed of the glow. */
    private static final long TRAIL_SEED = 0x7A11L;
    /** Seed of the shards. */
    private static final long DEBRIS_SEED = 0xDEB5L;
    /** Sparks thrown by a hit. */
    private static final int SPARKS_PER_HIT = 10;
    /** Motes left per second. */
    private static final double TRAIL_PER_SECOND = 40.0;
    /** Distance of the motes behind the center of the moth, in meters. */
    private static final double TRAIL_BEHIND = 0.6;
    /** Shards thrown per meter of size of an explosion. */
    private static final int DEBRIS_PER_METER = 5;
    /** Shards thrown by an explosion at most. */
    private static final int DEBRIS_PER_BURST = 24;

    /**
     * Loads the definitions and creates the emitters.
     *
     * @param resources The resources of the game.
     * @param textures The textures of the render backend.
     * @return The particles.
     */
    static Particles create(Resources resources, TextureStore textures)
    {
        return new Particles(resources, textures);
    }

    /** The sparks of the hits. */
    private final ParticleEmitter sparksEmitter;
    /** The glow of the engine of the moth. */
    private final ParticleEmitter trailEmitter;
    /** The shards of the explosions. */
    private final ParticleEmitter debrisEmitter;
    /** Fraction of a mote of the glow carried to the next step. */
    private double carry;

    /**
     * Loads the definitions and creates the emitters.
     *
     * @param resources The resources of the game.
     * @param textures The textures of the render backend.
     */
    private Particles(Resources resources, TextureStore textures)
    {
        sparksEmitter = new ParticleEmitter(new ParticleLoader(resources).load(SPARKS),
                                            SPARKS_CAPACITY,
                                            new RandomSource(SPARKS_SEED),
                                            textures);
        sparksEmitter.setLayer(Layers.HITS);
        trailEmitter = new ParticleEmitter(new ParticleLoader(resources).load(TRAIL),
                                           TRAIL_CAPACITY,
                                           new RandomSource(TRAIL_SEED),
                                           textures);
        trailEmitter.setLayer(Layers.FOES);
        debrisEmitter = new ParticleEmitter(new ParticleLoader(resources).load(DEBRIS),
                                            DEBRIS_CAPACITY,
                                            new RandomSource(DEBRIS_SEED),
                                            textures);
        debrisEmitter.setLayer(Layers.BURSTS);
    }

    /**
     * Removes every particle, before a flight.
     */
    void reset()
    {
        sparksEmitter.clear();
        trailEmitter.clear();
        debrisEmitter.clear();
        carry = 0.0;
    }

    /**
     * Throws the particles of a step, then advances every particle by the step.
     *
     * @param stage The flight, just updated.
     * @param seconds The time of the step, in seconds.
     */
    void update(Stage stage, double seconds)
    {
        throwSparks(stage.getHits());
        leaveTrail(stage, seconds);
        throwDebris(stage.getBursts());
        sparksEmitter.update(seconds);
        trailEmitter.update(seconds);
        debrisEmitter.update(seconds);
    }

    /**
     * Throws sparks at the place of each hit.
     *
     * @param hits The hits of the step.
     */
    private void throwSparks(Marks hits)
    {
        for (int i = 0; i < hits.getCount(); i++)
        {
            sparksEmitter.setPosition(hits.getX(i), hits.getY(i));
            sparksEmitter.burst(SPARKS_PER_HIT);
        }
    }

    /**
     * Leaves the motes of the step behind the moth unless it is lost, the fraction of a mote being carried to the next
     * step.
     *
     * @param stage The flight.
     * @param seconds The time of the step, in seconds.
     */
    private void leaveTrail(Stage stage, double seconds)
    {
        if (stage.getPhase() == Phase.LOST)
        {
            carry = 0.0;
        }
        else
        {
            carry += TRAIL_PER_SECOND * seconds;
            final int whole = (int) carry;
            if (whole > 0)
            {
                final Transformable moth = stage.getSky().getMothPosition();
                trailEmitter.setPosition(moth.getX() - TRAIL_BEHIND, moth.getY());
                trailEmitter.burst(whole);
                carry -= whole;
            }
        }
    }

    /**
     * Throws shards at the place of each explosion, in proportion to its size.
     *
     * @param bursts The explosions of the step.
     */
    private void throwDebris(Marks bursts)
    {
        for (int i = 0; i < bursts.getCount(); i++)
        {
            debrisEmitter.setPosition(bursts.getX(i), bursts.getY(i));
            debrisEmitter.burst(Math.min(DEBRIS_PER_BURST, (int) (bursts.getSize(i) * DEBRIS_PER_METER)));
        }
    }

    /**
     * Adds every particle to the render commands.
     *
     * @param commands The render commands of the frame.
     * @param view The view of the camera.
     * @param alpha The interpolation between the last two steps.
     */
    void render(CommandBuffer commands, CameraView view, double alpha)
    {
        trailEmitter.render(commands, view.getScale(alpha), view.getOffsetX(alpha), view.getOffsetY(alpha), alpha);
        debrisEmitter.render(commands, view.getScale(alpha), view.getOffsetX(alpha), view.getOffsetY(alpha), alpha);
        sparksEmitter.render(commands, view.getScale(alpha), view.getOffsetX(alpha), view.getOffsetY(alpha), alpha);
    }

    /**
     * Returns the sparks of the hits, for the tests.
     *
     * @return The emitter.
     */
    ParticleEmitter getSparks()
    {
        return sparksEmitter;
    }

    /**
     * Returns the glow of the engine of the moth, for the tests.
     *
     * @return The emitter.
     */
    ParticleEmitter getTrail()
    {
        return trailEmitter;
    }

    /**
     * Returns the shards of the explosions, for the tests.
     *
     * @return The emitter.
     */
    ParticleEmitter getDebris()
    {
        return debrisEmitter;
    }

    /**
     * Releases every emitter and its texture.
     */
    void release()
    {
        sparksEmitter.close();
        trailEmitter.close();
        debrisEmitter.close();
    }
}
