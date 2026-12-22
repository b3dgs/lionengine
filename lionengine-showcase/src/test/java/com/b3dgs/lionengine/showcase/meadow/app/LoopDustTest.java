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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.meadow.Actors;
import com.b3dgs.lionengine.showcase.meadow.Level;
import com.b3dgs.lionengine.showcase.meadow.LoopRide;
import com.b3dgs.lionengine.showcase.meadow.Stage;
import com.b3dgs.lionengine.showcase.meadow.StageState;
import com.b3dgs.lionengine.showcase.meadow.Tuning;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Tests of the dust of the fox in the loop of the level at 30, 60 and 120 steps per second (REQ-STD-022, ADR-0312):
 * neither going round it nor falling off its wall and landing back on it kicks up a landing puff.
 */
final class LoopDustTest
{
    /** Run-up of the fox before the entry of the loop, in meters. */
    private static final double RUN_UP = 3.0;
    /** Run-up too short to go round, in meters. */
    private static final double SHORT_RUN_UP = 0.3;

    /** The renderer holding the textures. */
    private final RecordingBackend backend = new RecordingBackend();
    /** The resources of the game. */
    private final Resources resources = Assets.createResources();
    /** The assets. */
    private final Assets assets = new Assets(resources, backend.getTextureStore());
    /** The particles. */
    private final Particles particles = Particles.create(resources, assets, backend.getTextureStore());
    /** The largest number of landing puffs alive after a step. */
    private int puffs;

    /**
     * Creates the test.
     */
    LoopDustTest()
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
     * Starts a game without monsters, plays the ready pause and runs the fox at the loop, its dust updated.
     *
     * @param rate The steps per second.
     * @param runUp The distance of the start of the fox before the loop, in meters.
     * @param held The move held while riding: {@code 1} right, {@code 0} none.
     * @return What the fox did.
     */
    private LoopRide ride(int rate, double runUp, int held)
    {
        final double step = 1.0 / rate;
        final Level.Loop loop = assets.getLevel().getLoops().get(0);
        final Stage stage = new Stage(assets.getLevel());
        stage.start(Tuning.DEFAULT_LIVES, Tuning.DEFAULT_HEALTH);
        while (stage.getState() == StageState.READY)
        {
            stage.update(0, false, step);
        }
        final Actors actors = stage.getActors();
        final Query monsters = actors.getMonsterQuery();
        for (int i = 0; i < monsters.getCount(); i++)
        {
            actors.getWorld().remove(monsters.getId(i));
        }
        actors.getWorld().flush();
        final Transformable fox = actors.getTransformables().get(actors.getHero());
        final double x = loop.x() - runUp;
        final double y = loop.y() + fox.getHeight() / 2.0;
        fox.setPosition(x, y);
        fox.setPreviousPosition(x, y);
        actors.getMovables().get(actors.getHero()).setVelocity(0.0, 0.0);

        final LoopRide ride = new LoopRide(stage, loop.y(), step);
        ride.run(held, () ->
        {
            particles.update(stage, step);
            puffs = Math.max(puffs, particles.getDust().getLandingEmitter().getCount());
        });
        return ride;
    }

    /**
     * Going round the loop from a run-up kicks up no landing puff.
     *
     * @param rate The steps per second.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        30, 60, 120
    })
    void testRunThrough(int rate)
    {
        final LoopRide ride = ride(rate, RUN_UP, 1);

        assertEquals(1, ride.getForward());
        assertEquals(0, puffs);
    }

    /**
     * Falling off the wall of the loop from a short run-up and landing back on it kicks up no landing puff.
     *
     * @param rate The steps per second.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        30, 60, 120
    })
    void testFallOff(int rate)
    {
        final LoopRide ride = ride(rate, SHORT_RUN_UP, 0);

        assertEquals(1, ride.getFalls());
        assertEquals(0, puffs);
    }
}
