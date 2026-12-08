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
package com.b3dgs.lionengine.showcase.hollow;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.camera.FollowLookup;
import com.b3dgs.lionengine.ecs.GameSystem;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.ecs.WorldConfig;
import com.b3dgs.lionengine.inventory.Item;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Lifetime;
import com.b3dgs.lionengine.traits.LifetimeSystem;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.Steerer;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The objects of a hunt, in an ECS world: the soldier, the monsters and the items on the ground.
 *
 * <p>
 * A walker (the soldier or a monster) has a position, a velocity, a box at its feet of {@value Tuning#BODY_WIDTH} by
 * {@value Tuning#BODY_HEIGHT} m and a {@link Fighter}; the standard collision pushes it out of the solid tiles of the
 * layer of the things, the only way a walker is stopped: walkers cross each other, and blows are measured by
 * distance, so the boxes accept no pair. A monster has a {@link Monster} and a {@link Steerer} too, through which its
 * mind walks by the steering of the engine. An item on the ground has a position and a {@link Loot}. Each step runs the
 * standard systems in their slots: the capture of the positions, the minds of the monsters (added by the rules, at
 * {@value MonsterSystem#SLOT}), the movement, the collision and the lifetimes that remove the slain.
 * </p>
 */
final class Realm implements FollowLookup
{
    /** The world. */
    private final World world;
    /** Positions. */
    private final TraitStorage<Transformable> transformables;
    /** Velocities. */
    private final TraitStorage<Movable> movables;
    /** Boxes at the feet of the walkers. */
    private final TraitStorage<Collidable> collidables;
    /** Lifetimes of the slain monsters. */
    private final TraitStorage<Lifetime> lifetimes;
    /** The fighters. */
    private final TraitStorage<Fighter> fighters;
    /** The monsters. */
    private final TraitStorage<Monster> monsters;
    /** The steering of the monsters. */
    private final TraitStorage<Steerer> steerers;
    /** The items on the ground. */
    private final TraitStorage<Loot> loots;
    /** The monsters, in their creation order. */
    private final Query monsterQuery;
    /** The items on the ground. */
    private final Query lootQuery;
    /** The soldier. */
    private final long soldier;
    /** The ground of the hunt. */
    private final Field field;

    /**
     * Creates the world with the soldier at the start of the level.
     *
     * @param level The level: its solid tiles, the trunks of its trees and its barrels stop the walkers.
     * @param seed The seed of the random source of the world.
     */
    Realm(Level level, long seed)
    {
        world = new World(new WorldConfig(WorldConfig.DEFAULT_OBJECT_CAPACITY,
                                          WorldConfig.DEFAULT_TRAIT_CAPACITY,
                                          seed));
        transformables = world.register(Transformable.TYPE);
        movables = world.register(Movable.TYPE);
        collidables = world.register(Collidable.TYPE);
        lifetimes = world.register(Lifetime.TYPE);
        fighters = world.register(Fighter.TYPE);
        monsters = world.register(Monster.TYPE);
        steerers = world.register(Steerer.TYPE);
        loots = world.register(Loot.TYPE);
        final TraitStorage<Jumpable> jumpables = world.register(Jumpable.TYPE);
        field = new Field(level);
        monsterQuery = world.createQuery(transformables, monsters);
        lootQuery = world.createQuery(transformables, loots);
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        world.addSystem(new CollisionSystem(world, transformables, collidables, movables, jumpables, field),
                        CollisionSystem.SLOT);
        world.addSystem(new LifetimeSystem(world, lifetimes), LifetimeSystem.SLOT);
        soldier = addWalker(level.getStartX(), level.getStartY(), false, Tuning.MAX_HEALTH);
        world.flush();
    }

    /**
     * Adds a system of the game.
     *
     * @param system The system.
     * @param slot Its slot.
     */
    void addSystem(GameSystem system, int slot)
    {
        world.addSystem(system, slot);
    }

    /**
     * Adds a monster.
     *
     * @param kind Its kind.
     * @param x The horizontal coordinate of its feet, in meters.
     * @param y The vertical coordinate of its feet, in meters.
     * @param rest The time it rests before its first walk, in seconds.
     */
    void addMonster(Kind kind, double x, double y, double rest)
    {
        final long id = addWalker(x, y, kind.isHeavy(), kind.getHealth());
        monsters.add(id).spawn(kind, rest);
        steerers.add(id);
    }

    /**
     * Lays an item on the ground.
     *
     * @param item The item, in no inventory and no slot.
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     * @param byHand {@code true} if the soldier left it there.
     */
    void addLoot(Item item, double x, double y, boolean byHand)
    {
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(x, y);
        transformable.setPreviousPosition(x, y);
        loots.add(id).lay(item, byHand);
    }

    /**
     * Adds a walker.
     *
     * @param x The horizontal coordinate of its feet, in meters.
     * @param y The vertical coordinate of its feet, in meters.
     * @param heavy {@code true} for a heavy walker: a wider body, and no blow throws it back.
     * @param health Its health.
     * @return Its id.
     */
    private long addWalker(double x, double y, boolean heavy, int health)
    {
        final double width = heavy ? Tuning.HEAVY_WIDTH : Tuning.BODY_WIDTH;
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setSize(width, Tuning.BODY_HEIGHT);
        transformable.setPosition(x, y);
        transformable.setPreviousPosition(x, y);
        movables.add(id);
        final Collidable collidable = collidables.add(id);
        collidable.setSize(width, Tuning.BODY_HEIGHT);
        collidable.setMask(0);
        final Fighter fighter = fighters.add(id);
        fighter.spawn(health);
        fighter.setSteady(heavy);
        return id;
    }

    /**
     * Leaves a slain monster lying for {@value Tuning#CORPSE_TIME} s, then removes it.
     *
     * @param id The monster.
     */
    void bury(long id)
    {
        movables.get(id).setVelocity(0.0, 0.0);
        lifetimes.add(id).setDuration(Tuning.CORPSE_TIME);
    }

    /**
     * Removes an object at the end of the step.
     *
     * @param id The object.
     */
    void remove(long id)
    {
        world.remove(id);
    }

    /**
     * Advances the world by one step.
     *
     * @param seconds The step, in seconds.
     */
    void update(double seconds)
    {
        world.update(seconds);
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
     * Returns the random source of the world.
     *
     * @return The random source.
     */
    RandomSource getRandom()
    {
        return world.getRandomSource();
    }

    /**
     * Returns the ground of the hunt.
     *
     * @return The cells and the props, as the hunt left them.
     */
    Field getField()
    {
        return field;
    }

    /**
     * Returns the soldier.
     *
     * @return Its id.
     */
    long getSoldier()
    {
        return soldier;
    }

    /**
     * Returns the position of an object.
     *
     * @param id The object.
     * @return Its position.
     */
    Transformable getPosition(long id)
    {
        return transformables.get(id);
    }

    /**
     * Returns the velocity of a walker.
     *
     * @param id The walker.
     * @return Its velocity.
     */
    Movable getMotion(long id)
    {
        return movables.get(id);
    }

    /**
     * Returns the fighter of a walker.
     *
     * @param id The walker.
     * @return Its fighter.
     */
    Fighter getFighter(long id)
    {
        return fighters.get(id);
    }

    /**
     * Returns the monster of an object.
     *
     * @param id The monster.
     * @return Its trait.
     */
    Monster getMonster(long id)
    {
        return monsters.get(id);
    }

    /**
     * Returns the steering of a monster.
     *
     * @param id The monster.
     * @return Its steerer.
     */
    Steerer getSteerer(long id)
    {
        return steerers.get(id);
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
     * Returns the positions.
     *
     * @return The positions of the objects.
     */
    TraitStorage<Transformable> getTransformables()
    {
        return transformables;
    }

    /**
     * Returns the monsters.
     *
     * @return The traits of the monsters.
     */
    TraitStorage<Monster> getMonsters()
    {
        return monsters;
    }

    /**
     * Returns the lifetimes of the slain monsters.
     *
     * @return The lifetimes, one per monster buried.
     */
    TraitStorage<Lifetime> getLifetimes()
    {
        return lifetimes;
    }

    /**
     * Returns the item of an object on the ground.
     *
     * @param id The object.
     * @return Its trait.
     */
    Loot getLoot(long id)
    {
        return loots.get(id);
    }

    /**
     * Returns the monsters.
     *
     * @return The monsters, the slain ones lying included, in their creation order.
     */
    Query getMonsterQuery()
    {
        return monsterQuery;
    }

    /**
     * Returns the items on the ground.
     *
     * @return The items.
     */
    Query getLootQuery()
    {
        return lootQuery;
    }
}
