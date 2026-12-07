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
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;

/**
 * A world whose objects are steered by a game system before {@link MovementSystem}, for the steering tests
 * (REQ-STD-019, ADR-0255).
 */
final class SteeringScene
{
    /** The slot of the steering system: a game decision (ADR-0034). */
    static final int SLOT = 1500;

    /** The world. */
    private final World world;
    /** The transformables. */
    private final TraitStorage<Transformable> transformables;
    /** The movables. */
    private final TraitStorage<Movable> movables;
    /** The steerers. */
    private final TraitStorage<Steerer> steerers;

    /**
     * Creates the world, its storages, the steering system and the movement.
     *
     * @param world The world.
     * @param behaviors The behaviors given to each object steered.
     */
    SteeringScene(World world, Behaviors behaviors)
    {
        this.world = world;
        transformables = world.register(Transformable.TYPE);
        movables = world.register(Movable.TYPE);
        steerers = world.register(Steerer.TYPE);
        world.addSystem(new SteerSystem(world, transformables, movables, steerers, behaviors), SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
    }

    /**
     * Adds an object steered, pending until the next flush.
     *
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @param maxSpeed The maximum speed, in meters per second, finite.
     * @param maxAcceleration The maximum acceleration, in meters per second squared.
     * @return The id of the object.
     */
    long add(double x, double y, double maxSpeed, double maxAcceleration)
    {
        final long id = world.create();
        transformables.add(id).setPosition(x, y);
        movables.add(id).setMaxSpeed(maxSpeed);
        steerers.add(id).setMaxAcceleration(maxAcceleration);
        return id;
    }

    /**
     * Returns the world.
     *
     * @return The world.
     */
    World getWorld()
    {
        return world;
    }

    /**
     * Returns the transformable of an object.
     *
     * @param id The id of the object, flushed.
     * @return The transformable.
     */
    Transformable getTransformable(long id)
    {
        return transformables.get(id);
    }

    /**
     * Returns the movable of an object.
     *
     * @param id The id of the object, flushed.
     * @return The movable.
     */
    Movable getMovable(long id)
    {
        return movables.get(id);
    }

    /**
     * Returns the steerer of an object.
     *
     * @param id The id of the object, flushed.
     * @return The steerer.
     */
    Steerer getSteerer(long id)
    {
        return steerers.get(id);
    }

    /**
     * The behaviors given to each object steered, between the start and the apply.
     */
    @FunctionalInterface
    interface Behaviors
    {
        /**
         * Gives the behaviors of an object.
         *
         * @param steering The steering, started for the object.
         * @param position The position of the object in the query of the system.
         */
        void steer(Steering steering, int position);
    }

    /**
     * The game system that steers every object with a transformable, a movable and a steerer.
     */
    private static final class SteerSystem implements GameSystem
    {
        /** The steering. */
        private final Steering steering = new Steering();
        /** The objects steered. */
        private final Query steered;
        /** The transformables. */
        private final TraitReader<Transformable> transformables;
        /** The movables. */
        private final TraitReader<Movable> movables;
        /** The steerers. */
        private final TraitReader<Steerer> steerers;
        /** The behaviors. */
        private final Behaviors behaviors;

        /**
         * Creates the system.
         *
         * @param world The world.
         * @param transformables The transformables.
         * @param movables The movables.
         * @param steerers The steerers.
         * @param behaviors The behaviors.
         */
        SteerSystem(World world,
                    TraitStorage<Transformable> transformables,
                    TraitStorage<Movable> movables,
                    TraitStorage<Steerer> steerers,
                    Behaviors behaviors)
        {
            steered = world.createQuery(transformables, movables, steerers);
            this.transformables = transformables.createReader(steered);
            this.movables = movables.createReader(steered);
            this.steerers = steerers.createReader(steered);
            this.behaviors = behaviors;
        }

        @Override
        public void update(double stepSeconds)
        {
            final int count = steered.getCount();
            for (int i = 0; i < count; i++)
            {
                steering.start(transformables.get(i), movables.get(i), steerers.get(i), stepSeconds);
                behaviors.steer(steering, i);
                steering.apply();
            }
        }
    }
}
