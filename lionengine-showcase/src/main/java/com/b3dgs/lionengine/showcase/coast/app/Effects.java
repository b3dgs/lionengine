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
import com.b3dgs.lionengine.graphics.ParticleBank;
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

    /** Emitter of the dust. */
    private static final int DUST = 0;
    /** Emitter of the flames. */
    private static final int FLAME = 1;
    /** Emitter of the sparks. */
    private static final int SPARKS = 2;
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
        final ParticleBank bank = new ParticleBank(resources, textures);
        bank.add(DUST_FILE, CAPACITY, random, RoadView.CAR_LAYER);
        bank.add(FLAME_FILE, CAPACITY, random, RoadView.NEAR_LAYER);
        bank.add(SPARKS_FILE, CAPACITY, random, RoadView.NEAR_LAYER);
        return new Effects(bank);
    }

    /** The emitters: the dust, the flames and the sparks. */
    private final ParticleBank bank;
    /** Part of a puff of dust not emitted yet. */
    private double dustLeft;
    /** Part of a flame not emitted yet. */
    private double flameLeft;
    /** Side of the exhaust of the next flames: {@code 1} the right one, {@code -1} the left one. */
    private double side = 1.0;

    /**
     * Creates the effects.
     *
     * @param bank The emitters: the dust, the flames and the sparks.
     */
    private Effects(ParticleBank bank)
    {
        this.bank = bank;
    }

    /**
     * Removes every particle.
     */
    void reset()
    {
        bank.clear();
        dustLeft = 0.0;
        flameLeft = 0.0;
    }

    /**
     * Emits and moves the particles of one update step.
     *
     * @param race The run.
     * @param stepSeconds The step, in seconds.
     */
    void update(Race race, double stepSeconds)
    {
        dustLeft = race.isOffRoad() && race.getSpeed() > DUST_SPEED ? dustLeft + DUST_RATE * stepSeconds : 0.0;
        flameLeft = race.isTurbo() ? flameLeft + FLAME_RATE * stepSeconds : 0.0;
        dustLeft = bank.emit(DUST, dustLeft, 0.0, DUST_Y);
        flameLeft = bank.emit(FLAME, flameLeft, side * FLAME_X, FLAME_Y);
        side = -side;
        if ((race.getEvents() & (Race.EVENT_BUMP | Race.EVENT_CRASH)) != 0)
        {
            bank.burst(SPARKS, BURST, 0.0, SPARKS_Y);
        }
        bank.update(stepSeconds);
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
        bank.render(commands, SCALE, Game.WIDTH / 2.0, carRow, alpha);
    }

    /**
     * Returns the number of particles alive.
     *
     * @return The particles of the three emitters.
     */
    int getCount()
    {
        return bank.getCount();
    }

    /**
     * Releases the emitters.
     */
    void release()
    {
        bank.close();
    }
}
