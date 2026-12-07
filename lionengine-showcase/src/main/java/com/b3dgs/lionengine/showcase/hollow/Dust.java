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
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The dust the soldier kicks up under its feet while it walks and runs (REQ-PART-001 to REQ-PART-004, ADR-0211).
 *
 * <p>
 * One emitter built from {@code particles/dust.json}. Puffs appear at the feet in proportion to the distance walked
 * during the step, so that a run kicks up more dust per second than a walk and a soldier that stands kicks up none;
 * the fraction of a puff is carried from a step to the next. The emitter is a fixed pool drawn from a random source of
 * its own, so the puffs never change the hunt, and is advanced with the update steps: a pause stops it. Runtime
 * thread only.
 * </p>
 */
final class Dust
{
    /** Definition file of the dust. */
    static final ResourceKey FILE = new ResourceKey("particles/dust.json");
    /** Puffs alive at once at most. */
    static final int CAPACITY = 96;
    /** Puffs per meter walked. */
    static final double PER_METER = 3.0;

    /** Seed of the particles. */
    private static final long SEED = 0xD057L;

    /**
     * Loads the definition and creates the emitter.
     *
     * @param resources The resources of the game.
     * @param speck The sheet of one white pixel the particles are drawn with, packed with the images of the game.
     * @return The dust.
     */
    static Dust create(Resources resources, SpriteSheet speck)
    {
        final ParticleEmitter made =
                new ParticleEmitter(ParticleLoader.load(resources, FILE), CAPACITY, new RandomSource(SEED), speck);
        made.setLayer(View.THING_LAYER);
        return new Dust(made);
    }

    /** The emitter. */
    private final ParticleEmitter emitter;
    /** Fraction of a puff carried to the next step. */
    private double carry;

    /**
     * Creates the dust.
     *
     * @param emitter The emitter of the puffs.
     */
    private Dust(ParticleEmitter emitter)
    {
        this.emitter = emitter;
    }

    /**
     * Removes every puff, before a hunt.
     */
    void reset()
    {
        emitter.clear();
        carry = 0.0;
    }

    /**
     * Kicks up the puffs of the distance walked in the step, then advances every puff by the step.
     *
     * @param walker The position of the walker, at the last step and the one before.
     * @param seconds The time of the step, in seconds.
     */
    void update(Transformable walker, double seconds)
    {
        final double walked = Math.hypot(walker.getX() - walker.getPreviousX(), walker.getY() - walker.getPreviousY());
        carry += walked * PER_METER;
        final int whole = (int) carry;
        if (whole > 0)
        {
            emitter.setPosition(walker.getX(), walker.getY() - Tuning.BODY_HEIGHT / 2.0);
            emitter.burst(whole);
            carry -= whole;
        }
        emitter.update(seconds);
    }

    /**
     * Adds the puffs to the render commands.
     *
     * @param commands The render commands of the frame.
     * @param scale The pixels per meter of the frame.
     * @param offsetX The horizontal pixel of the world origin.
     * @param offsetY The vertical pixel of the world origin, from the top of the frame.
     * @param alpha The interpolation between the last two steps.
     */
    void render(CommandBuffer commands, double scale, double offsetX, double offsetY, double alpha)
    {
        emitter.render(commands, scale, offsetX, offsetY, alpha);
    }

    /**
     * Returns the number of puffs alive, for the tests.
     *
     * @return The puffs alive.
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
