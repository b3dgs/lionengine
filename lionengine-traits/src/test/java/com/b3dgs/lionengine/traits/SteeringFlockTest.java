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
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitReader;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;

/**
 * Test {@link Steering} with the neighbours of a flock: separation, alignment and cohesion against hand-computed
 * values, the neighbours within the radius only and never the steered object itself, the neighbour at the same
 * position, and the refusals (REQ-STD-020, ADR-0230, ADR-0262).
 */
final class SteeringFlockTest
{
    /** Tolerance of the checks of a {@code double}. */
    private static final double EPSILON = 1.0E-12;
    /** The step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** The maximum speed of every object, in meters per second. */
    private static final double SPEED = 2.0;
    /** The radius of the neighbours, in meters. */
    private static final double RADIUS = 4.0;

    /** No flock, the {@code null} reader of the refusals. */
    private static final TraitReader<Transformable> NO_FLOCK = null;

    /** The world. */
    private final World world = new World();
    /** The transformables. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The movables. */
    private final TraitStorage<Movable> movables = world.register(Movable.TYPE);
    /** The steerers. */
    private final TraitStorage<Steerer> steerers = world.register(Steerer.TYPE);
    /** The flock. */
    private final Query flock = world.createQuery(transformables, movables);
    /** The positions of the flock. */
    private final TraitReader<Transformable> positions = transformables.createReader(flock);
    /** The velocities of the flock. */
    private final TraitReader<Movable> velocities = movables.createReader(flock);
    /** The steering under test. */
    private final Steering steering = new Steering();

    /**
     * Separation: the unit vectors away from the neighbours scaled by {@code 1 - d / radius}, a neighbour on the
     * radius and one beyond it left out, then {@code Δv = s * w} with {@code |w| < 1}, weighted.
     */
    @Test
    void testSeparate()
    {
        final long object = add(0.0, 0.0, 0.5, 0.25);
        add(1.0, 0.0, 0.0, 0.0);
        add(0.0, 2.0, 0.0, 0.0);
        add(RADIUS, 0.0, 0.0, 0.0);
        add(10.0, 10.0, 0.0, 0.0);
        world.flush();

        start(object);
        steering.separate(positions, RADIUS, 1.0);
        steering.apply();

        assertVelocity(object, 0.5 + SPEED * -0.75, 0.25 + SPEED * -0.5);

        movables.get(object).setVelocity(0.0, 0.0);
        start(object);
        steering.separate(positions, RADIUS, 0.5);
        steering.apply();

        assertVelocity(object, 0.5 * SPEED * -0.75, 0.5 * SPEED * -0.5);
    }

    /**
     * Separation: a sum longer than {@code 1} is limited to the unit length.
     */
    @Test
    void testSeparateLimited()
    {
        final long object = add(0.0, 0.0, 0.0, 0.0);
        add(0.5, 0.0, 0.0, 0.0);
        add(0.0, 0.5, 0.0, 0.0);
        world.flush();

        start(object);
        steering.separate(positions, RADIUS, 1.0);
        steering.apply();

        final double side = -SPEED / Math.sqrt(2.0);
        assertVelocity(object, side, side);
    }

    /**
     * Separation: a neighbour at the same position counts but gives no direction.
     */
    @Test
    void testSeparateSamePosition()
    {
        final long object = add(0.0, 0.0, 0.5, 0.25);
        add(0.0, 0.0, 0.0, 0.0);
        world.flush();

        start(object);
        steering.separate(positions, RADIUS, 1.0);
        steering.apply();

        assertVelocity(object, 0.5, 0.25);
    }

    /**
     * Alignment: {@code Δv = mean(v_j) - v} over the neighbours, the velocity of the object itself and of the objects
     * beyond the radius left out.
     */
    @Test
    void testAlign()
    {
        final long object = add(0.0, 0.0, 1.0, 0.0);
        add(1.0, 0.0, 0.0, 2.0);
        add(0.0, 2.0, 2.0, 0.0);
        add(RADIUS, 0.0, 100.0, 100.0);
        world.flush();

        start(object);
        steering.align(positions, velocities, RADIUS, 1.0);
        steering.apply();

        assertVelocity(object, 1.0, 1.0);

        movables.get(object).setVelocity(1.0, 0.0);
        start(object);
        steering.align(positions, velocities, RADIUS, 0.5);
        steering.apply();

        assertVelocity(object, 1.0, 0.5);
    }

    /**
     * Alignment: a neighbour at the same position counts.
     */
    @Test
    void testAlignSamePosition()
    {
        final long object = add(0.0, 0.0, 1.0, 0.0);
        add(0.0, 0.0, 0.0, 2.0);
        world.flush();

        start(object);
        steering.align(positions, velocities, RADIUS, 1.0);
        steering.apply();

        assertVelocity(object, 0.0, 2.0);
    }

    /**
     * Cohesion: seeks the mean position of the neighbours, the object itself and the objects beyond the radius left
     * out.
     */
    @Test
    void testCohere()
    {
        final long object = add(0.0, 0.0, 0.5, 0.0);
        add(1.0, 0.0, 0.0, 0.0);
        add(0.0, 2.0, 0.0, 0.0);
        add(-RADIUS, 0.0, 0.0, 0.0);
        world.flush();

        start(object);
        steering.cohere(positions, RADIUS, 1.0);
        steering.apply();

        final double factor = SPEED / Math.sqrt(0.5 * 0.5 + 1.0);
        assertVelocity(object, 0.5 * factor, factor);
    }

    /**
     * Cohesion: a neighbour at the same position counts: the mean position is that of the object, so the seek stops
     * it.
     */
    @Test
    void testCohereSamePosition()
    {
        final long object = add(0.0, 0.0, 0.5, 0.25);
        add(0.0, 0.0, 0.0, 0.0);
        world.flush();

        start(object);
        steering.cohere(positions, RADIUS, 1.0);
        steering.apply();

        assertVelocity(object, 0.0, 0.0);
    }

    /**
     * Without a neighbour (alone in the flock, the others beyond the radius, or a radius of {@code 0}) no behavior
     * changes the velocity.
     */
    @Test
    void testNoNeighbour()
    {
        final long object = add(0.0, 0.0, 0.5, 0.25);
        world.flush();
        flockAll(object, RADIUS);
        assertVelocity(object, 0.5, 0.25);

        add(RADIUS, 0.0, 1.0, 1.0);
        add(0.0, -5.0, 1.0, 1.0);
        world.flush();
        flockAll(object, RADIUS);
        assertVelocity(object, 0.5, 0.25);

        add(0.0, 0.0, 1.0, 1.0);
        world.flush();
        flockAll(object, 0.0);
        assertVelocity(object, 0.5, 0.25);
    }

    /**
     * An object outside the flock excludes nothing: a member at its position is a neighbour.
     */
    @Test
    void testObjectOutsideFlock()
    {
        add(1.0, 0.0, 0.0, 0.0);
        add(0.0, 0.0, 0.0, 2.0);
        world.flush();
        final Transformable transformable = new Transformable();
        final Movable movable = new Movable();
        movable.setMaxSpeed(SPEED);

        steering.start(transformable, movable, new Steerer(), STEP);
        steering.separate(positions, RADIUS, 1.0);
        steering.align(positions, velocities, RADIUS, 1.0);
        steering.apply();

        assertEquals(SPEED * -0.75, movable.getVelocityX(), EPSILON);
        assertEquals(1.0, movable.getVelocityY(), EPSILON);
    }

    /**
     * The arguments are checked before the state, and nothing changes on a refusal.
     */
    @Test
    void testRefusals()
    {
        final long object = add(0.0, 0.0, 0.5, 0.25);
        add(1.0, 0.0, 0.0, 0.0);
        final Query other = world.createQuery(movables);
        final TraitReader<Movable> otherVelocities = movables.createReader(other);
        world.flush();

        assertThrows(IllegalArgumentException.class, () -> steering.separate(NO_FLOCK, RADIUS, 1.0));
        assertThrows(IllegalStateException.class, () -> steering.separate(positions, RADIUS, 1.0));
        assertThrows(IllegalStateException.class, () -> steering.align(positions, velocities, RADIUS, 1.0));
        assertThrows(IllegalStateException.class, () -> steering.cohere(positions, RADIUS, 1.0));

        start(object);
        assertThrows(IllegalArgumentException.class, () -> steering.separate(NO_FLOCK, RADIUS, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.separate(positions, -1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.separate(positions, Double.NaN, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.separate(positions, RADIUS, -1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.align(NO_FLOCK, velocities, RADIUS, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.align(positions, null, RADIUS, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.align(positions, otherVelocities, RADIUS, 1.0));
        assertThrows(IllegalArgumentException.class,
                     () -> steering.align(positions, velocities, Double.POSITIVE_INFINITY, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.align(positions, velocities, RADIUS, -1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.cohere(NO_FLOCK, RADIUS, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.cohere(positions, -1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.cohere(positions, RADIUS, Double.NaN));
        steering.apply();
        assertVelocity(object, 0.5, 0.25);

        movables.get(object).setMaxSpeed(Double.POSITIVE_INFINITY);
        start(object);
        assertThrows(IllegalStateException.class, () -> steering.separate(positions, RADIUS, 1.0));
        assertThrows(IllegalStateException.class, () -> steering.align(positions, velocities, RADIUS, 1.0));
        assertThrows(IllegalStateException.class, () -> steering.cohere(positions, RADIUS, 1.0));
    }

    /**
     * Adds an object to the flock, pending until the next flush.
     *
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @param velocityX The horizontal velocity, in meters per second.
     * @param velocityY The vertical velocity, in meters per second.
     * @return The id of the object.
     */
    private long add(double x, double y, double velocityX, double velocityY)
    {
        final long id = world.create();
        transformables.add(id).setPosition(x, y);
        final Movable movable = movables.add(id);
        movable.setMaxSpeed(SPEED);
        movable.setVelocity(velocityX, velocityY);
        steerers.add(id);
        return id;
    }

    /**
     * Starts the steering of an object.
     *
     * @param id The id of the object, flushed.
     */
    private void start(long id)
    {
        steering.start(transformables.get(id), movables.get(id), steerers.get(id), STEP);
    }

    /**
     * Steers an object with the three behaviors of the flock, then applies them.
     *
     * @param id The id of the object, flushed.
     * @param radius The radius of the neighbours, in meters.
     */
    private void flockAll(long id, double radius)
    {
        start(id);
        steering.separate(positions, radius, 1.0);
        steering.align(positions, velocities, radius, 1.0);
        steering.cohere(positions, radius, 1.0);
        steering.apply();
    }

    /**
     * Checks the velocity of an object.
     *
     * @param id The id of the object, flushed.
     * @param velocityX The expected horizontal velocity, in meters per second.
     * @param velocityY The expected vertical velocity, in meters per second.
     */
    private void assertVelocity(long id, double velocityX, double velocityY)
    {
        final Movable movable = movables.get(id);
        assertEquals(velocityX, movable.getVelocityX(), EPSILON);
        assertEquals(velocityY, movable.getVelocityY(), EPSILON);
    }
}
