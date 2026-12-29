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
import com.b3dgs.lionengine.graphics.ParticleBank;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.effect.ParticleEffect;
import com.b3dgs.lionengine.graphics.effect.ParticleEffectLoader;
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
 * it, and the bursts of the objects, each an effect of several emitters played as one: the shards, the light of the
 * explosion, then its embers (REQ-PART-001 to REQ-PART-004, ADR-0211, ADR-0577).
 *
 * <p>
 * The look of each kind is a definition file read once with {@link ParticleBank}. Each emitter is a fixed pool drawn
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
    /** Effect files of the bursts, from the smallest. */
    private static final ResourceKey[] BURST_FILES =
    {
        new ResourceKey("particles/burst-small.json"), new ResourceKey("particles/burst-big.json")
    };
    /** Size of a burst from which it is a big one, in meters. */
    private static final double BIG = 2.5;
    /** Bursts of one size shown at once at most, as the capacities of the effect files. */
    private static final int[] PLAYS =
    {
        16, 8
    };
    /** Sparks alive at once at most. */
    private static final int SPARKS_CAPACITY = 256;
    /** Motes of the glow alive at once at most. */
    private static final int TRAIL_CAPACITY = 96;
    /** Emitter of the sparks. */
    private static final int SPARK = 0;
    /** Emitter of the glow. */
    private static final int GLOW = 1;
    /** Seed of the sparks. */
    private static final long SPARKS_SEED = 0x5AFEL;
    /** Seed of the glow. */
    private static final long TRAIL_SEED = 0x7A11L;
    /** Seed of the bursts. */
    private static final long BURSTS_SEED = 0xDEB5L;
    /** Sparks thrown by a hit. */
    private static final int SPARKS_PER_HIT = 10;
    /** Motes left per second. */
    private static final double TRAIL_PER_SECOND = 40.0;
    /** Distance of the motes behind the center of the moth, in meters. */
    private static final double TRAIL_BEHIND = 0.6;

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

    /** The sparks of the hits and the glow of the engine of the moth. */
    private final ParticleBank bank;
    /** The bursts, from the smallest: several emitters played as one. */
    private final ParticleEffect[] bursts = new ParticleEffect[BURST_FILES.length];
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
        bank = new ParticleBank(resources, textures);
        bank.add(SPARKS, SPARKS_CAPACITY, new RandomSource(SPARKS_SEED), Layers.HITS);
        bank.add(TRAIL, TRAIL_CAPACITY, new RandomSource(TRAIL_SEED), Layers.FOES);
        final ParticleEffectLoader loader = new ParticleEffectLoader(resources);
        final RandomSource random = new RandomSource(BURSTS_SEED);
        for (int i = 0; i < bursts.length; i++)
        {
            bursts[i] = new ParticleEffect(loader.load(BURST_FILES[i]), PLAYS[i], random, textures);
            bursts[i].setLayer(Layers.BURSTS);
        }
    }

    /**
     * Removes every particle, before a flight.
     */
    void reset()
    {
        bank.clear();
        for (final ParticleEffect burst : bursts)
        {
            burst.clear();
        }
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
        burst(stage.getBursts());
        bank.update(seconds);
        for (final ParticleEffect burst : bursts)
        {
            burst.update(seconds);
        }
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
            bank.burst(SPARK, SPARKS_PER_HIT, hits.getX(i), hits.getY(i));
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
            final Transformable moth = stage.getSky().getMothPosition();
            carry = bank.emit(GLOW, carry + TRAIL_PER_SECOND * seconds, moth.getX() - TRAIL_BEHIND, moth.getY());
        }
    }

    /**
     * Plays a burst at the place of each explosion, the small or the big one by its size.
     *
     * @param marks The explosions of the step.
     */
    private void burst(Marks marks)
    {
        for (int i = 0; i < marks.getCount(); i++)
        {
            bursts[marks.getSize(i) < BIG ? 0 : 1].play(marks.getX(i), marks.getY(i));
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
        getTrail().render(commands, view.getScale(), view.getOffsetX(), view.getOffsetY(), alpha);
        for (final ParticleEffect burst : bursts)
        {
            burst.render(commands, view.getScale(), view.getOffsetX(), view.getOffsetY(), alpha);
        }
        getSparks().render(commands, view.getScale(), view.getOffsetX(), view.getOffsetY(), alpha);
    }

    /**
     * Returns the sparks of the hits, for the tests.
     *
     * @return The emitter.
     */
    ParticleEmitter getSparks()
    {
        return bank.get(SPARK);
    }

    /**
     * Returns the glow of the engine of the moth, for the tests.
     *
     * @return The emitter.
     */
    ParticleEmitter getTrail()
    {
        return bank.get(GLOW);
    }

    /**
     * Returns the bursts of a size, for the tests.
     *
     * @param size The rank of the size, from the smallest.
     * @return The effect.
     */
    ParticleEffect getBurst(int size)
    {
        return bursts[size];
    }

    /**
     * Releases every emitter and its texture.
     */
    void release()
    {
        for (final ParticleEffect burst : bursts)
        {
            burst.close();
        }
        bank.close();
    }
}
