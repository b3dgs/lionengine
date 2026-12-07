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
 * The splashes of the rain on the ground: tiny droplets that spring up from the ground the camera shows, as many as
 * the rain asks (REQ-PART-001 to REQ-PART-004, ADR-0211).
 *
 * <p>
 * One emitter built from {@code particles/rain.json}, whose area is a little larger than the frame, centered on the
 * camera: the droplets appear at random places of the ground in view. The rain, from {@code 0} to {@code 1}, sets how
 * many appear each second; the fraction of a droplet is carried from a step to the next. The emitter is a fixed pool
 * drawn from a random source of its own, so the droplets never change the hunt or the weather, and is advanced with
 * the update steps: a pause stops it. Runtime thread only.
 * </p>
 */
final class Drizzle
{
    /** Definition file of the splashes. */
    static final ResourceKey FILE = new ResourceKey("particles/rain.json");
    /** Splashes alive at once at most. */
    static final int CAPACITY = 160;
    /** Splashes per second under the heaviest rain. */
    static final double RATE = 70.0;

    /** Seed of the particles. */
    private static final long SEED = 0x2A1AL;

    /**
     * Loads the definition and creates the emitter.
     *
     * @param resources The resources of the game.
     * @param speck The sheet of one white pixel the particles are drawn with, packed with the images of the game.
     * @return The drizzle.
     */
    static Drizzle create(Resources resources, SpriteSheet speck)
    {
        final ParticleEmitter made =
                new ParticleEmitter(ParticleLoader.load(resources, FILE), CAPACITY, new RandomSource(SEED), speck);
        made.setLayer(View.EFFECT_LAYER);
        return new Drizzle(made);
    }

    /** The emitter. */
    private final ParticleEmitter emitter;
    /** Fraction of a splash carried to the next step. */
    private double carry;

    /**
     * Creates the drizzle.
     *
     * @param emitter The emitter of the splashes.
     */
    private Drizzle(ParticleEmitter emitter)
    {
        this.emitter = emitter;
    }

    /**
     * Removes every splash, before a hunt.
     */
    void reset()
    {
        emitter.clear();
        carry = 0.0;
    }

    /**
     * Throws the splashes of the step on the ground in view, then advances every droplet by the step.
     *
     * @param rain The rain, from {@code 0} to {@code 1}.
     * @param cameraX The horizontal place the camera looks at, in meters.
     * @param cameraY The vertical place the camera looks at, in meters.
     * @param seconds The time of the step, in seconds.
     */
    void update(double rain, double cameraX, double cameraY, double seconds)
    {
        carry += rain * RATE * seconds;
        final int whole = (int) carry;
        if (whole > 0)
        {
            emitter.setPosition(cameraX, cameraY);
            emitter.burst(whole);
            carry -= whole;
        }
        emitter.update(seconds);
    }

    /**
     * Adds the droplets to the render commands.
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
     * Returns the number of droplets alive, for the tests.
     *
     * @return The droplets alive.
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
