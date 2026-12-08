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

import com.b3dgs.lionengine.ecs.GameSystem;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitReader;
import com.b3dgs.lionengine.physics.RayCaster;
import com.b3dgs.lionengine.physics.ShapeQuery;

/**
 * The game system of the flock tests: each object of the flock separates from, aligns with and keeps with its
 * neighbours, avoids the walls and the pillars, and flies to the right (REQ-STD-020, REQ-STD-021, ADR-0262,
 * ADR-0279): over the whole query, or through a {@link NeighbourGrid} built at the start of each update.
 *
 * <p>
 * The ray of the avoidance keeps the heading of an object off the shapes, not its body: the pillars are given a
 * collision shape grown by {@link #CLEARANCE} around them, and the cohesion is kept low so that the flock does not
 * press its front into a pillar.
 * </p>
 */
final class FlockSystem implements GameSystem
{
    /** The slot of the system: a game decision before the movement (ADR-0034). */
    static final int SLOT = 1500;
    /** The layer of the pillars, the only layer the rays meet. */
    static final int PILLAR_LAYER = 2;
    /** The clearance added around a pillar to its collision shape, in meters: half an object and as much again. */
    static final double CLEARANCE = 0.5;
    /** The radius of the separation, in meters. */
    static final double SEPARATION_RADIUS = 1.0;
    /** The radius of the alignment and the cohesion, in meters. */
    static final double NEIGHBOUR_RADIUS = 2.5;
    /** The look-ahead time of the avoidance, in seconds. */
    static final double LOOK_AHEAD = 2.0;
    /** The minimum length of the ray of the avoidance, in meters. */
    static final double MINIMUM = 1.5;
    /** The distance of the point sought ahead, to the right, in meters. */
    static final double AHEAD = 1.0;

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

    /** The steering. */
    private final Steering steering = new Steering();
    /** The caster of the walls. */
    private final RayCaster caster = new RayCaster();
    /** The flock. */
    private final Query flock;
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
    /** The neighbour grid, {@code null} to walk the whole query. */
    private final NeighbourGrid grid;

    /**
     * Creates the system.
     *
     * @param positions The positions of the flock.
     * @param velocities The velocities of the flock, of the same query.
     * @param steerers The steerers of the flock, of the same query.
     * @param walls The walls.
     * @param pillars The collision system holding the pillars.
     * @param grid The neighbour grid, {@code null} to walk the whole query.
     */
    FlockSystem(TraitReader<Transformable> positions,
                TraitReader<Movable> velocities,
                TraitReader<Steerer> steerers,
                ShapeQuery walls,
                CollisionSystem pillars,
                NeighbourGrid grid)
    {
        flock = positions.getQuery();
        this.positions = positions;
        this.velocities = velocities;
        this.steerers = steerers;
        this.walls = walls;
        this.pillars = pillars;
        this.grid = grid;
    }

    @Override
    public void update(double stepSeconds)
    {
        if (grid != null)
        {
            grid.build(positions);
        }
        final int count = flock.getCount();
        for (int i = 0; i < count; i++)
        {
            final Transformable position = positions.get(i);
            steering.start(position, velocities.get(i), steerers.get(i), stepSeconds);
            if (grid == null)
            {
                steering.separate(positions, SEPARATION_RADIUS, SEPARATION);
                steering.align(positions, velocities, NEIGHBOUR_RADIUS, ALIGNMENT);
                steering.cohere(positions, NEIGHBOUR_RADIUS, COHESION);
            }
            else
            {
                steering.separate(grid, SEPARATION_RADIUS, SEPARATION);
                steering.align(grid, velocities, NEIGHBOUR_RADIUS, ALIGNMENT);
                steering.cohere(grid, NEIGHBOUR_RADIUS, COHESION);
            }
            steering.avoid(caster, walls, pillars, PILLAR_LAYER, LOOK_AHEAD, MINIMUM, AVOIDANCE);
            steering.seek(position.getX() + AHEAD, position.getY(), FLIGHT);
            steering.apply();
        }
    }
}
