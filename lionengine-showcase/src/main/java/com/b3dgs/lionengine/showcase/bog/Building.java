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

import com.b3dgs.lionengine.ecs.TraitType;
import com.b3dgs.lionengine.pathfinding.GoalArea;
import com.b3dgs.lionengine.pathfinding.GoalReach;

/**
 * The trait of a building (real-time-strategy.md, "World, steps and orders" and "Economy"): its kind, its side, its
 * health, the bottom-left cell of its footprint and its stage: planned (the order to build it accepted, its footprint
 * not yet taken), a site (its footprint taken, built by the work of its workers) or complete. A complete building that
 * trains has a queue of at most {@value #QUEUE} units, the progress of the head of the queue and a rally point.
 *
 * <p>
 * A site starts with {@code 1/10} of the health of the building and gains health with its progress. The cells beside
 * its footprint are its goal area ({@link #getArea()}), made at each raise.
 * </p>
 *
 * @since 11.0.0
 */
public final class Building
{
    /** Type of the trait. */
    static final TraitType<Building> TYPE = new TraitType<>()
    {
        @Override
        public Building create()
        {
            return new Building();
        }

        @Override
        public void reset(Building trait)
        {
            trait.raise(Kind.GREAT_HUT, 0, 0, 0);
        }
    };

    /** Stage: the order accepted, the footprint not yet taken. */
    static final int PLANNED = 0;
    /** Stage: a site on its footprint. */
    public static final int SITE = 1;
    /** Stage: complete. */
    public static final int COMPLETE = 2;
    /** Stage: removed (cancelled or destroyed), gone at the next flush. */
    static final int GONE = 3;
    /** The most units of a training queue. */
    public static final int QUEUE = 5;
    /** The part of the health of a building a site starts with. */
    static final double SITE_HEALTH = 0.1;
    /** Half of a size. */
    private static final double HALF = 0.5;

    /** The units of the queue, the head first. */
    private final Kind[] trainees = new Kind[QUEUE];
    /** The kind. */
    private Kind kind = Kind.GREAT_HUT;
    /** The side, {@code 1} or {@code 2}. */
    private int side;
    /** The health. */
    private int health;
    /** The column of the bottom-left cell of the footprint. */
    private int cellX;
    /** The row of the bottom-left cell of the footprint. */
    private int cellY;
    /** The stage. */
    private int stage;
    /** The work done on the site, in seconds of one worker. */
    private double work;
    /** Time a planned building waited for its footprint, in seconds. */
    private double wait;
    /** The cells beside the footprint. */
    private GoalArea area;
    /** The number of units in the queue. */
    private int size;
    /** Time the head of the queue trained, in seconds. */
    private double training;
    /** {@code true} once the training of the head started (its food used). */
    private boolean started;
    /** {@code true} once the lack of food was told for the head. */
    private boolean told;
    /** {@code true} if a rally point is set. */
    private boolean rallied;
    /** The horizontal coordinate of the rally point, in meters. */
    private double rallyX;
    /** The vertical coordinate of the rally point, in meters. */
    private double rallyY;
    /** The sides that have seen it, a bit per side. */
    private int seen;

    /**
     * Creates a building trait in its reset state.
     */
    public Building()
    {
        super();
    }

    /**
     * Gives the building its kind, side and footprint, complete and whole.
     *
     * @param kind The kind.
     * @param side The side, {@code 1} or {@code 2}.
     * @param x The column of the bottom-left cell of its footprint.
     * @param y The row of the bottom-left cell of its footprint.
     */
    void raise(Kind kind, int side, int x, int y)
    {
        this.kind = kind;
        this.side = side;
        health = kind.getHealth();
        cellX = x;
        cellY = y;
        stage = COMPLETE;
        work = kind.getTime();
        wait = 0.0;
        area = new GoalArea(Math.max(0, x), Math.max(0, y), kind.getSize(), kind.getSize(), GoalReach.BESIDE);
        size = 0;
        training = 0.0;
        started = false;
        told = false;
        rallied = false;
        seen = 0;
    }

    /**
     * Gives the building its kind, side and footprint, planned: no health and no work yet.
     *
     * @param kind The kind.
     * @param side The side, {@code 1} or {@code 2}.
     * @param x The column of the bottom-left cell of its footprint.
     * @param y The row of the bottom-left cell of its footprint.
     */
    public void plan(Kind kind, int side, int x, int y)
    {
        raise(kind, side, x, y);
        stage = PLANNED;
        health = 0;
        work = 0.0;
    }

    /**
     * Starts the site on its footprint, with its health of a site.
     */
    public void start()
    {
        stage = SITE;
        health = Math.max(1, (int) Math.round(kind.getHealth() * SITE_HEALTH));
    }

    /**
     * Adds work to the site; its health follows the progress.
     *
     * @param seconds The work, in seconds of one worker.
     * @return {@code true} if the building is complete.
     */
    public boolean build(double seconds)
    {
        work = Math.min(kind.getTime(), work + seconds);
        final double progress = getProgress();
        health = Math.max(health, (int) Math.round(kind.getHealth() * (SITE_HEALTH + (1.0 - SITE_HEALTH) * progress)));
        if (work >= kind.getTime())
        {
            stage = COMPLETE;
            health = kind.getHealth();
        }
        return stage == COMPLETE;
    }

    /**
     * Takes the identity of a building of the server, on the client world of a player (ADR-0288): its kind, side and
     * footprint, the cells beside it made again only when they change.
     *
     * @param building The kind.
     * @param number The side.
     * @param x The column of the bottom-left cell of the footprint.
     * @param y The row of the bottom-left cell of the footprint.
     */
    void mirror(Kind building, int number, int x, int y)
    {
        if (area == null || kind != building || cellX != x || cellY != y)
        {
            final int edge = building.getSize();
            area = new GoalArea(Math.max(0, x), Math.max(0, y), edge, edge, GoalReach.BESIDE);
        }
        kind = building;
        side = number;
        cellX = x;
        cellY = y;
    }

    /**
     * Takes the state of a building of the server, on the client world of a player (ADR-0288), its queue emptied.
     *
     * @param points The health.
     * @param shownStage The stage.
     * @param done The work done on its construction, in seconds.
     * @param trained The time of the training of the head, in seconds.
     * @param training {@code true} once the training of the head started.
     */
    void mirror(int points, int shownStage, double done, double trained, boolean training)
    {
        health = points;
        stage = shownStage;
        work = done;
        this.training = trained;
        started = training;
        while (size > 0)
        {
            size--;
            trainees[size] = null;
        }
    }

    /**
     * Marks the building removed: cancelled or destroyed, gone at the next flush.
     */
    void remove()
    {
        stage = GONE;
        size = 0;
    }

    /**
     * Adds time to the wait of a planned building for its footprint.
     *
     * @param seconds The time, in seconds.
     * @return The time waited, in seconds.
     */
    double waitFor(double seconds)
    {
        wait += seconds;
        return wait;
    }

    /**
     * Adds a unit at the end of the queue.
     *
     * @param unit The unit, the queue not full.
     */
    void enqueue(Kind unit)
    {
        trainees[size] = unit;
        size++;
    }

    /**
     * Removes a unit of the queue; removing the head drops its training.
     *
     * @param slot The slot, {@code 0} for the head.
     * @return The unit removed.
     */
    Kind dequeue(int slot)
    {
        final Kind removed = trainees[slot];
        System.arraycopy(trainees, slot + 1, trainees, slot, size - slot - 1);
        size--;
        trainees[size] = null;
        if (slot == 0)
        {
            training = 0.0;
            started = false;
            told = false;
        }
        return removed;
    }

    /**
     * Starts the training of the head.
     */
    void startTraining()
    {
        started = true;
        told = false;
    }

    /**
     * Adds time to the training of the head.
     *
     * @param seconds The time, in seconds.
     * @return The time trained, in seconds.
     */
    double train(double seconds)
    {
        training += seconds;
        return training;
    }

    /**
     * Marks the lack of food as told for the head.
     *
     * @return {@code true} if it was not told yet.
     */
    boolean tell()
    {
        final boolean first = !told;
        told = true;
        return first;
    }

    /**
     * Sets the rally point.
     *
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     */
    void setRally(double x, double y)
    {
        rallied = true;
        rallyX = x;
        rallyY = y;
    }

    /**
     * Returns the kind.
     *
     * @return The kind.
     */
    public Kind getKind()
    {
        return kind;
    }

    /**
     * Returns the side.
     *
     * @return {@code 1} or {@code 2}.
     */
    public int getSide()
    {
        return side;
    }

    /**
     * Takes health away.
     *
     * @param amount The health taken, positive.
     * @return The health left, {@code 0} or less when it falls.
     */
    public int hurt(int amount)
    {
        health -= amount;
        return health;
    }

    /**
     * Tells that a side saw it (real-time-strategy.md, "Fog"): it stays drawn for that side under the veil.
     *
     * @param side The side, {@code 1} or {@code 2}.
     */
    void see(int side)
    {
        seen |= 1 << side - 1;
    }

    /**
     * Tells whether a side has seen it.
     *
     * @param side The side, {@code 1} or {@code 2}.
     * @return {@code true} if seen once.
     */
    boolean isSeenBy(int side)
    {
        return (seen & 1 << side - 1) != 0;
    }

    /**
     * Tells whether it stands: a site or a building complete, which can be attacked and seen.
     *
     * @return {@code true} if standing.
     */
    public boolean isStanding()
    {
        return stage == SITE || stage == COMPLETE;
    }

    /**
     * Returns the distance from a point to its footprint: {@code 0} inside it.
     *
     * @param x The horizontal coordinate of the point, in meters.
     * @param y The vertical coordinate of the point, in meters.
     * @return The distance, in meters.
     */
    double distance(double x, double y)
    {
        final int across = kind.getSize();
        final double dx = Math.max(0.0, Math.max(cellX - x, x - (cellX + across)));
        final double dy = Math.max(0.0, Math.max(cellY - y, y - (cellY + across)));
        return Math.hypot(dx, dy);
    }

    /**
     * Returns its health.
     *
     * @return The health.
     */
    public int getHealth()
    {
        return health;
    }

    /**
     * Returns the column of the bottom-left cell of the footprint.
     *
     * @return The column.
     */
    public int getCellX()
    {
        return cellX;
    }

    /**
     * Returns the row of the bottom-left cell of the footprint.
     *
     * @return The row.
     */
    public int getCellY()
    {
        return cellY;
    }

    /**
     * Returns the stage.
     *
     * @return {@link #PLANNED}, {@link #SITE}, {@link #COMPLETE} or {@link #GONE}.
     */
    public int getStage()
    {
        return stage;
    }

    /**
     * Tells whether the building is complete.
     *
     * @return {@code true} if complete.
     */
    public boolean isComplete()
    {
        return stage == COMPLETE;
    }

    /**
     * Returns the progress of the construction.
     *
     * @return The work done over the work needed, {@code 0} to {@code 1}.
     */
    public double getProgress()
    {
        return work / kind.getTime();
    }

    /**
     * Returns the work done on the construction.
     *
     * @return The time worked, in seconds.
     */
    double getWork()
    {
        return work;
    }

    /**
     * Returns the time of the training of the head.
     *
     * @return The time trained, in seconds.
     */
    double getTraining()
    {
        return training;
    }

    /**
     * Returns the cells beside the footprint.
     *
     * @return The goal area, reached beside.
     */
    GoalArea getArea()
    {
        return area;
    }

    /**
     * Returns the number of units in the queue.
     *
     * @return The count, at most {@value #QUEUE}.
     */
    public int getQueueSize()
    {
        return size;
    }

    /**
     * Returns a unit of the queue.
     *
     * @param slot The slot, {@code 0} for the head.
     * @return The unit.
     */
    public Kind getQueued(int slot)
    {
        return trainees[slot];
    }

    /**
     * Tells whether the training of the head started.
     *
     * @return {@code true} once started.
     */
    boolean isTraining()
    {
        return started;
    }

    /**
     * Returns the progress of the training of the head.
     *
     * @return The time trained over the time of the unit, {@code 0} without a queue.
     */
    public double getTrainingProgress()
    {
        return size == 0 ? 0.0 : Math.min(1.0, training / trainees[0].getTime());
    }

    /**
     * Tells whether a rally point is set.
     *
     * @return {@code true} if set.
     */
    boolean isRallied()
    {
        return rallied;
    }

    /**
     * Returns the horizontal coordinate of the rally point.
     *
     * @return The coordinate, in meters.
     */
    double getRallyX()
    {
        return rallyX;
    }

    /**
     * Returns the vertical coordinate of the rally point.
     *
     * @return The coordinate, in meters.
     */
    double getRallyY()
    {
        return rallyY;
    }

    /**
     * Returns the horizontal coordinate of the middle of its footprint.
     *
     * @return The coordinate, in meters.
     */
    double getMiddleX()
    {
        return cellX + kind.getSize() * HALF;
    }

    /**
     * Returns the vertical coordinate of the middle of its footprint.
     *
     * @return The coordinate, in meters.
     */
    double getMiddleY()
    {
        return cellY + kind.getSize() * HALF;
    }
}
