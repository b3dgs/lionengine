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

import java.util.function.Consumer;

import com.b3dgs.lionengine.ecs.World;

/**
 * The rules of a match, created for each match (real-time-strategy.md, "World, steps and orders"): the world of its
 * objects, the passability of its map, its two sides and the systems of a step, in the order of their slots: the orders
 * received (500), the computer players (600, ADR-0287), the minds of the units (1100), their paths within the budget of
 * the step (1200), their steering (1500), the movement (3000), their collision with the blocked cells (4000), the
 * combat (4500), the economy (4600), the sight of the sides (4700) and the end of the match (4800, ADR-0286).
 *
 * <p>
 * Each side starts with its town hall complete at its start and {@value #WORKERS} workers on the free cells below it;
 * the mines of the map hold their gold. Every change to the world is an order ({@link #give(Order)}) applied at the
 * next step, the same path for the player, the computer and a distant player. The rules depend on the seed of the
 * match, the orders and the steps they are applied at, never on the wall clock. Headless: the view only reads them.
 * </p>
 *
 * <p>
 * In network play (ADR-0288) the host runs the rules over the world of its server world, its objects replicated; the
 * view of each player, the host's included, reads a match of its own made over its client world: the same objects,
 * sides, events, map and passability that the view reads, without rules, its fog computed by its own sight; an order
 * given there goes to the server ({@code bog:order}).
 * </p>
 *
 * @since 11.0.0
 */
public final class Match
{
    /** Workers of a side at the start. */
    public static final int WORKERS = 4;
    /** The side of the player of a local match, the host of a network match. */
    public static final int PLAYER = 1;
    /** The side of the computer in a local match. */
    public static final int COMPUTER = 2;
    /** The middle of a cell. */
    private static final double HALF = 0.5;

    /** The state of the rules. */
    private final Realm realm;
    /** The minds of the units, {@code null} in the match a network view reads. */
    private final Minds minds;
    /** The computer players, {@code null} in the match a network view reads. */
    private final Rivals rivals;
    /** The side of the player whose view reads the match. */
    private final int viewerSide;
    /** Where the orders given go: the orders of the rules, or the server. */
    private final Consumer<Order> courier;

    /**
     * Creates a match on a map without fog: the town halls, the workers and the mines placed.
     *
     * @param level The map, its layers auto-tiled.
     * @param first The faction of side 1.
     * @param second The faction of side 2.
     * @param seed The seed of the match.
     */
    public Match(Level level, Faction first, Faction second, long seed)
    {
        this(level, first, second, seed, Fog.OFF);
    }

    /**
     * Creates a match on a map with a fog: the town halls, the workers and the mines placed, what each side sees from
     * them computed.
     *
     * @param level The map, its layers auto-tiled.
     * @param first The faction of side 1.
     * @param second The faction of side 2.
     * @param seed The seed of the match.
     * @param fog The option of the fog.
     */
    public Match(Level level, Faction first, Faction second, long seed, Fog fog)
    {
        this(level, first, second, fog, Board.create(seed), null);
    }

    /**
     * Creates the rules of a match over a world: the town halls, the workers and the mines placed, what each side
     * sees from them computed.
     *
     * @param level The map, its layers auto-tiled.
     * @param first The faction of side 1.
     * @param second The faction of side 2.
     * @param fog The option of the fog.
     * @param world The world of the match, drawing from the seed of the match.
     * @param replica How its replicated traits are registered, {@code null} for a local match.
     */
    public Match(Level level, Faction first, Faction second, Fog fog, World world, Replica replica)
    {
        final Ground ground = Realm.read(level);
        final Board board = Board.simulate(world, replica == null ? Replica.of(world) : replica, ground);
        realm = new Realm(level, first, second, fog, ground, board);
        viewerSide = PLAYER;
        final Moves moves = new Moves(board, ground);
        final Labor labor = new Labor(realm, moves.getPaths());
        minds = new Minds(board, moves.getPaths(), labor, Fights.create(realm, moves.getPaths()));
        final Orders orders = new Orders(realm, moves, minds, new EconomyOrders(realm, minds, labor));
        courier = orders::add;
        final Economy economy = new Economy(realm, minds, labor, moves.getPaths());
        board.addSystem(orders, Orders.SLOT);
        rivals = Rivals.create(realm, minds, orders);
        board.addSystem(minds, Minds.SLOT);
        board.addSystem(Combat.create(realm, minds), Combat.SLOT);
        board.addSystem(economy, Economy.SLOT);
        board.addSystem(realm.getSight(), Sight.SLOT);
        board.addSystem(Ending.create(realm), Ending.SLOT);
        placeStarts();
        economy.countFood();
        realm.getSight().look();
    }

    /**
     * Creates the match the view of a player reads in network play, over its client world: no rule, no object but
     * those of the snapshots; its sight computed from them at its slot; the orders given sent to the server.
     *
     * @param level The map, its layers auto-tiled, a copy of the server's.
     * @param first The faction of side 1.
     * @param second The faction of side 2.
     * @param fog The option of the fog.
     * @param board The objects of the client world.
     * @param player The side of the player.
     * @param courier Where the orders given go.
     */
    public Match(Level level, Faction first, Faction second, Fog fog, Board board, int player, Consumer<Order> courier)
    {
        realm = new Realm(level, first, second, fog, Realm.read(level), board);
        this.viewerSide = player;
        this.courier = courier;
        minds = null;
        rivals = null;
        board.addSystem(realm.getSight(), Sight.SLOT);
    }

    /**
     * Places the mines with their gold, the town hall of each side at its start and its workers, flushed.
     */
    private void placeStarts()
    {
        final Level level = realm.getLevel();
        final Ground ground = realm.getGround();
        final Board board = realm.getBoard();
        for (final MineSpot mine : level.getMines())
        {
            board.addMine(mine);
            ground.occupy(mine.x(), mine.y(), Mine.SIZE, true);
        }
        for (int number = 1; number <= Side.COUNT; number++)
        {
            final Side side = realm.getSide(number);
            final Kind hall = side.getFaction().getHall();
            final int x = level.getStartX(side.getNumber());
            final int y = level.getStartY(side.getNumber());
            board.addBuilding(hall, side.getNumber(), x, y);
            ground.occupy(x, y, hall.getSize(), true);
        }
        for (int number = 1; number <= Side.COUNT; number++)
        {
            placeWorkers(realm.getSide(number));
        }
        board.flush();
    }

    /**
     * Returns the side of the player whose view reads the match.
     *
     * @return The side: {@code 1} in a local match, the side of the player in network play.
     */
    public int getPlayer()
    {
        return viewerSide;
    }

    /**
     * Places the workers of a side on the free cells below its town hall, from the left, the row under it next.
     *
     * @param side The side.
     */
    private void placeWorkers(Side side)
    {
        final int size = side.getFaction().getHall().getSize();
        final int x = realm.getLevel().getStartX(side.getNumber());
        final int y = realm.getLevel().getStartY(side.getNumber());
        int placed = 0;
        for (int row = y - 1; row > y - size && placed < WORKERS; row--)
        {
            for (int column = x - 1; column <= x + size && placed < WORKERS; column++)
            {
                if (realm.getGround().isPassable(column, row))
                {
                    addUnit(side.getFaction().getWorker(), side.getNumber(), column + HALF, row + HALF);
                    placed++;
                }
            }
        }
    }

    /**
     * Adds a unit, at rest; it joins the match at the next step.
     *
     * @param kind Its kind.
     * @param side Its side, {@code 1} or {@code 2}.
     * @param x The horizontal coordinate of its feet, in meters.
     * @param y The vertical coordinate of its feet, in meters.
     * @return Its id.
     */
    public long addUnit(Kind kind, int side, double x, double y)
    {
        return realm.getBoard().addUnit(kind, side, x, y);
    }

    /**
     * Returns the computer players, a side given to one before the first step (ADR-0287); of the rules only, the match
     * a network view reads has none.
     *
     * @return The computer players.
     */
    public Rivals getRivals()
    {
        return rivals;
    }

    /**
     * Receives an order, applied at the next step.
     *
     * @param order The order of a side.
     */
    public void give(Order order)
    {
        courier.accept(order);
    }

    /**
     * Runs a step of the rules of a local match; a network match is stepped by its world.
     *
     * @param stepSeconds The step, in seconds.
     */
    public void update(double stepSeconds)
    {
        realm.getEvents().clear();
        realm.getBoard().update(stepSeconds);
        realm.tick(stepSeconds);
        rivals.hear(realm.getEvents());
    }

    /**
     * Returns the mind of a unit; of the rules only, the match a network view reads has none.
     *
     * @param id The unit, alive.
     * @return Its mind.
     */
    public Mind getMind(long id)
    {
        return minds.getMind(id);
    }

    /**
     * Returns the map.
     *
     * @return The map.
     */
    public Level getLevel()
    {
        return realm.getLevel();
    }

    /**
     * Returns the passability.
     *
     * @return The passability.
     */
    public Ground getGround()
    {
        return realm.getGround();
    }

    /**
     * Returns the objects.
     *
     * @return The objects.
     */
    public Board getBoard()
    {
        return realm.getBoard();
    }

    /**
     * Returns a side.
     *
     * @param number The number of the side, {@code 1} or {@code 2}.
     * @return The side.
     */
    public Side getSide(int number)
    {
        return realm.getSide(number);
    }

    /**
     * Returns the events of the last step.
     *
     * @return The events.
     */
    public Events getEvents()
    {
        return realm.getEvents();
    }

    /**
     * Returns the state of the rules: the trees, the fields, the sites.
     *
     * @return The realm.
     */
    public Realm getRealm()
    {
        return realm;
    }

    /**
     * Tells whether a building can be built on a footprint (the view shows it under the pointer).
     *
     * @param kind The building.
     * @param side The side that would build it.
     * @param x The column of the bottom-left cell of the footprint.
     * @param y The row of the bottom-left cell of the footprint.
     * @return {@code true} if it can be built there.
     */
    public boolean canBuild(Kind kind, int side, int x, int y)
    {
        return realm.getSites().canBuild(kind, side, x, y);
    }

    /**
     * Stops listening to the layers of the map: the match is over.
     */
    public void close()
    {
        realm.getWoods().close();
    }

    /**
     * Returns the time of the match.
     *
     * @return The time, in seconds.
     */
    public double getTime()
    {
        return realm.getTime();
    }

    /**
     * Returns the result of the match.
     *
     * @return {@link Realm#PLAYING}, the side that won, or {@link Realm#DRAW}.
     */
    public int getResult()
    {
        return realm.getResult();
    }

    /**
     * Returns the sight of the sides.
     *
     * @return The sight.
     */
    public Sight getSight()
    {
        return realm.getSight();
    }
}
