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
package com.b3dgs.lionengine.showcase.nebula;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.ecs.GameSystem;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.ecs.WorldConfig;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.Lifetime;
import com.b3dgs.lionengine.traits.LifetimeSystem;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The world of one flight and its objects: the moth, its bolts, the foes, their orbs, the sparks and the weapon pickups
 * are objects of an ECS {@link World}, made of the standard traits ({@link Transformable}, {@link Movable},
 * {@link Collidable}, {@link Lifetime}) and of the game traits {@link Foe} and {@link Shot}.
 *
 * <p>
 * The standard systems run in their slots (ADR-0034): capture, movement (3000), collision (4000), which only finds the
 * boxes that overlap, and lifetime (5000), which removes the bolts, the orbs, the sparks and the pickups once their
 * time is over; the stage adds its game systems between them. Each object is in one collision layer and meets the
 * layers of its mask: the moth meets the foes, the orbs, the sparks and the pickups, a bolt meets the foes. A bolt is
 * swept (ADR-0210): it meets a foe it crosses between two steps, whatever the length of the step. The random
 * generator of the world, seeded at its creation, draws the waves, so a flight is the same for the same seed on every
 * platform. Created again for each flight.
 * </p>
 *
 * @since 11.0.0
 */
public final class Sky
{
    /** Collision layer of the moth. */
    static final int MOTH_LAYER = 1;
    /** Collision layer of the bolts. */
    public static final int BOLT_LAYER = 1 << 1;
    /** Collision layer of the foes. */
    static final int FOE_LAYER = 1 << 2;
    /** Collision layer of the orbs. */
    public static final int ORB_LAYER = 1 << 3;
    /** Collision layer of the sparks. */
    static final int SPARK_LAYER = 1 << 4;
    /** Collision layer of the weapon pickups. */
    public static final int PICKUP_LAYER = 1 << 5;

    /** The world. */
    private final World world;
    /** Positions. */
    private final TraitStorage<Transformable> transformables;
    /** Velocities. */
    private final TraitStorage<Movable> movables;
    /** Contact boxes. */
    private final TraitStorage<Collidable> collidables;
    /** Lifetimes of the bolts, the orbs, the sparks and the pickups. */
    private final TraitStorage<Lifetime> lifetimes;
    /** The foes. */
    private final TraitStorage<Foe> foes;
    /** The weapons of the bullets and of the pickups. */
    private final TraitStorage<Shot> shots;
    /** The foes, in their creation order. */
    private final Query foeQuery;
    /** The bolts, the orbs, the sparks and the pickups: the objects with a lifetime. */
    private final Query shotQuery;
    /** The collision, for its pairs. */
    private final CollisionSystem collision;
    /** The moth. */
    private final long moth;

    /**
     * Creates the world, the standard systems and the moth.
     *
     * @param seed The seed of the random generator of the world.
     */
    Sky(long seed)
    {
        world = new World(new WorldConfig(WorldConfig.DEFAULT_OBJECT_CAPACITY,
                                          WorldConfig.DEFAULT_TRAIT_CAPACITY,
                                          seed));
        transformables = world.register(Transformable.TYPE);
        movables = world.register(Movable.TYPE);
        collidables = world.register(Collidable.TYPE);
        lifetimes = world.register(Lifetime.TYPE);
        foes = world.register(Foe.TYPE);
        shots = world.register(Shot.TYPE);
        foeQuery = world.createQuery(transformables, foes);
        shotQuery = world.createQuery(transformables, lifetimes);
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        collision = new CollisionSystem(world, transformables, collidables);
        world.addSystem(collision, CollisionSystem.SLOT);
        world.addSystem(new LifetimeSystem(world, lifetimes), LifetimeSystem.SLOT);
        moth = place(Tuning.START_X, Tuning.HEIGHT / 2.0, Tuning.MOTH_WIDTH, Tuning.MOTH_HEIGHT);
        movables.add(moth);
        box(moth,
            Tuning.MOTH_WIDTH,
            Tuning.MOTH_HEIGHT,
            MOTH_LAYER,
            FOE_LAYER | ORB_LAYER | SPARK_LAYER | PICKUP_LAYER);
        world.flush();
    }

    /**
     * Adds a game system.
     *
     * @param system The system.
     * @param slot The slot.
     */
    void addSystem(GameSystem system, int slot)
    {
        world.addSystem(system, slot);
    }

    /**
     * Creates a foe, at the next flush.
     *
     * @param kind The kind.
     * @param x The horizontal center, in meters.
     * @param y The vertical center, in meters.
     * @param velocityX The horizontal velocity, in meters per second.
     * @param velocityY The vertical velocity, in meters per second.
     * @return The trait of the foe, to set up.
     */
    public Foe addFoe(Kind kind, double x, double y, double velocityX, double velocityY)
    {
        final long id = place(x, y, kind.getSize(), kind.getSize());
        movables.add(id).setVelocity(velocityX, velocityY);
        box(id, kind.getSize(), kind.getSize(), FOE_LAYER, MOTH_LAYER | BOLT_LAYER);
        final Foe foe = foes.add(id);
        foe.spawn(kind);
        return foe;
    }

    /**
     * Creates a bullet of the moth, at the next flush: a swept box, which meets the foes it crosses within a step.
     *
     * @param x The horizontal center, in meters.
     * @param y The vertical center, in meters.
     * @param weapon The weapon it comes from, which gives its size, its life and its damage.
     * @param velocityX The horizontal velocity, in meters per second.
     * @param velocityY The vertical velocity, in meters per second.
     */
    void addBolt(double x, double y, Weapon weapon, double velocityX, double velocityY)
    {
        final long id = place(x, y, weapon.getWidth(), Tuning.BOLT_HEIGHT);
        movables.add(id).setVelocity(velocityX, velocityY);
        box(id, weapon.getWidth(), Tuning.BOLT_HEIGHT, BOLT_LAYER, FOE_LAYER).setSwept(true);
        lifetimes.add(id).setDuration(weapon.getLife());
        shots.add(id).setWeapon(weapon);
    }

    /**
     * Creates an orb of a wasp, at the next flush.
     *
     * @param x The horizontal center, in meters.
     * @param y The vertical center, in meters.
     * @param velocityX The horizontal velocity, in meters per second.
     * @param velocityY The vertical velocity, in meters per second.
     */
    void addOrb(double x, double y, double velocityX, double velocityY)
    {
        final long id = place(x, y, Tuning.ORB_SIZE, Tuning.ORB_SIZE);
        movables.add(id).setVelocity(velocityX, velocityY);
        box(id, Tuning.ORB_SIZE, Tuning.ORB_SIZE, ORB_LAYER, MOTH_LAYER);
        lifetimes.add(id).setDuration(Tuning.ORB_LIFE);
    }

    /**
     * Creates a spark, at the next flush.
     *
     * @param x The horizontal center, in meters.
     * @param y The vertical center, in meters.
     */
    public void addSpark(double x, double y)
    {
        final long id = place(x, y, Tuning.SPARK_SIZE, Tuning.SPARK_SIZE);
        movables.add(id).setVelocity(-Tuning.SPARK_SPEED, 0.0);
        box(id, Tuning.SPARK_SIZE, Tuning.SPARK_SIZE, SPARK_LAYER, MOTH_LAYER);
        lifetimes.add(id).setDuration(Tuning.SPARK_LIFE);
    }

    /**
     * Creates the pickup of a weapon, at the next flush: it drifts to the left and the moth takes it by touching it.
     *
     * @param x The horizontal center, in meters.
     * @param y The vertical center, in meters.
     * @param weapon The weapon it hands over.
     */
    public void addPickup(double x, double y, Weapon weapon)
    {
        final long id = place(x, y, Tuning.PICKUP_SIZE, Tuning.PICKUP_SIZE);
        movables.add(id).setVelocity(-Tuning.PICKUP_SPEED, 0.0);
        box(id, Tuning.PICKUP_SIZE, Tuning.PICKUP_SIZE, PICKUP_LAYER, MOTH_LAYER);
        lifetimes.add(id).setDuration(Tuning.PICKUP_LIFE);
        shots.add(id).setWeapon(weapon);
    }

    /**
     * Creates an object at a position, at the next flush.
     *
     * @param x The horizontal center, in meters.
     * @param y The vertical center, in meters.
     * @param width The width, in meters.
     * @param height The height, in meters.
     * @return The object.
     */
    private long place(double x, double y, double width, double height)
    {
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setSize(width, height);
        transformable.setPosition(x, y);
        transformable.setPreviousPosition(x, y);
        return id;
    }

    /**
     * Gives an object its contact box, in a collision layer, meeting the layers of a mask; every box is a trigger,
     * nothing is pushed.
     *
     * @param id The object, created in this step.
     * @param width The width, in meters.
     * @param height The height, in meters.
     * @param layer The layer.
     * @param mask The layers it meets.
     * @return The contact box, to set up further.
     */
    private Collidable box(long id, double width, double height, int layer, int mask)
    {
        final Collidable collidable = collidables.add(id);
        collidable.setSize(width, height);
        collidable.setTrigger(true);
        collidable.setLayer(layer);
        collidable.setMask(mask);
        return collidable;
    }

    /**
     * Removes an object, at the next flush.
     *
     * @param id The object.
     */
    void remove(long id)
    {
        world.remove(id);
    }

    /**
     * Runs one step of the world.
     *
     * @param seconds The time of the step, in seconds.
     */
    void update(double seconds)
    {
        world.update(seconds);
    }

    /**
     * Returns the random generator of the world.
     *
     * @return The generator, seeded at the creation of the world.
     */
    RandomSource getRandom()
    {
        return world.getRandomSource();
    }

    /**
     * Returns the moth.
     *
     * @return The object.
     */
    public long getMoth()
    {
        return moth;
    }

    /**
     * Returns the position of the moth.
     *
     * @return Its position.
     */
    public Transformable getMothPosition()
    {
        return transformables.get(moth);
    }

    /**
     * Returns the position of an object.
     *
     * @param id The object.
     * @return Its position.
     */
    public Transformable getPosition(long id)
    {
        return transformables.get(id);
    }

    /**
     * Returns the velocity of an object.
     *
     * @param id The object.
     * @return Its velocity.
     */
    public Movable getMotion(long id)
    {
        return movables.get(id);
    }

    /**
     * Returns the collision layer of an object.
     *
     * @param id The object.
     * @return The layer.
     */
    public int getLayer(long id)
    {
        return collidables.get(id).getLayer();
    }

    /**
     * Returns the foe trait of an object.
     *
     * @param id The object, a foe.
     * @return Its trait.
     */
    public Foe getFoe(long id)
    {
        return foes.get(id);
    }

    /**
     * Returns the weapon of a bullet or of a pickup.
     *
     * @param id The object, a bullet of the moth or a pickup.
     * @return Its weapon.
     */
    public Weapon getWeapon(long id)
    {
        return shots.get(id).getWeapon();
    }

    /**
     * Returns the collision system, for the pairs of the step.
     *
     * @return The system.
     */
    CollisionSystem getCollision()
    {
        return collision;
    }

    /**
     * Returns the query of the foes.
     *
     * @return The query.
     */
    public Query getFoeQuery()
    {
        return foeQuery;
    }

    /**
     * Returns the query of the bolts, the orbs, the sparks and the pickups.
     *
     * @return The query.
     */
    public Query getShotQuery()
    {
        return shotQuery;
    }
}
