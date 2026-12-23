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
package com.b3dgs.lionengine.showcase.meadow.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.graphics.ParticleDefinition;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.meadow.Actors;
import com.b3dgs.lionengine.showcase.meadow.Stage;
import com.b3dgs.lionengine.showcase.meadow.StageState;
import com.b3dgs.lionengine.showcase.meadow.Tuning;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Headless tests of the particles of the game (ADR-0311): the cadence of the dust of a run, no dust in the air, under
 * the water or out of play, the bigger puff of a landing, the burst of sparkles at each coin taken, their definitions,
 * and no allocation once warmed up.
 */
final class ParticlesTest
{
    /** Step of the game, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Bottom of the fox on the ground of the start, in meters. */
    private static final double GROUND = 2.0;
    /** Distance of each step of a run of the tests, in meters: a puff every other step. */
    private static final double STRIDE = 0.25;

    /** The renderer holding the textures. */
    private final RecordingBackend backend = new RecordingBackend();
    /** The resources of the game. */
    private final Resources resources = Assets.createResources();
    /** The assets. */
    private final Assets assets = new Assets(resources, backend.getTextureStore());
    /** The particles. */
    private final Particles particles = Particles.create(resources, assets, backend.getTextureStore());
    /** The fox, as the dust reads it. */
    private final Transformable fox = new Transformable();

    /**
     * Creates the test.
     */
    ParticlesTest()
    {
        super();
    }

    /**
     * Releases the particles and the assets.
     */
    @AfterEach
    void release()
    {
        particles.release();
        assets.release();
    }

    /**
     * Puts the fox somewhere, its previous position a run of one stride to the left.
     *
     * @param x The horizontal center, in meters.
     * @param bottom The bottom, in meters.
     */
    private void place(double x, double bottom)
    {
        fox.setSize(Tuning.HERO_WIDTH, Tuning.HERO_HEIGHT);
        fox.setPreviousPosition(x - STRIDE, bottom + Tuning.HERO_HEIGHT / 2.0);
        fox.setPosition(x, bottom + Tuning.HERO_HEIGHT / 2.0);
    }

    /**
     * Runs the fox steps of one stride to the right, the particles not aged (a step of {@code 0} seconds).
     *
     * @param steps The steps.
     * @param bottom The bottom of the fox, in meters.
     * @param grounded {@code true} on the ground.
     * @param playing {@code true} while played.
     */
    private void run(int steps, double bottom, boolean grounded, boolean playing)
    {
        final Dust dust = particles.getDust();
        for (int i = 0; i < steps; i++)
        {
            place(fox.getX() + STRIDE, bottom);
            dust.update(fox, grounded, playing, Tuning.WATER_HEIGHT, 0.0);
        }
    }

    /**
     * A fox running on the ground kicks up {@value Dust#PER_METER} puffs per meter, the fraction carried from step to
     * step; a fox standing still none; the puffs fade within half a second.
     */
    @Test
    void testRunCadence()
    {
        final Dust dust = particles.getDust();
        place(10.0, GROUND);

        run(1, GROUND, true, true);
        assertEquals(0, dust.getRunEmitter().getCount());
        run(1, GROUND, true, true);
        assertEquals(1, dust.getRunEmitter().getCount());
        run(6, GROUND, true, true);
        assertEquals(4, dust.getRunEmitter().getCount());
        assertEquals(0, dust.getLandingEmitter().getCount());

        fox.setPreviousPosition(fox.getX(), fox.getY());
        dust.update(fox, true, true, Tuning.WATER_HEIGHT, 0.0);
        assertEquals(4, dust.getRunEmitter().getCount());

        for (int i = 0; i < 30; i++)
        {
            dust.update(fox, true, true, Tuning.WATER_HEIGHT, STEP);
        }
        assertEquals(0, dust.getRunEmitter().getCount());
    }

    /**
     * No dust while the fox is in the air; landing throws the bigger puff of {@value Dust#LANDING} particles at once,
     * then the run goes on with its small puffs.
     */
    @Test
    void testLanding()
    {
        final Dust dust = particles.getDust();
        place(10.0, GROUND + 1.0);

        run(8, GROUND + 1.0, false, true);
        assertEquals(0, dust.getRunEmitter().getCount());
        assertEquals(0, dust.getLandingEmitter().getCount());

        run(1, GROUND, true, true);
        assertEquals(0, dust.getRunEmitter().getCount());
        assertEquals(Dust.LANDING, dust.getLandingEmitter().getCount());

        run(4, GROUND, true, true);
        assertEquals(2, dust.getRunEmitter().getCount());
        assertEquals(Dust.LANDING, dust.getLandingEmitter().getCount());
    }

    /**
     * No dust under the water, landing included, nor out of play; the first step played after the ready pause is no
     * landing.
     */
    @Test
    void testNoDust()
    {
        final Dust dust = particles.getDust();
        final double wet = Tuning.WATER_HEIGHT - 0.5;
        place(10.0, wet);

        run(1, wet + 1.0, false, true);
        run(8, wet, true, true);
        run(8, GROUND, true, false);
        assertEquals(0, dust.getRunEmitter().getCount());
        assertEquals(0, dust.getLandingEmitter().getCount());

        run(1, GROUND, false, false);
        run(1, GROUND, true, true);
        assertEquals(0, dust.getLandingEmitter().getCount());

        dust.reset();
        run(2, GROUND, true, true);
        assertEquals(1, dust.getRunEmitter().getCount());
    }

    /**
     * Each coin taken in a step throws {@value Sparkles#PER_COIN} sparkles at its center, a coin of the tiles in the
     * middle of its tile; the sparkles live less than half a second.
     */
    @Test
    void testSparkles()
    {
        final Stage stage = new Stage(assets.getLevel());
        stage.start(Tuning.DEFAULT_LIVES, Tuning.DEFAULT_HEALTH);
        while (stage.getState() == StageState.READY)
        {
            stage.update(0, false, STEP);
        }
        final Actors actors = stage.getActors();
        final Transformable hero = actors.getTransformables().get(actors.getHero());
        hero.setPosition(10.5, 4.0 + Tuning.HERO_HEIGHT / 2.0);
        hero.setPreviousPosition(10.5, 4.0 + Tuning.HERO_HEIGHT / 2.0);
        final Sparkles sparkles = particles.getSparkles();

        stage.update(0, false, STEP);
        assertEquals(1, stage.getTakenCount());
        assertEquals(10.5, stage.getTakenX(0));
        assertEquals(4.5, stage.getTakenY(0));
        sparkles.update(stage, STEP);
        assertEquals(Sparkles.PER_COIN, sparkles.getEmitter().getCount());
        assertEquals(10.5, sparkles.getEmitter().getX());
        assertEquals(4.5, sparkles.getEmitter().getY());

        stage.update(0, false, STEP);
        assertEquals(0, stage.getTakenCount());
        for (int i = 0; i < 30; i++)
        {
            sparkles.update(stage, STEP);
        }
        assertEquals(0, sparkles.getEmitter().getCount());

        final ParticleDefinition definition = new ParticleLoader(resources).load(Sparkles.FILE);
        assertTrue(definition.getLife().max() < 0.5);
        assertEquals(3, definition.getLastFrame());
        assertEquals(View.EFFECT_LAYER, sparkles.getEmitter().getLayer());
    }

    /**
     * Running, landing, sparkling and drawing allocate nothing once the pools are warm.
     */
    @Test
    void testNoAllocation()
    {
        final Dust dust = particles.getDust();
        final Sparkles sparkles = particles.getSparkles();
        final CommandBuffer commands = new CommandBuffer(Game.WIDTH, Game.HEIGHT, 1024);
        final CameraView view = new CameraView();
        view.sample(new Camera(Game.WIDTH, Game.HEIGHT, (double) Game.WIDTH / Assets.CELL), 0.5);
        final int[] count = new int[1];
        place(10.0, GROUND);
        final Runnable round = () ->
        {
            commands.clear();
            final boolean grounded = count[0] % 20 != 0;
            place(10.0 + count[0] % 40 * STRIDE, grounded ? GROUND : GROUND + 1.0);
            dust.update(fox, grounded, true, Tuning.WATER_HEIGHT, STEP);
            sparkles.getEmitter().burst(count[0] % 10 == 0 ? Sparkles.PER_COIN : 0);
            sparkles.getEmitter().update(STEP);
            particles.render(commands, view, 0.5);
            count[0]++;
        };

        assertEquals(0L, AllocationMeasure.steadyState(round, 1L));
    }
}
