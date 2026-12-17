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
import com.b3dgs.lionengine.physics.Box;

/**
 * Standard system {@code Projectile}: fires the {@link Projectile}s straight or aimed, ends each one on the first
 * object it hits, on a solid tile or at the end of its life, reports its end with the id of its effect, and removes it
 * (REQ-STD-025, ADR-0428).
 *
 * <p>
 * <b>Firing</b>, operations called by the game between steps or from a system, on an alive object having a
 * {@link Transformable}, a {@link Movable} and a {@link Projectile} with a speed:
 * {@link #fire(long, double, double)} sets its velocity to its speed along a direction, normalized;
 * {@link #aim(long, double, double)} sets it toward a point from its position: for a projectile not
 * {@link Projectile#isAimed() aimed} or without gravity, its speed straight at the point; for an aimed one under the
 * acceleration of its {@link Gravity}, the lower of the two arcs at its speed that pass through the point, and when
 * the point is out of reach at that speed, the arc of 45 degrees toward it (ADR-0428 decision 2); a point straight
 * above or under is shot straight at, or straight up against the gravity when out of reach. The arc is that of a
 * constant acceleration; the steps of {@link GravitySystem} and {@link MovementSystem} follow it within the error of
 * their integration. The {@link Movable#getMaxSpeed()} of the projectile must allow its speed.
 * </p>
 *
 * <p>
 * <b>The end</b>, at most once per projectile, checked at each step after the collision for each object having a
 * {@link Transformable}, a {@link Movable} and a {@link Projectile}, the first of:
 * </p>
 * <ol>
 * <li>{@link ProjectileEnd#HIT_OBJECT}: an enter pair of the collision of the step with another object (the pairs
 * keep the objects whose layers and masks accept each other); of several, the lowest ID;</li>
 * <li>{@link ProjectileEnd#HIT_TILE}: a contact with a solid tile in the step, of the push-out or of the sweep, when
 * {@link Projectile#isHittingTiles()};</li>
 * <li>{@link ProjectileEnd#EXPIRED}: its {@link Lifetime} ends in the step, its duration less the step at or under
 * {@code 0}, as {@link LifetimeSystem} counts it.</li>
 * </ol>
 *
 * <p>
 * The ends are reported to the listeners ({@link #addListener(ProjectileListener)}) in ascending ID of the
 * projectiles, with the position of the projectile at its end, the object hit or {@link #NO_OBJECT} and its effect id;
 * then the projectile is removed with {@link World#remove(long)}, at the flush that ends the step. The game creates
 * the effect (ADR-0428 decision 1).
 * </p>
 *
 * <p>
 * <b>With the collision</b>: the system learns the hits and the contacts of the step as a {@link CollisionListener}
 * and a {@link TileContactListener} of the collision system of the world; the game adds it as both, once
 * ({@code collision.addListener(projectiles)}, {@code collision.addTileContactListener(projectiles)}). The collision
 * reports the tile contacts of its movers only: a projectile ended by the tiles has a {@link Collidable} that is not a
 * trigger. A projectile that the tiles do not end is still stopped by them, as any mover, when the collision has the
 * solid shapes of the tiles.
 * </p>
 *
 * <p>
 * Units: meters, seconds, meters per second, meters per second squared. Determinism: the ends depend only on the
 * pairs, the contacts, the lifetimes and the IDs, never on the iteration order of the query, rendering or a frontend;
 * an aim uses only {@code sqrt}, the same on every platform.
 * </p>
 *
 * <p>
 * Slot: {@value #SLOT} (ADR-0034), after {@link CollisionSystem} ({@value CollisionSystem#SLOT}), so that it sees the
 * pairs and the contacts of the step, and before {@link LifetimeSystem} ({@value LifetimeSystem#SLOT}), so that it
 * sees a projectile whose life ends before its removal.
 * </p>
 *
 * <p>
 * Preconditions: the storages are the ones {@link World#register(com.b3dgs.lionengine.ecs.TraitType)} returned in the
 * given world; the system is added to that world only, with {@link World#addSystem(GameSystem, int)} and
 * {@link #SLOT}. It creates one query at construction and allocates nothing per step once its buffer fits the
 * projectiles ending in one step; its listeners are kept in a list that grows. Runtime thread only; it owns nothing to
 * close.
 * </p>
 *
 * @since 11.0.0
 */
public final class ProjectileSystem implements GameSystem, CollisionListener, TileContactListener
{
    /** The slot of the system (ADR-0034). */
    public static final int SLOT = 4500;
    /** No object hit. */
    public static final long NO_OBJECT = ObjectRayCaster.NO_OBJECT;

    /** Ends and listeners before the first growth. */
    private static final int CAPACITY = 8;
    /** Error: an object without the traits of a projectile. */
    private static final String ERROR_NOT_PROJECTILE = "Not a projectile with a position and a velocity: ";

    /** The world. */
    private final World world;
    /** The positions. */
    private final TraitStorage<Transformable> transformables;
    /** The velocities. */
    private final TraitStorage<Movable> movables;
    /** The gravities. */
    private final TraitStorage<Gravity> gravities;
    /** The lifetimes. */
    private final TraitStorage<Lifetime> lifetimes;
    /** The projectiles. */
    private final TraitStorage<Projectile> projectiles;
    /** The projectiles of the query. */
    private final Query query;
    /** The projectiles, by index of the query. */
    private final TraitReader<Projectile> reader;
    /** The projectiles ending in the step. */
    private long[] ended = new long[CAPACITY];
    /** The positions moved with the ends by the sort, unused. */
    private int[] positions = new int[CAPACITY];
    /** The listeners. */
    private ProjectileListener[] listeners = new ProjectileListener[CAPACITY];
    /** Number of listeners. */
    private int listenerCount;

    /**
     * Creates the system, without listener.
     *
     * @param world The world the system is added to.
     * @param transformables The storage of {@link Transformable#TYPE} in the world.
     * @param movables The storage of {@link Movable#TYPE} in the world.
     * @param gravities The storage of {@link Gravity#TYPE} in the world, whose acceleration an aimed shot follows; a
     *            projectile needs no {@link Gravity}.
     * @param lifetimes The storage of {@link Lifetime#TYPE} in the world, whose end ends a projectile; a projectile
     *            needs no {@link Lifetime}.
     * @param projectiles The storage of {@link Projectile#TYPE} in the world.
     * @throws IllegalArgumentException If an argument is {@code null}, or a storage belongs to another world.
     * @throws IllegalStateException If called during a flush, or if the world failed.
     */
    public ProjectileSystem(World world,
                            TraitStorage<Transformable> transformables,
                            TraitStorage<Movable> movables,
                            TraitStorage<Gravity> gravities,
                            TraitStorage<Lifetime> lifetimes,
                            TraitStorage<Projectile> projectiles)
    {
        MovementSystem.check(world, transformables, "Transformable");
        MovementSystem.check(world, movables, "Movable");
        MovementSystem.check(world, gravities, "Gravity");
        MovementSystem.check(world, lifetimes, "Lifetime");
        MovementSystem.check(world, projectiles, "Projectile");
        this.world = world;
        this.transformables = transformables;
        this.movables = movables;
        this.gravities = gravities;
        this.lifetimes = lifetimes;
        this.projectiles = projectiles;
        query = world.createQuery(transformables, movables, projectiles);
        reader = projectiles.createReader(query);
    }

    /**
     * Returns the projectiles.
     *
     * @return The query of the objects having a {@link Transformable}, a {@link Movable} and a {@link Projectile}.
     */
    public Query getQuery()
    {
        return query;
    }

    /**
     * Fires a projectile along a direction: its velocity is its speed along the direction, normalized.
     *
     * @param id The ID of an alive object having a {@link Transformable}, a {@link Movable} and a {@link Projectile}.
     * @param dx The horizontal part of the direction, any length but zero.
     * @param dy The vertical part of the direction, Y up.
     * @throws IllegalArgumentException If the ID is stale, never named an object of the world, or the object misses
     *             one of the traits; or the direction is zero or not finite.
     * @throws IllegalStateException If the object is pending, or its speed is not set.
     */
    public void fire(long id, double dx, double dy)
    {
        final Projectile projectile = getProjectile(id);
        ProjectileAim.fire(movables.get(id), projectile.getSpeed(), dx, dy);
    }

    /**
     * Fires a projectile at a point from its position: aimed under its gravity, the lower arc at its speed through the
     * point, or the arc of 45 degrees toward it when out of reach; not aimed or without gravity, straight at it.
     *
     * @param id The ID of an alive object having a {@link Transformable}, a {@link Movable} and a {@link Projectile}.
     * @param x The horizontal position of the point, in meters.
     * @param y The vertical position of the point, in meters, Y up.
     * @throws IllegalArgumentException If the ID is stale, never named an object of the world, or the object misses
     *             one of the traits; or the point is the position of the projectile or not finite.
     * @throws IllegalStateException If the object is pending, or its speed is not set.
     */
    public void aim(long id, double x, double y)
    {
        final Projectile projectile = getProjectile(id);
        final Transformable transformable = transformables.get(id);
        final double dx = x - transformable.getX();
        final double dy = y - transformable.getY();
        final Movable movable = movables.get(id);
        if (projectile.isAimed() && gravities.has(id))
        {
            ProjectileAim.aim(movable, projectile.getSpeed(), dx, dy, gravities.get(id).getAcceleration());
        }
        else
        {
            ProjectileAim.fire(movable, projectile.getSpeed(), dx, dy);
        }
    }

    /**
     * Adds a listener of the ends.
     *
     * @param listener The listener, not {@code null}, not added yet.
     * @throws IllegalArgumentException If the listener is {@code null} or already added.
     */
    public void addListener(ProjectileListener listener)
    {
        if (listener == null || indexOf(listener) >= 0)
        {
            throw new IllegalArgumentException("Projectile listener null or already added");
        }
        if (listenerCount == listeners.length)
        {
            final ProjectileListener[] grown = new ProjectileListener[listeners.length * 2];
            System.arraycopy(listeners, 0, grown, 0, listenerCount);
            listeners = grown;
        }
        listeners[listenerCount] = listener;
        listenerCount++;
    }

    /**
     * Removes a listener of the ends; nothing happens for a listener not added.
     *
     * @param listener The listener.
     */
    public void removeListener(ProjectileListener listener)
    {
        final int index = indexOf(listener);
        if (index >= 0)
        {
            System.arraycopy(listeners, index + 1, listeners, index, listenerCount - index - 1);
            listenerCount--;
            listeners[listenerCount] = null;
        }
    }

    /**
     * Records the hit of a projectile by an enter pair of the collision; called by the collision system.
     *
     * @param objectA The lower object ID.
     * @param objectB The higher object ID.
     */
    @Override
    public void onEnter(long objectA, long objectB)
    {
        hit(objectA, objectB);
        hit(objectB, objectA);
    }

    /**
     * Records the contact of a projectile with a solid tile; called by the collision system.
     *
     * @param object The object stopped.
     * @param side The side of the object, unused: any side ends a projectile.
     * @param shape The solid shape met, unused.
     */
    @Override
    public void onTileContact(long object, TileSide side, Box shape)
    {
        if (projectiles.has(object))
        {
            projectiles.get(object).touch();
        }
    }

    /**
     * Ends the projectiles that hit an object, touched a solid tile or reach the end of their life in the step,
     * reports their ends in ascending ID and requests their removal.
     *
     * @param stepSeconds The constant step, in seconds, positive and finite (ADR-0017).
     */
    @Override
    public void update(double stepSeconds)
    {
        final int count = query.getCount();
        int endCount = 0;
        for (int i = 0; i < count; i++)
        {
            final long id = query.getId(i);
            final Projectile projectile = reader.get(i);
            if (projectile.getEnd(isExpiring(id, stepSeconds)) == null)
            {
                projectile.clearStep();
            }
            else
            {
                if (endCount == ended.length)
                {
                    grow();
                }
                ended[endCount] = id;
                endCount++;
            }
        }
        HeapSort.sort(ended, positions, endCount);
        for (int i = 0; i < endCount; i++)
        {
            end(ended[i], stepSeconds);
        }
    }

    /**
     * Returns the projectile trait of an object, checked.
     *
     * @param id The ID of the object.
     * @return The trait, with a speed.
     * @throws IllegalArgumentException If the object misses one of the traits of a projectile.
     * @throws IllegalStateException If the speed is not set.
     */
    private Projectile getProjectile(long id)
    {
        if (!projectiles.has(id) || !movables.has(id) || !transformables.has(id))
        {
            throw new IllegalArgumentException(ERROR_NOT_PROJECTILE + id);
        }
        final Projectile projectile = projectiles.get(id);
        if (Double.compare(projectile.getSpeed(), 0.0) == 0)
        {
            throw new IllegalStateException("Speed of the projectile not set: " + id);
        }
        return projectile;
    }

    /**
     * Records the hit of an object if it is a projectile.
     *
     * @param object The object.
     * @param other The other object of the pair.
     */
    private void hit(long object, long other)
    {
        if (projectiles.has(object))
        {
            projectiles.get(object).hit(other);
        }
    }

    /**
     * Tells whether the life of a projectile ends in the step.
     *
     * @param id The ID of the projectile.
     * @param stepSeconds The step, in seconds.
     * @return {@code true} if it has a {@link Lifetime} whose duration less the step is at or under {@code 0}.
     */
    private boolean isExpiring(long id, double stepSeconds)
    {
        return lifetimes.has(id) && lifetimes.get(id).getDuration() - stepSeconds <= 0.0;
    }

    /**
     * Reports the end of a projectile and requests its removal.
     *
     * @param id The ID of the projectile.
     * @param stepSeconds The step, in seconds.
     */
    private void end(long id, double stepSeconds)
    {
        final Projectile projectile = projectiles.get(id);
        final ProjectileEnd end = projectile.getEnd(isExpiring(id, stepSeconds));
        final Transformable transformable = transformables.get(id);
        final long other = projectile.getHit();
        final double x = transformable.getX();
        final double y = transformable.getY();
        final String effect = projectile.getEffect();
        projectile.clearStep();
        for (int i = 0; i < listenerCount; i++)
        {
            listeners[i].onEnd(id, end, x, y, other, effect);
        }
        world.remove(id);
    }

    /**
     * Doubles the buffer of the ends.
     */
    private void grow()
    {
        final long[] grownEnds = new long[ended.length * 2];
        System.arraycopy(ended, 0, grownEnds, 0, ended.length);
        ended = grownEnds;
        positions = new int[grownEnds.length];
    }

    /**
     * Returns the index of a listener.
     *
     * @param listener The listener.
     * @return The index, {@code -1} if not added.
     */
    private int indexOf(ProjectileListener listener)
    {
        int index = -1;
        for (int i = 0; i < listenerCount && index < 0; i++)
        {
            if (listeners[i] == listener)
            {
                index = i;
            }
        }
        return index;
    }
}
