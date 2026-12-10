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
package com.b3dgs.lionengine.traits;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Track;

/**
 * Tests of {@link TrackSystem}: a rider runs a loop through when fast enough, upside down at its top, and leaves it
 * forward; slower, it falls off the wall, lands back on the loop and leaves it backward; it enters a track at its start
 * only, lands on its floors only, and leaves it when told or when the track is removed, at several step durations
 * (REQ-STD-022, ADR-0312).
 */
final class TrackSystemTest
{
    /** Tolerance of a position or a velocity set by the track. */
    private static final double EPSILON = 1e-9;
    /** Radius of the loop, in meters. */
    private static final double RADIUS = 1.75;
    /** Gravity of the jumps, in meters per second squared. */
    private static final double GRAVITY = -42.0;
    /** Gravity along the track, in meters per second squared. */
    private static final double TRACK_GRAVITY = -5.25;
    /** Grip speed, in meters per second. */
    private static final double GRIP = 3.0;
    /** Running speed, in meters per second. */
    private static final double RUN = 7.5;
    /** Width of the box, in meters. */
    private static final double WIDTH = 0.7;
    /** Height of the box, in meters. */
    private static final double HEIGHT = 0.9;
    /** Longest test, in seconds. */
    private static final double DURATION = 10.0;

    /** The world. */
    private final World world = new World();
    /** The positions. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The velocities. */
    private final TraitStorage<Movable> movables = world.register(Movable.TYPE);
    /** The gravities. */
    private final TraitStorage<Gravity> gravities = world.register(Gravity.TYPE);
    /** The boxes. */
    private final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
    /** The riders. */
    private final TraitStorage<TrackRider> riders = world.register(TrackRider.TYPE);
    /** The system tested. */
    private final TrackSystem system = new TrackSystem(world, transformables, movables, collidables, riders);
    /** A run-up, a loop and a run-out: from {@code (-3, 0)} to {@code (3, 0)}, the loop at {@code (0, 0)}. */
    private final Track loop = new Track(-3.0, 0.0, 0.0).line(3.0).arc(RADIUS, 360.0).line(3.0);

    /**
     * Creates the test: the capture, the gravity, the movement and the track systems.
     */
    TrackSystemTest()
    {
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(new GravitySystem(world, movables, gravities), GravitySystem.SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        world.addSystem(system, TrackSystem.SLOT);
    }

    /**
     * Creates a rider pulled by the gravity of the jumps, its point at a place.
     *
     * @param x The horizontal coordinate of its point.
     * @param y The vertical coordinate of its point.
     * @param velocityX The horizontal velocity.
     * @param velocityY The vertical velocity.
     * @return The rider.
     */
    private long create(double x, double y, double velocityX, double velocityY)
    {
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(x, y + HEIGHT / 2.0);
        transformable.setPreviousPosition(x, y + HEIGHT / 2.0);
        movables.add(id).setVelocity(velocityX, velocityY);
        final Gravity gravity = gravities.add(id);
        gravity.setAcceleration(GRAVITY);
        collidables.add(id).setSize(WIDTH, HEIGHT);
        final TrackRider rider = riders.add(id);
        rider.setGravity(TRACK_GRAVITY);
        rider.setGripSpeed(GRIP);
        world.flush();
        return id;
    }

    /**
     * Runs a rider on the loop until it leaves the track or the test lasts too long.
     *
     * @param id The rider.
     * @param step The step, in seconds.
     * @return What the rider did.
     */
    private TrackRide ride(long id, double step)
    {
        final TrackRide ride = new TrackRide(loop, HEIGHT);
        final TrackRider rider = riders.get(id);
        final Transformable transformable = transformables.get(id);
        for (int i = 0; i < DURATION / step && !ride.hasLeft(); i++)
        {
            final boolean before = rider.isRiding();
            world.update(step);
            ride.step(before, rider, transformable, step);
        }
        return ride;
    }

    /**
     * At running speed the rider enters the loop at the start of the track, goes round once, upside down at the top,
     * its box moving on without jump, and leaves the track at its end, forward, at the speed it entered with and on
     * the line of the ground.
     *
     * @param updatesPerSecond The updates per second: steps of 1/30, 1/60 and 1/120 s.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        30, 60, 120
    })
    void testRunThrough(int updatesPerSecond)
    {
        final double step = 1.0 / updatesPerSecond;
        system.addTrack(loop);
        final long id = create(-3.2, 0.0, RUN, 0.0);

        final TrackRide ride = ride(id, step);

        assertTrue(ride.hasLeft());
        assertTrue(ride.isUpsideDown());
        assertEquals(0, ride.getFalls());
        assertTrue(ride.getJump() <= EPSILON, () -> "Jump: " + ride.getJump());
        assertTrue(transformables.get(id).getX() > 3.0);
        assertEquals(RUN, movables.get(id).getVelocityX(), 0.05);
        assertEquals(0.0, movables.get(id).getVelocityY(), EPSILON);
        assertEquals(HEIGHT / 2.0, transformables.get(id).getY(), EPSILON);
        assertFalse(riders.get(id).isRiding());
        assertEquals(0.0, riders.get(id).getAngle());
    }

    /**
     * Slower, the rider climbs the wall of the loop, falls off past it under its grip speed, lands back on the loop
     * and slides back: it leaves the track at its start, backward, never upside down.
     *
     * @param updatesPerSecond The updates per second: steps of 1/30, 1/60 and 1/120 s.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        30, 60, 120
    })
    void testFallOff(int updatesPerSecond)
    {
        final double step = 1.0 / updatesPerSecond;
        system.addTrack(loop);
        final long id = create(-3.2, 0.0, 5.5, 0.0);

        final TrackRide ride = ride(id, step);

        assertTrue(ride.hasLeft());
        assertEquals(1, ride.getFalls());
        assertFalse(ride.isUpsideDown());
        assertTrue(ride.hasLanded());
        assertTrue(transformables.get(id).getX() < -3.0);
        assertTrue(movables.get(id).getVelocityX() < 0.0);
        assertEquals(0.0, movables.get(id).getVelocityY(), EPSILON);
    }

    /**
     * Without grip speed the same rider never falls off: it slides back down the wall and leaves the track backward.
     */
    @Test
    void testNoGrip()
    {
        system.addTrack(loop);
        final long id = create(-3.2, 0.0, 5.5, 0.0);
        riders.get(id).setGripSpeed(0.0);

        final TrackRide ride = ride(id, 1.0 / 60.0);

        assertTrue(ride.hasLeft());
        assertEquals(0, ride.getFalls());
        assertFalse(ride.isUpsideDown());
        assertTrue(ride.getHighest() > RADIUS, () -> "Highest: " + ride.getHighest());
        assertTrue(movables.get(id).getVelocityX() < 0.0);
    }

    /**
     * A rider enters a track only passing its start line forward, near its start point: not going back, not high
     * above it, not standing on it.
     */
    @Test
    void testEnter()
    {
        system.addTrack(loop);
        final long back = create(-2.9, 0.0, -RUN, 0.0);
        final long high = create(-3.1, 1.0, RUN, 0.0);
        final long still = create(-3.0, 0.0, 0.0, 0.0);
        final long runner = create(-3.05, 0.0, RUN, 0.0);

        world.update(1.0 / 60.0);

        assertFalse(riders.get(back).isRiding());
        assertFalse(riders.get(high).isRiding());
        assertFalse(riders.get(still).isRiding());
        assertSame(loop, riders.get(runner).getTrack());
        assertEquals(RUN / 60.0 - 0.05, riders.get(runner).getDistance(), EPSILON);
        assertEquals(RUN, riders.get(runner).getSpeed(), EPSILON);
        assertEquals(-3.0 + RUN / 60.0 - 0.05, transformables.get(runner).getX(), EPSILON);
        assertEquals(HEIGHT / 2.0, transformables.get(runner).getY(), EPSILON);
        assertEquals(0.0, movables.get(runner).getVelocityY());
    }

    /**
     * A rider entering a track takes the speed of its velocity along the start, whatever the direction of the place
     * reached in the step and the fall of the step.
     */
    @Test
    void testEnterSpeed()
    {
        final Track arc = new Track(0.0, 0.0, 0.0).arc(RADIUS, 360.0);
        system.addTrack(arc);
        final long id = create(-0.05, 0.0, RUN, -1.4);

        world.update(1.0 / 30.0);

        assertSame(arc, riders.get(id).getTrack());
        assertEquals(RUN, riders.get(id).getSpeed(), EPSILON);
        assertEquals(RUN / 30.0 - 0.05, riders.get(id).getDistance(), EPSILON);
        assertTrue(riders.get(id).getAngle() > 5.0);
    }

    /**
     * A rider falling onto a floor of a track lands on it with the speed of its velocity along the track, its box
     * standing on the place; a rider rising through it from below does not.
     */
    @Test
    void testLand()
    {
        final Track floor = new Track(0.0, 0.0, 0.0).line(4.0);
        system.addTrack(floor);
        final long falling = create(1.0, 0.05, 2.0, -3.0);
        final long rising = create(2.0, -0.05, 0.0, 6.0);

        world.update(1.0 / 60.0);

        assertSame(floor, riders.get(falling).getTrack());
        assertEquals(2.0, riders.get(falling).getSpeed(), EPSILON);
        assertEquals(0.0, movables.get(falling).getVelocityY());
        assertEquals(HEIGHT / 2.0, transformables.get(falling).getY(), EPSILON);
        assertFalse(riders.get(rising).isRiding());
    }

    /**
     * A rider does not land on the ceiling of a loop, rising inside it.
     */
    @Test
    void testNoLandingOnCeiling()
    {
        system.addTrack(loop);
        final long id = create(0.0, 2.0 * RADIUS - 0.05, 0.0, 6.0);

        world.update(1.0 / 60.0);

        assertFalse(riders.get(id).isRiding());
    }

    /**
     * The speed caught and gained along the track never goes beyond the maximum speed of the {@link Movable}.
     */
    @Test
    void testMaxSpeed()
    {
        final Track slope = new Track(0.0, 0.0, 315.0).line(4.0);
        system.addTrack(slope);
        final long id = create(1.0, 0.05, RUN, -1.0);
        movables.get(id).setMaxSpeed(2.0);
        transformables.get(id).setPosition(1.1, HEIGHT / 2.0 - 1.5);

        system.update(1.0 / 60.0);

        assertSame(slope, riders.get(id).getTrack());
        assertEquals(2.0, riders.get(id).getSpeed(), EPSILON);
        riders.get(id).setGravity(GRAVITY);
        world.update(1.0 / 60.0);
        assertEquals(2.0, riders.get(id).getSpeed(), EPSILON);
    }

    /**
     * A rider told to leave keeps the velocity of the track and is not caught again where it stands; removing a track
     * lets its riders go.
     */
    @Test
    void testLeaveAndRemove()
    {
        system.addTrack(loop);
        final long left = create(-3.05, 0.0, RUN, 0.0);
        final long removed = create(-3.05, 0.0, RUN, 0.0);
        world.update(1.0 / 60.0);
        riders.get(left).leave();

        world.update(1.0 / 60.0);

        assertFalse(riders.get(left).isRiding());
        assertEquals(RUN, movables.get(left).getVelocityX(), EPSILON);
        assertTrue(riders.get(removed).isRiding());

        system.removeTrack(loop);

        assertFalse(riders.get(removed).isRiding());
        assertNull(riders.get(removed).getTrack());
        assertEquals(0, system.getTrackCount());
    }

    /**
     * Adding a track twice or {@code null}, and removing a track not added, are refused.
     */
    @Test
    void testTracks()
    {
        final Track other = new Track(0.0, 0.0, 0.0).line(1.0);
        system.addTrack(loop);
        system.addTrack(other);
        for (int i = 0; i < 4; i++)
        {
            system.addTrack(new Track(i, 0.0, 0.0).line(1.0));
        }

        assertEquals(6, system.getTrackCount());
        assertThrows(IllegalArgumentException.class, () -> system.addTrack(loop));
        assertThrows(IllegalArgumentException.class, () -> system.addTrack(null));
        system.removeTrack(loop);
        assertEquals(5, system.getTrackCount());
        assertThrows(IllegalArgumentException.class, () -> system.removeTrack(loop));
        assertThrows(IllegalArgumentException.class, () -> system.removeTrack(null));
    }

    /**
     * The objects carrying an excluded trait type are not processed; the storages are checked.
     */
    @Test
    void testExcluded()
    {
        final TraitStorage<Object> proxies = world.register(new MarkerType());
        final TraitStorage<?>[] excluded =
        {
            proxies
        };
        final TrackSystem excluding = new TrackSystem(world, transformables, movables, collidables, riders, excluded);
        excluding.addTrack(loop);
        final long id = create(-3.05, 0.0, RUN, 0.0);
        proxies.add(id);
        world.flush();

        excluding.update(1.0 / 60.0);

        assertEquals(0, excluding.getQuery().getCount());
        assertFalse(riders.get(id).isRiding());
        assertThrows(IllegalArgumentException.class,
                     () -> new TrackSystem(world, transformables, movables, collidables, null));
        final World other = new World();
        assertThrows(IllegalArgumentException.class,
                     () -> new TrackSystem(other, transformables, movables, collidables, riders));
    }
}
