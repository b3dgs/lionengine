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

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.ecs.GameSystem;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitReader;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.RayCaster;
import com.b3dgs.lionengine.physics.ShapeQuery;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.NeighbourGrid;
import com.b3dgs.lionengine.traits.Steerer;
import com.b3dgs.lionengine.traits.Steering;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * A flock of birds crossing a room with pillars: separation, alignment and cohesion with the neighbours, and the
 * avoidance of the walls and the pillars by ray casts, the neighbours read through a neighbour grid (REQ-STD-020,
 * REQ-STD-021, ADR-0157, ADR-0210, ADR-0262, ADR-0279).
 *
 * <p>
 * {@value #BIRDS} birds of {@value #BIRD_SIZE} m, each with a {@link Transformable} of their size, a {@link Movable}
 * and a {@link Steerer}, start on the left of a room of {@value #WIDTH} by {@value #HEIGHT} meters and fly to the
 * right. The game system at slot {@value #SLOT} owns one {@link Steering}, one {@link RayCaster} and one
 * {@link NeighbourGrid} over the room, of cells of {@value #NEIGHBOUR_RADIUS} m for {@value #BIRDS} birds; at the start
 * of each update it builds the grid from the query of the flock, read with readers created once (ADR-0157), then for
 * each bird reads the cells around it to separate within {@value #SEPARATION_RADIUS} m and to align and keep together
 * within {@value #NEIGHBOUR_RADIUS} m, with the same velocities as over the whole query, then avoids, by a
 * ray from the edge of the box of the bird along its heading, the walls (solid shapes of a {@link ShapeQuery}, as a
 * tile map gives them) and the {@value #PILLARS} pillars (round objects of a {@link CollisionSystem}, met by the mask
 * of their layer only), and last seeks a point ahead of it to the right.
 * </p>
 *
 * <p>
 * The ray keeps the heading of a bird off a shape, not its whole body, and a ray that starts inside a shape gives
 * nothing: each pillar of radius {@value #PILLAR_RADIUS} m has a collision shape grown by {@value #CLEARANCE} m, half a
 * bird and as much again, and the cohesion is kept low so that the flock does not press its front into a pillar. The
 * birds pass the pillars, none ever inside one or in a wall, and stop short of the far wall. Headless;
 * {@link #run(Log)} logs the closest approaches.
 * </p>
 *
 * @since 11.0.0
 */
public final class FlockExample
{
    /** The constant step, in seconds. */
    public static final double STEP_SECONDS = 1.0 / 60.0;
    /** Steps of the run: ten seconds. */
    public static final int STEPS = 600;
    /** The slot of the flight system: a game decision before the movement (ADR-0034). */
    public static final int SLOT = 1500;
    /** The width of the inside of the room, from {@code x = 0}, in meters. */
    public static final double WIDTH = 20.0;
    /** The height of the inside of the room, from {@code y = 0}, in meters. */
    public static final double HEIGHT = 10.0;
    /** The number of birds. */
    public static final int BIRDS = 20;
    /** The size of a bird, in meters. */
    public static final double BIRD_SIZE = 0.5;
    /** The maximum speed of a bird, in meters per second. */
    public static final double BIRD_SPEED = 2.0;
    /** The maximum acceleration of a bird, in meters per second squared. */
    public static final double BIRD_ACCELERATION = 8.0;
    /** The number of pillars. */
    public static final int PILLARS = 5;
    /** The radius of a pillar, in meters. */
    public static final double PILLAR_RADIUS = 0.6;
    /** The clearance added around a pillar to its collision shape, in meters: half a bird and as much again. */
    public static final double CLEARANCE = 0.5;
    /** The layer of the pillars, the only layer the rays meet. */
    public static final int PILLAR_LAYER = 2;
    /** The radius of the separation, in meters. */
    public static final double SEPARATION_RADIUS = 1.0;
    /** The radius of the alignment and the cohesion, in meters. */
    public static final double NEIGHBOUR_RADIUS = 2.5;
    /** The look-ahead time of the avoidance, in seconds. */
    public static final double LOOK_AHEAD = 2.0;
    /** The minimum length of the ray of the avoidance, in meters. */
    public static final double MINIMUM_RAY = 1.5;

    /** The weight of the separation. */
    private static final double SEPARATION = 1.0;
    /** The weight of the alignment. */
    private static final double ALIGNMENT = 0.3;
    /** The weight of the cohesion. */
    private static final double COHESION = 0.1;
    /** The weight of the avoidance. */
    private static final double AVOIDANCE = 4.0;
    /** The weight of the flight to the right. */
    private static final double FLIGHT = 1.0;
    /** The distance of the point sought ahead, to the right, in meters. */
    private static final double AHEAD = 1.0;
    /** The columns of the flock at the start. */
    private static final int COLUMNS = 5;
    /** The first bird, horizontal position, in meters. */
    private static final double START_X = 1.0;
    /** The first bird, vertical position, in meters. */
    private static final double START_Y = 2.5;
    /** The horizontal spacing of the flock at the start, in meters. */
    private static final double SPACING_X = 0.7;
    /** The vertical spacing of the flock at the start, in meters. */
    private static final double SPACING_Y = 5.0 / 3.0;
    /** The centers of the pillars, {@code x, y} pairs, in meters. */
    private static final double[] CENTERS =
    {
        8.0, 3.0, 8.0, 7.0, 12.0, 5.0, 16.0, 3.0, 16.0, 7.0
    };
    /** Half of a size. */
    private static final double HALF = 0.5;

    /** The world. */
    private final World world = new World();
    /** The transformables. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The movables. */
    private final TraitStorage<Movable> movables = world.register(Movable.TYPE);
    /** The steerers. */
    private final TraitStorage<Steerer> steerers = world.register(Steerer.TYPE);
    /** The collidables. */
    private final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
    /** The identifiers of the birds. */
    private final long[] birdIds = new long[BIRDS];

    /**
     * Creates the room, its pillars and the flock, and the systems: the flight, the movement and the collision.
     */
    public FlockExample()
    {
        for (int i = 0; i < PILLARS; i++)
        {
            final long pillar = world.create();
            transformables.add(pillar).setPosition(getPillarX(i), getPillarY(i));
            final Collidable shape = collidables.add(pillar);
            shape.setRadius(PILLAR_RADIUS + CLEARANCE);
            shape.setLayer(PILLAR_LAYER);
        }
        for (int i = 0; i < BIRDS; i++)
        {
            birdIds[i] = world.create();
            final int column = i % COLUMNS;
            final int row = i / COLUMNS;
            final Transformable transformable = transformables.add(birdIds[i]);
            transformable.setPosition(START_X + column * SPACING_X, START_Y + row * SPACING_Y);
            transformable.setSize(BIRD_SIZE, BIRD_SIZE);
            movables.add(birdIds[i]).setMaxSpeed(BIRD_SPEED);
            steerers.add(birdIds[i]).setMaxAcceleration(BIRD_ACCELERATION);
        }
        final CollisionSystem collision = new CollisionSystem(world, transformables, collidables);
        final Query flock = world.createQuery(transformables, movables, steerers);
        world.addSystem(new Flight(transformables.createReader(flock),
                                   movables.createReader(flock),
                                   steerers.createReader(flock),
                                   new Room(),
                                   collision),
                        SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        world.addSystem(collision, CollisionSystem.SLOT);
        world.flush();
    }

    /**
     * Runs the example: {@link #STEPS} steps, logging the closest approaches of the birds to the pillars and the
     * walls.
     *
     * @param log The log, at level {@link LogLevel#INFO} or finer to see the approaches.
     * @return The example after the last step.
     */
    public static FlockExample run(Log log)
    {
        final FlockExample room = new FlockExample();
        double pillars = Double.POSITIVE_INFINITY;
        double walls = Double.POSITIVE_INFINITY;
        for (int step = 0; step < STEPS; step++)
        {
            room.step();
            pillars = Math.min(pillars, room.getPillarClearance());
            walls = Math.min(walls, room.getWallClearance());
        }
        log.log(LogLevel.INFO, "Closest approach of a bird to a pillar, in meters:", pillars);
        log.log(LogLevel.INFO, "Closest approach of a bird to a wall, in meters:", walls);
        log.log(LogLevel.INFO, "Last bird at x:", room.getLastX());
        return room;
    }

    /**
     * Returns the center of a pillar, horizontal position.
     *
     * @param index The pillar, in [0, {@link #PILLARS}).
     * @return The position, in meters.
     */
    public static double getPillarX(int index)
    {
        return CENTERS[index * 2];
    }

    /**
     * Returns the center of a pillar, vertical position.
     *
     * @param index The pillar, in [0, {@link #PILLARS}).
     * @return The position, in meters.
     */
    public static double getPillarY(int index)
    {
        return CENTERS[index * 2 + 1];
    }

    /**
     * Plays one step: the flight, the movement and the collision, which keeps the pillars the next rays meet.
     */
    public void step()
    {
        world.update(STEP_SECONDS);
    }

    /**
     * Returns the transformable of a bird.
     *
     * @param index The bird, in [0, {@link #BIRDS}).
     * @return The transformable.
     */
    public Transformable getBird(int index)
    {
        return transformables.get(birdIds[index]);
    }

    /**
     * Returns the smallest distance from the position of a bird to the surface of a pillar, negative when a bird is
     * inside a pillar.
     *
     * @return The distance, in meters.
     */
    public double getPillarClearance()
    {
        double clearance = Double.POSITIVE_INFINITY;
        for (int i = 0; i < BIRDS; i++)
        {
            final Transformable bird = getBird(i);
            for (int j = 0; j < PILLARS; j++)
            {
                final double distance = Math.hypot(bird.getX() - getPillarX(j), bird.getY() - getPillarY(j));
                clearance = Math.min(clearance, distance - PILLAR_RADIUS);
            }
        }
        return clearance;
    }

    /**
     * Returns the smallest distance from the box of a bird to the inside of a wall, negative when a bird overlaps a
     * wall.
     *
     * @return The distance, in meters.
     */
    public double getWallClearance()
    {
        double clearance = Double.POSITIVE_INFINITY;
        for (int i = 0; i < BIRDS; i++)
        {
            final Transformable bird = getBird(i);
            final double x = Math.min(bird.getX(), WIDTH - bird.getX());
            final double y = Math.min(bird.getY(), HEIGHT - bird.getY());
            clearance = Math.min(clearance, Math.min(x, y) - BIRD_SIZE * HALF);
        }
        return clearance;
    }

    /**
     * Returns the horizontal position of the last bird, the one most to the left.
     *
     * @return The position, in meters.
     */
    public double getLastX()
    {
        double last = Double.POSITIVE_INFINITY;
        for (int i = 0; i < BIRDS; i++)
        {
            last = Math.min(last, getBird(i).getX());
        }
        return last;
    }

    /**
     * The walls of the room, one meter thick around its inside: the solid shapes a tile map would give.
     */
    private static final class Room implements ShapeQuery
    {
        /** The walls: floor, ceiling, left and right. */
        private final Box[] walls;

        /**
         * Creates the walls.
         */
        Room()
        {
            walls = new Box[]
            {
                new Box(WIDTH * HALF, -HALF, WIDTH + 2.0, 1.0),
                new Box(WIDTH * HALF, HEIGHT + HALF, WIDTH + 2.0, 1.0),
                new Box(-HALF, HEIGHT * HALF, 1.0, HEIGHT + 2.0),
                new Box(WIDTH + HALF, HEIGHT * HALF, 1.0, HEIGHT + 2.0)
            };
        }

        @Override
        public int query(Box area, Box[] results)
        {
            int count = 0;
            for (final Box wall : walls)
            {
                if (wall.overlaps(area))
                {
                    if (count < results.length)
                    {
                        results[count].set(wall);
                    }
                    count++;
                }
            }
            return count;
        }
    }

    /**
     * The game system that steers the birds, before the movement.
     */
    private static final class Flight implements GameSystem
    {
        /** The steering, one for the system. */
        private final Steering steering = new Steering();
        /** The caster of the walls, one for the system. */
        private final RayCaster caster = new RayCaster();
        /** The neighbour grid over the room, one for the system, built at the start of each update. */
        private final NeighbourGrid grid = new NeighbourGrid(0.0, 0.0, WIDTH, HEIGHT, NEIGHBOUR_RADIUS, BIRDS);
        /** The positions of the flock. */
        private final TraitReader<Transformable> positions;
        /** The velocities of the flock. */
        private final TraitReader<Movable> velocities;
        /** The steerers of the flock. */
        private final TraitReader<Steerer> steerers;
        /** The walls. */
        private final ShapeQuery walls;
        /** The collision system holding the pillars. */
        private final CollisionSystem pillars;

        /**
         * Creates the system.
         *
         * @param positions The positions of the flock.
         * @param velocities The velocities of the flock, of the same query.
         * @param steerers The steerers of the flock, of the same query.
         * @param walls The walls.
         * @param pillars The collision system holding the pillars.
         */
        Flight(TraitReader<Transformable> positions,
               TraitReader<Movable> velocities,
               TraitReader<Steerer> steerers,
               ShapeQuery walls,
               CollisionSystem pillars)
        {
            this.positions = positions;
            this.velocities = velocities;
            this.steerers = steerers;
            this.walls = walls;
            this.pillars = pillars;
        }

        @Override
        public void update(double stepSeconds)
        {
            grid.build(positions);
            final int count = positions.getQuery().getCount();
            for (int i = 0; i < count; i++)
            {
                final Transformable bird = positions.get(i);
                steering.start(bird, velocities.get(i), steerers.get(i), stepSeconds);
                steering.separate(grid, SEPARATION_RADIUS, SEPARATION);
                steering.align(grid, velocities, NEIGHBOUR_RADIUS, ALIGNMENT);
                steering.cohere(grid, NEIGHBOUR_RADIUS, COHESION);
                steering.avoid(caster, walls, pillars, PILLAR_LAYER, LOOK_AHEAD, MINIMUM_RAY, AVOIDANCE);
                steering.seek(bird.getX() + AHEAD, bird.getY(), FLIGHT);
                steering.apply();
            }
        }
    }
}
