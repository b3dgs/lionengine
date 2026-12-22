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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.meadow.Actors;
import com.b3dgs.lionengine.showcase.meadow.Kind;
import com.b3dgs.lionengine.showcase.meadow.Level;
import com.b3dgs.lionengine.showcase.meadow.Monster;
import com.b3dgs.lionengine.showcase.meadow.Stage;
import com.b3dgs.lionengine.showcase.meadow.StageState;
import com.b3dgs.lionengine.showcase.meadow.Tuning;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Runs the fox through the loop of the level at 30, 60 and 120 steps per second (REQ-STD-022, ADR-0312): from a run-up
 * at running speed it goes round once, upside down at the top, facing ahead, its box never moving faster than its run
 * so that the camera follows it smoothly, and leaves the loop forward on the floor, grounded from the next step; from
 * a short run-up it falls off the wall, lands back on the loop and slides back before it, free to run at it again;
 * neither kicks up a landing puff of dust; a hedgehog and a beetle walk through the loop and back on the ground.
 */
final class LoopTest
{
    /** Run-up of the fox before the entry of the loop, in meters. */
    private static final double RUN_UP = 3.0;
    /** Run-up too short to go round, in meters. */
    private static final double SHORT_RUN_UP = 0.3;
    /** Walk of a monster beyond the loop on each side, in meters. */
    private static final double WALK = 1.0;
    /** Place of the fox while a monster walks, far from the loop, in meters. */
    private static final double AWAY = 170.5;
    /** Time of a run through the loop, in seconds. */
    private static final double RUN = 4.0;
    /** Longest walk, in seconds. */
    private static final double LONGEST = 6.0;
    /** Tolerance of a speed, in meters per second. */
    private static final double SPEED_TOLERANCE = 0.05;
    /** Tolerance of a bottom on the floor, in meters. */
    private static final double ON_FLOOR = 1.0E-9;

    /** The renderer holding the textures. */
    private final RecordingBackend backend = new RecordingBackend();
    /** The resources of the game. */
    private final Resources resources = Assets.createResources();
    /** The assets. */
    private final Assets assets = new Assets(resources, backend.getTextureStore());
    /** The particles. */
    private final Particles particles = Particles.create(resources, assets, backend.getTextureStore());
    /** The loop of the level. */
    private final Level.Loop loop = assets.getLevel().getLoops().get(0);
    /** The stage. */
    private Stage stage;
    /** The time of a step, in seconds. */
    private double step;

    /**
     * Creates the test.
     */
    LoopTest()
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
     * Starts a game, plays the ready pause and keeps one monster.
     *
     * @param rate The steps per second.
     * @param kept The kind of the monster kept, {@code null} for none.
     * @return The monster kept, {@code -1} for none.
     */
    private long start(int rate, Kind kept)
    {
        step = 1.0 / rate;
        stage = new Stage(assets.getLevel());
        stage.start(Tuning.DEFAULT_LIVES, Tuning.DEFAULT_HEALTH);
        while (stage.getState() == StageState.READY)
        {
            stage.update(0, false, step);
        }
        final Actors actors = stage.getActors();
        final Query query = actors.getMonsterQuery();
        long found = -1L;
        for (int i = query.getCount() - 1; i >= 0; i--)
        {
            final long id = query.getId(i);
            if (found < 0L && actors.getMonsters().get(id).getKind() == kept)
            {
                found = id;
            }
            else
            {
                actors.getWorld().remove(id);
            }
        }
        actors.getWorld().flush();
        return found;
    }

    /**
     * Puts an object on the floor of the loop at a point, still.
     *
     * @param id The object.
     * @param x The horizontal center, in meters.
     */
    private void place(long id, double x)
    {
        final Transformable position = stage.getActors().getTransformables().get(id);
        final double y = loop.y() + position.getHeight() / 2.0;
        position.setPosition(x, y);
        position.setPreviousPosition(x, y);
        stage.getActors().getMovables().get(id).setVelocity(0.0, 0.0);
    }

    /**
     * Runs the fox at the loop: holds right until it rides the loop, then the move given until it leaves the loop,
     * then nothing.
     *
     * @param held The move held while riding: {@code 1} right, {@code 0} none.
     * @return What the fox did.
     */
    private LoopRide ride(int held)
    {
        final Actors actors = stage.getActors();
        final LoopRide ride = new LoopRide(actors, loop.y(), step);
        int move = 1;
        for (int i = 0; i * step < RUN; i++)
        {
            final boolean before = actors.getRider().isRiding();
            final double distance = actors.getRider().getDistance();
            stage.update(move, false, step);
            particles.update(stage, step);
            ride.step(before, distance, particles.getDust().getLandingEmitter().getCount());
            if (ride.getEntries() > 0)
            {
                move = actors.getRider().isRiding() ? held : 0;
            }
        }
        return ride;
    }

    /**
     * Checks that the fox stands still on the floor out of the loop, still playing.
     */
    private void assertStanding()
    {
        final Actors actors = stage.getActors();
        final long fox = actors.getHero();
        final Transformable position = actors.getTransformables().get(fox);
        assertEquals(StageState.PLAYING, stage.getState());
        assertFalse(actors.getRider().isRiding());
        assertTrue(actors.getJumpables().get(fox).isGrounded());
        assertEquals(loop.y(), position.getY() - position.getHeight() / 2.0, ON_FLOOR);
        assertEquals(0.0, actors.getMovables().get(fox).getVelocityX(), ON_FLOOR);
    }

    /**
     * From a run-up at running speed, the fox goes round the loop once, upside down at the top, without slipping back
     * nor turning, its box never moving faster than its run, and leaves it forward at running speed on the floor,
     * grounded from the next step, without a landing puff.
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
        start(rate, null);
        final long fox = stage.getActors().getHero();
        place(fox, loop.x() - RUN_UP);

        final LoopRide ride = ride(1);

        assertEquals(1, ride.getEntries());
        assertEquals(0, ride.getFalls());
        assertEquals(1, ride.getForward());
        assertEquals(0, ride.getBackward());
        assertTrue(ride.isUpsideDown());
        assertFalse(ride.hasSlipped());
        assertFalse(ride.hasTurned());
        assertTrue(ride.getFastest() <= Tuning.RUN_SPEED + SPEED_TOLERANCE, () -> "Fastest " + ride.getFastest());
        assertEquals(Tuning.RUN_SPEED, ride.getExitSpeed(), SPEED_TOLERANCE);
        assertTrue(ride.isExitGrounded());
        assertEquals(0, ride.getPuffs());
        assertStanding();
        assertTrue(stage.getActors().getTransformables().get(fox).getX() > loop.x());
    }

    /**
     * From a short run-up, the fox falls off the wall of the loop, lands back on it, slides back and stops before it,
     * without a landing puff, then runs back for a run-up and goes round.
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
        start(rate, null);
        final long fox = stage.getActors().getHero();
        final Transformable position = stage.getActors().getTransformables().get(fox);
        place(fox, loop.x() - SHORT_RUN_UP);

        final LoopRide ride = ride(0);

        assertEquals(2, ride.getEntries());
        assertEquals(1, ride.getFalls());
        assertEquals(0, ride.getForward());
        assertEquals(1, ride.getBackward());
        assertFalse(ride.isUpsideDown());
        assertEquals(0, ride.getPuffs());
        assertStanding();
        assertTrue(position.getX() < loop.x(), () -> "Stopped at " + position.getX());

        for (int i = 0; position.getX() > loop.x() - RUN_UP && i * step < LONGEST; i++)
        {
            stage.update(-1, false, step);
        }
        final LoopRide again = ride(1);

        assertEquals(1, again.getForward());
        assertEquals(0, again.getFalls());
        assertStanding();
    }

    /**
     * A hedgehog and a beetle walk through the loop and back on its floor, never turning nor leaving the floor.
     *
     * @param rate The steps per second.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        30, 60, 120
    })
    void testWalkers(int rate)
    {
        for (final Kind kind : new Kind[]
        {
            Kind.HEDGEHOG, Kind.BEETLE
        })
        {
            final long walker = start(rate, kind);
            place(stage.getActors().getHero(), AWAY);
            place(walker, loop.x() - loop.radius() - WALK);
            final Monster monster = stage.getActors().getMonsters().get(walker);
            if (monster.getDirection() < 0)
            {
                monster.turn();
            }
            stage.getActors().getMovables().get(walker).setVelocity(kind.getSpeed(), 0.0);
            walk(walker, loop.x() + loop.radius() + WALK);
            monster.turn();
            walk(walker, loop.x() - loop.radius() - WALK);
        }
    }

    /**
     * Lets a monster walk one way to a point, checking it on the floor of the loop at every step.
     *
     * @param id The monster, walking toward the point.
     * @param to The point to reach, in meters.
     */
    private void walk(long id, double to)
    {
        final Actors actors = stage.getActors();
        final Monster monster = actors.getMonsters().get(id);
        final Transformable position = actors.getTransformables().get(id);
        final int direction = monster.getDirection();
        for (int i = 0; (position.getX() - to) * direction < 0.0 && i * step < LONGEST; i++)
        {
            stage.update(0, false, step);
            assertTrue(actors.getJumpables().get(id).isGrounded(), () -> "In the air at " + position.getX());
            assertEquals(loop.y(), position.getY() - position.getHeight() / 2.0, ON_FLOOR);
            assertEquals(direction, monster.getDirection(), () -> "Turned at " + position.getX());
        }
        assertTrue((position.getX() - to) * direction >= 0.0, () -> "Stopped at " + position.getX());
    }
}
