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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.SplittableRandom;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitReader;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;

/**
 * Test {@link NeighbourGrid} and the forms of separation, alignment and cohesion of {@link Steering} that read it:
 * every velocity equal, bit for bit, to that of the same behavior over the whole query, on seeded flocks with objects
 * outside the rectangle, on the edges of the cells and at the radius; the cells read, the clamping to the border cells,
 * the capacity and the refusals (REQ-STD-021, ADR-0272, ADR-0279).
 */
final class NeighbourGridTest
{
    /** The step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** The maximum speed of every object, in meters per second. */
    private static final double SPEED = 2.0;
    /** The width of the rectangle of the grids, in meters. */
    private static final double WIDTH = 20.0;
    /** The height of the rectangle of the grids, in meters. */
    private static final double HEIGHT = 10.0;
    /** The margin around the rectangle where the random objects are placed too, in meters. */
    private static final double OUTSIDE = 6.0;
    /** The lattice of the objects snapped to it, in meters: the edges of the cells and the radii fall on it. */
    private static final double LATTICE = 0.25;
    /** The seeded flocks. */
    private static final int SEEDS = 40;
    /** The objects of a seeded flock. */
    private static final int OBJECTS = 250;
    /** The cell sizes of the seeded flocks, in meters. */
    private static final double[] CELL_SIZES =
    {
        0.5, 1.0, 2.5, 3.7, 25.0
    };
    /** The radii of the seeded flocks, in meters. */
    private static final double[] RADII =
    {
        0.0, 0.25, 0.8, 1.0, 2.5, 4.0, 100.0
    };
    /** A small distance across the edge of a cell, in meters. */
    private static final double NUDGE = 1.0E-6;
    /** No grid, for the refusals. */
    private static final NeighbourGrid NO_GRID = null;

    /** The world. */
    private final World world = new World();
    /** The transformables. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The movables. */
    private final TraitStorage<Movable> movables = world.register(Movable.TYPE);
    /** The steerers. */
    private final TraitStorage<Steerer> steerers = world.register(Steerer.TYPE);
    /** The flock. */
    private final Query flock = world.createQuery(transformables, movables, steerers);
    /** The positions of the flock. */
    private final TraitReader<Transformable> positions = transformables.createReader(flock);
    /** The velocities of the flock. */
    private final TraitReader<Movable> velocities = movables.createReader(flock);
    /** The steerers of the flock. */
    private final TraitReader<Steerer> steerings = steerers.createReader(flock);
    /** The steering under test. */
    private final Steering steering = new Steering();

    /**
     * Seeded flocks, objects inside and around the rectangle, a third of them on a lattice of the edges of the cells,
     * some at the same position: every velocity given by each behavior through the grid is that of the reference walk
     * of the whole query, bit for bit, for several cell sizes and radii, a radius of 0 and one larger than the grid
     * included.
     */
    @Test
    void testSameAsWholeQuery()
    {
        for (int seed = 0; seed < SEEDS; seed++)
        {
            final NeighbourGridTest scene = new NeighbourGridTest();
            scene.populate(new SplittableRandom(seed));
            for (final double cellSize : CELL_SIZES)
            {
                final NeighbourGrid grid = new NeighbourGrid(0.0, 0.0, WIDTH, HEIGHT, cellSize, OBJECTS);
                grid.build(scene.positions);
                for (final double radius : RADII)
                {
                    scene.assertSameAsWholeQuery(grid, radius);
                }
            }
        }
    }

    /**
     * A grid with its corner away from the origin, every object outside its rectangle, in the border cells: the same
     * velocities as over the whole query.
     */
    @Test
    void testAllOutside()
    {
        add(-50.0, -50.0);
        add(-50.0, 0.5);
        add(-49.5, 0.5);
        add(100.0, 3.2);
        add(100.0, 2.4);
        add(3.0, 100.0);
        add(3.5, 100.0);
        add(Double.MAX_VALUE, 1.0);
        world.flush();
        final NeighbourGrid grid = new NeighbourGrid(1.0, 2.0, 4.0, 3.0, 1.0, 8);
        grid.build(positions);

        for (final double radius : RADII)
        {
            assertSameAsWholeQuery(grid, radius);
        }
    }

    /**
     * Neighbours just inside the radius across the edges of the cells, to the right and below, are read and change
     * the velocity, as over the whole query.
     */
    @Test
    void testNeighboursAcrossEdges()
    {
        final long object = add(0.5, 0.5);
        add(1.0 + NUDGE, 0.5);
        add(0.5, -NUDGE);
        world.flush();
        final NeighbourGrid grid = new NeighbourGrid(-2.0, -2.0, 4.0, 4.0, 1.0, 3);
        grid.build(positions);
        final double radius = 0.5 + 2.0 * NUDGE;

        grid.select(0.5, 0.5, radius);
        assertSelection(grid, 0, 1, 2);
        assertSameAsWholeQuery(grid, radius);

        start(object);
        steering.separate(grid, radius, 1.0);
        steering.apply();
        assertTrue(movables.get(object).getVelocityX() < 0.0);
        assertTrue(movables.get(object).getVelocityY() > 0.0);
    }

    /**
     * The objects of the cells that overlap the box of the radius only are read, in ascending order of their position
     * in the query whatever their cells, an object on the edge between two cells being in the one to its right or
     * above it.
     */
    @Test
    void testSelection()
    {
        add(3.5, 3.5);
        add(1.0, 0.5);
        add(0.5, 0.5);
        add(2.9, 2.9);
        add(0.2, 3.9);
        add(2.0, 2.0);
        world.flush();
        final NeighbourGrid grid = new NeighbourGrid(0.0, 0.0, 4.0, 4.0, 1.0, 6);
        grid.build(positions);

        grid.select(1.6, 0.5, 0.3);
        assertSelection(grid, 1);

        grid.select(0.5, 0.5, 0.3);
        assertSelection(grid, 2);

        grid.select(1.5, 1.5, 0.6);
        assertSelection(grid, 1, 2, 3, 5);

        grid.select(-10.0, 10.0, 0.1);
        assertSelection(grid, 4);

        grid.select(2.0, 2.0, 100.0);
        assertSelection(grid, 0, 1, 2, 3, 4, 5);
    }

    /**
     * Objects outside the rectangle are in the border cell nearest to them.
     */
    @Test
    void testOutsideInBorderCells()
    {
        add(-100.0, 1.5);
        add(1.5, 1e300);
        add(-1e300, -1e300);
        add(-1e300, -1.0);
        add(1e300, 0.0);
        world.flush();
        final NeighbourGrid grid = new NeighbourGrid(0.0, 0.0, 3.0, 3.0, 1.0, 5);
        grid.build(positions);

        grid.select(0.5, 1.5, 0.1);
        assertSelection(grid, 0);

        grid.select(1.5, 2.5, 0.1);
        assertSelection(grid, 1);

        grid.select(0.5, 0.5, 0.1);
        assertSelection(grid, 2, 3);

        grid.select(2.5, 0.5, 0.1);
        assertSelection(grid, 4);
    }

    /**
     * A selection not read to the end is cleared by the next one and by a build; a build of fewer objects forgets
     * the others.
     */
    @Test
    void testClearedSelection()
    {
        final long first = add(0.5, 0.5);
        add(0.6, 0.5);
        add(2.5, 2.5);
        world.flush();
        final NeighbourGrid grid = new NeighbourGrid(0.0, 0.0, 3.0, 3.0, 1.0, 3);
        grid.build(positions);

        grid.select(0.5, 0.5, 0.1);
        assertEquals(0, grid.next());
        grid.select(2.5, 2.5, 0.1);
        assertSelection(grid, 2);

        grid.select(0.5, 0.5, 0.1);
        assertEquals(0, grid.next());
        grid.build(positions);
        grid.select(2.5, 2.5, 0.1);
        assertSelection(grid, 2);

        world.remove(first);
        world.flush();
        grid.build(positions);

        assertEquals(2, grid.getCount());
        grid.select(1.5, 1.5, 100.0);
        assertSelection(grid, 0, 1);
    }

    /**
     * A build beyond the capacity is refused and the grid keeps its previous content.
     */
    @Test
    void testCapacity()
    {
        add(0.5, 0.5);
        add(1.5, 0.5);
        world.flush();
        final NeighbourGrid grid = new NeighbourGrid(0.0, 0.0, 3.0, 3.0, 1.0, 2);
        assertEquals(2, grid.getCapacity());
        assertEquals(0, grid.getCount());
        grid.build(positions);
        add(2.5, 0.5);
        world.flush();

        assertThrows(IllegalStateException.class, () -> grid.build(positions));
        assertEquals(2, grid.getCount());
        grid.select(1.5, 1.5, 100.0);
        assertSelection(grid, 0, 1);
        assertEquals(1.5, grid.getX(1));
        assertEquals(0.5, grid.getY(1));
        assertEquals(positions.get(1), grid.get(1));
    }

    /**
     * The arguments of the grid are checked.
     */
    @Test
    void testRefusals()
    {
        assertThrows(IllegalArgumentException.class, () -> new NeighbourGrid(Double.NaN, 0.0, 1.0, 1.0, 1.0, 1));
        assertThrows(IllegalArgumentException.class,
                     () -> new NeighbourGrid(0.0, Double.NEGATIVE_INFINITY, 1.0, 1.0, 1.0, 1));
        assertThrows(IllegalArgumentException.class, () -> new NeighbourGrid(0.0, 0.0, 0.0, 1.0, 1.0, 1));
        assertThrows(IllegalArgumentException.class, () -> new NeighbourGrid(0.0, 0.0, 1.0, -1.0, 1.0, 1));
        assertThrows(IllegalArgumentException.class,
                     () -> new NeighbourGrid(0.0, 0.0, 1.0, 1.0, Double.POSITIVE_INFINITY, 1));
        assertThrows(IllegalArgumentException.class, () -> new NeighbourGrid(0.0, 0.0, 1.0, 1.0, Double.NaN, 1));
        assertThrows(IllegalArgumentException.class, () -> new NeighbourGrid(0.0, 0.0, 1.0, 1.0, 1.0, 0));
        assertThrows(IllegalArgumentException.class, () -> new NeighbourGrid(0.0, 0.0, 1e6, 1e6, 1e-3, 1));

        final NeighbourGrid grid = new NeighbourGrid(0.0, 0.0, 1.0, 1.0, 1.0, 1);
        assertThrows(IllegalArgumentException.class, () -> grid.build(null));
        assertEquals(1, new NeighbourGrid(0.0, 0.0, 0.5, 0.5, 1.0, 1).getCapacity());
    }

    /**
     * The behaviors of the neighbours check their arguments before the state, refuse a grid never built
     * and velocities of another query, and change nothing then.
     */
    @Test
    void testSteeringRefusals()
    {
        final long object = add(0.0, 0.0);
        add(1.0, 0.0);
        final Query other = world.createQuery(movables);
        final TraitReader<Movable> otherVelocities = movables.createReader(other);
        world.flush();
        movables.get(object).setVelocity(0.5, 0.25);
        final NeighbourGrid grid = new NeighbourGrid(0.0, 0.0, 4.0, 4.0, 1.0, 2);

        assertThrows(IllegalStateException.class, () -> steering.separate(grid, 1.0, 1.0));
        start(object);
        assertThrows(IllegalArgumentException.class, () -> steering.separate(NO_GRID, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.separate(grid, -1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.separate(grid, 1.0, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> steering.align(NO_GRID, velocities, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.align(grid, null, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.align(grid, velocities, Double.NaN, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.align(grid, velocities, 1.0, -1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.cohere(NO_GRID, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.cohere(grid, Double.POSITIVE_INFINITY, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.cohere(grid, 1.0, -1.0));
        assertThrows(IllegalStateException.class, () -> steering.separate(grid, 1.0, 1.0));
        assertThrows(IllegalStateException.class, () -> steering.align(grid, velocities, 1.0, 1.0));
        assertThrows(IllegalStateException.class, () -> steering.cohere(grid, 1.0, 1.0));

        grid.build(positions);
        assertThrows(IllegalArgumentException.class, () -> steering.align(grid, otherVelocities, 1.0, 1.0));
        steering.apply();
        assertEquals(0.5, movables.get(object).getVelocityX());
        assertEquals(0.25, movables.get(object).getVelocityY());

        movables.get(object).setMaxSpeed(Double.POSITIVE_INFINITY);
        start(object);
        assertThrows(IllegalStateException.class, () -> steering.separate(grid, 1.0, 1.0));
        assertThrows(IllegalStateException.class, () -> steering.align(grid, velocities, 1.0, 1.0));
        assertThrows(IllegalStateException.class, () -> steering.cohere(grid, 1.0, 1.0));
    }

    /**
     * Adds random objects to the flock, inside the rectangle and around it, a third of them on the lattice, every
     * tenth at the position of the one before, then flushes.
     *
     * @param random The random source.
     */
    private void populate(SplittableRandom random)
    {
        double x = 0.0;
        double y = 0.0;
        for (int i = 0; i < OBJECTS; i++)
        {
            if (i % 10 != 9)
            {
                x = random.nextDouble(-OUTSIDE, WIDTH + OUTSIDE);
                y = random.nextDouble(-OUTSIDE, HEIGHT + OUTSIDE);
                if (random.nextInt(3) == 0)
                {
                    x = Math.rint(x / LATTICE) * LATTICE;
                    y = Math.rint(y / LATTICE) * LATTICE;
                }
            }
            add(x, y, random.nextDouble(-SPEED, SPEED), random.nextDouble(-SPEED, SPEED));
        }
        world.flush();
    }

    /**
     * Checks, for every object of the flock, that each behavior through the grid gives the velocity of the reference
     * walk of the whole query, bit for bit; the velocities are set back after each.
     *
     * @param grid The grid, built from the flock.
     * @param radius The radius of the neighbours, in meters.
     */
    private void assertSameAsWholeQuery(NeighbourGrid grid, double radius)
    {
        final int count = flock.getCount();
        for (int i = 0; i < count; i++)
        {
            final Movable movable = velocities.get(i);
            final double x = movable.getVelocityX();
            final double y = movable.getVelocityY();
            for (int behavior = 0; behavior < 3; behavior++)
            {
                final double[] change = reference(behavior, i, radius);
                steering.start(positions.get(i), movable, steerings.get(i), STEP);
                steer(behavior, grid, radius);
                steering.apply();

                final int object = i;
                assertEquals(x + change[0], movable.getVelocityX(), () -> "Object " + object + ", radius " + radius);
                assertEquals(y + change[1], movable.getVelocityY(), () -> "Object " + object + ", radius " + radius);
                movable.setVelocity(x, y);
            }
        }
    }

    /**
     * Computes the change of velocity of an object by one behavior of its neighbours of weight 1, walking the whole
     * query: the reference of the grid.
     *
     * @param behavior The behavior: 0 the separation, 1 the alignment, 2 the cohesion.
     * @param object The position of the object in the query.
     * @param radius The radius of the neighbours, in meters.
     * @return The horizontal and vertical change, in meters per second, limited by the steerer of the object.
     */
    private double[] reference(int behavior, int object, double radius)
    {
        final Transformable self = positions.get(object);
        double totalX = 0.0;
        double totalY = 0.0;
        int neighbours = 0;
        for (int i = 0; i < flock.getCount(); i++)
        {
            final Transformable other = positions.get(i);
            final double dx = self.getX() - other.getX();
            final double dy = self.getY() - other.getY();
            final double squared = dx * dx + dy * dy;
            if (i != object && squared < radius * radius)
            {
                if (behavior == 1)
                {
                    totalX += velocities.get(i).getVelocityX();
                    totalY += velocities.get(i).getVelocityY();
                }
                else if (behavior == 2)
                {
                    totalX += other.getX();
                    totalY += other.getY();
                }
                else if (squared > 0.0)
                {
                    final double distance = Math.sqrt(squared);
                    final double scale = (1.0 - distance / radius) / distance;
                    totalX += dx * scale;
                    totalY += dy * scale;
                }
                neighbours++;
            }
        }
        double[] change = new double[2];
        if (behavior == 0)
        {
            final double length = Math.sqrt(totalX * totalX + totalY * totalY);
            final double factor = velocities.get(object).getMaxSpeed() / Math.max(length, 1.0);
            change = new double[]
            {
                totalX * factor, totalY * factor
            };
        }
        else if (neighbours > 0)
        {
            change = toMean(behavior, object, totalX / neighbours, totalY / neighbours);
        }
        return limit(change, steerings.get(object).getMaxAcceleration() * STEP);
    }

    /**
     * Computes the change of velocity of an object toward the mean of its neighbours: their mean velocity, or the seek
     * of their mean position.
     *
     * @param behavior The behavior: 1 the alignment, 2 the cohesion.
     * @param object The position of the object in the query.
     * @param meanX The horizontal mean, in meters per second or in meters.
     * @param meanY The vertical mean, in meters per second or in meters.
     * @return The horizontal and vertical change, in meters per second.
     */
    private double[] toMean(int behavior, int object, double meanX, double meanY)
    {
        double wantedX = meanX;
        double wantedY = meanY;
        if (behavior == 2)
        {
            final double dx = meanX - positions.get(object).getX();
            final double dy = meanY - positions.get(object).getY();
            final double distance = Math.sqrt(dx * dx + dy * dy);
            final double factor = distance > 0.0 ? velocities.get(object).getMaxSpeed() / distance : 0.0;
            wantedX = dx * factor;
            wantedY = dy * factor;
        }
        return new double[]
        {
            wantedX - velocities.get(object).getVelocityX(), wantedY - velocities.get(object).getVelocityY()
        };
    }

    /**
     * Limits a change of velocity to a length.
     *
     * @param change The horizontal and vertical change, in meters per second.
     * @param limit The largest length, in meters per second.
     * @return The change limited.
     */
    private static double[] limit(double[] change, double limit)
    {
        final double length = Math.sqrt(change[0] * change[0] + change[1] * change[1]);
        final double factor = length > limit ? limit / length : 1.0;
        return new double[]
        {
            change[0] * factor, change[1] * factor
        };
    }

    /**
     * Steers the started object with one behavior of the neighbours, weight 1.
     *
     * @param behavior The behavior: 0 the separation, 1 the alignment, 2 the cohesion.
     * @param grid The grid.
     * @param radius The radius of the neighbours, in meters.
     */
    private void steer(int behavior, NeighbourGrid grid, double radius)
    {
        if (behavior == 0)
        {
            steering.separate(grid, radius, 1.0);
        }
        else if (behavior == 1)
        {
            steering.align(grid, velocities, radius, 1.0);
        }
        else
        {
            steering.cohere(grid, radius, 1.0);
        }
    }

    /**
     * Checks the objects of the last selection, read to the end.
     *
     * @param grid The grid.
     * @param expected The expected positions in the query, ascending.
     */
    private static void assertSelection(NeighbourGrid grid, int... expected)
    {
        for (final int object : expected)
        {
            assertEquals(object, grid.next());
        }
        assertEquals(NeighbourGrid.NONE, grid.next());
        assertEquals(NeighbourGrid.NONE, grid.next());
    }

    /**
     * Adds an object to the flock, at rest, pending until the next flush.
     *
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @return The id of the object.
     */
    private long add(double x, double y)
    {
        return add(x, y, 0.0, 0.0);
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
}
