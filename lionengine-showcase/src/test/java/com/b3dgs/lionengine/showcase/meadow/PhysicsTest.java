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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.dynamics.BodyType;
import com.b3dgs.lionengine.dynamics.RigidBody;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.LevelShape;
import com.b3dgs.lionengine.physics.ConvexShape;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Tests of the rigid bodies of the level, created from their definition files: the column of light crates the fox
 * knocks over and pushes into a pit, and the post it wakes, which topples across the next pit, a bridge the fox
 * crosses on (REQ-DYN-005, REQ-DOC-001, ADR-0266, ADR-0307).
 */
final class PhysicsTest
{
    /** Step of the game, in seconds. */
    private static final double STEP = LevelFixture.STEP;
    /** The post and the crates: the first bodies of the level, the post, then the crates from the bottom. */
    private static final int BODIES = 4;
    /** Rank of the bench in the bodies of the level. */
    private static final int BENCH = BODIES;
    /** Top of the platform of the bench, in meters. */
    private static final double PLATFORM = 6.0;
    /** Mass of the bench: its three boards, of 10 kilograms per square meter. */
    private static final double BENCH_MASS = 9.25;
    /** Ground of both places, in meters. */
    private static final double GROUND = 2.0;
    /** Column of the crates, in meters. */
    private static final double CRATES = 131.5;
    /** Start of the fox before the crates, in meters. */
    private static final double CRATES_START = 128.0;
    /** Near edge of the pit after the crates, in meters. */
    private static final double CRATES_PIT = 136.0;
    /** Past the pit after the crates, in meters. */
    private static final double CRATES_PAST = 141.0;
    /** Start of the fox before the post, in meters. */
    private static final double POST_START = 160.0;
    /** Near edge of the pit of the post, in meters. */
    private static final double NEAR_EDGE = 165.0;
    /** Far edge of the pit of the post, in meters. */
    private static final double FAR_EDGE = 168.0;
    /** Past the pit of the post, in meters. */
    private static final double POST_PAST = 170.0;
    /** Mass of the post: 0.4 by 4.5 meters of 40 kilograms per square meter. */
    private static final double POST_MASS = 72.0;
    /** Angle of the post at the start, in degrees: leaning 6 degrees to the right. */
    private static final double POST_LEAN = 354.0;
    /** Angle of a body lying on its long side, in degrees. */
    private static final double LYING = 270.0;
    /** Tolerance on an angle, in degrees. */
    private static final double ANGLE_TOLERANCE = 5.0;
    /** Distance ahead of its center at which the fox looks for the pit to jump, in meters. */
    private static final double LOOK = 0.9;
    /** Steps of a short hop of the driver. */
    private static final int HOP = 6;
    /** Steps of a full jump of the driver. */
    private static final int PRESS = 30;
    /** Movement under which the fox is stopped, in meters per step. */
    private static final double STOPPED = 1.0e-3;
    /** Distance under which a stop is at the same place as the last hop, in meters. */
    private static final double SAME_PLACE = 0.3;
    /** Longest drive, in steps: ten seconds. */
    private static final int LONGEST = 600;
    /** Values traced per body and per step: its position and its angle. */
    private static final int PER_BODY = 3;
    /** Start of the fox jumping against the column of crates, in meters. */
    private static final double LIFT_START = 127.82;
    /** Step of the jump against the column of crates. */
    private static final int LIFT_JUMP = 14;
    /** Steps of the jump key held against the column of crates. */
    private static final int LIFT_HOLD = 3;
    /** Steps of the drive against the column of crates. */
    private static final int LIFT_STEPS = 90;
    /** First start of the probe of the column of crates, in meters. */
    private static final double PROBE_FIRST = 127.5;
    /** Distance between two starts of the probe of the column of crates, in meters. */
    private static final double PROBE_SPACING = 0.05;
    /** Starts of the probe of the column of crates. */
    private static final int PROBE_STARTS = 21;
    /** Steps of the jump of the probe of the column of crates, from the first step. */
    private static final int PROBE_JUMPS = 30;
    /** Steps the jump key is held in the probe of the column of crates: a short hop and a full jump. */
    private static final int[] PROBE_HOLDS =
    {
        LIFT_HOLD, PRESS
    };
    /** Steps of a run of the probe of the column of crates: two seconds, the fall into the pit included. */
    private static final int PROBE_STEPS = 120;
    /** Horizontal move over which the fox is thrown aside in one step, in meters. */
    private static final double THROWN = 0.3;
    /** Relative tolerance on a mass. */
    private static final double EPSILON = 1.0e-9;

    /** The level, loaded as the game loads it. */
    private final LevelFixture fixture = new LevelFixture();

    /**
     * Creates the test.
     */
    PhysicsTest()
    {
        super();
    }

    /**
     * Releases the level.
     */
    @AfterEach
    void release()
    {
        fixture.release();
    }

    /**
     * Starts a game, after the ready pause, with the monsters removed so that nothing disturbs the fox.
     *
     * @return The stage.
     */
    private Stage play()
    {
        final Stage stage = new Stage(fixture.getLevel());
        stage.start(Tuning.DEFAULT_LIVES, Tuning.DEFAULT_HEALTH);
        final Actors actors = stage.getActors();
        final Query monsters = actors.getMonsterQuery();
        for (int i = 0; i < monsters.getCount(); i++)
        {
            actors.getWorld().remove(monsters.getId(i));
        }
        actors.getWorld().flush();
        while (stage.getState() == StageState.READY)
        {
            stage.update(0, false, STEP);
        }
        return stage;
    }

    /**
     * Returns the bodies of the level, in the order of the map, before any is removed.
     *
     * @param stage The stage.
     * @return The objects: the post, then the crates from the bottom.
     */
    private static long[] bodies(Stage stage)
    {
        final Query query = stage.getActors().getPhysics().getQuery();
        final long[] ids = new long[query.getCount()];
        for (int i = 0; i < ids.length; i++)
        {
            ids[i] = query.getId(i);
        }
        return ids;
    }

    /**
     * Returns the position of an object.
     *
     * @param stage The stage.
     * @param id The object.
     * @return The position.
     */
    private static Transformable at(Stage stage, long id)
    {
        return stage.getActors().getTransformables().get(id);
    }

    /**
     * Returns a rigid body.
     *
     * @param stage The stage.
     * @param id The object.
     * @return The body.
     */
    private static RigidBody body(Stage stage, long id)
    {
        return stage.getActors().getPhysics().getBodies().get(id);
    }

    /**
     * The level places a post and three light crates, read from their definition files through the factory of the
     * rigid bodies: each is created asleep at its place, in the layer of the props, the post heavy and leaning over
     * the near edge of its pit, the crates of one kilogram in a column.
     */
    @Test
    void testBodies()
    {
        final Level level = fixture.getLevel();
        final List<ResourceKey> files = level.getObjects()
                                             .stream()
                                             .filter(object -> object.file() != null)
                                             .map(LevelObject::file)
                                             .toList();
        assertEquals(BODIES + 1, files.size());
        assertEquals("levels/post.json", files.get(0).path());
        assertEquals("levels/light-crate.json", files.get(1).path());
        final Stage stage = play();
        final long[] ids = bodies(stage);
        assertEquals("levels/bench.json", files.get(BENCH).path());
        assertEquals(BODIES + 1, ids.length);

        final RigidBody post = body(stage, ids[0]);
        assertEquals(BodyType.DYNAMIC, post.getType());
        assertEquals(POST_MASS, post.getMass(), EPSILON * POST_MASS);
        assertEquals(1.0, post.getFriction());
        assertEquals(POST_LEAN, post.getAngle());
        assertTrue(post.isSleeping());
        assertEquals(Actors.PROP_LAYER, post.getLayer());
        assertEquals(Actors.HERO_LAYER | Actors.MONSTER_LAYER | Actors.PROP_LAYER, post.getMask());
        assertTrue(at(stage, ids[0]).getX() < NEAR_EDGE);

        for (int i = 1; i < BODIES; i++)
        {
            final RigidBody crate = body(stage, ids[i]);
            assertEquals(1.0, crate.getMass(), EPSILON);
            assertTrue(crate.isSleeping());
            assertEquals(CRATES, at(stage, ids[i]).getX());
            assertEquals(GROUND + i - 0.5, at(stage, ids[i]).getY());
        }
    }

    /**
     * The bench is one body of three boards standing on its platform; the fox pushes it off the edge, it turns over as
     * one piece and comes to rest on the ground.
     */
    @Test
    void testBench()
    {
        final Stage stage = play();
        final long id = bodies(stage)[BENCH];
        final RigidBody bench = body(stage, id);
        assertTrue(bench.isCompound());
        assertEquals(3, bench.getCompoundShape().getPartCount());
        assertEquals(BENCH_MASS, bench.getMass(), 1.0e-6);
        stage.update(0, false, STEP);
        assertEquals(PLATFORM, bench.getCompoundShape().getMinY(), 1.0e-3);
        final Transformable fox = at(stage, stage.getActors().getHero());
        fox.setPosition(15.6, PLATFORM + Tuning.HERO_HEIGHT / 2.0);
        fox.setPreviousPosition(fox.getX(), fox.getY());
        double turned = 0.0;
        for (int step = 0; step < LONGEST; step++)
        {
            stage.update(fox.getX() < 18.5 ? 1 : 0, false, STEP);
            turned = Math.max(turned, Math.min(bench.getAngle(), 360.0 - bench.getAngle()));
        }
        assertTrue(at(stage, id).getX() > 20.0, () -> "Bench at " + at(stage, id).getX());
        final double turn = turned;
        assertTrue(turn > 20.0, () -> "Turned by " + turn);
        assertEquals(GROUND, bench.getCompoundShape().getMinY(), 0.05);
    }

    /**
     * A body named by the level without its definition file is refused when the level is read.
     */
    @Test
    void testMissingDefinition()
    {
        final LevelShape start = new LevelShape("start", LevelShape.Kind.POINT, List.of(1.0, 1.0));
        final LevelShape den = new LevelShape("den", LevelShape.Kind.RECTANGLE, List.of(5.0, 1.0, 2.0, 3.0));
        final LevelObject body = new LevelObject(new ResourceKey("levels/missing.json"), null, null, 3.0, 2.0, null);
        final TileMap map = fixture.getMap();
        final com.b3dgs.lionengine.level.Level level = LevelFixture.level(map, List.of(body), List.of(start, den));

        assertThrows(ResourceException.class, () -> LevelFixture.read(level));
    }

    /**
     * The fox runs into the column of crates: the bottom crate gives way, the column falls, and the fox pushes the
     * crates into the pit before the pillars, where they fall out of the level and are removed; the fox jumps the pit.
     */
    @Test
    void testCrates()
    {
        final Stage stage = play();
        final long[] ids = bodies(stage);
        final Drive drive = drive(stage, CRATES_START, CRATES_PAST, CRATES_PIT, ids[BODIES - 1]);

        assertTrue(drive.crossed(), () -> "Stopped at " + drive.x());
        assertTrue(drive.lowest() < GROUND + 1.0, () -> "The column did not fall: " + drive.lowest());
        for (int i = 1; i < BODIES; i++)
        {
            assertFalse(stage.getActors().getWorld().isAlive(ids[i]), "Crate not in the pit: " + i);
        }
        assertTrue(stage.getActors().getWorld().isAlive(ids[0]));
        assertEquals(2, stage.getActors().getPhysics().getQuery().getCount());
    }

    /**
     * The fox jumps against the side of the column of crates and lands on the corner of the bottom one as the column
     * starts to topple: the box of a turning crate grows, and the fox standing on it rises with its top instead of
     * sinking into it, so it is never thrown out of it to its top (regression: the fox was lifted by more than a meter
     * in one step).
     */
    @Test
    void testNoLiftThroughCrate()
    {
        final Stage stage = play();
        final Actors actors = stage.getActors();
        final Transformable fox = at(stage, actors.getHero());
        fox.setPosition(LIFT_START, GROUND + Tuning.HERO_HEIGHT / 2.0);
        fox.setPreviousPosition(fox.getX(), fox.getY());
        final double rise = Tuning.JUMP_SPEED * STEP + EPSILON;
        for (int step = 0; step < LIFT_STEPS; step++)
        {
            final double before = fox.getY();
            stage.update(1, step >= LIFT_JUMP && step < LIFT_JUMP + LIFT_HOLD, STEP);
            final int at = step;
            assertTrue(fox.getY() - before <= rise, () -> "Lifted from " + before + " to " + fox.getY() + " at " + at);
        }
    }

    /**
     * The probe of the column of crates: the fox runs right from 21 starts before the column and jumps at each of the
     * first 30 steps, a short hop or a full jump, for two seconds; in none of the 1260 runs is it lifted faster than
     * its jump or thrown aside by more than 0.3 m in one step. Regression (ADR-0307): the fox thrown out of the box of
     * a crate it was squeezed into, up to 1.9 m.
     */
    @Test
    void testNoLiftAgainstColumn()
    {
        final StringBuilder lifts = new StringBuilder();
        final int perStart = PROBE_JUMPS * PROBE_HOLDS.length;
        for (int run = 0; run < PROBE_STARTS * perStart; run++)
        {
            final int column = run / perStart;
            final int jump = run % perStart / PROBE_HOLDS.length;
            final int hold = PROBE_HOLDS[run % PROBE_HOLDS.length];
            final String lift = lift(play(), PROBE_FIRST + column * PROBE_SPACING, jump, hold);
            if (lift != null)
            {
                lifts.append(lift);
            }
        }
        assertEquals("", lifts.toString());
    }

    /**
     * The fox runs into the post, which wakes and topples across the pit: it lies on both edges. The fox is stopped by
     * its end, hops onto it, crosses the pit standing on it and runs on.
     */
    @Test
    void testPost()
    {
        final Stage stage = play();
        final long post = bodies(stage)[0];
        final Drive drive = drive(stage, POST_START, POST_PAST, Double.NaN, post);

        assertTrue(drive.crossed(), () -> "Stopped at " + drive.x());
        assertTrue(drive.overPit(), "Never stood over the pit");
        assertEquals(LYING, body(stage, post).getAngle(), ANGLE_TOLERANCE);
        final ConvexShape lying = body(stage, post).getConvexShape();
        assertTrue(lying.getMinX() < NEAR_EDGE, () -> "Near end at " + lying.getMinX());
        assertTrue(lying.getMaxX() > FAR_EDGE, () -> "Far end at " + lying.getMaxX());
        assertEquals(GROUND, lying.getMinY(), 0.05);
    }

    /**
     * Two games driven the same way play both places with the same bits: the fox and every body, at every step
     * (REQ-DET-001, on one machine).
     */
    @Test
    void testSameBits()
    {
        final Stage first = play();
        final long[] ids = bodies(first);
        final Drive crates = drive(first, CRATES_START, CRATES_PAST, CRATES_PIT, ids[BODIES - 1]);
        final Drive post = drive(first, POST_START, POST_PAST, Double.NaN, ids[0]);
        final Stage second = play();
        final long[] again = bodies(second);
        final Drive cratesAgain = drive(second, CRATES_START, CRATES_PAST, CRATES_PIT, again[BODIES - 1]);
        final Drive postAgain = drive(second, POST_START, POST_PAST, Double.NaN, again[0]);

        assertTrue(crates.crossed() && post.crossed());
        assertArrayEquals(crates.trace(), cratesAgain.trace());
        assertArrayEquals(post.trace(), postAgain.trace());
    }

    /**
     * A crate fallen into a pit falls with the gravity of the game and is removed once under the pit depth; the next
     * life creates the bodies again at their places, asleep.
     */
    @Test
    void testFallen()
    {
        final Stage stage = play();
        final long crate = bodies(stage)[1];
        at(stage, crate).setPosition(166.5, 1.0);
        at(stage, crate).setPreviousPosition(166.5, 1.0);
        body(stage, crate).setSleeping(false);
        final int steps = 10;
        for (int i = 0; i < steps; i++)
        {
            stage.update(0, false, STEP);
        }
        assertEquals(Tuning.GRAVITY * steps * STEP, body(stage, crate).getVelocityY(), 0.01);
        int count = 0;
        final Physics physics = stage.getActors().getPhysics();
        final int bodies = physics.getQuery().getCount();
        while (physics.getQuery().getCount() == bodies && count < LONGEST)
        {
            stage.update(0, false, STEP);
            count++;
        }
        assertEquals(bodies - 1, physics.getQuery().getCount());
        assertFalse(stage.getActors().getWorld().isAlive(crate));

        final Actors first = stage.getActors();
        at(stage, first.getHero()).setPosition(166.5, GROUND);
        while (stage.getActors() == first && count < LONGEST * 2)
        {
            stage.update(0, false, STEP);
            count++;
        }
        assertNotSame(first, stage.getActors());
        final long[] again = bodies(stage);
        assertEquals(BODIES + 1, again.length);
        assertTrue(body(stage, again[1]).isSleeping());
        assertEquals(GROUND + 0.5, at(stage, again[1]).getY());
    }

    /**
     * Runs the fox right from a place on the ground, with one jump, and tells the first step that lifts it faster than
     * its jump or throws it aside.
     *
     * @param stage The stage, playing.
     * @param start The horizontal center of the fox at the start, in meters.
     * @param jump The step of the jump.
     * @param hold The steps the jump key is held.
     * @return The step and the move, {@code null} for none.
     */
    private static String lift(Stage stage, double start, int jump, int hold)
    {
        final Actors actors = stage.getActors();
        final Transformable fox = at(stage, actors.getHero());
        fox.setPosition(start, GROUND + Tuning.HERO_HEIGHT / 2.0);
        fox.setPreviousPosition(fox.getX(), fox.getY());
        final double rise = Tuning.JUMP_SPEED * STEP + EPSILON;
        String lift = null;
        int step = 0;
        while (lift == null && step < PROBE_STEPS)
        {
            final double x = fox.getX();
            final double y = fox.getY();
            stage.update(1, step >= jump && step < jump + hold, STEP);
            if (fox.getY() - y > rise || Math.abs(fox.getX() - x) > THROWN)
            {
                lift = start + " " + jump + " " + hold + " at " + step + ": " + x + ", " + y + " to " + fox.getX()
                       + ", " + fox.getY() + "\n";
            }
            step++;
        }
        return lift;
    }

    /**
     * Drives the fox from a place on the ground: it holds right, hops when something stops it, jumps fully when it is
     * stopped again at the same place or at the edge of a given pit, until it is past a place, loses a life or the
     * drive is too long.
     *
     * @param stage The stage, playing.
     * @param start The horizontal center of the fox at the start, in meters.
     * @param past The place to get past, in meters.
     * @param pit The near edge of the pit to jump, {@code NaN} for none.
     * @param watched The body whose lowest height is kept.
     * @return What happened.
     */
    private static Drive drive(Stage stage, double start, double past, double pit, long watched)
    {
        final Actors actors = stage.getActors();
        final Transformable fox = at(stage, actors.getHero());
        fox.setPosition(start, GROUND + Tuning.HERO_HEIGHT / 2.0);
        fox.setPreviousPosition(fox.getX(), fox.getY());
        final Query bodies = actors.getPhysics().getQuery();
        final long[] trace = new long[LONGEST * (2 + PER_BODY * BODIES)];
        int written = 0;
        int hold = 0;
        boolean overPit = false;
        double lowest = Double.MAX_VALUE;
        double before = Double.NaN;
        double hop = Double.NaN;
        int step = 0;
        while (step < LONGEST && stage.getState() == StageState.PLAYING && fox.getX() < past)
        {
            final boolean grounded = actors.getJumpables().get(actors.getHero()).isGrounded();
            overPit |= grounded && fox.getX() > NEAR_EDGE && fox.getX() < FAR_EDGE;
            final boolean edge = fox.getX() + LOOK >= pit && fox.getX() < pit;
            if (hold == 0 && grounded && (edge || Math.abs(fox.getX() - before) < STOPPED))
            {
                hold = edge || Math.abs(fox.getX() - hop) < SAME_PLACE ? PRESS : HOP;
                hop = fox.getX();
            }
            final boolean jump = hold > 0;
            hold = Math.max(0, hold - 1);
            before = fox.getX();
            stage.update(1, jump, STEP);
            if (actors.getWorld().isAlive(watched))
            {
                lowest = Math.min(lowest, at(stage, watched).getY());
            }
            trace[written++] = Double.doubleToLongBits(fox.getX());
            trace[written++] = Double.doubleToLongBits(fox.getY());
            for (int i = 0; i < bodies.getCount(); i++)
            {
                final long id = bodies.getId(i);
                trace[written++] = Double.doubleToLongBits(at(stage, id).getX());
                trace[written++] = Double.doubleToLongBits(at(stage, id).getY());
                trace[written++] = Double.doubleToLongBits(body(stage, id).getAngle());
            }
            step++;
        }
        final boolean crossed = stage.getState() == StageState.PLAYING && fox.getX() >= past;
        return new Drive(crossed, overPit, lowest, fox.getX(), Arrays.copyOf(trace, written));
    }

    /**
     * What a drive did.
     *
     * @param crossed {@code true} if the fox got past the place alive.
     * @param overPit {@code true} if it stood on something over the pit of the post.
     * @param lowest The lowest height of the center of the watched body while alive, in meters.
     * @param x Its last horizontal position, in meters.
     * @param trace The bits of the fox and of the bodies at each step.
     */
    private record Drive(boolean crossed, boolean overPit, double lowest, double x, long[] trace)
    {
        // Result of a drive.
    }
}
