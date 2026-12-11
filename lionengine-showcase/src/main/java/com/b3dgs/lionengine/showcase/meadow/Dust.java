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
package com.b3dgs.lionengine.showcase.meadow;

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
 * The dust at the feet of the fox (ADR-0311), as the dust of Grim Hollow: small puffs while it runs on the ground, by
 * the distance it covers, and a bigger puff where it lands; none in the air or under the water, whose line at rest is
 * the one of the water file ({@link #setWaterHeight(double)}). Drawn only: the dust never changes the play.
 *
 * <p>
 * Two emitters drawing squares of one white pixel, built from {@code particles/dust.json} and
 * {@code particles/landing.json}, with pools of a fixed size drawn from a random source of their own; they are
 * advanced with the update steps, so a pause stops them, and allocate nothing once created.
 * </p>
 */
final class Dust
{
    /** Definition file of the puffs of a run. */
    static final ResourceKey RUN_FILE = new ResourceKey("particles/dust.json");
    /** Definition file of the puff of a landing. */
    static final ResourceKey LANDING_FILE = new ResourceKey("particles/landing.json");
    /** Puffs per meter run on the ground. */
    static final double PER_METER = 2.0;
    /** Particles of the puff of a landing. */
    static final int LANDING = 8;
    /** Puffs of a run alive at once at most. */
    static final int RUN_CAPACITY = 24;
    /** Particles of landings alive at once at most. */
    static final int LANDING_CAPACITY = 24;

    /** Seed of the puffs of a run. */
    private static final long RUN_SEED = 0xF0D5L;
    /** Seed of the puffs of a landing. */
    private static final long LANDING_SEED = 0x1A4DL;

    /**
     * Loads the definitions and creates the emitters.
     *
     * @param resources The resources of the game.
     * @param textures The texture store of the render backend, for the white pixel of each emitter.
     * @return The dust.
     */
    static Dust create(Resources resources, TextureStore textures)
    {
        final ParticleEmitter run = new ParticleEmitter(ParticleLoader.load(resources, RUN_FILE),
                                                        RUN_CAPACITY,
                                                        new RandomSource(RUN_SEED),
                                                        textures);
        final ParticleEmitter landing = new ParticleEmitter(ParticleLoader.load(resources, LANDING_FILE),
                                                            LANDING_CAPACITY,
                                                            new RandomSource(LANDING_SEED),
                                                            textures);
        run.setLayer(View.MONSTER_LAYER);
        landing.setLayer(View.MONSTER_LAYER);
        return new Dust(run, landing);
    }

    /** The puffs of a run. */
    private final ParticleEmitter run;
    /** The puffs of a landing. */
    private final ParticleEmitter puffs;
    /** Fraction of a puff carried to the next step. */
    private double carry;
    /** {@code true} if the fox stood on the ground at the previous step. */
    private boolean wasGrounded = true;
    /** Height of the surface of the water at rest, in meters from the bottom of the level. */
    private double waterHeight = Tuning.WATER_HEIGHT;

    /**
     * Creates the dust.
     *
     * @param run The puffs of a run.
     * @param landing The puffs of a landing.
     */
    private Dust(ParticleEmitter run, ParticleEmitter landing)
    {
        this.run = run;
        this.puffs = landing;
    }

    /**
     * Sets the height of the surface of the water at rest, above which the fox kicks up dust: derived from the
     * {@code line} of the water file ({@link Raster#getWaterHeight()}).
     *
     * @param height The height, in meters from the bottom of the level.
     */
    void setWaterHeight(double height)
    {
        waterHeight = height;
    }

    /**
     * Removes every puff, before a game.
     */
    void reset()
    {
        run.clear();
        puffs.clear();
        carry = 0.0;
        wasGrounded = true;
    }

    /**
     * Advances every puff by the step, then kicks up the puffs of the step at the feet of the fox: those of the
     * distance it ran on the ground, or a bigger puff if it has just landed; none while it is in the air, under the
     * water or not playing.
     *
     * @param fox The position of the fox, at the last step and the one before.
     * @param grounded {@code true} if the fox stands on the ground after the step.
     * @param playing {@code true} while the fox is played, {@code false} in the ready pause, while it leaves the
     *            screen, in its den and while it runs round a loop.
     * @param seconds The time of the step, in seconds.
     */
    void update(Transformable fox, boolean grounded, boolean playing, double seconds)
    {
        run.update(seconds);
        puffs.update(seconds);
        final double feet = fox.getY() - fox.getHeight() / 2.0;
        final boolean dry = feet >= waterHeight;
        if (playing && grounded && dry)
        {
            kick(fox, feet);
        }
        else
        {
            carry = 0.0;
        }
        wasGrounded = grounded || !playing;
    }

    /**
     * Kicks up the puffs of a step on the ground: those of the distance run since the previous step, or the puff of a
     * landing if the fox was in the air.
     *
     * @param fox The position of the fox, at the last step and the one before.
     * @param feet The height of its feet, in meters.
     */
    private void kick(Transformable fox, double feet)
    {
        if (wasGrounded)
        {
            carry += Math.hypot(fox.getX() - fox.getPreviousX(), fox.getY() - fox.getPreviousY()) * PER_METER;
            final int whole = (int) carry;
            if (whole > 0)
            {
                run.setPosition(fox.getX(), feet);
                run.burst(whole);
                carry -= whole;
            }
        }
        else
        {
            puffs.setPosition(fox.getX(), feet);
            puffs.burst(LANDING);
        }
    }

    /**
     * Adds the puffs to the render commands.
     *
     * @param commands The render commands of the frame.
     * @param view The view of the frame.
     * @param alpha The interpolation between the last two steps.
     */
    void render(CommandBuffer commands, ViewTransform view, double alpha)
    {
        run.render(commands, view.scale(), view.offsetX(), view.offsetY(), alpha);
        puffs.render(commands, view.scale(), view.offsetX(), view.offsetY(), alpha);
    }

    /**
     * Returns the number of puffs of a run alive, for the tests.
     *
     * @return The puffs alive.
     */
    int getRunCount()
    {
        return run.getCount();
    }

    /**
     * Returns the number of particles of landings alive, for the tests.
     *
     * @return The particles alive.
     */
    int getLandingCount()
    {
        return puffs.getCount();
    }

    /**
     * Returns the emitter of the puffs of a run, for the in-game editor.
     *
     * @return The emitter built from {@link #RUN_FILE}.
     */
    ParticleEmitter getRunEmitter()
    {
        return run;
    }

    /**
     * Returns the emitter of the puffs of a landing, for the in-game editor.
     *
     * @return The emitter built from {@link #LANDING_FILE}.
     */
    ParticleEmitter getLandingEmitter()
    {
        return puffs;
    }

    /**
     * Releases the emitters and their textures.
     */
    void release()
    {
        run.close();
        puffs.close();
    }
}
