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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.ecs.GameSystem;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.ecs.WorldConfig;
import com.b3dgs.lionengine.multiplayer.StandardCodecs;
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
 *
 * <p>
 * In network play (ADR-0288) the replicated traits (positions, units, buildings, mines, shots, bodies, sides) are
 * registered through a {@link Replica}, and every object added is marked with its replicated type. The board of the
 * rules (a local match, the server of a network match) runs the standard systems ({@link #simulate(Ground)}); the
 * board of the view of a player in network play runs none: its objects are the proxies of the snapshots. The server
 * holds every system of its board until the tick the match starts at ({@link #hold(boolean)}).
 * </p>
 *
 * @since 11.0.0
 */
public final class Board
{
    /** Radius of the body of a unit against the blocked cells, in meters. */
    static final double RADIUS = 0.3;
    /** Maximum acceleration of a unit, in meters per second squared. */
    static final double ACCELERATION = 12.0;
    /** No object, where an id is expected. */
    public static final long NONE = -1L;
    /** Objects a match holds at first; the world grows beyond. */
    public static final int CAPACITY = 256;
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
    /** The replicated sides. */
    private final TraitStorage<Side> sides;
    /** The replicated sides, alone. */
    private final Query sideQuery;
    /** The heights, read by the collision. */
    private final TraitStorage<Jumpable> jumpables;
    /** How the replicated traits are registered and the objects marked. */
    private final Replica replica;
    /** The systems added, held together. */
    private final List<GameSystem> systems = new ArrayList<>();

    /**
     * Creates the board of a world whose replicated traits are registered through a replica, without system.
     *
     * @param world The world of the match, its replicated traits not registered yet.
     * @param replica How the replicated traits are registered and the objects marked.
     */
    Board(World world, Replica replica)
    {
        this.world = world;
        this.replica = replica;
        transformables = replica.register(StandardCodecs.TRANSFORMABLE);
        movables = world.register(Movable.TYPE);
        collidables = world.register(Collidable.TYPE);
        steerers = world.register(Steerer.TYPE);
        units = replica.register(Codecs.UNIT);
        buildings = replica.register(Codecs.BUILDING);
        mines = replica.register(Codecs.MINE);
        shots = replica.register(Codecs.SHOT);
        bodies = replica.register(Codecs.BODY);
        jumpables = world.register(Jumpable.TYPE);
        sides = replica.register(Codecs.SIDE);
        unitQuery = world.createQuery(transformables, movables, units);
        buildingQuery = world.createQuery(transformables, buildings);
        mineQuery = world.createQuery(transformables, mines);
        shotQuery = world.createQuery(transformables, shots);
        bodyQuery = world.createQuery(transformables, bodies);
        sideQuery = world.createQuery(sides);
    }

    /**
     * Creates the world of a match.
     *
     * @param seed The seed of its random source.
     * @return The world.
     */
    public static World create(long seed)
    {
        return new World(new WorldConfig(CAPACITY, CAPACITY, seed));
    }

    /**
     * Creates the board of the rules of a match, with the standard systems ({@link #simulate(Ground)}).
     *
     * @param world The world of the match, its replicated traits not registered yet.
     * @param replica How the replicated traits are registered and the objects marked.
     * @param ground The passability the units are pushed out of.
     * @return The board.
     */
    static Board simulate(World world, Replica replica, Ground ground)
    {
        final Board board = new Board(world, replica);
        board.simulate(ground);
        return board;
    }

    /**
     * Adds the standard systems of the rules: the capture of the positions, the movement, the collision with the
     * blocked cells.
     *
     * @param ground The passability the units are pushed out of.
     */
    void simulate(Ground ground)
    {
        addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        addSystem(new CollisionSystem(world, transformables, collidables, movables, jumpables, ground),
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
        systems.add(system);
    }

    /**
     * Holds every system added, or lets them run: a held world only flushes at its updates.
     *
     * @param held {@code true} to hold them.
     */
    void hold(boolean held)
    {
        for (int i = 0; i < systems.size(); i++)
        {
            world.setSystemEnabled(systems.get(i), !held);
        }
    }

    /**
     * Adds the replicated side of a side of the match, in network play: a copy that the server updates at each step.
     *
     * @param side The side of the match.
     * @return The replicated side, pending.
     */
    Side addSide(Side side)
    {
        final long id = world.create();
        final Side replicated = sides.add(id);
        replicated.copy(side, 0.0);
        replica.mark(id, Wire.SIDE);
        return replicated;
    }

    /**
     * Returns the replicated sides.
     *
     * @return The query of the objects with a {@link Side}.
     */
    Query getSides()
    {
        return sideQuery;
    }

    /**
     * Returns a replicated side.
     *
     * @param id The object.
     * @return Its side.
     */
    Side getSide(long id)
    {
        return sides.get(id);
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
        replica.mark(id, Wire.UNIT);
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
    public long addBuilding(Kind kind, int side, int x, int y)
    {
        final long id = world.create();
        final double half = kind.getSize() * HALF;
        transformables.add(id).setPosition(x + half, y + half);
        buildings.add(id).raise(kind, side, x, y);
        replica.mark(id, Wire.BUILDING);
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
        replica.mark(id, Wire.BUILDING);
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
    long addMine(MineSpot spot)
    {
        final long id = world.create();
        final double half = Mine.SIZE * HALF;
        transformables.add(id).setPosition(spot.x() + half, spot.y() + half);
        mines.add(id).open(spot.x(), spot.y(), spot.gold());
        replica.mark(id, Wire.MINE);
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
        replica.mark(id, Wire.SHOT);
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
        replica.mark(id, Wire.BODY);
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
    public void flush()
    {
        world.flush();
    }

    /**
     * Tells whether an object is a unit of the match.
     *
     * @param id The object.
     * @return {@code true} if it lives and is a unit.
     */
    public boolean isUnit(long id)
    {
        return world.isAlive(id) && units.has(id);
    }

    /**
     * Tells whether an object is a mine of the match.
     *
     * @param id The object.
     * @return {@code true} if it lives and is a mine.
     */
    public boolean isMine(long id)
    {
        return world.isAlive(id) && mines.has(id);
    }

    /**
     * Tells whether an object is a building of the match.
     *
     * @param id The object.
     * @return {@code true} if it lives and is a building.
     */
    public boolean isBuilding(long id)
    {
        return world.isAlive(id) && buildings.has(id);
    }

    /**
     * Tells whether an object is a body of the match.
     *
     * @param id The object.
     * @return {@code true} if it lives and is a body.
     */
    public boolean isBody(long id)
    {
        return world.isAlive(id) && bodies.has(id);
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
     * Returns the units, with their positions.
     *
     * @return The query.
     */
    public Query getUnits()
    {
        return unitQuery;
    }

    /**
     * Returns the buildings, with their positions.
     *
     * @return The query.
     */
    public Query getBuildings()
    {
        return buildingQuery;
    }

    /**
     * Returns the mines, with their positions.
     *
     * @return The query.
     */
    public Query getMines()
    {
        return mineQuery;
    }

    /**
     * Returns the shots, with their positions.
     *
     * @return The query.
     */
    public Query getShots()
    {
        return shotQuery;
    }

    /**
     * Returns the bodies, with their positions.
     *
     * @return The query.
     */
    public Query getBodies()
    {
        return bodyQuery;
    }

    /**
     * Returns the trait of a shot.
     *
     * @param id The shot.
     * @return Its trait.
     */
    public Shot getShot(long id)
    {
        return shots.get(id);
    }

    /**
     * Returns the trait of a body.
     *
     * @param id The body.
     * @return Its trait.
     */
    public Body getBody(long id)
    {
        return bodies.get(id);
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
     * Returns the velocities, which the client of a player adds to the units of the snapshots (ADR-0288).
     *
     * @return The storage.
     */
    TraitStorage<Movable> getMovables()
    {
        return movables;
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
    public Unit getUnit(long id)
    {
        return units.get(id);
    }

    /**
     * Returns the trait of a building.
     *
     * @param id The building.
     * @return Its trait.
     */
    public Building getBuilding(long id)
    {
        return buildings.get(id);
    }

    /**
     * Returns the trait of a mine.
     *
     * @param id The mine.
     * @return Its trait.
     */
    public Mine getMine(long id)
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

    /**
     * Tells whether an object can be hurt: a unit alive and not inside a mine, or a building standing.
     *
     * @param id The object.
     * @return {@code true} if it can be hurt.
     */
    boolean isTarget(long id)
    {
        final boolean target;
        if (isUnit(id))
        {
            final Unit unit = getUnit(id);
            target = !unit.isDead() && !unit.getChore().isHidden();
        }
        else
        {
            target = isBuilding(id) && getBuilding(id).isStanding();
        }
        return target;
    }

    /**
     * Returns the side of a target.
     *
     * @param id The target, a unit or a building.
     * @return Its side.
     */
    public int getSideOf(long id)
    {
        return isUnit(id) ? getUnit(id).getSide() : getBuilding(id).getSide();
    }

    /**
     * Returns the distance from a point to a target: to its feet for a unit, to its footprint for a building.
     *
     * @param x The horizontal coordinate of the point, in meters.
     * @param y The vertical coordinate of the point, in meters.
     * @param id The target.
     * @return The distance, in meters.
     */
    double distance(double x, double y, long id)
    {
        final double distance;
        if (isUnit(id))
        {
            final Transformable position = getPosition(id);
            distance = Math.hypot(position.getX() - x, position.getY() - y);
        }
        else
        {
            distance = getBuilding(id).distance(x, y);
        }
        return distance;
    }
}
