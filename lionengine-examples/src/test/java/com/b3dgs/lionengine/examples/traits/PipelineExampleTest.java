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
package com.b3dgs.lionengine.examples.traits;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.runtime.ControllableClock;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * Integration test of the standard pipeline: the five standard systems together on a headless world, driven by
 * {@code World.update} with a constant step and by the runtime game loop with a controllable clock (REQ-STD-008,
 * REQ-STD-001 to REQ-STD-006, REQ-STD-010, REQ-TEST-001, ADR-0017, ADR-0030, ADR-0034, ADR-0085).
 *
 * <p>
 * Checks the exact steps of the scene at 1/60 s, the order of the effects inside one step with probe systems added
 * between the standard slots, the structural changes applied at the flush only, the same scene at steps of 1/30,
 * 1/60 and 1/120 s, and a simulation independent of the display rate when the game loop drives it.
 * </p>
 */
final class PipelineExampleTest
{
    /** Step of the jump at 1/60 s: the first step the pad holds the jump. */
    private static final int JUMP_STEP = 31;
    /** Step the crate lands at, at 1/60 s. */
    private static final int CRATE_LANDING = 36;
    /** Step the hero enters the sensor at, at 1/60 s. */
    private static final int ENTER_STEP = 42;
    /** Step the spark expires at, at 1/60 s: removed at the flush of that step. */
    private static final int SPARK_EXPIRY = 58;
    /** Step the hero exits the sensor at, at 1/60 s. */
    private static final int EXIT_STEP = 78;
    /** Step the hero lands at, at 1/60 s. */
    private static final int HERO_LANDING = 90;
    /** Slot of a probe after the jump. */
    private static final int AFTER_JUMP = 1500;
    /** Slot of a probe after the gravity. */
    private static final int AFTER_GRAVITY = 2500;
    /** Slot of a probe after the movement. */
    private static final int AFTER_MOVEMENT = 3500;
    /** Slot of a probe after the collision, before the spark system. */
    private static final int AFTER_COLLISION = 4400;
    /** Slot of a probe after the lifetime. */
    private static final int AFTER_LIFETIME = 5500;
    /** Objects without the spark: hero, sensor, crate. */
    private static final int OBJECTS = 3;
    /** Nanoseconds per second. */
    private static final double NANOS = 1e9;

    /** The pipeline under test. */
    private final Pipeline pipeline = Pipeline.create(new Ground());
    /** Values recorded by the probes at their step. */
    private final double[] probed = new double[8];
    /** {@code true} if the spark is alive after the lifetime system of its expiry step. */
    private boolean sparkSeen;

    /**
     * Plays steps of 1/60 s up to a step.
     *
     * @param last The last step to play.
     */
    private void playTo(int last)
    {
        while (pipeline.getSteps() < last)
        {
            pipeline.step();
        }
    }

    /**
     * Step by step at 1/60 s: the crate lands, the hero jumps, enters the sensor, the spark lives and expires, the hero
     * exits the sensor and lands.
     */
    @Test
    void testStepByStep()
    {
        playTo(JUMP_STEP - 1);
        assertTrue(pipeline.getHeroJumpable().isGrounded());
        assertEquals(Pipeline.STANDING_Y, pipeline.getHero().getY());
        pipeline.step();
        assertEquals(Pipeline.IMPULSE + Pipeline.ACCELERATION * Pipeline.STEP_SECONDS,
                     pipeline.getHeroMovable().getVelocityY());
        assertFalse(pipeline.getHeroJumpable().isGrounded());

        playTo(CRATE_LANDING - 1);
        assertTrue(pipeline.getCrate().getY() > Pipeline.STANDING_Y);
        pipeline.step();
        assertEquals(Pipeline.STANDING_Y, pipeline.getCrate().getY());
        assertEquals(0.0, pipeline.getCrateMovable().getVelocityY());

        playTo(ENTER_STEP - 1);
        assertEquals(0, pipeline.getEnters());
        pipeline.step();
        assertEquals(1, pipeline.getEnters());
        assertEquals(ENTER_STEP, pipeline.getEnterStep());
        assertTrue(pipeline.isSparkAlive(), "Created at the flush of the enter step");
        assertEquals(OBJECTS + 1, pipeline.getObjectCount());

        playTo(SPARK_EXPIRY - 1);
        assertTrue(pipeline.isSparkAlive());
        pipeline.step();
        assertFalse(pipeline.isSparkAlive(), "Removed at the flush of its expiry step");
        assertEquals(OBJECTS, pipeline.getObjectCount());

        playTo(EXIT_STEP - 1);
        assertEquals(0, pipeline.getExits());
        pipeline.step();
        assertEquals(1, pipeline.getExits());
        assertEquals(EXIT_STEP, pipeline.getExitStep());

        playTo(HERO_LANDING - 1);
        assertFalse(pipeline.getHeroJumpable().isGrounded());
        pipeline.step();
        assertTrue(pipeline.getHeroJumpable().isGrounded());
        assertEquals(Pipeline.STANDING_Y, pipeline.getHero().getY());
        assertEquals(1, pipeline.getEnters());
        assertEquals(1, pipeline.getExits());
    }

    /**
     * Inside one step, each standard system sees the effects of the ones before it: the jump replaces the vertical
     * velocity, the gravity then accelerates it, the movement moves the position from the captured previous one, the
     * collision pushes the crate out of the floor and reports the enter before the reaction slot, and the lifetime
     * requests a removal that only the flush applies.
     */
    @Test
    void testOrderInsideOneStep()
    {
        final World world = pipeline.getWorld();
        world.addSystem(stepSeconds -> probe(JUMP_STEP, 0, pipeline.getHeroMovable().getVelocityY()), AFTER_JUMP);
        world.addSystem(stepSeconds -> probe(JUMP_STEP, 1, pipeline.getHeroMovable().getVelocityY()), AFTER_GRAVITY);
        world.addSystem(stepSeconds -> probeMovement(), AFTER_MOVEMENT);
        world.addSystem(stepSeconds -> probeCollision(), AFTER_COLLISION);
        world.addSystem(stepSeconds -> probeLifetime(world), AFTER_LIFETIME);

        playTo(SPARK_EXPIRY);

        final double velocity = Pipeline.IMPULSE + Pipeline.ACCELERATION * Pipeline.STEP_SECONDS;
        assertEquals(Pipeline.IMPULSE, probed[0], "After Jump, before Gravity");
        assertEquals(velocity, probed[1], "After Gravity, before Movement");
        assertEquals(Pipeline.STANDING_Y, probed[2], "Previous position captured at the step start");
        assertEquals(Pipeline.STANDING_Y + velocity * Pipeline.STEP_SECONDS, probed[3], "After Movement");
        assertTrue(probed[4] < Pipeline.STANDING_Y, "Crate into the floor after Movement");
        assertEquals(Pipeline.STANDING_Y, probed[5], "Crate pushed out after Collision");
        assertEquals(1.0, probed[6], "Enter delivered by the collision system, before the reaction slot");
        assertTrue(sparkSeen, "Expired spark still alive until the flush");
        assertFalse(pipeline.isSparkAlive());
    }

    /**
     * The same scene at several steps: the crate and the hero land on the floor, the hero enters the sensor once then
     * exits it once, and the spark lives from the enter for its lifetime, rounded up to the step.
     *
     * @param updateRate The steps per second.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        30, 60, 120
    })
    void testSteps(int updateRate)
    {
        final double step = 1.0 / updateRate;
        final Pipeline played = Pipeline.create(new Ground());
        int sparkSteps = 0;
        for (int i = 0; i < 2 * updateRate; i++)
        {
            played.update(step);
            assertTrue(played.getExits() <= played.getEnters(), "Exit before enter");
            if (played.isSparkAlive())
            {
                sparkSteps++;
            }
        }
        final int lifetimeSteps = (int) Math.ceil(Pipeline.SPARK_SECONDS / step);
        final int alive = sparkSteps;

        assertEquals(Pipeline.STANDING_Y, played.getCrate().getY());
        assertEquals(Pipeline.STANDING_Y, played.getHero().getY());
        assertTrue(played.getHeroJumpable().isGrounded());
        assertEquals(1, played.getEnters());
        assertEquals(1, played.getExits());
        assertTrue(played.getEnterStep() < played.getExitStep());
        assertTrue(alive == lifetimeSteps || alive == lifetimeSteps + 1, () -> "Spark steps " + alive);
        assertEquals(OBJECTS, played.getObjectCount());
    }

    /**
     * Driven by the game loop with a controllable clock, the scene gives the same state after the same steps whatever
     * the display rate: one step per frame at 60 Hz, some frames without a step at 144 Hz, two steps per frame at
     * 30 Hz; the render callback only reads the state, with the interpolation factor.
     */
    @Test
    void testGameLoop()
    {
        final double step = LoopConfig.DEFAULT.stepSeconds();
        final int steps = HERO_LANDING + 10;
        final Pipeline direct = Pipeline.create(new Ground());
        for (int i = 0; i < steps; i++)
        {
            direct.update(step);
        }

        for (final int displayRate : new int[]
        {
            60, 144, 30
        })
        {
            final Pipeline looped = loop(displayRate, steps);
            assertEquals(steps, looped.getSteps(), () -> "Display rate " + displayRate);
            assertEquals(direct.getHero().getY(), looped.getHero().getY());
            assertEquals(direct.getHeroMovable().getVelocityY(), looped.getHeroMovable().getVelocityY());
            assertEquals(direct.getCrate().getY(), looped.getCrate().getY());
            assertEquals(direct.getEnterStep(), looped.getEnterStep());
            assertEquals(direct.getExitStep(), looped.getExitStep());
            assertEquals(direct.getObjectCount(), looped.getObjectCount());
        }
        assertEquals(1, direct.getExits());
    }

    /**
     * The example runs: after three seconds both objects stand on the floor and the spark expired.
     */
    @Test
    void testRun()
    {
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);
        final Pipeline played = PipelineExample.run(log);

        assertEquals(PipelineExample.STEPS, played.getSteps());
        assertEquals(Pipeline.STANDING_Y, played.getHero().getY());
        assertEquals(Pipeline.STANDING_Y, played.getCrate().getY());
        assertEquals(1, played.getEnters());
        assertEquals(1, played.getExits());
        assertFalse(played.isSparkAlive());
        assertEquals(OBJECTS, played.getObjectCount());
        assertEquals(EXIT_STEP, played.getExitStep());
    }

    /**
     * The pad holds the jump from the press time included to the release time excluded; the tiles are required.
     */
    @Test
    void testPadAndArguments()
    {
        assertFalse(Pipeline.isHeld(Pipeline.PRESS_SECONDS - Pipeline.STEP_SECONDS));
        assertTrue(Pipeline.isHeld(Pipeline.PRESS_SECONDS));
        assertFalse(Pipeline.isHeld(Pipeline.RELEASE_SECONDS));
        assertEquals(0L, pipeline.getSpark());
        assertEquals(0, pipeline.getCollision().getPairCount());
        assertThrows(IllegalArgumentException.class, () -> Pipeline.create(null));
    }

    /**
     * Runs a pipeline in a game loop until it played some steps.
     *
     * @param displayRate The display frames per second, advancing the clock between iterations.
     * @param steps The steps to play.
     * @return The pipeline.
     */
    private static Pipeline loop(int displayRate, int steps)
    {
        final Pipeline looped = Pipeline.create(new Ground());
        final ControllableClock clock = new ControllableClock();
        final double[] rendered = new double[1];
        final GameLoop loop = new GameLoop(LoopConfig.DEFAULT,
                                           clock,
                                           new Log(),
                                           looped::update,
                                           (alpha, delta) -> rendered[0] = interpolate(looped, alpha));
        final long frame = Math.round(NANOS / displayRate);
        loop.iterate();
        while (looped.getSteps() < steps)
        {
            clock.advance(frame);
            loop.iterate();
        }
        assertTrue(rendered[0] >= Pipeline.STANDING_Y);
        return looped;
    }

    /**
     * Interpolates the hero between its previous and current positions, as a renderer would.
     *
     * @param pipeline The pipeline.
     * @param alpha The interpolation factor, in {@code [0, 1]}.
     * @return The interpolated hero center Y, in meters.
     */
    private static double interpolate(Pipeline pipeline, double alpha)
    {
        final double previous = pipeline.getHero().getPreviousY();
        return previous + (pipeline.getHero().getY() - previous) * alpha;
    }

    /**
     * Records a value at a step.
     *
     * @param step The step to record at.
     * @param index The index of the value.
     * @param value The value.
     */
    private void probe(int step, int index, double value)
    {
        if (pipeline.getSteps() == step)
        {
            probed[index] = value;
        }
    }

    /**
     * Records the hero previous and current positions at the jump step, and the crate position at its landing step.
     */
    private void probeMovement()
    {
        probe(JUMP_STEP, 2, pipeline.getHero().getPreviousY());
        probe(JUMP_STEP, 3, pipeline.getHero().getY());
        probe(CRATE_LANDING, 4, pipeline.getCrate().getY());
    }

    /**
     * Records the crate position at its landing step and the enters at the enter step.
     */
    private void probeCollision()
    {
        probe(CRATE_LANDING, 5, pipeline.getCrate().getY());
        probe(ENTER_STEP, 6, pipeline.getEnters());
    }

    /**
     * Records whether the spark is alive after the lifetime system of its expiry step.
     *
     * @param world The world.
     */
    private void probeLifetime(World world)
    {
        if (pipeline.getSteps() == SPARK_EXPIRY)
        {
            sparkSeen = world.isAlive(pipeline.getSpark());
        }
    }
}
