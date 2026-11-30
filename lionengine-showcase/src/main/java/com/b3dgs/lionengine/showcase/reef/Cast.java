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
package com.b3dgs.lionengine.showcase.reef;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.ecs.WorldConfig;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionListener;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The world of a game and its actors: the puffers and the jellies are objects of an ECS {@link World}, made of the
 * standard {@link Transformable} and {@link Collidable} traits and of the game traits {@link Walker}, {@link Pilot},
 * {@link Eater} and {@link Hunter}.
 *
 * <p>
 * A puffer is in the collision layer {@link #EATER_LAYER} and meets the layer {@link #HUNTER_LAYER}, and the reverse;
 * an eaten jelly leaves its layer until it is home. The queries list the puffers and the jellies; the systems of {@link
 * Round} create their own. Created for each game, with the seed of its random source.
 * </p>
 */
final class Cast
{
    /** Collision layer of the puffers. */
    static final int EATER_LAYER = 1;
    /** Collision layer of the jellies. */
    static final int HUNTER_LAYER = 2;
    /** No player: played by the computer. */
    static final int COMPUTER = -1;

    /** Capacity of objects and traits: two puffers and the jellies. */
    private static final int CAPACITY = 16;

    /** The world. */
    private final World world;
    /** Positions, for the drawing between two steps and the collisions. */
    private final TraitStorage<Transformable> transformables;
    /** Contact boxes. */
    private final TraitStorage<Collidable> collidables;
    /** Walks in the maze. */
    private final TraitStorage<Walker> walkers;
    /** Players. */
    private final TraitStorage<Pilot> pilots;
    /** Puffers. */
    private final TraitStorage<Eater> eaters;
    /** Jellies. */
    private final TraitStorage<Hunter> hunters;
    /** The puffers. */
    private final Query eaterQuery;
    /** The jellies. */
    private final Query hunterQuery;

    /**
     * Creates the world, registers the traits and adds the standard systems: the capture of the positions at the start
     * of each step and the collisions.
     *
     * @param seed The seed of the random source of the world.
     * @param listener The listener of the contacts.
     */
    Cast(long seed, CollisionListener listener)
    {
        world = new World(new WorldConfig(CAPACITY, CAPACITY, seed));
        transformables = world.register(Transformable.TYPE);
        collidables = world.register(Collidable.TYPE);
        walkers = world.register(Walker.TYPE);
        pilots = world.register(Pilot.TYPE);
        eaters = world.register(Eater.TYPE);
        hunters = world.register(Hunter.TYPE);
        eaterQuery = world.createQuery(walkers, eaters);
        hunterQuery = world.createQuery(walkers, hunters);
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        final CollisionSystem collisions = new CollisionSystem(world, transformables, collidables);
        collisions.addListener(listener);
        world.addSystem(collisions, CollisionSystem.SLOT);
    }

    /**
     * Creates a puffer, at the next flush.
     *
     * @param colors The colors, {@code 0} yellow, {@code 1} green.
     * @param player The player, {@link #COMPUTER} for the computer.
     */
    void addEater(int colors, int player)
    {
        final long id = addActor(EATER_LAYER, HUNTER_LAYER, player);
        eaters.add(id).setColors(colors);
    }

    /**
     * Creates a jelly, at the next flush.
     *
     * @param index The index of the jelly, its color and its way of hunting.
     * @param player The player, {@link #COMPUTER} for the computer.
     */
    void addHunter(int index, int player)
    {
        final long id = addActor(HUNTER_LAYER, EATER_LAYER, player);
        hunters.add(id).setIndex(index);
    }

    /**
     * Creates an actor with its position, its contact box and its walk.
     *
     * @param layer The collision layer.
     * @param mask The collision layers it meets.
     * @param player The player, {@link #COMPUTER} for the computer.
     * @return The object.
     */
    private long addActor(int layer, int mask, int player)
    {
        final long id = world.create();
        transformables.add(id).setSize(1.0, 1.0);
        final Collidable collidable = collidables.add(id);
        collidable.setSize(Tuning.CONTACT, Tuning.CONTACT);
        collidable.setLayer(layer);
        collidable.setMask(mask);
        walkers.add(id);
        if (player != COMPUTER)
        {
            pilots.add(id).setPlayer(player);
        }
        return id;
    }

    /**
     * Places every actor at its start: the puffers on their spawns, jelly {@code 0} at the exit of the house, hunting,
     * the others in the house, released one after the other, the jellies of the players at once.
     *
     * @param maze The maze.
     * @param speed The speed of the puffers, in tiles per second.
     * @param gap The delay between two releases, in seconds.
     */
    void reset(Maze maze, double speed, double gap)
    {
        for (int i = 0; i < eaterQuery.getCount(); i++)
        {
            final long id = eaterQuery.getId(i);
            final Eater eater = eaters.get(id);
            final Walker walker = walkers.get(id);
            walker.place(maze.getSpawn(eaterQuery.getCount(), eater.getColors()), Direction.NONE);
            walker.setHouse(false);
            walker.setSpeed(speed);
            eater.setChain(0);
        }
        for (int i = 0; i < hunterQuery.getCount(); i++)
        {
            final long id = hunterQuery.getId(i);
            final Hunter hunter = hunters.get(id);
            final Walker walker = walkers.get(id);
            final int index = hunter.getIndex();
            if (index == 0)
            {
                walker.place(maze.getExit(), Direction.LEFT);
                hunter.setMode(HunterMode.ACTIVE);
            }
            else
            {
                walker.place(maze.getHouse(index - 1), Direction.NONE);
                hunter.setMode(HunterMode.HOME);
                hunter.setRelease(pilots.has(id) ? 0.0 : index * gap);
            }
            walker.setHouse(index != 0);
            collidables.get(id).setLayer(HUNTER_LAYER);
        }
        freeze();
    }

    /**
     * Stops the drawing between two steps: the previous position of every actor becomes its position, so that it is
     * drawn still while the game waits.
     */
    void freeze()
    {
        freeze(eaterQuery);
        freeze(hunterQuery);
    }

    /**
     * Sets the position of the actors of a query from their walk, the previous one too.
     *
     * @param query The actors.
     */
    private void freeze(Query query)
    {
        for (int i = 0; i < query.getCount(); i++)
        {
            final long id = query.getId(i);
            final Walker walker = walkers.get(id);
            final Transformable transformable = transformables.get(id);
            transformable.setPosition(walker.getX(), walker.getY());
            transformable.setPreviousPosition(walker.getX(), walker.getY());
        }
    }

    /**
     * Changes the mode of the jellies in a mode; those of the computer turn back.
     *
     * @param from The mode changed.
     * @param to The new mode.
     */
    void switchHunters(HunterMode from, HunterMode to)
    {
        for (int i = 0; i < hunterQuery.getCount(); i++)
        {
            final long id = hunterQuery.getId(i);
            final Hunter hunter = hunters.get(id);
            if (hunter.getMode() == from)
            {
                hunter.setMode(to);
                if (!pilots.has(id))
                {
                    walkers.get(id).reverse();
                }
            }
        }
    }

    /**
     * Returns the player of an actor.
     *
     * @param id The actor.
     * @return The player, {@link #COMPUTER} for the computer.
     */
    int getPlayer(long id)
    {
        return pilots.has(id) ? pilots.get(id).getPlayer() : COMPUTER;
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
     * @return The storage.
     */
    TraitStorage<Transformable> getTransformables()
    {
        return transformables;
    }

    /**
     * Returns the contact boxes.
     *
     * @return The storage.
     */
    TraitStorage<Collidable> getCollidables()
    {
        return collidables;
    }

    /**
     * Returns the walks.
     *
     * @return The storage.
     */
    TraitStorage<Walker> getWalkers()
    {
        return walkers;
    }

    /**
     * Returns the players.
     *
     * @return The storage.
     */
    TraitStorage<Pilot> getPilots()
    {
        return pilots;
    }

    /**
     * Returns the puffers.
     *
     * @return The storage.
     */
    TraitStorage<Eater> getEaters()
    {
        return eaters;
    }

    /**
     * Returns the jellies.
     *
     * @return The storage.
     */
    TraitStorage<Hunter> getHunters()
    {
        return hunters;
    }

    /**
     * Returns the query of the puffers.
     *
     * @return The query.
     */
    Query getEaterQuery()
    {
        return eaterQuery;
    }

    /**
     * Returns the query of the jellies.
     *
     * @return The query.
     */
    Query getHunterQuery()
    {
        return hunterQuery;
    }
}
