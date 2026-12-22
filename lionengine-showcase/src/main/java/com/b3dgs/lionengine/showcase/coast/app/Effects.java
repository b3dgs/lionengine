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
package com.b3dgs.lionengine.showcase.coast.app;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.coast.Race;

/**
 * The particles around the roadster: the dust of the verge, the flames of a turbo and the sparks of a contact
 * (ADR-0455, ADR-0211).
 *
 * <p>
 * Three emitters read from definition files. Their world is the roadster: its origin is the middle of its rear
 * wheels, one unit is one meter at its distance, and they are drawn at its scale around its place on the screen, so
 * the particles stay with it. The dust and the flames are emitted at a fixed rate, whatever the step, the flames from
 * one exhaust then the other. Created and
 * released on the thread that creates the game.
 * </p>
 */
final class Effects
{
    /** Definition of the dust. */
    static final ResourceKey DUST_FILE = new ResourceKey("particles/dust.json");
    /** Definition of the flames. */
    static final ResourceKey FLAME_FILE = new ResourceKey("particles/flame.json");
    /** Definition of the sparks. */
    static final ResourceKey SPARKS_FILE = new ResourceKey("particles/sparks.json");

    /** Largest number of particles of an emitter. */
    private static final int CAPACITY = 96;
    /** Puffs of dust per second. */
    private static final double DUST_RATE = 50.0;
    /** Flames per second. */
    private static final double FLAME_RATE = 110.0;
    /** Sparks of a contact. */
    private static final int BURST = 28;
    /** Speed from which the wheels raise dust. */
    private static final double DUST_SPEED = 6.0;
    /** Height of the dust above the road, in meters. */
    private static final double DUST_Y = 0.15;
    /** Height of the exhausts above the road, in meters. */
    private static final double FLAME_Y = 0.12;
    /** Distance of an exhaust from the axis of the roadster, in meters. */
    private static final double FLAME_X = 0.37;
    /** Height of the sparks above the road, in meters. */
    private static final double SPARKS_Y = 0.6;
    /** Pixels of the frame per meter at the roadster. */
    private static final double SCALE = Projector.FOCAL / Projector.CAR_DISTANCE;
    /** Seed of the particles. */
    private static final long SEED = 0xC0A57L;

    /**
     * Creates the effects.
     *
     * @param resources The resources of the definition files.
     * @param textures The texture store of the render backend.
     * @return The effects.
     */
    static Effects create(Resources resources, TextureStore textures)
    {
        final RandomSource random = new RandomSource(SEED);
        return new Effects(load(resources, DUST_FILE, RoadView.CAR_LAYER, random, textures),
                           load(resources, FLAME_FILE, RoadView.NEAR_LAYER, random, textures),
                           load(resources, SPARKS_FILE, RoadView.NEAR_LAYER, random, textures));
    }

    /**
     * Creates an emitter from its definition file.
     *
     * @param resources The resources of the definition files.
     * @param file The definition file.
     * @param layer The layer of its particles.
     * @param random The numbers of the particles.
     * @param textures The texture store of the render backend.
     * @return The emitter.
     */
    private static ParticleEmitter load(Resources resources, ResourceKey file, int layer, RandomSource random,
                                        TextureStore textures)
    {
        final ParticleEmitter emitter = new ParticleEmitter(new ParticleLoader(resources).load(file),
                                                            CAPACITY,
                                                            random,
                                                            textures);
        emitter.setLayer(layer);
        return emitter;
    }

    /** The emitters: the dust, the flames and the sparks. */
    private final ParticleEmitter[] emitters;
    /** Part of a puff of dust not emitted yet. */
    private double dust;
    /** Part of a flame not emitted yet. */
    private double flame;
    /** Side of the exhaust of the next flames: {@code 1} the right one, {@code -1} the left one. */
    private double side = 1.0;

    /**
     * Creates the effects.
     *
     * @param emitters The emitters: the dust, the flames and the sparks.
     */
    private Effects(ParticleEmitter... emitters)
    {
        this.emitters = emitters;
    }

    /**
     * Removes every particle.
     */
    void reset()
    {
        for (final ParticleEmitter emitter : emitters)
        {
            emitter.clear();
        }
        dust = 0.0;
        flame = 0.0;
    }

    /**
     * Emits and moves the particles of one update step.
     *
     * @param race The run.
     * @param stepSeconds The step, in seconds.
     */
    void update(Race race, double stepSeconds)
    {
        dust = race.isOffRoad() && race.getSpeed() > DUST_SPEED ? dust + DUST_RATE * stepSeconds : 0.0;
        flame = race.isTurbo() ? flame + FLAME_RATE * stepSeconds : 0.0;
        dust -= emit(emitters[0], dust, 0.0, DUST_Y);
        flame -= emit(emitters[1], flame, side * FLAME_X, FLAME_Y);
        side = -side;
        if ((race.getEvents() & (Race.EVENT_BUMP | Race.EVENT_CRASH)) != 0)
        {
            emitters[2].setPosition(0.0, SPARKS_Y);
            emitters[2].burst(BURST);
        }
        for (final ParticleEmitter emitter : emitters)
        {
            emitter.update(stepSeconds);
        }
    }

    /**
     * Emits the whole particles of an amount.
     *
     * @param emitter The emitter.
     * @param amount The particles to emit, with a fraction.
     * @param across The place of the emitter to the right of the axis of the roadster, in meters.
     * @param height The height of the emitter above the road, in meters.
     * @return The number of particles emitted.
     */
    private static int emit(ParticleEmitter emitter, double amount, double across, double height)
    {
        final int whole = (int) amount;
        if (whole > 0)
        {
            emitter.setPosition(across, height);
            emitter.burst(whole);
        }
        return whole;
    }

    /**
     * Draws the particles around the roadster.
     *
     * @param commands The render commands of the frame.
     * @param carRow The row of the wheels of the roadster, in pixels of the frame.
     * @param alpha The position of the frame between the last two steps, in {@code [0, 1]}.
     */
    void render(CommandBuffer commands, double carRow, double alpha)
    {
        for (final ParticleEmitter emitter : emitters)
        {
            emitter.render(commands, SCALE, Game.WIDTH / 2.0, carRow, alpha);
        }
    }

    /**
     * Returns the number of particles alive.
     *
     * @return The particles of the three emitters.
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
