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
package com.b3dgs.lionengine.showcase.bog;

import com.b3dgs.lionengine.ecs.GameSystem;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.ecs.WorldConfig;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.Steerer;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The objects of a match: the ECS world created for it, its trait storages and queries, and the standard systems of
 * the engine at their slots (ADR-0034): the capture of the positions, the movement and the collision of the units with
 * the blocked cells of the {@link Ground}.
 *
 * <p>
 * A unit has a {@link Transformable} at its feet, a {@link Movable} limited to the speed of its kind, a circle of
 * {@value #RADIUS} m that the collision pushes out of the blocked cells and never against another unit (it reports no
 * pair), a {@link Steerer} and its {@link Unit}. A building and a mine have a {@link Transformable} at the middle of
 * their footprint and their trait. A shot and a body have a {@link Transformable} and their trait (ADR-0286). The
 * world draws its random numbers from the seed of the match.
 * </p>
 */
final class Board
{
    /** Radius of the body of a unit against the blocked cells, in meters. */
    static final double RADIUS = 0.3;
    /** Maximum acceleration of a unit, in meters per second squared. */
    static final double ACCELERATION = 12.0;
    /** Objects a match holds at first; the world grows beyond. */
    static final int CAPACITY = 256;
    /** Half of a size. */
    private static final double HALF = 0.5;

    /** The world. */
    private final World world;
    /** The positions. */
    private final TraitStorage<Transformable> transformables;
    /** The velocities. */
    private final TraitStorage<Movable> movables;
    /** The bodies. */
    private final TraitStorage<Collidable> collidables;
    /** The steering states. */
    private final TraitStorage<Steerer> steerers;
    /** The units. */
    private final TraitStorage<Unit> units;
    /** The buildings. */
    private final TraitStorage<Building> buildings;
    /** The mines. */
    private final TraitStorage<Mine> mines;
    /** The shots. */
    private final TraitStorage<Shot> shots;
    /** The bodies. */
    private final TraitStorage<Body> bodies;
    /** The units, with their positions. */
    private final Query unitQuery;
    /** The buildings, with their positions. */
    private final Query buildingQuery;
    /** The mines, with their positions. */
    private final Query mineQuery;
    /** The shots, with their positions. */
    private final Query shotQuery;
    /** The bodies, with their positions. */
    private final Query bodyQuery;

    /**
     * Creates the world of a match and its standard systems.
     *
     * @param ground The passability the units are pushed out of.
     * @param seed The seed of the random source of the world.
     */
    Board(Ground ground, long seed)
    {
        world = new World(new WorldConfig(CAPACITY, CAPACITY, seed));
        transformables = world.register(Transformable.TYPE);
        movables = world.register(Movable.TYPE);
        collidables = world.register(Collidable.TYPE);
        steerers = world.register(Steerer.TYPE);
        units = world.register(Unit.TYPE);
        buildings = world.register(Building.TYPE);
        mines = world.register(Mine.TYPE);
        shots = world.register(Shot.TYPE);
        bodies = world.register(Body.TYPE);
        final TraitStorage<Jumpable> jumpables = world.register(Jumpable.TYPE);
        unitQuery = world.createQuery(transformables, movables, units);
        buildingQuery = world.createQuery(transformables, buildings);
        mineQuery = world.createQuery(transformables, mines);
        shotQuery = world.createQuery(transformables, shots);
        bodyQuery = world.createQuery(transformables, bodies);
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        world.addSystem(new CollisionSystem(world, transformables, collidables, movables, jumpables, ground),
                        CollisionSystem.SLOT);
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
     * Adds a unit, at rest; it joins the queries at the next flush.
     *
     * @param kind Its kind.
     * @param side Its side.
     * @param x The horizontal coordinate of its feet, in meters.
     * @param y The vertical coordinate of its feet, in meters.
     * @return Its id.
     */
    long addUnit(Kind kind, int side, double x, double y)
    {
        final long id = world.create();
        place(id, kind, side, x, y);
        return id;
    }

    /**
     * Adds a unit trained, at rest; it joins the queries at the next flush.
     *
     * @param kind Its kind.
     * @param side Its side.
     * @param x The horizontal coordinate of its feet, in meters.
     * @param y The vertical coordinate of its feet, in meters.
     * @return Its trait, set up before the flush.
     */
    Unit addTrained(Kind kind, int side, double x, double y)
    {
        return place(world.create(), kind, side, x, y);
    }

    /**
     * Gives a new object the traits of a unit.
     *
     * @param id The object, pending.
     * @param kind Its kind.
     * @param side Its side.
     * @param x The horizontal coordinate of its feet, in meters.
     * @param y The vertical coordinate of its feet, in meters.
     * @return Its unit trait.
     */
    private Unit place(long id, Kind kind, int side, double x, double y)
    {
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(x, y);
        transformable.setPreviousPosition(x, y);
        movables.add(id).setMaxSpeed(kind.getSpeed());
        final Collidable collidable = collidables.add(id);
        collidable.setRadius(RADIUS);
        collidable.setMask(0);
        steerers.add(id).setMaxAcceleration(ACCELERATION);
        final Unit unit = units.add(id);
        unit.spawn(kind, side);
        return unit;
    }

    /**
     * Adds a building, whole; it joins the queries at the next flush.
     *
     * @param kind Its kind.
     * @param side Its side.
     * @param x The column of the bottom-left cell of its footprint.
     * @param y The row of the bottom-left cell of its footprint.
     * @return Its id.
     */
    long addBuilding(Kind kind, int side, int x, int y)
    {
        final long id = world.create();
        final double half = kind.getSize() * HALF;
        transformables.add(id).setPosition(x + half, y + half);
        buildings.add(id).raise(kind, side, x, y);
        return id;
    }

    /**
     * Adds a building planned: the order to build it accepted, its footprint not yet taken; it joins the queries at
     * the next flush.
     *
     * @param kind Its kind.
     * @param side Its side.
     * @param x The column of the bottom-left cell of its footprint.
     * @param y The row of the bottom-left cell of its footprint.
     * @return Its id.
     */
    long planBuilding(Kind kind, int side, int x, int y)
    {
        final long id = world.create();
        final double half = kind.getSize() * HALF;
        transformables.add(id).setPosition(x + half, y + half);
        buildings.add(id).plan(kind, side, x, y);
        return id;
    }

    /**
     * Removes an object at the next flush; it stays readable until then.
     *
     * @param id The object, alive.
     */
    void remove(long id)
    {
        world.remove(id);
    }

    /**
     * Adds a mine; it joins the queries at the next flush.
     *
     * @param spot Its place and its gold.
     * @return Its id.
     */
    long addMine(Spot spot)
    {
        final long id = world.create();
        final double half = Mine.SIZE * HALF;
        transformables.add(id).setPosition(spot.x() + half, spot.y() + half);
        mines.add(id).open(spot.x(), spot.y(), spot.gold());
        return id;
    }

    /**
     * Adds a shot as it leaves; it joins the queries at the next flush.
     *
     * @param x The horizontal coordinate it leaves from, in meters.
     * @param y The vertical coordinate it leaves from, in meters.
     * @return Its trait, set up before the flush.
     */
    Shot addShot(double x, double y)
    {
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(x, y);
        transformable.setPreviousPosition(x, y);
        return shots.add(id);
    }

    /**
     * Adds the body of a unit that died; it joins the queries at the next flush.
     *
     * @param unit The unit, alive until the flush.
     * @param x The horizontal coordinate of its feet, in meters.
     * @param y The vertical coordinate of its feet, in meters.
     */
    void addBody(Unit unit, double x, double y)
    {
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(x, y);
        transformable.setPreviousPosition(x, y);
        bodies.add(id).lay(unit.getKind(), unit.getSide(), unit.getFacing());
    }

    /**
     * Runs the systems of a step.
     *
     * @param stepSeconds The step, in seconds.
     */
    void update(double stepSeconds)
    {
        world.update(stepSeconds);
    }

    /**
     * Adds the objects created since the last flush to the queries.
     */
    void flush()
    {
        world.flush();
    }

    /**
     * Tells whether an object is a unit of the match.
     *
     * @param id The object.
     * @return {@code true} if it lives and is a unit.
     */
    boolean isUnit(long id)
    {
        return world.isAlive(id) && units.has(id);
    }

    /**
     * Tells whether an object is a mine of the match.
     *
     * @param id The object.
     * @return {@code true} if it lives and is a mine.
     */
    boolean isMine(long id)
    {
        return world.isAlive(id) && mines.has(id);
    }

    /**
     * Tells whether an object is a building of the match.
     *
     * @param id The object.
     * @return {@code true} if it lives and is a building.
     */
    boolean isBuilding(long id)
    {
        return world.isAlive(id) && buildings.has(id);
    }

    /**
     * Tells whether an object is a body of the match.
     *
     * @param id The object.
     * @return {@code true} if it lives and is a body.
     */
    boolean isBody(long id)
    {
        return world.isAlive(id) && bodies.has(id);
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
     * Returns the units, with their positions.
     *
     * @return The query.
     */
    Query getUnits()
    {
        return unitQuery;
    }

    /**
     * Returns the buildings, with their positions.
     *
     * @return The query.
     */
    Query getBuildings()
    {
        return buildingQuery;
    }

    /**
     * Returns the mines, with their positions.
     *
     * @return The query.
     */
    Query getMines()
    {
        return mineQuery;
    }

    /**
     * Returns the shots, with their positions.
     *
     * @return The query.
     */
    Query getShots()
    {
        return shotQuery;
    }

    /**
     * Returns the bodies, with their positions.
     *
     * @return The query.
     */
    Query getBodies()
    {
        return bodyQuery;
    }

    /**
     * Returns the trait of a shot.
     *
     * @param id The shot.
     * @return Its trait.
     */
    Shot getShot(long id)
    {
        return shots.get(id);
    }

    /**
     * Returns the trait of a body.
     *
     * @param id The body.
     * @return Its trait.
     */
    Body getBody(long id)
    {
        return bodies.get(id);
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
     * Returns the velocity of a unit.
     *
     * @param id The unit.
     * @return Its velocity.
     */
    Movable getMovable(long id)
    {
        return movables.get(id);
    }

    /**
     * Returns the steering state of a unit.
     *
     * @param id The unit.
     * @return Its steering state.
     */
    Steerer getSteerer(long id)
    {
        return steerers.get(id);
    }

    /**
     * Returns the trait of a unit.
     *
     * @param id The unit.
     * @return Its trait.
     */
    Unit getUnit(long id)
    {
        return units.get(id);
    }

    /**
     * Returns the trait of a building.
     *
     * @param id The building.
     * @return Its trait.
     */
    Building getBuilding(long id)
    {
        return buildings.get(id);
    }

    /**
     * Returns the trait of a mine.
     *
     * @param id The mine.
     * @return Its trait.
     */
    Mine getMine(long id)
    {
        return mines.get(id);
    }

    /**
     * Returns the storage of the positions, for the readers of the steering.
     *
     * @return The storage.
     */
    TraitStorage<Transformable> getTransformables()
    {
        return transformables;
    }
}
