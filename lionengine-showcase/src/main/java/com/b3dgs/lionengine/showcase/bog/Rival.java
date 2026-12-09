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

import com.b3dgs.lionengine.StateTrack;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * A computer player (ADR-0272, "Computer player", ADR-0287): the same rules and the same queue of orders as the
 * player, its orders applied at the next step as a distant player's, reading only what its side sees and has explored,
 * never a resource the rules do not give, its decisions drawn from the random source of the match.
 *
 * <p>
 * It decides every {@link Skill#getThinking()} s of its level, the first decision at a time drawn from the random
 * source of the world within that period. At each decision it counts its side ({@link Census}), manages its economy
 * (a town hall when it has none, its workers, the gatherers, a farm, its barracks, a second town hall near a middle
 * mine) and its soldiers, then its phase ({@link Phases}) decides the attacks and the defense ({@link Army}). It plans
 * at most one building a decision, and keeps the gold and wood it spent at the decision, the cost being taken when the
 * order is applied.
 * </p>
 */
final class Rival
{
    /** Share of the gatherers sent to wood, in percent; the others go to gold. */
    static final int WOOD_SHARE = 40;
    /** Share of the soldiers of distant combat, in percent; the others are of close combat. */
    static final int DISTANT_SHARE = 40;
    /** Units waiting in each queue at most. */
    static final int WAITING = 2;
    /** Free food under which a farm is built. */
    static final int FREE_FOOD = 2;
    /** Workers needed before the first barracks. */
    static final int FIRST_BARRACKS = 6;
    /** Gold kept when building another barracks. */
    static final int SPARE_GOLD = 100;
    /** Distance of the trees looked at around a town hall, in cells. */
    static final int TREES = 20;
    /** Tolerance of the time of a decision, in seconds. */
    private static final double EPSILON = 1E-9;
    /** Half of a size. */
    private static final double HALF = 0.5;

    /**
     * Creates a computer player, its first phase started.
     *
     * @param realm The state of the rules.
     * @param minds The minds of the units.
     * @param orders The orders received.
     * @param side Its side.
     * @param skill Its level.
     * @return The computer player.
     */
    static Rival create(Realm realm, Minds minds, Orders orders, int side, Skill skill)
    {
        final Rival rival = new Rival(realm, minds, orders, side, skill);
        Phases.MACHINE.start(rival.track, rival, Phase.OPENING);
        return rival;
    }

    /** The state of the rules. */
    private final Realm realm;
    /** The objects. */
    private final Board board;
    /** The orders received. */
    private final Orders orders;
    /** The side. */
    private final Side side;
    /** Its level. */
    private final Skill skill;
    /** The track of its phase. */
    private final StateTrack<Phase> track = new StateTrack<>();
    /** The count of its side. */
    private final Census census;
    /** The placement of its buildings. */
    private final Placer placer;
    /** The workers of an order. */
    private final long[] chosen = new long[Census.CAPACITY];
    /** The horizontal coordinate of the middle of its first town hall, in meters. */
    private final double homeX;
    /** The vertical coordinate of the middle of its first town hall, in meters. */
    private final double homeY;
    /** Time left before its next decision, in seconds. */
    private double wait;
    /** Its soldiers. */
    private final Army army;
    /** Gold left at the decision. */
    private int gold;
    /** Wood left at the decision. */
    private int wood;
    /** {@code true} once a building was planned at the decision. */
    private boolean planned;
    /** {@code true} while it saves for a second town hall: no soldier, no barracks. */
    private boolean saving;
    /** Soldiers of the next attack. */
    private int waveSize;
    /** Time of the match before which the next attack does not start, in seconds. */
    private double waveTime;
    /** The worker sent to see the mine of a second town hall, {@link Order#NONE} for none. */
    private long scout = Order.NONE;
    /** Decisions taken. */
    private int decisions;
    /** Orders given. */
    private int given;

    /**
     * Creates a computer player.
     *
     * @param realm The state of the rules.
     * @param minds The minds of the units.
     * @param orders The orders received.
     * @param side Its side.
     * @param skill Its level.
     */
    private Rival(Realm realm, Minds minds, Orders orders, int side, Skill skill)
    {
        this.realm = realm;
        this.orders = orders;
        this.skill = skill;
        board = realm.getBoard();
        this.side = realm.getSide(side);
        census = new Census(board, minds, side);
        placer = new Placer(realm);
        army = new Army(realm, minds, orders, side);
        final double half = this.side.getFaction().getHall().getSize() * HALF;
        homeX = realm.getLevel().getStartX(side) + half;
        homeY = realm.getLevel().getStartY(side) + half;
        wait = board.getWorld().getRandomSource().nextDouble() * skill.getThinking();
        waveSize = skill.getFirstArmy();
        waveTime = skill.getFirstTime();
    }

    /**
     * Runs a step: a decision when its time came, nothing once the match has a result or its side is defeated.
     *
     * @param stepSeconds The step, in seconds.
     */
    void update(double stepSeconds)
    {
        if (realm.getResult() == Realm.PLAYING && !side.isDefeated())
        {
            wait -= stepSeconds;
            if (wait <= EPSILON)
            {
                wait += skill.getThinking();
                think();
            }
        }
    }

    /**
     * Takes a decision: counts its side, then lets its phase act.
     */
    private void think()
    {
        decisions++;
        census.count();
        army.prune();
        gold = side.getGold();
        wood = side.getWood();
        planned = false;
        Phases.MACHINE.update(track, this, skill.getThinking());
    }

    /**
     * Gives an order: it joins the queue of the match, applied at the next step.
     *
     * @param order The order.
     */
    private void give(Order order)
    {
        given++;
        orders.add(order);
    }

    /**
     * Hears the events of a step.
     *
     * @param events The events of the step.
     */
    void hear(Events events)
    {
        army.hear(events, realm.getTime());
    }

    /**
     * Manages its economy: a town hall when it has none, its workers, a farm, a second town hall, its barracks, the
     * gatherers, in that order.
     */
    void manage()
    {
        rebuild();
        trainWorkers();
        farm();
        expand();
        barracks();
        gather();
    }

    /**
     * Builds a town hall when it has none, at its start when it can, else around it.
     */
    private void rebuild()
    {
        final Kind hall = side.getFaction().getHall();
        if (census.getAllHalls() == 0 && census.getLiving() > 0 && canAfford(hall))
        {
            final int x = realm.getLevel().getStartX(side.getNumber());
            final int y = realm.getLevel().getStartY(side.getNumber());
            if (realm.getSites().canBuild(hall, side.getNumber(), x, y))
            {
                place(hall, x, y);
            }
            else if (placer.find(hall, side.getNumber(), (int) homeX, (int) homeY))
            {
                place(hall, placer.getX(), placer.getY());
            }
        }
    }

    /**
     * Trains a worker at each complete town hall while it has fewer workers than its level keeps.
     */
    private void trainWorkers()
    {
        final Kind worker = side.getFaction().getWorker();
        for (int i = 0; i < census.getHallCount(); i++)
        {
            final long hall = census.getHall(i);
            final boolean room = board.getBuilding(hall).getQueueSize() < WAITING;
            if (room && census.getWorkers() < skill.getWorkers() && canAfford(worker))
            {
                train(hall, worker);
            }
        }
    }

    /**
     * Builds a farm when its free food is {@value #FREE_FOOD} or less and none is under construction.
     */
    private void farm()
    {
        final Kind farm = side.getFaction().getFarm();
        final int free = side.getFoodProvided() - side.getFoodUsed();
        final boolean hungry = free <= FREE_FOOD && side.getFoodProvided() < Side.FOOD_CAP;
        if (!planned && census.getFarmSites() == 0 && hungry && canAfford(farm))
        {
            placeAround(farm, (int) homeX, (int) homeY);
        }
    }

    /**
     * Builds its first barracks once it has {@value #FIRST_BARRACKS} workers, the others when it can pay them and
     * keep {@value #SPARE_GOLD} gold, one at a time, up to the barracks of its level.
     */
    private void barracks()
    {
        final Kind barracks = side.getFaction().getBarracks();
        final int built = census.getAllBarracks();
        final boolean first = built == 0 && census.getLiving() >= FIRST_BARRACKS;
        final boolean other = built > 0 && !saving && gold >= barracks.getGold() + SPARE_GOLD;
        final boolean room = !planned && census.getBarracksSites() == 0 && built < skill.getBarracks();
        final boolean due = first || other;
        if (room && due && canAfford(barracks))
        {
            placeAround(barracks, (int) homeX, (int) homeY);
        }
    }

    /**
     * Builds a second town hall near the middle mine nearest its home once its own mine has less gold than its level
     * allows, sending a worker to see that mine first when its side has not explored it.
     */
    private void expand()
    {
        saving = false;
        final long own = findMine(homeX, homeY, Order.NONE);
        if (isExpanding(own))
        {
            final long middle = findMiddle(own);
            if (middle != Order.NONE)
            {
                settle(board.getMine(middle));
            }
        }
    }

    /**
     * Tells whether a second town hall is due: its level builds one, it has one complete town hall and no other, and
     * its own mine has less gold than its level allows, or none.
     *
     * @param own Its own mine, {@link Order#NONE} for none.
     * @return {@code true} if due.
     */
    private boolean isExpanding(long own)
    {
        final boolean low = own == Order.NONE || board.getMine(own).getGold() < skill.getExpansion();
        final boolean single = census.getAllHalls() == 1 && census.getHallCount() == 1;
        return skill.getExpansion() > 0 && !planned && single && low;
    }

    /**
     * Builds a second town hall around a mine its side explored, saving for it until it can pay it, or sends a worker
     * to see the mine.
     *
     * @param mine The mine.
     */
    private void settle(Mine mine)
    {
        final int x = mine.getCellX() + 1;
        final int y = mine.getCellY() + 1;
        if (!realm.getSight().isExplored(side.getNumber(), x, y))
        {
            see(x + HALF, y + HALF);
        }
        else if (canAfford(side.getFaction().getHall()))
        {
            placeAround(side.getFaction().getHall(), x, y);
        }
        else
        {
            saving = true;
        }
    }

    /**
     * Finds the mine of a second town hall: the mine nearest its home but its own, where the map has one (a player
     * knows the map), not explored yet or explored with gold.
     *
     * @param own Its own mine, {@link Order#NONE} for none.
     * @return The mine, {@link Order#NONE} for none.
     */
    private long findMiddle(long own)
    {
        long found = Order.NONE;
        double nearest = Double.MAX_VALUE;
        final Query mines = board.getMines();
        for (int i = 0; i < mines.getCount(); i++)
        {
            final long id = mines.getId(i);
            final Mine mine = board.getMine(id);
            final boolean explored = realm.getSight().isExplored(side.getNumber(),
                                                                 mine.getCellX() + 1,
                                                                 mine.getCellY() + 1);
            final boolean open = !explored || !mine.isCaved();
            final double distance = distanceToMine(id, homeX, homeY);
            if (id != own && open && distance < nearest)
            {
                nearest = distance;
                found = id;
            }
        }
        return found;
    }

    /**
     * Sends a worker to see a cell, unless the one sent before still walks there.
     *
     * @param x The horizontal coordinate of the point, in meters.
     * @param y The vertical coordinate of the point, in meters.
     */
    private void see(double x, double y)
    {
        final boolean walking = scout != Order.NONE
                                && board.isUnit(scout)
                                && !board.getUnit(scout).isDead()
                                && census.isWalking(scout);
        if (!walking)
        {
            scout = chooseWorker(x, y);
            if (scout != Order.NONE)
            {
                chosen[0] = scout;
                give(Order.group(OrderType.MOVE, side.getNumber(), chosen, 1, x, y));
            }
        }
    }

    /**
     * Sends its workers at rest to gather: to wood while the workers at wood are fewer than {@value #WOOD_SHARE} % of
     * its gatherers, rounded down, else to gold; to the other when one has nowhere to go. Without a mine with gold its
     * side explored, a worker is sent to see the nearest mine of the map.
     */
    private void gather()
    {
        final int total = census.getGold() + census.getWood() + census.getIdleCount();
        final int woods = total * WOOD_SHARE / 100;
        final int tree = findTree();
        final long mine = findMine(Order.NONE);
        int toWood = 0;
        int toGold = 0;
        for (int i = 0; i < census.getIdleCount(); i++)
        {
            final boolean wooded = census.getWood() + toWood < woods || mine == Order.NONE;
            if (wooded && tree >= 0)
            {
                toWood++;
            }
            else if (mine != Order.NONE)
            {
                toGold++;
            }
        }
        sendIdle(toWood, tree, Order.NONE);
        sendIdle(toGold, -1, mine);
        if (mine == Order.NONE && census.getHallCount() > 0)
        {
            final long unseen = findMiddle(Order.NONE);
            if (unseen != Order.NONE)
            {
                final Mine trait = board.getMine(unseen);
                see(trait.getCellX() + 1 + HALF, trait.getCellY() + 1 + HALF);
            }
        }
    }

    /**
     * Sends workers at rest to a tree or a mine, the first ones of the count.
     *
     * @param count The workers to send.
     * @param tree The cell of the tree, {@code -1} for a mine.
     * @param mine The mine, {@link Order#NONE} for a tree.
     */
    private void sendIdle(int count, int tree, long mine)
    {
        if (count > 0)
        {
            for (int i = 0; i < count; i++)
            {
                chosen[i] = census.getIdle(0);
                census.takeIdle(0);
                census.addGatherer(mine != Order.NONE);
            }
            if (mine == Order.NONE)
            {
                final int column = tree % Level.SIZE;
                final int row = tree / Level.SIZE;
                final double x = column + HALF;
                final double y = row + HALF;
                give(Order.group(OrderType.GATHER, side.getNumber(), chosen, count, x, y));
            }
            else
            {
                give(Order.groupToward(OrderType.GATHER, side.getNumber(), chosen, count, mine));
            }
        }
    }

    /**
     * Trains soldiers at its complete barracks, {@value #DISTANT_SHARE} % of them distant, at most {@value #WAITING}
     * waiting in each queue, while the food allows them and it does not save for a second town hall.
     */
    void trainSoldiers()
    {
        final Faction faction = side.getFaction();
        for (int i = 0; i < census.getBarracksCount() && !saving; i++)
        {
            final long barracks = census.getBarracks(i);
            final int soldiers = census.getMelee() + census.getDistant();
            final boolean distant = census.getDistant() * 100 < (soldiers + 1) * DISTANT_SHARE;
            final Kind kind = distant ? faction.getDistant() : faction.getMelee();
            final boolean room = board.getBuilding(barracks).getQueueSize() < WAITING;
            final boolean fed = side.getFoodUsed() + census.getQueued() < Side.FOOD_CAP;
            if (room && fed && canAfford(kind))
            {
                train(barracks, kind);
            }
        }
    }

    /**
     * Gives the order to train a unit.
     *
     * @param building The building.
     * @param kind The unit.
     */
    private void train(long building, Kind kind)
    {
        spend(kind);
        census.addQueued(kind);
        give(Order.of(OrderType.TRAIN, side.getNumber(), building, kind, 0.0, 0.0));
    }

    /**
     * Places a building around a middle cell, out of the lane between its first town hall and its mine, and sends a
     * worker to build it.
     *
     * @param kind The building.
     * @param middleX The column of the middle cell.
     * @param middleY The row of the middle cell.
     */
    private void placeAround(Kind kind, int middleX, int middleY)
    {
        final long mine = findMine(homeX, homeY, Order.NONE);
        if (mine == Order.NONE)
        {
            placer.clearLane();
        }
        else
        {
            final int size = side.getFaction().getHall().getSize();
            final Mine trait = board.getMine(mine);
            final int hallX = realm.getLevel().getStartX(side.getNumber());
            final int hallY = realm.getLevel().getStartY(side.getNumber());
            placer.setLane(hallX, hallY, size, trait.getCellX(), trait.getCellY(), Mine.SIZE);
        }
        if (placer.find(kind, side.getNumber(), middleX, middleY))
        {
            place(kind, placer.getX(), placer.getY());
        }
    }

    /**
     * Sends the worker nearest a footprint to build there.
     *
     * @param kind The building.
     * @param x The column of the bottom-left cell of the footprint.
     * @param y The row of the bottom-left cell of the footprint.
     */
    private void place(Kind kind, int x, int y)
    {
        final double half = kind.getSize() * HALF;
        final long worker = chooseWorker(x + half, y + half);
        if (worker != Order.NONE)
        {
            planned = true;
            spend(kind);
            census.addPlanned(kind);
            give(Order.build(side.getNumber(), new long[]
            {
                worker
            }, kind, x, y));
        }
    }

    /**
     * Chooses the worker nearest a point: among those at rest, else among the gatherers outside a mine; a worker at
     * rest chosen leaves the count of those at rest.
     *
     * @param x The horizontal coordinate of the point, in meters.
     * @param y The vertical coordinate of the point, in meters.
     * @return The worker, {@link Order#NONE} for none.
     */
    private long chooseWorker(double x, double y)
    {
        int best = -1;
        double nearest = Double.MAX_VALUE;
        for (int i = 0; i < census.getIdleCount(); i++)
        {
            final double distance = distance(census.getIdle(i), x, y);
            if (distance < nearest)
            {
                nearest = distance;
                best = i;
            }
        }
        long worker = Order.NONE;
        if (best >= 0)
        {
            worker = census.getIdle(best);
            census.takeIdle(best);
        }
        else
        {
            for (int i = 0; i < census.getGathererCount(); i++)
            {
                final double distance = distance(census.getGatherer(i), x, y);
                if (distance < nearest)
                {
                    nearest = distance;
                    worker = census.getGatherer(i);
                }
            }
        }
        return worker;
    }

    /**
     * Returns the distance from a unit to a point.
     *
     * @param id The unit.
     * @param x The horizontal coordinate of the point, in meters.
     * @param y The vertical coordinate of the point, in meters.
     * @return The distance, in meters.
     */
    private double distance(long id, double x, double y)
    {
        final Transformable position = board.getPosition(id);
        return Math.hypot(position.getX() - x, position.getY() - y);
    }

    /**
     * Finds the mine to gather: the one with gold its side explored nearest one of its complete town halls.
     *
     * @param except A mine not to choose, {@link Order#NONE} for none.
     * @return The mine, {@link Order#NONE} for none.
     */
    private long findMine(long except)
    {
        long found = Order.NONE;
        double nearest = Double.MAX_VALUE;
        for (int i = 0; i < census.getHallCount(); i++)
        {
            final Building hall = board.getBuilding(census.getHall(i));
            final double half = hall.getKind().getSize() * HALF;
            final long mine = findMine(hall.getCellX() + half, hall.getCellY() + half, except);
            if (mine != Order.NONE)
            {
                final double distance = distanceToMine(mine, hall.getCellX() + half, hall.getCellY() + half);
                if (distance < nearest)
                {
                    nearest = distance;
                    found = mine;
                }
            }
        }
        return found;
    }

    /**
     * Finds the mine with gold its side explored nearest a point.
     *
     * @param x The horizontal coordinate of the point, in meters.
     * @param y The vertical coordinate of the point, in meters.
     * @param except A mine not to choose, {@link Order#NONE} for none.
     * @return The mine, {@link Order#NONE} for none.
     */
    private long findMine(double x, double y, long except)
    {
        long found = Order.NONE;
        double nearest = Double.MAX_VALUE;
        final Query mines = board.getMines();
        for (int i = 0; i < mines.getCount(); i++)
        {
            final long id = mines.getId(i);
            final Mine mine = board.getMine(id);
            final boolean explored = realm.getSight().isExplored(side.getNumber(),
                                                                 mine.getCellX() + 1,
                                                                 mine.getCellY() + 1);
            final double distance = distanceToMine(id, x, y);
            if (id != except && !mine.isCaved() && explored && distance < nearest)
            {
                nearest = distance;
                found = id;
            }
        }
        return found;
    }

    /**
     * Returns the distance from the middle of a mine to a point.
     *
     * @param id The mine.
     * @param x The horizontal coordinate of the point, in meters.
     * @param y The vertical coordinate of the point, in meters.
     * @return The distance, in meters.
     */
    private double distanceToMine(long id, double x, double y)
    {
        final Mine mine = board.getMine(id);
        final double half = Mine.SIZE * HALF;
        return Math.hypot(mine.getCellX() + half - x, mine.getCellY() + half - y);
    }

    /**
     * Finds the tree to fell: the first tree with wood its side explored met on squares of cells around its first
     * complete town hall, from the nearest, up to {@value #TREES} cells away.
     *
     * @return The cell of the tree, {@code y * size + x}, {@code -1} for none.
     */
    private int findTree()
    {
        int found = -1;
        if (census.getHallCount() > 0)
        {
            final Building hall = board.getBuilding(census.getHall(0));
            final int middle = hall.getKind().getSize() / 2;
            final int x = hall.getCellX() + middle;
            final int y = hall.getCellY() + middle;
            for (int distance = 1; distance <= TREES && found < 0; distance++)
            {
                found = findTree(x, y, distance);
            }
        }
        return found;
    }

    /**
     * Finds a tree with wood its side explored on a square of cells.
     *
     * @param middleX The column of the middle cell.
     * @param middleY The row of the middle cell.
     * @param distance The distance of the square from the middle cell, in cells.
     * @return The cell of the tree, {@code y * size + x}, {@code -1} for none.
     */
    private int findTree(int middleX, int middleY, int distance)
    {
        int found = -1;
        for (int y = middleY - distance; y <= middleY + distance && found < 0; y++)
        {
            final boolean edge = y == middleY - distance || y == middleY + distance;
            final int step = edge ? 1 : distance * 2;
            for (int x = middleX - distance; x <= middleX + distance && found < 0; x += step)
            {
                if (isTree(x, y))
                {
                    found = y * Level.SIZE + x;
                }
            }
        }
        return found;
    }

    /**
     * Tells whether a cell is a tree with wood its side explored.
     *
     * @param x The column.
     * @param y The row.
     * @return {@code true} if a tree to fell.
     */
    private boolean isTree(int x, int y)
    {
        return realm.getGround().isInside(x, y)
               && realm.getWoods().isTree(x, y)
               && realm.getSight().isExplored(side.getNumber(), x, y);
    }

    /**
     * Tells whether it can pay a kind with what is left at the decision.
     *
     * @param kind The kind.
     * @return {@code true} if it can pay it.
     */
    private boolean canAfford(Kind kind)
    {
        return gold >= kind.getGold() && wood >= kind.getWood();
    }

    /**
     * Keeps what a kind costs out of what is left at the decision.
     *
     * @param kind The kind.
     */
    private void spend(Kind kind)
    {
        gold -= kind.getGold();
        wood -= kind.getWood();
    }

    /**
     * Tells whether its next attack is ready: the time of the match reached and enough soldiers at rest outside an
     * attack.
     *
     * @return {@code true} if ready.
     */
    boolean isReady()
    {
        return realm.getTime() >= waveTime && army.countAvailable() >= waveSize;
    }

    /**
     * Sends an attack, and sets the next one: later by the interval of its level, larger by its growth.
     */
    void attack()
    {
        army.launch(homeX, homeY);
        waveTime = realm.getTime() + skill.getInterval();
        waveSize += skill.getGrowth();
    }

    /**
     * Sends the soldiers of the attack at rest on.
     */
    void press()
    {
        army.press(homeX, homeY);
    }

    /**
     * Calls its soldiers near the last blow to the defense.
     */
    void defend()
    {
        army.defend();
    }

    /**
     * Tells whether it defends.
     *
     * @return {@code true} while an enemy hurt one of its buildings or workers within {@value Army#ALERT} s.
     */
    boolean isAssaulted()
    {
        return army.isAssaulted(realm.getTime());
    }

    /**
     * Tells whether soldiers of an attack are alive.
     *
     * @return {@code true} if an attack is on its way.
     */
    boolean hasWave()
    {
        return army.getWaveCount() > 0;
    }

    /**
     * Tells whether it has a complete barracks.
     *
     * @return {@code true} if it has one.
     */
    boolean hasBarracks()
    {
        return census.getBarracksCount() > 0;
    }

    /**
     * Tells whether its economy is complete: the barracks and the workers of its level.
     *
     * @return {@code true} if complete.
     */
    boolean isComplete()
    {
        return census.getAllBarracks() >= skill.getBarracks() && census.getWorkers() >= skill.getWorkers();
    }

    /**
     * Returns its phase.
     *
     * @return The phase.
     */
    Phase getPhase()
    {
        return track.getState();
    }

    /**
     * Returns its level.
     *
     * @return The level.
     */
    Skill getSkill()
    {
        return skill;
    }

    /**
     * Returns its soldiers.
     *
     * @return The soldiers.
     */
    Army getArmy()
    {
        return army;
    }

    /**
     * Returns the soldiers of its next attack.
     *
     * @return The count.
     */
    int getWaveSize()
    {
        return waveSize;
    }

    /**
     * Returns the time of the match before which its next attack does not start.
     *
     * @return The time, in seconds.
     */
    double getWaveTime()
    {
        return waveTime;
    }

    /**
     * Returns the orders it gave, its soldiers' included.
     *
     * @return The count.
     */
    int getGiven()
    {
        return given + army.getGiven();
    }

    /**
     * Returns the decisions it took.
     *
     * @return The count.
     */
    int getDecisions()
    {
        return decisions;
    }
}
