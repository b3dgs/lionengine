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
package com.b3dgs.lionengine.dynamics;

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.ecs.WorldConfig;
import com.b3dgs.lionengine.physics.OrientedBox;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionRole;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.Gravity;
import com.b3dgs.lionengine.traits.GravitySystem;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * A world with the movement, the dynamics and the collision systems attached to each other over a bin of solid tiles
 * of 1 m, its floor top at {@code y = 0}, and helpers to add bodies, characters and solid objects, for the tests of
 * the coexistence (REQ-DYN-005).
 */
final class Arena
{
    /** The step of the tests, in seconds. */
    static final double STEP = 1.0 / 60.0;
    /** The gravity of the characters, in meters per second squared. */
    static final double FALL = -20.0;
    /** The number of bodies of {@link #yard()}. */
    static final int YARD_BODIES = 4;
    /** The index of the first body in the IDs of {@link #yard()}. */
    static final int YARD_BODIES_FIRST = 3;
    /** Steps of a walk turn of {@link #drive(long[], int)}. */
    private static final int WALK_TURN = 90;
    /** Steps of a slide turn of {@link #drive(long[], int)}. */
    private static final int SLIDE_TURN = 60;

    /** The world. */
    final World world;
    /** The transformables. */
    final TraitStorage<Transformable> transformables;
    /** The rigid bodies. */
    final TraitStorage<RigidBody> bodies;
    /** The collidables. */
    final TraitStorage<Collidable> collidables;
    /** The movables. */
    final TraitStorage<Movable> movables;
    /** The jumpables. */
    final TraitStorage<Jumpable> jumpables;
    /** The gravities. */
    final TraitStorage<Gravity> gravities;
    /** The dynamics. */
    final DynamicsSystem dynamics;
    /** The collision. */
    final CollisionSystem collision;

    /**
     * Creates the arena, the systems attached.
     */
    Arena()
    {
        this(true);
    }

    /**
     * Creates the arena.
     *
     * @param attach {@code true} to attach the dynamics to the collision.
     */
    Arena(boolean attach)
    {
        world = new World(WorldConfig.DEFAULT);
        transformables = world.register(Transformable.TYPE);
        bodies = world.register(RigidBody.TYPE);
        collidables = world.register(Collidable.TYPE);
        movables = world.register(Movable.TYPE);
        jumpables = world.register(Jumpable.TYPE);
        gravities = world.register(Gravity.TYPE);
        final TileBin tiles = new TileBin(40, 20);
        dynamics = new DynamicsSystem(world, transformables, bodies);
        dynamics.setShapeQuery(tiles);
        collision = new CollisionSystem(world, transformables, collidables, movables, jumpables, tiles);
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(new GravitySystem(world, movables, gravities), GravitySystem.SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        world.addSystem(dynamics, DynamicsSystem.SLOT);
        world.addSystem(collision, CollisionSystem.SLOT);
        if (attach)
        {
            dynamics.attach(collision, collidables, movables);
        }
    }

    /**
     * Adds a box body.
     *
     * @param type The type.
     * @param x The center horizontal coordinate.
     * @param y The center vertical coordinate.
     * @param halfWidth The half width.
     * @param halfHeight The half height.
     * @return The body ID.
     */
    long box(BodyType type, double x, double y, double halfWidth, double halfHeight)
    {
        final long id = create(x, y);
        final RigidBody body = bodies.add(id);
        body.setShape(new OrientedBox(0.0, 0.0, halfWidth, halfHeight, 0.0));
        body.setType(type);
        return id;
    }

    /**
     * Adds a character: a mover of role {@link CollisionRole#NONE} that falls and jumps, its position at its feet.
     *
     * @param x The horizontal coordinate of its feet.
     * @param y The vertical coordinate of its feet.
     * @return The character ID.
     */
    long character(double x, double y)
    {
        final long id = create(x, y);
        final Collidable collidable = collidables.add(id);
        collidable.setSize(0.5, 1.0);
        collidable.setOffset(0.0, 0.5);
        movables.add(id);
        jumpables.add(id);
        gravities.add(id).setAcceleration(FALL);
        return id;
    }

    /**
     * Adds a solid object, moving at a velocity.
     *
     * @param role The role, {@link CollisionRole#SOLID} or {@link CollisionRole#PLATFORM}.
     * @param x The center horizontal coordinate.
     * @param y The center vertical coordinate.
     * @param width The width.
     * @param height The height.
     * @return The object ID.
     */
    long solid(CollisionRole role, double x, double y, double width, double height)
    {
        final long id = create(x, y);
        final Collidable collidable = collidables.add(id);
        collidable.setSize(width, height);
        collidable.setRole(role);
        movables.add(id);
        return id;
    }

    /**
     * Fills the arena with a scene of every coexistence case: a character, a crate on the floor, a solid object with
     * a crate on it, a one-way platform object with a box on it and a tall box, flushed.
     *
     * @return The IDs: the character, then the solid object, then the platform object, then the {@link #YARD_BODIES}
     *         bodies.
     */
    long[] yard()
    {
        final long[] ids = new long[YARD_BODIES + YARD_BODIES_FIRST];
        ids[0] = character(0.0, 0.0);
        ids[1] = solid(CollisionRole.SOLID, -8.0, 3.0, 4.0, 0.5);
        ids[2] = solid(CollisionRole.PLATFORM, 8.0, 3.0, 4.0, 0.5);
        ids[YARD_BODIES_FIRST] = box(BodyType.DYNAMIC, 2.0, 0.5, 0.5, 0.5);
        ids[YARD_BODIES_FIRST + 1] = box(BodyType.DYNAMIC, -8.0, 3.75, 0.5, 0.5);
        ids[YARD_BODIES_FIRST + 2] = box(BodyType.DYNAMIC, 8.0, 5.0, 0.25, 0.25);
        ids[YARD_BODIES_FIRST + 3] = box(BodyType.DYNAMIC, -4.0, 1.0, 0.25, 1.0);
        world.flush();
        return ids;
    }

    /**
     * Runs one step of {@link #STEP} of the scene of {@link #yard()}: the character walks right then left, by turns
     * of {@value #WALK_TURN} steps, and the solid object moves right then left, by turns of {@value #SLIDE_TURN}
     * steps.
     *
     * @param ids The IDs of the scene.
     * @param step The step index, positive or zero.
     */
    void drive(long[] ids, int step)
    {
        final double walk = step / WALK_TURN % 2 == 0 ? 2.0 : -2.0;
        final double slide = step / SLIDE_TURN % 2 == 0 ? 1.0 : -1.0;
        movables.get(ids[1]).setVelocity(slide, 0.0);
        walk(1, ids[0], walk);
    }

    /**
     * Returns the position of an object.
     *
     * @param id The ID.
     * @return The transformable.
     */
    Transformable at(long id)
    {
        return transformables.get(id);
    }

    /**
     * Returns a body.
     *
     * @param id The ID.
     * @return The body.
     */
    RigidBody body(long id)
    {
        return bodies.get(id);
    }

    /**
     * Returns the velocity of an object.
     *
     * @param id The ID.
     * @return The movable.
     */
    Movable movable(long id)
    {
        return movables.get(id);
    }

    /**
     * Runs steps of {@link #STEP}.
     *
     * @param steps The number of steps.
     */
    void run(int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            world.update(STEP);
        }
    }

    /**
     * Runs steps of {@link #STEP}, a character walking at a speed, the pending objects flushed first.
     *
     * @param steps The number of steps.
     * @param walker The character.
     * @param speed The horizontal speed, in meters per second.
     */
    void walk(int steps, long walker, double speed)
    {
        world.flush();
        for (int i = 0; i < steps; i++)
        {
            final Movable movable = movables.get(walker);
            movable.setVelocity(speed, movable.getVelocityY());
            world.update(STEP);
        }
    }

    /**
     * Creates an object with a transformable.
     *
     * @param x The horizontal coordinate.
     * @param y The vertical coordinate.
     * @return The ID.
     */
    long create(double x, double y)
    {
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(x, y);
        transformable.setPreviousPosition(x, y);
        return id;
    }
}
