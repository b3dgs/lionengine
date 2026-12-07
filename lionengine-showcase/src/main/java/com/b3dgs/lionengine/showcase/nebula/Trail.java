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
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The additive glow of the engine of the moth: motes left behind it while it flies (REQ-PART-001 to REQ-PART-004,
 * ADR-0211).
 *
 * <p>
 * One emitter built from {@code particles/trail.json}. Motes appear behind the moth at {@value #PER_SECOND} per second,
 * the fraction of a mote being carried from a step to the next, and none once the moth is lost. The emitter is a
 * fixed pool drawn from a random source of its own, so the motes never change the waves of the flight, and is
 * advanced with the update steps: a pause stops it. Runtime thread only.
 * </p>
 */
final class Trail
{
    /** Definition file of the glow. */
    static final ResourceKey FILE = new ResourceKey("particles/trail.json");
    /** Layer of the glow, under the moth. */
    static final int LAYER = View.FOE_LAYER;
    /** Motes alive at once at most. */
    static final int CAPACITY = 96;
    /** Motes left per second. */
    static final double PER_SECOND = 40.0;

    /** Distance of the motes behind the center of the moth, in meters. */
    private static final double BEHIND = 0.6;
    /** Seed of the particles. */
    private static final long SEED = 0x7A11L;

    /**
     * Loads the definition and creates the emitter.
     *
     * @param resources The resources of the game.
     * @param textures The textures of the render backend.
     * @return The glow.
     */
    static Trail create(Resources resources, TextureStore textures)
    {
        final ParticleEmitter made =
                new ParticleEmitter(ParticleLoader.load(resources, FILE), CAPACITY, new RandomSource(SEED), textures);
        made.setLayer(LAYER);
        return new Trail(made);
    }

    /** The emitter. */
    private final ParticleEmitter emitter;
    /** Fraction of a mote carried to the next step. */
    private double carry;

    /**
     * Creates the glow.
     *
     * @param emitter The emitter of the motes.
     */
    private Trail(ParticleEmitter emitter)
    {
        this.emitter = emitter;
    }

    /**
     * Removes every mote, before a flight.
     */
    void reset()
    {
        emitter.clear();
        carry = 0.0;
    }

    /**
     * Leaves the motes of the step behind the moth unless it is lost, then advances every mote by the step.
     *
     * @param stage The flight, just updated.
     * @param seconds The time of the step, in seconds.
     */
    void update(Stage stage, double seconds)
    {
        if (stage.getPhase() == Phase.LOST)
        {
            carry = 0.0;
        }
        else
        {
            final Transformable moth = stage.getSky().getPosition(stage.getSky().getMoth());
            carry += PER_SECOND * seconds;
            final int whole = (int) carry;
            if (whole > 0)
            {
                emitter.setPosition(moth.getX() - BEHIND, moth.getY());
                emitter.burst(whole);
                carry -= whole;
            }
        }
        emitter.update(seconds);
    }

    /**
     * Adds the motes to the render commands.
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
     * Returns the number of motes alive, for the tests.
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
