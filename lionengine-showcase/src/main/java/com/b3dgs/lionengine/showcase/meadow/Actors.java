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
package com.b3dgs.lionengine.showcase.meadow;

import com.b3dgs.lionengine.camera.FollowLookup;
import com.b3dgs.lionengine.ecs.GameSystem;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.Gravity;
import com.b3dgs.lionengine.traits.GravitySystem;
import com.b3dgs.lionengine.traits.JumpSystem;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Lifetime;
import com.b3dgs.lionengine.traits.LifetimeSystem;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.TrackRider;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The world of one life and its objects: the fox, the monsters, the hearts and the den are objects of an ECS
 * {@link World}, made of the standard traits ({@link Transformable}, {@link Movable}, {@link Gravity},
 * {@link Jumpable}, {@link Collidable}, {@link Lifetime}) and of the game traits {@link Hero}, {@link Monster} and
 * {@link Item}, and of the props, the moving planks, the lifts and the crates, with the collision roles of ADR-0210,
 * and of the rigid bodies of {@link Physics}. The fox is also a {@link TrackRider}, which runs round the loops of the
 * level (ADR-0312).
 *
 * <p>
 * The standard systems run in their slots (ADR-0034): capture, jump (1000), gravity (2000), movement (3000), track
 * (3100) of the {@link Loops}, dynamics (3500) of the rigid bodies, collision (4000) against the solid tiles and the
 * one-way planks of the map and the rigid bodies, lifetime (5000); the stage adds its game systems between them. The
 * fox is in the collision layer {@link #HERO_LAYER} and meets the monsters and the items; the monsters and the items
 * meet the fox only. The props are in the layer {@link #PROP_LAYER}, which the fox and the monsters meet: a plank
 * (one-way platform) and a lift (solid) carry them, a crate (pushable) is pushed by them. Created again for each life,
 * so the level starts afresh.
 * </p>
 *
 * @since 11.0.0
 */
public final class Actors implements FollowLookup
{
    /** Collision layer of the fox. */
    public static final int HERO_LAYER = 1;
    /** Collision layer of the monsters. */
    public static final int MONSTER_LAYER = 2;
    /** Collision layer of the items. */
    static final int ITEM_LAYER = 4;
    /** Collision layer of the props. */
    public static final int PROP_LAYER = 8;
    /** Width of the den, in meters. */
    private static final double DEN_WIDTH = 2.0;
    /** Height of the den, in meters. */
    private static final double DEN_HEIGHT = 3.0;
    /** Side of a heart, in meters. */
    private static final double HEART_SIZE = 0.6;

    /** The world. */
    private final World world = new World();
    /** Positions. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** Velocities. */
    private final TraitStorage<Movable> movables = world.register(Movable.TYPE);
    /** Gravities. */
    private final TraitStorage<Gravity> gravities = world.register(Gravity.TYPE);
    /** Jumps and ground contacts. */
    private final TraitStorage<Jumpable> jumpables = world.register(Jumpable.TYPE);
    /** Contact boxes. */
    private final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
    /** Lifetimes of the defeated monsters. */
    private final TraitStorage<Lifetime> lifetimes = world.register(Lifetime.TYPE);
    /** The fox. */
    private final TraitStorage<Hero> heroes = world.register(Hero.TYPE);
    /** The monsters. */
    private final TraitStorage<Monster> monsters = world.register(Monster.TYPE);
    /** The items. */
    private final TraitStorage<Item> items = world.register(Item.TYPE);
    /** The props. */
    private final TraitStorage<Prop> props = world.register(Prop.TYPE);
    /** The monsters, in their creation order. */
    private final Query monsterQuery = world.createQuery(transformables, monsters);
    /** The items. */
    private final Query itemQuery = world.createQuery(transformables, items);
    /** The props. */
    private final Query propQuery = world.createQuery(transformables, props);
    /** The collision, for its pairs. */
    private final CollisionSystem collision;
    /** The loops. */
    private final Loops loops;
    /** The rigid bodies. */
    private final Physics physics;
    /** The fox. */
    private final long hero;

    /**
     * Creates the world, the standard systems and the fox.
     *
     * @param map The map: its solid tiles, also for the rigid bodies, its one-way planks and the slopes of its hills,
     *            which the fox and the monsters walk up and down (ADR-0268).
     * @param x The horizontal center of the fox, in meters.
     * @param y The bottom of the fox, in meters.
     */
    Actors(TileMap map, double x, double y)
    {
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(new JumpSystem(world, movables, jumpables), JumpSystem.SLOT);
        world.addSystem(new GravitySystem(world, movables, gravities), GravitySystem.SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        loops = Loops.attach(world, transformables, movables, collidables);
        collision = new CollisionSystem(world, transformables, collidables, movables, jumpables, map);
        collision.setPlatformQuery(map::queryPlatforms);
        collision.setSlopeQuery(map::querySlopes);
        world.addSystem(collision, CollisionSystem.SLOT);
        physics = Physics.attach(world, transformables, collidables, movables, collision, map);
        world.addSystem(new LifetimeSystem(world, lifetimes), LifetimeSystem.SLOT);
        final int heroMask = MONSTER_LAYER | ITEM_LAYER | PROP_LAYER;
        hero = addBody(x, y, Tuning.HERO_WIDTH, Tuning.HERO_HEIGHT, HERO_LAYER, heroMask, 0.0);
        heroes.add(hero);
        final Jumpable jumpable = jumpables.add(hero);
        jumpable.setImpulse(Tuning.JUMP_SPEED);
        jumpable.setVariableHeight(true);
        jumpable.setCutFactor(Tuning.JUMP_CUT);
        addGravity(hero);
        loops.addRider(hero);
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
     * Adds a loop, which the fox runs round from the next step.
     *
     * @param loop The loop of the level.
     */
    void addLoop(Level.Loop loop)
    {
        loops.add(loop);
    }

    /**
     * Creates a monster, at the next flush.
     *
     * @param kind The kind.
     * @param x The horizontal center, in meters.
     * @param y The bottom, in meters.
     * @return The ID of the monster, pending.
     */
    public long addMonster(Kind kind, double x, double y)
    {
        final double width = kind == Kind.BEE ? Tuning.BEE_WIDTH : Tuning.MONSTER_WIDTH;
        final double height = kind.isWalker() ? Tuning.WALKER_HEIGHT : Tuning.FLYER_HEIGHT;
        final double velocity = kind == Kind.BAT ? 0.0 : -kind.getSpeed();
        final long id = addBody(x, y, width, height, MONSTER_LAYER, HERO_LAYER | PROP_LAYER, velocity);
        monsters.add(id).spawn(kind, x, y + height / 2.0);
        if (kind.isWalker())
        {
            addGravity(id);
            jumpables.add(id);
        }
        return id;
    }

    /**
     * Creates a prop, at the next flush: a plank starts at the left end of its course, a lift at its bottom, going
     * back and forth at their speed; a crate stands on the bottom of its cell, under gravity.
     *
     * @param place The place of the prop in the level.
     */
    void addProp(Level.Placement place)
    {
        final PropKind kind = place.kind();
        final double width = kind.getWidth() > 0.0 ? kind.getWidth() : place.width();
        final double thickness = kind.getThickness();
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        final Movable movable = movables.add(id);
        final Prop prop = props.add(id);
        final boolean plank = kind == PropKind.PLANK;
        final double x = plank ? place.x() + width / 2.0 : place.x() + place.width() / 2.0;
        final double y = plank ? place.y() + place.height() - thickness / 2.0 : place.y() + thickness / 2.0;
        switch (kind)
        {
            case PLANK ->
            {
                prop.set(kind, x, place.x() + place.width() - width / 2.0);
                movable.setVelocity(kind.getSpeed(), 0.0);
            }
            case LIFT ->
            {
                prop.set(kind, y, place.y() + place.height() - thickness / 2.0);
                movable.setVelocity(0.0, kind.getSpeed());
            }
            default ->
            {
                prop.set(kind, 0.0, 0.0);
                addGravity(id);
                jumpables.add(id);
            }
        }
        transformable.setSize(width, thickness);
        transformable.setPosition(x, y);
        transformable.setPreviousPosition(x, y);
        final Collidable collidable = collidables.add(id);
        collidable.setSize(width, thickness);
        collidable.setLayer(PROP_LAYER);
        collidable.setMask(HERO_LAYER | MONSTER_LAYER);
        collidable.setRole(kind.getRole());
    }

    /**
     * Creates a heart, at the next flush.
     *
     * @param x The horizontal center, in meters.
     * @param y The bottom, in meters.
     */
    void addHeart(double x, double y)
    {
        addItem(x, y, HEART_SIZE, HEART_SIZE, false);
    }

    /**
     * Creates the den, at the next flush.
     *
     * @param x The horizontal center, in meters.
     * @param y The bottom, in meters.
     */
    void addGoal(double x, double y)
    {
        addItem(x, y, DEN_WIDTH, DEN_HEIGHT, true);
    }

    /**
     * Creates an item: a trigger box that meets the fox only.
     *
     * @param x The horizontal center, in meters.
     * @param y The bottom, in meters.
     * @param width The width, in meters.
     * @param height The height, in meters.
     * @param goal {@code true} for the den.
     */
    private void addItem(double x, double y, double width, double height, boolean goal)
    {
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setSize(width, height);
        transformable.setPosition(x, y + height / 2.0);
        transformable.setPreviousPosition(x, y + height / 2.0);
        final Collidable collidable = collidables.add(id);
        collidable.setSize(width, height);
        collidable.setTrigger(true);
        collidable.setLayer(ITEM_LAYER);
        collidable.setMask(HERO_LAYER);
        items.add(id).setGoal(goal);
    }

    /**
     * Creates a moving body.
     *
     * @param x The horizontal center, in meters.
     * @param y The bottom, in meters.
     * @param width The width, in meters.
     * @param height The height, in meters.
     * @param layer The collision layer.
     * @param mask The layers it meets.
     * @param velocityX The horizontal velocity, in meters per second.
     * @return The object.
     */
    private long addBody(double x, double y, double width, double height, int layer, int mask, double velocityX)
    {
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setSize(width, height);
        transformable.setPosition(x, y + height / 2.0);
        transformable.setPreviousPosition(x, y + height / 2.0);
        movables.add(id).setVelocity(velocityX, 0.0);
        final Collidable collidable = collidables.add(id);
        collidable.setSize(width, height);
        collidable.setLayer(layer);
        collidable.setMask(mask);
        return id;
    }

    /**
     * Gives an object the gravity of the game.
     *
     * @param id The object.
     */
    void addGravity(long id)
    {
        final Gravity gravity = gravities.add(id);
        gravity.setAcceleration(Tuning.GRAVITY);
        gravity.setTerminalVelocity(Tuning.TERMINAL_SPEED);
    }

    /**
     * Removes an object after a time.
     *
     * @param id The object.
     * @param seconds The time, in seconds.
     */
    void expire(long id, double seconds)
    {
        lifetimes.add(id).setDuration(seconds);
    }

    @Override
    public boolean locate(long key, double[] position)
    {
        final boolean found = world.isAlive(key) && transformables.has(key);
        if (found)
        {
            position[0] = transformables.get(key).getX();
            position[1] = transformables.get(key).getY();
        }
        return found;
    }

    /**
     * Returns the world.
     *
     * @return The world.
     */
    public World getWorld()
    {
        return world;
    }

    /**
     * Returns the fox.
     *
     * @return The object.
     */
    public long getHero()
    {
        return hero;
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
     * Returns the rigid bodies.
     *
     * @return The physics of the world.
     */
    public Physics getPhysics()
    {
        return physics;
    }

    /**
     * Returns the positions.
     *
     * @return The storage.
     */
    public TraitStorage<Transformable> getTransformables()
    {
        return transformables;
    }

    /**
     * Returns the velocities.
     *
     * @return The storage.
     */
    public TraitStorage<Movable> getMovables()
    {
        return movables;
    }

    /**
     * Returns the jumps.
     *
     * @return The storage.
     */
    public TraitStorage<Jumpable> getJumpables()
    {
        return jumpables;
    }

    /**
     * Returns the contact boxes.
     *
     * @return The storage.
     */
    public TraitStorage<Collidable> getCollidables()
    {
        return collidables;
    }

    /**
     * Returns the fox trait.
     *
     * @return The storage.
     */
    public TraitStorage<Hero> getHeroes()
    {
        return heroes;
    }

    /**
     * Returns the monsters.
     *
     * @return The storage.
     */
    public TraitStorage<Monster> getMonsters()
    {
        return monsters;
    }

    /**
     * Returns the items.
     *
     * @return The storage.
     */
    public TraitStorage<Item> getItems()
    {
        return items;
    }

    /**
     * Returns the props.
     *
     * @return The storage.
     */
    public TraitStorage<Prop> getProps()
    {
        return props;
    }

    /**
     * Returns the rider of the fox on the loops.
     *
     * @return The track rider of the fox.
     */
    public TrackRider getRider()
    {
        return loops.getRider(hero);
    }

    /**
     * Tells whether the fox is on a loop in this step: it rides one, or rode one when the step started and left it in
     * the step. The fox left on the floor at an end of a loop stands on it without moving into it, so the collisions
     * ground it from the next step only (ADR-0312); the step it leaves is drawn and dusted as one of the loop.
     *
     * @return {@code true} if the fox rides a loop or left one in this step.
     */
    public boolean isOnLoop()
    {
        return loops.getRider(hero).isRiding() || heroes.get(hero).isLooping();
    }

    /**
     * Returns the query of the props.
     *
     * @return The query.
     */
    public Query getPropQuery()
    {
        return propQuery;
    }

    /**
     * Returns the query of the monsters.
     *
     * @return The query.
     */
    public Query getMonsterQuery()
    {
        return monsterQuery;
    }

    /**
     * Returns the query of the items.
     *
     * @return The query.
     */
    public Query getItemQuery()
    {
        return itemQuery;
    }
}
