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
package com.b3dgs.lionengine.showcase.ridge;

import com.b3dgs.lionengine.dynamics.RigidBody;
import com.b3dgs.lionengine.physics.Circle;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.Projectile;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The things that fly: a fixed number of them, used again, each with its object of the world. They stay in the order
 * they were made.
 */
final class FlyingPool
{
    /** Most things at a time: more than a cluster and its berries. */
    static final int SIZE = 12;

    /** The world. */
    private final Space space;
    /** The things, the active ones first once compacted. */
    private final Flying[] all = new Flying[SIZE];
    /** The shape of a rigid body, copied by it. */
    private final Circle shape = new Circle(0.0, 0.0, Tuning.BOUNCER_RADIUS);
    /** Number of things, those ended in the step included. */
    private int count;

    /**
     * Creates the pool, empty.
     *
     * @param space The world.
     */
    FlyingPool(Space space)
    {
        super();

        this.space = space;
        for (int i = 0; i < SIZE; i++)
        {
            all[i] = new Flying();
        }
    }

    /**
     * Makes a shot or a berry: a swept projectile under the gravity, ended by the ground, the carts and its life.
     *
     * @param crop The crop.
     * @param state {@link FlyingState#SHOT} or {@link FlyingState#BERRY}.
     * @param owner The cart that shot it, {@link Events#NO_CART} for none.
     * @param x The horizontal center, in meters.
     * @param y The vertical center, in meters.
     * @return The thing, at rest and without targets, {@code null} when the pool is full.
     */
    Flying addShot(Crop crop, FlyingState state, int owner, double x, double y)
    {
        final Flying flying = add(crop, state, owner, x, y);
        if (flying != null)
        {
            final long id = flying.getId();
            space.drop(id);
            space.getLives().add(id).setDuration(Tuning.SHOT_LIFE);
            final Projectile projectile = space.getShots().add(id);
            projectile.setSpeed(Tuning.MUZZLE_SPEED);
            projectile.setHittingTiles(true);
            final Collidable box = space.getBoxes().add(id);
            box.setRadius(Tuning.SHOT_RADIUS);
            box.setSwept(true);
            box.setLayer(Carts.SHOT_LAYER);
            box.setMask(0);
            flying.setMotion(space.getMotions().add(id), box);
        }
        return flying;
    }

    /**
     * Makes a borer: it goes straight on, through the ground.
     *
     * @param crop The crop.
     * @param owner The cart that shot it, {@link Events#NO_CART} for none.
     * @param x The horizontal center, in meters.
     * @param y The vertical center, in meters.
     * @return The thing, at rest, {@code null} when the pool is full.
     */
    Flying addBorer(Crop crop, int owner, double x, double y)
    {
        final Flying flying = add(crop, FlyingState.BORER, owner, x, y);
        if (flying != null)
        {
            flying.setMotion(space.getMotions().add(flying.getId()), null);
        }
        return flying;
    }

    /**
     * Makes a bouncer: a rigid body, a circle that bounces on the ground.
     *
     * @param crop The crop.
     * @param restitution The part of its speed it keeps.
     * @param x The horizontal center, in meters.
     * @param y The vertical center, in meters.
     * @return Its body, at rest, {@code null} when the pool is full.
     */
    RigidBody addBouncer(Crop crop, double restitution, double x, double y)
    {
        final Flying flying = add(crop, FlyingState.BOUNCER, Events.NO_CART, x, y);
        final RigidBody body;
        if (flying == null)
        {
            body = null;
        }
        else
        {
            body = space.getBodies().add(flying.getId());
            body.setShape(shape);
            body.setSwept(true);
            body.setRestitution(restitution);
            body.setDamping(0.0, Tuning.BOUNCER_DAMPING);
            flying.setBody(body);
        }
        return body;
    }

    /**
     * Ends a thing and removes its object.
     *
     * @param flying The thing, active.
     */
    void end(Flying flying)
    {
        space.getWorld().remove(flying.getId());
        flying.end();
    }

    /**
     * Ends every thing.
     */
    void clear()
    {
        for (int i = 0; i < count; i++)
        {
            if (all[i].isActive())
            {
                end(all[i]);
            }
        }
        count = 0;
    }

    /**
     * Puts the active things first, in their order; called between two steps.
     */
    void compact()
    {
        int kept = 0;
        for (int i = 0; i < count; i++)
        {
            final Flying flying = all[i];
            if (flying.isActive())
            {
                all[i] = all[kept];
                all[kept] = flying;
                kept++;
            }
        }
        count = kept;
    }

    /**
     * Returns the active thing of an object.
     *
     * @param id The object.
     * @return The thing, {@code null} for none.
     */
    Flying find(long id)
    {
        Flying found = null;
        for (int i = 0; i < count && found == null; i++)
        {
            if (all[i].isActive() && all[i].getId() == id)
            {
                found = all[i];
            }
        }
        return found;
    }

    /**
     * Tells whether the object of a thing is in the world, not only asked for.
     *
     * @param flying The thing.
     * @return {@code true} once a step ended after it was made, and while it is active.
     */
    boolean isThere(Flying flying)
    {
        return flying.isActive() && space.getWorld().isAlive(flying.getId());
    }

    /**
     * Returns the number of things, those ended in the step included until {@link #compact()}.
     *
     * @return The number.
     */
    int getCount()
    {
        return count;
    }

    /**
     * Returns a thing.
     *
     * @param index The index, from {@code 0} to {@link #getCount()} excluded.
     * @return The thing.
     */
    Flying get(int index)
    {
        return all[index];
    }

    /**
     * Takes a thing of the pool and creates its object.
     *
     * @param crop The crop.
     * @param state What it is.
     * @param owner The cart that shot it, {@link Events#NO_CART} for none.
     * @param x The horizontal center, in meters.
     * @param y The vertical center, in meters.
     * @return The thing, {@code null} when the pool is full.
     */
    private Flying add(Crop crop, FlyingState state, int owner, double x, double y)
    {
        Flying flying = null;
        if (count < SIZE)
        {
            flying = all[count];
            count++;
            final double side = Tuning.SHOT_RADIUS * 2.0;
            final long id = space.create(x, y, side, side);
            final Transformable place = space.getPlaces().getStaged(id);
            flying.start(id, crop, state, place, owner);
        }
        return flying;
    }
}
