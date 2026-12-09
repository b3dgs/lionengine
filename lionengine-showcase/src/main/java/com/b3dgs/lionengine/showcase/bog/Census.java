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

import com.b3dgs.lionengine.ecs.Query;

/**
 * What a computer player counts of its own side at each decision (ADR-0287 decision 4): its workers by work, its
 * soldiers, its buildings by kind and stage, the units waiting in its queues. Only its own objects: the other side is
 * read through the sight by {@link Army}. Reusable: no allocation after its creation.
 */
final class Census
{
    /** Objects of a kind a side holds at most: the food of a side is at most {@value Side#FOOD_CAP}. */
    static final int CAPACITY = 128;

    /** The objects. */
    private final Board board;
    /** The minds of the units. */
    private final Minds minds;
    /** The side counted. */
    private final int side;
    /** Its workers at rest. */
    private final long[] idle = new long[CAPACITY];
    /** Its workers gathering, outside a mine. */
    private final long[] gatherers = new long[CAPACITY];
    /** Its complete town halls. */
    private final long[] halls = new long[CAPACITY];
    /** Its complete barracks. */
    private final long[] barracks = new long[CAPACITY];
    /** Workers at rest. */
    private int idleCount;
    /** Workers gathering, outside a mine. */
    private int gathererCount;
    /** Complete town halls. */
    private int hallCount;
    /** Complete barracks. */
    private int barracksCount;
    /** Workers alive. */
    private int workers;
    /** Workers at a mine or carrying gold. */
    private int gold;
    /** Workers at a tree or carrying wood. */
    private int wood;
    /** Workers waiting in the queues. */
    private int queuedWorkers;
    /** Soldiers of close combat alive or waiting in a queue. */
    private int melee;
    /** Distant soldiers alive or waiting in a queue. */
    private int distant;
    /** Units waiting in the queues. */
    private int queued;
    /** Town halls of any stage. */
    private int allHalls;
    /** Town halls planned or under construction. */
    private int hallSites;
    /** Farms planned or under construction. */
    private int farmSites;
    /** Barracks of any stage. */
    private int allBarracks;
    /** Barracks planned or under construction. */
    private int barracksSites;

    /**
     * Creates the count of a side.
     *
     * @param board The objects.
     * @param minds The minds of the units.
     * @param side The side counted.
     */
    Census(Board board, Minds minds, int side)
    {
        this.board = board;
        this.minds = minds;
        this.side = side;
    }

    /**
     * Counts the side.
     */
    void count()
    {
        idleCount = 0;
        gathererCount = 0;
        workers = 0;
        gold = 0;
        wood = 0;
        melee = 0;
        distant = 0;
        final Query units = board.getUnits();
        for (int i = 0; i < units.getCount(); i++)
        {
            final long id = units.getId(i);
            final Unit unit = board.getUnit(id);
            if (unit.getSide() == side && !unit.isDead())
            {
                countUnit(id, unit);
            }
        }
        countBuildings();
    }

    /**
     * Counts a unit of the side.
     *
     * @param id The unit.
     * @param unit Its trait.
     */
    private void countUnit(long id, Unit unit)
    {
        final Kind kind = unit.getKind();
        if (kind.isWorker())
        {
            workers++;
            countWorker(id, unit);
        }
        else if (kind.isDistant())
        {
            distant++;
        }
        else
        {
            melee++;
        }
    }

    /**
     * Counts a worker by its work.
     *
     * @param id The worker.
     * @param unit Its trait.
     */
    private void countWorker(long id, Unit unit)
    {
        final Mind mind = minds.getMind(id);
        final Chore chore = unit.getChore();
        if (mind == Mind.IDLE && !minds.isRequested(id))
        {
            idle[idleCount] = id;
            idleCount++;
        }
        else if (mind == Mind.GATHER || mind == Mind.CARRY)
        {
            final boolean mine = chore.getTarget() != Chore.NO_TARGET || chore.getLoad() == Load.GOLD;
            if (mine)
            {
                gold++;
            }
            else
            {
                wood++;
            }
            if (!chore.isHidden())
            {
                gatherers[gathererCount] = id;
                gathererCount++;
            }
        }
    }

    /**
     * Counts the buildings of the side and the units in their queues.
     */
    private void countBuildings()
    {
        hallCount = 0;
        barracksCount = 0;
        queuedWorkers = 0;
        queued = 0;
        allHalls = 0;
        hallSites = 0;
        farmSites = 0;
        allBarracks = 0;
        barracksSites = 0;
        final Query buildings = board.getBuildings();
        for (int i = 0; i < buildings.getCount(); i++)
        {
            final long id = buildings.getId(i);
            final Building building = board.getBuilding(id);
            if (building.getSide() == side && building.getStage() != Building.GONE)
            {
                countBuilding(id, building);
                countQueue(building);
            }
        }
    }

    /**
     * Counts a building of the side by its kind and stage.
     *
     * @param id The building.
     * @param building Its trait.
     */
    private void countBuilding(long id, Building building)
    {
        final Kind kind = building.getKind();
        final boolean complete = building.isComplete();
        if (kind.isHall())
        {
            allHalls++;
            if (complete)
            {
                halls[hallCount] = id;
                hallCount++;
            }
            else
            {
                hallSites++;
            }
        }
        else if (kind.isTraining())
        {
            allBarracks++;
            if (complete)
            {
                barracks[barracksCount] = id;
                barracksCount++;
            }
            else
            {
                barracksSites++;
            }
        }
        else if (!complete)
        {
            farmSites++;
        }
    }

    /**
     * Counts the units waiting in the queue of a building.
     *
     * @param building The building.
     */
    private void countQueue(Building building)
    {
        for (int slot = 0; slot < building.getQueueSize(); slot++)
        {
            final Kind unit = building.getQueued(slot);
            queued++;
            if (unit.isWorker())
            {
                queuedWorkers++;
            }
            else if (unit.isDistant())
            {
                distant++;
            }
            else
            {
                melee++;
            }
        }
    }

    /**
     * Removes a worker at rest from the count, given an order.
     *
     * @param index Its index among the workers at rest.
     */
    void takeIdle(int index)
    {
        idleCount--;
        idle[index] = idle[idleCount];
    }

    /**
     * Counts a unit added to a queue by a decision.
     *
     * @param unit The unit.
     */
    void addQueued(Kind unit)
    {
        queued++;
        if (unit.isWorker())
        {
            queuedWorkers++;
        }
        else if (unit.isDistant())
        {
            distant++;
        }
        else
        {
            melee++;
        }
    }

    /**
     * Counts a building planned by a decision.
     *
     * @param kind The building.
     */
    void addPlanned(Kind kind)
    {
        if (kind.isHall())
        {
            allHalls++;
            hallSites++;
        }
        else if (kind.isTraining())
        {
            allBarracks++;
            barracksSites++;
        }
        else
        {
            farmSites++;
        }
    }

    /**
     * Counts a worker sent to gather by a decision.
     *
     * @param toGold {@code true} for gold, {@code false} for wood.
     */
    void addGatherer(boolean toGold)
    {
        if (toGold)
        {
            gold++;
        }
        else
        {
            wood++;
        }
    }

    /**
     * Tells whether a unit walks or is about to: its mind {@link Mind#MOVE}, or a change of its mind requested.
     *
     * @param id The unit.
     * @return {@code true} if it walks.
     */
    boolean isWalking(long id)
    {
        return minds.getMind(id) == Mind.MOVE || minds.isRequested(id);
    }

    /**
     * Returns the side counted.
     *
     * @return The side.
     */
    int getSide()
    {
        return side;
    }

    /**
     * Returns the workers at rest.
     *
     * @return The count.
     */
    int getIdleCount()
    {
        return idleCount;
    }

    /**
     * Returns a worker at rest.
     *
     * @param index Its index, below {@link #getIdleCount()}.
     * @return The worker.
     */
    long getIdle(int index)
    {
        return idle[index];
    }

    /**
     * Returns the workers gathering, outside a mine.
     *
     * @return The count.
     */
    int getGathererCount()
    {
        return gathererCount;
    }

    /**
     * Returns a worker gathering, outside a mine.
     *
     * @param index Its index, below {@link #getGathererCount()}.
     * @return The worker.
     */
    long getGatherer(int index)
    {
        return gatherers[index];
    }

    /**
     * Returns the complete town halls.
     *
     * @return The count.
     */
    int getHallCount()
    {
        return hallCount;
    }

    /**
     * Returns a complete town hall.
     *
     * @param index Its index, below {@link #getHallCount()}.
     * @return The building.
     */
    long getHall(int index)
    {
        return halls[index];
    }

    /**
     * Returns the complete barracks.
     *
     * @return The count.
     */
    int getBarracksCount()
    {
        return barracksCount;
    }

    /**
     * Returns a complete barracks.
     *
     * @param index Its index, below {@link #getBarracksCount()}.
     * @return The building.
     */
    long getBarracks(int index)
    {
        return barracks[index];
    }

    /**
     * Returns the workers alive and waiting in the queues.
     *
     * @return The count.
     */
    int getWorkers()
    {
        return workers + queuedWorkers;
    }

    /**
     * Returns the workers alive.
     *
     * @return The count.
     */
    int getLiving()
    {
        return workers;
    }

    /**
     * Returns the workers at a mine or carrying gold.
     *
     * @return The count.
     */
    int getGold()
    {
        return gold;
    }

    /**
     * Returns the workers at a tree or carrying wood.
     *
     * @return The count.
     */
    int getWood()
    {
        return wood;
    }

    /**
     * Returns the soldiers of close combat alive or waiting in a queue.
     *
     * @return The count.
     */
    int getMelee()
    {
        return melee;
    }

    /**
     * Returns the distant soldiers alive or waiting in a queue.
     *
     * @return The count.
     */
    int getDistant()
    {
        return distant;
    }

    /**
     * Returns the units waiting in the queues.
     *
     * @return The count.
     */
    int getQueued()
    {
        return queued;
    }

    /**
     * Returns the town halls of any stage.
     *
     * @return The count.
     */
    int getAllHalls()
    {
        return allHalls;
    }

    /**
     * Returns the town halls planned or under construction.
     *
     * @return The count.
     */
    int getHallSites()
    {
        return hallSites;
    }

    /**
     * Returns the farms planned or under construction.
     *
     * @return The count.
     */
    int getFarmSites()
    {
        return farmSites;
    }

    /**
     * Returns the barracks of any stage.
     *
     * @return The count.
     */
    int getAllBarracks()
    {
        return allBarracks;
    }

    /**
     * Returns the barracks planned or under construction.
     *
     * @return The count.
     */
    int getBarracksSites()
    {
        return barracksSites;
    }
}
