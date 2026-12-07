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

import java.util.Arrays;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The smoke and the embers that rise from the fires of the hollow, thrown as particles above the flames of every fire
 * near the soldier (REQ-PART-001 to REQ-PART-004, ADR-0211).
 *
 * <p>
 * The smoke and the embers are an emitter each, built from {@code particles/smoke.json} and
 * {@code particles/embers.json}; the embers glow with the additive blend mode. Each fire near enough keeps its own
 * fraction of a particle, so that the whole fires smoke at the same rate whatever the step. The emitters are fixed
 * pools drawn from a random source of their own, so the particles never change the hunt, and are advanced with the
 * update steps: a pause stops them. Runtime thread only.
 * </p>
 */
final class Fumes
{
    /** Definition file of the smoke. */
    static final ResourceKey SMOKE_FILE = new ResourceKey("particles/smoke.json");
    /** Definition file of the embers. */
    static final ResourceKey EMBERS_FILE = new ResourceKey("particles/embers.json");
    /** Farthest a fire is from the soldier and still smokes, in meters: a little more than the frame. */
    static final double REACH = 16.0;
    /** Particles of smoke alive at once at most. */
    static final int SMOKE_CAPACITY = 192;
    /** Embers alive at once at most. */
    static final int EMBERS_CAPACITY = 96;

    /** Puffs of smoke of a fire per second. */
    private static final double SMOKE_RATE = 5.0;
    /** Embers of a fire per second. */
    private static final double EMBER_RATE = 3.0;
    /** Height of the flames above the foot of a fire, in meters. */
    private static final double FLAMES = 1.1;
    /** Props followed at most: the fires of a level are few. */
    private static final int PROPS = 512;
    /** Seed of the particles. */
    private static final long SEED = 0xF1AEL;

    /**
     * Loads the definitions and creates the emitters.
     *
     * @param resources The resources of the game.
     * @param speck The sheet of one white pixel the particles are drawn with, packed with the images of the game.
     * @return The fumes.
     */
    static Fumes create(Resources resources, SpriteSheet speck)
    {
        final RandomSource random = new RandomSource(SEED);
        final ParticleEmitter smoke =
                new ParticleEmitter(ParticleLoader.load(resources, SMOKE_FILE), SMOKE_CAPACITY, random, speck);
        final ParticleEmitter embers =
                new ParticleEmitter(ParticleLoader.load(resources, EMBERS_FILE), EMBERS_CAPACITY, random, speck);
        smoke.setLayer(View.EFFECT_LAYER);
        embers.setLayer(View.EFFECT_LAYER);
        return new Fumes(smoke, embers);
    }

    /** The smoke. */
    private final ParticleEmitter smoke;
    /** The embers. */
    private final ParticleEmitter embers;
    /** Fraction of a puff of smoke carried by each prop. */
    private final double[] smokeCarry = new double[PROPS];
    /** Fraction of an ember carried by each prop. */
    private final double[] emberCarry = new double[PROPS];

    /**
     * Creates the fumes.
     *
     * @param smoke The emitter of the smoke.
     * @param embers The emitter of the embers.
     */
    private Fumes(ParticleEmitter smoke, ParticleEmitter embers)
    {
        this.smoke = smoke;
        this.embers = embers;
    }

    /**
     * Removes every particle, before a hunt.
     */
    void reset()
    {
        smoke.clear();
        embers.clear();
        Arrays.fill(smokeCarry, 0.0);
        Arrays.fill(emberCarry, 0.0);
    }

    /**
     * Lets the fires near a place smoke, then advances every particle by the step.
     *
     * @param field The ground of the hunt.
     * @param x The horizontal place the fires are near, in meters: the soldier.
     * @param y The vertical place the fires are near, in meters.
     * @param seconds The time of the step, in seconds.
     */
    void update(Field field, double x, double y, double seconds)
    {
        final int props = Math.min(field.getCount(), PROPS);
        for (int i = 0; i < props; i++)
        {
            if (field.getKind(i) == PropKind.FIRE && Math.hypot(field.getX(i) - x, field.getY(i) - y) <= REACH)
            {
                final double top = field.getY(i) - Field.FOOT + FLAMES;
                smokeCarry[i] = emit(smoke, smokeCarry[i] + SMOKE_RATE * seconds, field.getX(i), top);
                emberCarry[i] = emit(embers, emberCarry[i] + EMBER_RATE * seconds, field.getX(i), top);
            }
        }
        smoke.update(seconds);
        embers.update(seconds);
    }

    /**
     * Emits the whole particles of a fraction carried.
     *
     * @param emitter The emitter.
     * @param carried The particles owed, whole and fraction.
     * @param x The horizontal place, in meters.
     * @param y The vertical place, in meters.
     * @return The fraction left.
     */
    private static double emit(ParticleEmitter emitter, double carried, double x, double y)
    {
        final int whole = (int) carried;
        if (whole > 0)
        {
            emitter.setPosition(x, y);
            emitter.burst(whole);
        }
        return carried - whole;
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
        smoke.render(commands, scale, offsetX, offsetY, alpha);
        embers.render(commands, scale, offsetX, offsetY, alpha);
    }

    /**
     * Returns the number of puffs of smoke alive, for the tests.
     *
     * @return The particles alive.
     */
    int getSmokeCount()
    {
        return smoke.getCount();
    }

    /**
     * Returns the number of embers alive, for the tests.
     *
     * @return The particles alive.
     */
    int getEmberCount()
    {
        return embers.getCount();
    }

    /**
     * Releases the emitters.
     */
    void release()
    {
        smoke.close();
        embers.close();
    }
}
