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
import com.b3dgs.lionengine.ecs.TraitType;
import com.b3dgs.lionengine.pathfinding.GoalArea;

/**
 * The trait of a unit (real-time-strategy.md, "World, steps and orders"): its kind, its side, its health, the side it
 * faces and whether it walks, which the view reads, and the state of its move, which only the rules read: the track of
 * its mind, its destination (a point, or an area such as the cells beside a tree), the world points of its path and the
 * serial of its last path request; and its work ({@link Chore}): what it carries and what it works at.
 *
 * <p>
 * The points of a path are kept in an array that grows when a longer path comes, so the moves allocate nothing once
 * the longest path of a match was met. A unit waits in place while its path is searched ({@link #isWaiting()}).
 * </p>
 *
 * @since 11.0.0
 */
public final class Unit
{
    /** Type of the trait. */
    static final TraitType<Unit> TYPE = new TraitType<>()
    {
        @Override
        public Unit create()
        {
            return new Unit();
        }

        @Override
        public void reset(Unit trait)
        {
            trait.spawn(Kind.GOBLIN_DIGGER, 0);
        }
    };

    /** Points of a path kept at first, {@code x, y} pairs. */
    private static final int INITIAL_POINTS = 32;

    /** The track of its mind. */
    private final StateTrack<Mind> track = new StateTrack<>();
    /** Its work. */
    private final Chore chore = new Chore();
    /** Its fight. */
    private final Fight fight = new Fight();
    /** The kind. */
    private Kind kind = Kind.GOBLIN_DIGGER;
    /** The side, {@code 1} or {@code 2}. */
    private int side;
    /** The health. */
    private int health;
    /** The side it faces. */
    private Facing facing = Facing.DOWN;
    /** {@code true} while it walks. */
    private boolean walking;
    /** Time in its pose, walking or standing, in seconds. */
    private double poseTime;
    /** The horizontal coordinate of its destination, in meters. */
    private double destinationX;
    /** The vertical coordinate of its destination, in meters. */
    private double destinationY;
    /** The column of the goal cell of its path request. */
    private int goalX;
    /** The row of the goal cell of its path request. */
    private int goalY;
    /** {@code true} if the destination is the exact point ordered, {@code false} for the middle of the goal cell. */
    private boolean exact;
    /** The points of its path, {@code x, y} pairs. */
    private double[] points = new double[INITIAL_POINTS * 2];
    /** The number of points of its path, {@code 0} while it has none. */
    private int count;
    /** {@code true} while its path is searched. */
    private boolean waiting;
    /** The serial of its last path request. */
    private int request;
    /** The revision of the passability its path was found on. */
    private int revision;
    /** Time it stayed slow near its destination, in seconds. */
    private double slowTime;
    /** The goal area of its path request, {@code null} for the cell of its destination. */
    private GoalArea area;
    /** The action shown at the last step. */
    private int shown;
    /** {@code true} while a rally point waits to be taken by its mind. */
    private boolean rallied;
    /** The horizontal coordinate of the rally point, in meters. */
    private double rallyX;
    /** The vertical coordinate of the rally point, in meters. */
    private double rallyY;

    /**
     * Creates a unit trait in its reset state.
     */
    public Unit()
    {
        super();
    }

    /**
     * Gives the unit its kind and side, whole and at rest.
     *
     * @param kind The kind.
     * @param side The side, {@code 1} or {@code 2}.
     */
    public void spawn(Kind kind, int side)
    {
        this.kind = kind;
        this.side = side;
        health = kind.getHealth();
        facing = Facing.DOWN;
        walking = false;
        poseTime = 0.0;
        count = 0;
        waiting = false;
        slowTime = 0.0;
        area = null;
        shown = Chore.NONE;
        rallied = false;
        chore.reset();
        fight.reset();
        track.clear();
    }

    /**
     * Sets the destination of a move and asks for a new path: the previous one is dropped.
     *
     * @param x The horizontal coordinate of the destination, in meters.
     * @param y The vertical coordinate of the destination, in meters.
     * @param point {@code true} if the destination is the exact point ordered.
     * @return The serial of the path request.
     */
    int moveTo(double x, double y, boolean point)
    {
        destinationX = x;
        destinationY = y;
        goalX = (int) Math.floor(x);
        goalY = (int) Math.floor(y);
        exact = point;
        area = null;
        return ask();
    }

    /**
     * Sets an area as the goal of a move (the cells beside a tree, a mine or a site) and asks for a new path.
     *
     * @param goal The area.
     * @param x The horizontal coordinate of the middle of the area, in meters.
     * @param y The vertical coordinate of the middle of the area, in meters.
     * @return The serial of the path request.
     */
    int approach(GoalArea goal, double x, double y)
    {
        destinationX = x;
        destinationY = y;
        goalX = (int) Math.floor(x);
        goalY = (int) Math.floor(y);
        exact = false;
        area = goal;
        return ask();
    }

    /**
     * Takes what the view reads of a unit of the server, on the client world of a player (ADR-0288): its kind, side,
     * health, facing and pose.
     *
     * @param unitKind The kind.
     * @param number The side.
     * @param points The health.
     * @param face The facing.
     * @param walk {@code true} while it walks.
     * @param pose The time of its pose, in seconds.
     */
    void mirror(Kind unitKind, int number, int points, Facing face, boolean walk, double pose)
    {
        kind = unitKind;
        side = number;
        health = points;
        facing = face;
        walking = walk;
        poseTime = pose;
    }

    /**
     * Turns the unit toward a side, as it stands.
     *
     * @param face The side it faces.
     */
    void face(Facing face)
    {
        facing = face;
    }

    /**
     * Keeps a rally point that its mind sends it to at its first update.
     *
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     */
    void rally(double x, double y)
    {
        rallied = true;
        rallyX = x;
        rallyY = y;
    }

    /**
     * Takes the rally point kept.
     *
     * @return {@code true} if one was kept; it is taken.
     */
    boolean takeRally()
    {
        final boolean taken = rallied;
        rallied = false;
        return taken;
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
     * Asks for a new path to the same destination, from where the unit is.
     *
     * @return The serial of the path request.
     */
    int ask()
    {
        count = 0;
        waiting = true;
        slowTime = 0.0;
        request++;
        return request;
    }

    /**
     * Drops the move: no path, nothing asked.
     */
    void stop()
    {
        count = 0;
        waiting = false;
        slowTime = 0.0;
        request++;
    }

    /**
     * Takes the path found: the world points to follow, the last one the destination, which may have moved to the end
     * of a partial path.
     *
     * @param path The points, {@code x, y} pairs, copied.
     * @param points The number of points, at least one.
     * @param passability The revision of the passability the path was found on.
     */
    void follow(double[] path, int points, int passability)
    {
        if (this.points.length < points * 2)
        {
            this.points = new double[points * 2];
        }
        System.arraycopy(path, 0, this.points, 0, points * 2);
        count = points;
        waiting = false;
        revision = passability;
        destinationX = path[points * 2 - 2];
        destinationY = path[points * 2 - 1];
    }

    /**
     * Sets the motion seen: the side faced and whether it walks; the time of the pose starts again when it changes.
     *
     * @param walk {@code true} if it walks.
     * @param face The side it faces.
     * @param stepSeconds The step, in seconds.
     */
    public void show(boolean walk, Facing face, double stepSeconds)
    {
        if (walk != walking || chore.getAction() != shown)
        {
            poseTime = 0.0;
        }
        else
        {
            poseTime += stepSeconds;
        }
        walking = walk;
        shown = chore.getAction();
        facing = face;
    }

    /**
     * Counts the time the unit stays slow near its destination.
     *
     * @param slow {@code true} if it was slow near its destination during the step.
     * @param stepSeconds The step, in seconds.
     * @return The time it stayed slow, in seconds, {@code 0} once it moved fast again.
     */
    double rest(boolean slow, double stepSeconds)
    {
        slowTime = slow ? slowTime + stepSeconds : 0.0;
        return slowTime;
    }

    /**
     * Returns the track of its mind.
     *
     * @return The track.
     */
    StateTrack<Mind> getTrack()
    {
        return track;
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
     * Returns the health.
     *
     * @return The health.
     */
    public int getHealth()
    {
        return health;
    }

    /**
     * Returns the side it faces.
     *
     * @return The facing.
     */
    public Facing getFacing()
    {
        return facing;
    }

    /**
     * Tells whether it walks.
     *
     * @return {@code true} while it walks.
     */
    public boolean isWalking()
    {
        return walking;
    }

    /**
     * Returns the time in its pose.
     *
     * @return The time, in seconds.
     */
    public double getPoseTime()
    {
        return poseTime;
    }

    /**
     * Returns the horizontal coordinate of its destination.
     *
     * @return The coordinate, in meters.
     */
    public double getDestinationX()
    {
        return destinationX;
    }

    /**
     * Returns the vertical coordinate of its destination.
     *
     * @return The coordinate, in meters.
     */
    public double getDestinationY()
    {
        return destinationY;
    }

    /**
     * Returns the column of the goal cell of its path request.
     *
     * @return The column.
     */
    int getGoalX()
    {
        return goalX;
    }

    /**
     * Returns the row of the goal cell of its path request.
     *
     * @return The row.
     */
    int getGoalY()
    {
        return goalY;
    }

    /**
     * Tells whether its destination is the exact point ordered.
     *
     * @return {@code true} for the exact point, {@code false} for the middle of the goal cell.
     */
    boolean isExact()
    {
        return exact;
    }

    /**
     * Returns the points of its path.
     *
     * @return The points, {@code x, y} pairs, owned by the unit, read only.
     */
    double[] getPoints()
    {
        return points;
    }

    /**
     * Returns the number of points of its path.
     *
     * @return The count, {@code 0} while it has none.
     */
    int getCount()
    {
        return count;
    }

    /**
     * Tells whether its path is searched.
     *
     * @return {@code true} while it waits for its path.
     */
    boolean isWaiting()
    {
        return waiting;
    }

    /**
     * Returns the serial of its last path request.
     *
     * @return The serial.
     */
    int getRequest()
    {
        return request;
    }

    /**
     * Returns the revision of the passability its path was found on.
     *
     * @return The revision.
     */
    int getRevision()
    {
        return revision;
    }

    /**
     * Returns its fight.
     *
     * @return The fight.
     */
    public Fight getFight()
    {
        return fight;
    }

    /**
     * Takes health away.
     *
     * @param amount The health taken, positive.
     * @return The health left, {@code 0} or less when dead.
     */
    public int hurt(int amount)
    {
        health -= amount;
        return health;
    }

    /**
     * Tells whether the unit died this step: its health is gone, it leaves the world at the end of the step.
     *
     * @return {@code true} if dead.
     */
    public boolean isDead()
    {
        return health <= 0;
    }

    /**
     * Returns the work of the unit.
     *
     * @return Its chore.
     */
    public Chore getChore()
    {
        return chore;
    }

    /**
     * Returns the goal area of its path request.
     *
     * @return The area, {@code null} for the cell of its destination.
     */
    GoalArea getArea()
    {
        return area;
    }
}
