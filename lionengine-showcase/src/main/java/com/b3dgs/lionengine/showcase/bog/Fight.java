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

/**
 * The fight of a unit (ADR-0272, "Combat"; ADR-0286), part of its {@link Unit} trait: its target, whether an order
 * gave it (no chase limit) or the unit took it itself (chased up to twice its sight from where the chase started),
 * the point of an attack-move, the attack in progress and its time, and the last unit that hurt it. The rules write
 * it; the view reads only whether an attack runs and its time, for the pose.
 */
final class Fight
{
    /** No object. */
    static final long NONE = -1L;

    /** The target, {@link #NONE} if none. */
    private long target = NONE;
    /** Whether an order gave the target. */
    private boolean ordered;
    /** Whether the unit fights on its way to a point. */
    private boolean advancing;
    /** Whether the unit of an attack-move walks to its point. */
    private boolean marching;
    /** The point of the attack-move, horizontal coordinate, in meters. */
    private double pointX;
    /** The point of the attack-move, vertical coordinate, in meters. */
    private double pointY;
    /** Where the chase started, horizontal coordinate, in meters. */
    private double fromX;
    /** Where the chase started, vertical coordinate, in meters. */
    private double fromY;
    /** Whether an attack runs. */
    private boolean striking;
    /** The time of the attack running, in seconds. */
    private double time;
    /** Whether the blow or the shot of the attack running left. */
    private boolean struck;
    /** Where the target was at the last path asked, horizontal coordinate, in meters. */
    private double aimX;
    /** Where the target was at the last path asked, vertical coordinate, in meters. */
    private double aimY;
    /** Time since the last path asked, in seconds. */
    private double asked;
    /** The last unit that hurt this one, {@link #NONE} if none. */
    private long attacker = NONE;
    /** The post taken around the target, {@link Posts#NONE} if none. */
    private int post = Posts.NONE;
    /** Time held within range off the post, at rest, in seconds. */
    private double held;

    /**
     * Creates a fight, no target.
     */
    Fight()
    {
        super();
    }

    /**
     * Takes what the view reads of the fight of a unit of the server, on the client world of a player (ADR-0288).
     *
     * @param strike {@code true} while it strikes.
     * @param elapsed The time of its attack, in seconds.
     */
    void mirror(boolean strike, double elapsed)
    {
        striking = strike;
        time = elapsed;
    }

    /**
     * Forgets everything: no target, no attack, no attacker.
     */
    void reset()
    {
        drop();
        advancing = false;
        marching = false;
        attacker = NONE;
    }

    /**
     * Takes a target given by an order: chased without limit.
     *
     * @param id The target.
     */
    void order(long id)
    {
        target = id;
        ordered = true;
        advancing = false;
        striking = false;
        asked = Double.POSITIVE_INFINITY;
        post = Posts.NONE;
        held = 0.0;
    }

    /**
     * Takes a target the unit chose itself: chased up to twice its sight from where it stands.
     *
     * @param id The target.
     * @param x The horizontal coordinate of the unit, in meters.
     * @param y The vertical coordinate of the unit, in meters.
     */
    void engage(long id, double x, double y)
    {
        target = id;
        ordered = false;
        striking = false;
        marching = false;
        fromX = x;
        fromY = y;
        asked = Double.POSITIVE_INFINITY;
        post = Posts.NONE;
        held = 0.0;
    }

    /**
     * Turns to another target the unit chose itself, from a target whose first posts were all held: the chase still
     * counts from where it started.
     *
     * @param id The target.
     */
    void retarget(long id)
    {
        target = id;
        striking = false;
        asked = Double.POSITIVE_INFINITY;
        post = Posts.NONE;
        held = 0.0;
    }

    /**
     * Fights on the way to a point: an attack-move.
     *
     * @param x The horizontal coordinate of the point, in meters.
     * @param y The vertical coordinate of the point, in meters.
     */
    void advance(double x, double y)
    {
        drop();
        advancing = true;
        marching = false;
        pointX = x;
        pointY = y;
    }

    /**
     * Drops the target and the attack running; an attack-move goes on.
     */
    void drop()
    {
        target = NONE;
        ordered = false;
        striking = false;
        struck = false;
        time = 0.0;
        post = Posts.NONE;
        held = 0.0;
    }

    /**
     * Ends the attack-move.
     */
    void arrive()
    {
        advancing = false;
        marching = false;
    }

    /**
     * Tells that the unit of an attack-move walks to its point.
     */
    void march()
    {
        marching = true;
    }

    /**
     * Tells whether the unit of an attack-move walks to its point.
     *
     * @return {@code true} if marching.
     */
    boolean isMarching()
    {
        return marching;
    }

    /**
     * Starts an attack.
     */
    void strike()
    {
        striking = true;
        struck = false;
        time = 0.0;
    }

    /**
     * Advances the attack running.
     *
     * @param seconds The time passed, in seconds.
     * @return The time of the attack, in seconds.
     */
    double advanceAttack(double seconds)
    {
        time += seconds;
        return time;
    }

    /**
     * Tells that the blow or the shot of the attack left.
     */
    void land()
    {
        struck = true;
    }

    /**
     * Ends the attack running.
     */
    void rest()
    {
        striking = false;
    }

    /**
     * Keeps where the target was when a path was asked.
     *
     * @param x The horizontal coordinate of the target, in meters.
     * @param y The vertical coordinate of the target, in meters.
     */
    void aim(double x, double y)
    {
        aimX = x;
        aimY = y;
        asked = 0.0;
    }

    /**
     * Counts the time since the last path asked.
     *
     * @param seconds The time passed, in seconds.
     * @return The time since the last path asked, in seconds.
     */
    double wait(double seconds)
    {
        asked += seconds;
        return asked;
    }

    /**
     * Takes a post around the target.
     *
     * @param index The post, {@link Posts#NONE} if none.
     */
    void take(int index)
    {
        post = index;
    }

    /**
     * Counts the time the unit is held within range off its post, at rest.
     *
     * @param seconds The time passed, in seconds; {@code 0} restarts the count.
     * @return The time held, in seconds.
     */
    double hold(double seconds)
    {
        if (seconds > 0.0)
        {
            held += seconds;
        }
        else
        {
            held = 0.0;
        }
        return held;
    }

    /**
     * Keeps the last unit that hurt this one.
     *
     * @param id The unit.
     */
    void hurtBy(long id)
    {
        attacker = id;
    }

    /**
     * Returns the target.
     *
     * @return The target, {@link #NONE} if none.
     */
    long getTarget()
    {
        return target;
    }

    /**
     * Tells whether an order gave the target.
     *
     * @return {@code true} if ordered.
     */
    boolean isOrdered()
    {
        return ordered;
    }

    /**
     * Tells whether the unit fights on its way to a point.
     *
     * @return {@code true} during an attack-move.
     */
    boolean isAdvancing()
    {
        return advancing;
    }

    /**
     * Returns the point of the attack-move, horizontal coordinate.
     *
     * @return The coordinate, in meters.
     */
    double getPointX()
    {
        return pointX;
    }

    /**
     * Returns the point of the attack-move, vertical coordinate.
     *
     * @return The coordinate, in meters.
     */
    double getPointY()
    {
        return pointY;
    }

    /**
     * Returns where the chase started, horizontal coordinate.
     *
     * @return The coordinate, in meters.
     */
    double getFromX()
    {
        return fromX;
    }

    /**
     * Returns where the chase started, vertical coordinate.
     *
     * @return The coordinate, in meters.
     */
    double getFromY()
    {
        return fromY;
    }

    /**
     * Tells whether an attack runs.
     *
     * @return {@code true} if striking.
     */
    boolean isStriking()
    {
        return striking;
    }

    /**
     * Tells whether the blow or the shot of the attack running left.
     *
     * @return {@code true} if struck.
     */
    boolean hasStruck()
    {
        return struck;
    }

    /**
     * Returns the time of the attack running.
     *
     * @return The time, in seconds.
     */
    double getTime()
    {
        return time;
    }

    /**
     * Returns where the target was when a path was asked, horizontal coordinate.
     *
     * @return The coordinate, in meters.
     */
    double getAimX()
    {
        return aimX;
    }

    /**
     * Returns where the target was when a path was asked, vertical coordinate.
     *
     * @return The coordinate, in meters.
     */
    double getAimY()
    {
        return aimY;
    }

    /**
     * Returns the last unit that hurt this one.
     *
     * @return The unit, {@link #NONE} if none.
     */
    long getAttacker()
    {
        return attacker;
    }

    /**
     * Returns the post taken around the target.
     *
     * @return The post, {@link Posts#NONE} if none.
     */
    int getPost()
    {
        return post;
    }
}
