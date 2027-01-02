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
import com.b3dgs.lionengine.ecs.GameSystem;
import com.b3dgs.lionengine.ecs.TraitReader;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.RayCaster;
import com.b3dgs.lionengine.physics.ShapeQuery;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.NeighbourGrid;
import com.b3dgs.lionengine.traits.Steerer;
import com.b3dgs.lionengine.traits.Steering;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The rules each fish follows.
 *
 * @since 11.0.0
 */
final class Swim implements GameSystem
{
    /** Distance between two fish, in meters. */
    private static final double CLOSE = 1.0;
    /** Distance a fish sees, in meters. */
    private static final double NEAR = 2.5;
    /** Weight of the distance. */
    private static final double SEPARATION = 1.0;
    /** Weight of the common way. */
    private static final double ALIGNMENT = 0.5;
    /** Weight of the group. */
    private static final double COHESION = 0.25;
    /** Weight of the walls and rocks. */
    private static final double AVOIDANCE = 4.0;
    /** Seconds looked ahead. */
    private static final double AHEAD = 0.7;
    /** Shortest look ahead, in meters. */
    private static final double SHORTEST = 1.5;
    /** Weight of the food or of the danger. */
    private static final double HAND = 0.5;
    /** Distance of the danger, in meters. */
    private static final double DANGER = 7.0;
    /** Strength of the danger, in parts of the food. */
    private static final double FEAR = 6.0;
    /** Weight of the random way. */
    private static final double WANDER = 0.25;
    /** Change of the random way, in degrees per second. */
    private static final double JITTER = 200.0;
    /** Seed of the random ways. */
    private static final long SEED = 41L;

    /** The steering. */
    private final Steering steering = new Steering();
    /** The random ways. */
    private final RandomSource random = new RandomSource(SEED);
    /** What looks ahead. */
    private final RayCaster caster = new RayCaster();
    /** The edges of the sea, as one object: a method reference written in the step makes a new one each time. */
    private final ShapeQuery edges = this::findWalls;
    /** Who is near. */
    private final NeighbourGrid grid = new NeighbourGrid(0.0, 0.0, School.WIDTH, School.HEIGHT, NEAR, School.COUNT);
    /** The places, in the order of the steering. */
    private final TraitReader<Transformable> readPlaces;
    /** The speeds, in the same order. */
    private final TraitReader<Movable> readSpeeds;
    /** The ways to turn, in the same order. */
    private final TraitReader<Steerer> readSteerers;
    /** The edges of the sea. */
    private final Box[] walls =
    {
        new Box(School.WIDTH / 2.0, -School.HALF, School.WIDTH + 2.0, 1.0),
        new Box(School.WIDTH / 2.0, School.HEIGHT + School.HALF, School.WIDTH + 2.0, 1.0),
        new Box(-School.HALF, School.HEIGHT / 2.0, 1.0, School.HEIGHT + 2.0),
        new Box(School.WIDTH + School.HALF, School.HEIGHT / 2.0, 1.0, School.HEIGHT + 2.0)
    };
    /** Place of the food or of the danger, in meters. */
    private double handX;
    /** Place of the food or of the danger, in meters, up. */
    private double handY;
    /** Whether the hand is a danger. */
    private boolean feared;
    /** Whether the fish stay in a group. */
    private boolean grouped = true;
    /** The rocks. */
    private final CollisionSystem collisions;

    /**
     * Creates the rules.
     *
     * @param readPlaces The places of the fish.
     * @param readSpeeds Their speeds, in the same order.
     * @param readSteerers Their ways to turn, in the same order.
     * @param collisions The rocks.
     */
    Swim(TraitReader<Transformable> readPlaces,
         TraitReader<Movable> readSpeeds,
         TraitReader<Steerer> readSteerers,
         CollisionSystem collisions)
    {
        super();

        this.readPlaces = readPlaces;
        this.readSpeeds = readSpeeds;
        this.readSteerers = readSteerers;
        this.collisions = collisions;
    }

    /**
     * Moves the food or the danger.
     *
     * @param x The place, in meters.
     * @param y The place, in meters, up.
     */
    void setHand(double x, double y)
    {
        handX = x;
        handY = y;
    }

    /**
     * Changes the hand from a food to a danger, and back.
     */
    void changeHand()
    {
        feared = !feared;
    }

    /**
     * Returns whether the hand is a danger.
     *
     * @return {@code true} if the fish flee it.
     */
    boolean isFeared()
    {
        return feared;
    }

    /**
     * Makes the fish swim together or each on its own.
     */
    void changeGroup()
    {
        grouped = !grouped;
    }

    /**
     * Returns whether the fish swim together.
     *
     * @return {@code true} if they do.
     */
    boolean isGrouped()
    {
        return grouped;
    }

    /**
     * Returns the edges of the sea that touch a box.
     *
     * @param area The box.
     * @param results The edges found.
     * @return Their number.
     */
    private int findWalls(Box area, Box[] results)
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

    @Override
    public void update(double seconds)
    {
        grid.build(readPlaces);
        for (int i = 0; i < readPlaces.getQuery().getCount(); i++)
        {
            steering.start(readPlaces.get(i), readSpeeds.get(i), readSteerers.get(i), seconds);
            steering.separate(grid, CLOSE, SEPARATION);
            if (grouped)
            {
                steering.align(grid, readSpeeds, NEAR, ALIGNMENT);
                steering.cohere(grid, NEAR, COHESION);
            }
            steering.wander(1.0, School.HALF, JITTER, random, WANDER);
            if (feared)
            {
                steering.flee(handX, handY, DANGER, HAND * FEAR);
            }
            else
            {
                steering.seek(handX, handY, HAND);
            }
            steering.avoid(caster, edges, collisions, School.ROCK_LAYER, AHEAD, SHORTEST, AVOIDANCE);
            steering.apply();
        }
    }
}
