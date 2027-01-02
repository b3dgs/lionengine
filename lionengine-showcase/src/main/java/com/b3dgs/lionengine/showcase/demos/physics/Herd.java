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
package com.b3dgs.lionengine.showcase.demos.physics;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitReader;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.pathfinding.CostField;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.NeighbourGrid;
import com.b3dgs.lionengine.traits.Steerer;
import com.b3dgs.lionengine.traits.Steering;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Walkers that follow the directions of a maze and keep apart.
 *
 * @since 11.0.0
 */
final class Herd
{
    /** Number of walkers. */
    static final int COUNT = 300;

    /** Slot of the steering, before the movements. */
    private static final int SLOT = 1500;
    /** Speed of a walker, in cells per second. */
    private static final double SPEED = 3.0;
    /** Change of speed, in cells per second for each second. */
    private static final double ACCELERATION = 30.0;
    /** Distance between two walkers, in cells. */
    private static final double APART = 0.7;
    /** Weight of that distance. */
    private static final double WEIGHT = 1.4;
    /** Middle of a cell. */
    private static final double HALF = 0.5;
    /** Seed of the places. */
    private static final long SEED = 29L;

    /** The walls. */
    private final Maze maze;
    /** The objects. */
    private final World world = new World();
    /** The places. */
    private final TraitStorage<Transformable> places = world.register(Transformable.TYPE);
    /** The speeds. */
    private final TraitStorage<Movable> speeds = world.register(Movable.TYPE);
    /** The ways to turn. */
    private final TraitStorage<Steerer> steerers = world.register(Steerer.TYPE);
    /** The walkers. */
    private final long[] ids = new long[COUNT];
    /** The random places. */
    private final RandomSource random = new RandomSource(SEED);
    /** The steering. */
    private final Steering steering = new Steering();
    /** Who is near. */
    private final NeighbourGrid grid = new NeighbourGrid(0.0, 0.0, Maze.WIDTH, Maze.HEIGHT, 1.0, COUNT);
    /** The places, in the order of the steering. */
    private final TraitReader<Transformable> readPlaces;
    /** The speeds, in the same order. */
    private final TraitReader<Movable> readSpeeds;
    /** The ways to turn, in the same order. */
    private final TraitReader<Steerer> readSteerers;

    /**
     * Creates the walkers.
     *
     * @param maze The walls.
     */
    Herd(Maze maze)
    {
        super();

        this.maze = maze;
        for (int i = 0; i < COUNT; i++)
        {
            ids[i] = world.create();
            places.add(ids[i]);
            speeds.add(ids[i]).setMaxSpeed(SPEED);
            steerers.add(ids[i]).setMaxAcceleration(ACCELERATION);
        }
        final Query walkers = world.createQuery(places, speeds, steerers);
        readPlaces = places.createReader(walkers);
        readSpeeds = speeds.createReader(walkers);
        readSteerers = steerers.createReader(walkers);
        world.addSystem(new TransformCaptureSystem(world));
        world.addSystem(this::steer, SLOT);
        world.addSystem(new MovementSystem(world));
        world.flush();
        scatter();
    }

    /**
     * Puts the walkers on free cells.
     */
    void scatter()
    {
        for (final long id : ids)
        {
            int cell = random.nextInt(Maze.WIDTH * Maze.HEIGHT);
            while (!maze.getField().isReached(cell % Maze.WIDTH, cell / Maze.WIDTH))
            {
                cell = random.nextInt(Maze.WIDTH * Maze.HEIGHT);
            }
            final int row = cell / Maze.WIDTH;
            places.get(id).place(cell % Maze.WIDTH + HALF, row + HALF);
        }
    }

    /**
     * Turns each walker to the next cell of its way.
     *
     * @param seconds The time of the step, in seconds.
     */
    private void steer(double seconds)
    {
        grid.build(readPlaces);
        for (int i = 0; i < readPlaces.getQuery().getCount(); i++)
        {
            final Transformable place = readPlaces.get(i);
            final int next = maze.getField().getNext((int) place.getX(), (int) place.getY());
            steering.start(place, readSpeeds.get(i), readSteerers.get(i), seconds);
            if (next == CostField.NONE)
            {
                steering.arrive(Math.floor(place.getX()) + HALF, Math.floor(place.getY()) + HALF, 1.0, 1.0);
            }
            else
            {
                final int row = next / Maze.WIDTH;
                steering.seek(next % Maze.WIDTH + HALF, row + HALF, 1.0);
            }
            steering.separate(grid, APART, WEIGHT);
            steering.apply();
        }
    }

    /**
     * Moves the walkers, which stop at the walls.
     *
     * @param seconds The time of the step, in seconds.
     */
    void update(double seconds)
    {
        world.update(seconds);
        for (final long id : ids)
        {
            final Transformable place = places.get(id);
            double x = place.getX();
            double y = place.getY();
            if (!maze.isPassable((int) Math.floor(x), (int) Math.floor(place.getPreviousY())))
            {
                x = place.getPreviousX();
            }
            if (!maze.isPassable((int) Math.floor(x), (int) Math.floor(y)))
            {
                y = place.getPreviousY();
            }
            place.setPosition(x, y);
        }
    }

    /**
     * Returns the place of a walker.
     *
     * @param index The index of the walker.
     * @return The place, in cells.
     */
    Transformable getPlace(int index)
    {
        return places.get(ids[index]);
    }

    /**
     * Returns the speed of a walker.
     *
     * @param index The index of the walker.
     * @return The speed, in cells per second.
     */
    Movable getSpeed(int index)
    {
        return speeds.get(ids[index]);
    }
}
