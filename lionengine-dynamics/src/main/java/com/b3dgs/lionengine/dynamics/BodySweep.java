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
package com.b3dgs.lionengine.dynamics;

import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.BroadPhase;
import com.b3dgs.lionengine.physics.ConvexShape;
import com.b3dgs.lionengine.physics.ShapeQuery;

/**
 * The time of impact of the swept bodies against the static and kinematic bodies and the solid tiles, by conservative
 * advancement (REQ-DYN-003, REQ-DYN-006, REQ-DYN-007, ADR-0221, ADR-0233, ADR-0590, ADR-0591).
 *
 * <p>
 * Run after the velocity iterations, before the positions are integrated, for each awake dynamic swept body that is not
 * a trigger: its move over the step (its velocity and spin times the step, poses interpolated linearly) is tested
 * against each static or kinematic body that is not a trigger, whose layers and masks accept it and that no joint keeps
 * from colliding with it (ADR-0239), found by the broad phase in the
 * box the body sweeps (grown by the farthest move of a kinematic body), and against each tile of the
 * {@link ShapeQuery} in that box. A shape the body already touches at the start of the step is skipped (the contacts
 * of the step handle it). Otherwise, from {@code t = 0}, the body is advanced by the separation of the two shapes
 * ({@link Separation}) plus {@value #TARGET} times the slop, divided by the fastest approach of any of their points
 * along the separating axis (their relative move along it, plus each turn times the farthest vertex from the center);
 * it stops when the separation is at most minus {@value #ACCEPT} times the slop (a hit), when the shapes stop
 * approaching or the move ends (no hit), or after {@value #MAX_ADVANCES} advances (a hit at the last safe fraction).
 * Each part of the body is tested against each part of the other one, and a one-way platform or a sided cell stops the
 * body only by a solid side that the whole body is beyond at the start of the step ({@link OneWaySides}).
 * The body moves only to its earliest hit, its velocity kept, so that the next step finds the contact and solves it;
 * the rest of the step is lost. The overlap aimed at, twice the slop, is deeper than a resting contact, so that a
 * body rolling on a row of tiles does not stop at their seams. Allocates nothing once its buffer fits the busiest
 * query.
 * </p>
 */
final class BodySweep
{
    /** Overlap aimed at by an advance, in slops. */
    static final double TARGET = 2.0;
    /** Least overlap of a hit, in slops. */
    static final double ACCEPT = 1.5;
    /** Largest number of advances against one shape. */
    static final int MAX_ADVANCES = 20;
    /** No hit. */
    private static final double NONE = Double.POSITIVE_INFINITY;
    /** Values of a pose and its move. */
    private static final int POSE = 6;
    /** Index of the horizontal coordinate in a pose, in meters. */
    private static final int X = 0;
    /** Index of the vertical coordinate in a pose, in meters. */
    private static final int Y = 1;
    /** Index of the angle in a pose, in radians. */
    private static final int ANGLE = 2;
    /** Index of the horizontal move in a pose, in meters. */
    private static final int MOVE_X = 3;
    /** Index of the vertical move in a pose, in meters. */
    private static final int MOVE_Y = 4;
    /** Index of the turn in a pose, in radians. */
    private static final int TURN = 5;

    /** The separation of the shapes. */
    private final Separation separation = new Separation();
    /** The tile being tested. */
    private ConvexShape tile;
    /** The box the body sweeps. */
    private final Box swept = new Box();
    /** The tiles found in the swept box. */
    private final TileBuffer tiles = new TileBuffer();
    /** The one-way sides of these tiles. */
    private final OneWaySides sides = new OneWaySides(tiles);
    /** The body indices found in the swept box. */
    private int[] found;
    /** The swept body. */
    private RigidBody moving;
    /** The part of the swept body being tested. */
    private int movingPart;
    /** The part of the other body being tested. */
    private int otherPart;
    /** The index of the swept body in the step. */
    private int movingIndex;
    /** The joints of the step. */
    private Joints joints;
    /** The other body, {@code null} for the tile. */
    private RigidBody other;
    /** Start pose and move of the swept body, by the indices {@link #X} to {@link #TURN}. */
    private final double[] movingPose = new double[POSE];
    /** Start pose and move of the other body, as {@link #movingPose}. */
    private final double[] otherPose = new double[POSE];
    /** Farthest point of the swept body from its center that a turn moves, in meters. */
    private double movingReach;
    /** Farthest point of the other body from its center that a turn moves, in meters. */
    private double otherReach;

    /**
     * Creates the sweep.
     *
     * @param capacity The initial capacity of bodies found, positive.
     */
    BodySweep(int capacity)
    {
        super();
        found = new int[capacity];
    }

    /**
     * Computes the fraction of the step each swept body moves.
     *
     * @param bodies The bodies, their velocities solved, at the poses of the start of the step, their fractions
     *            {@code 1}.
     * @param broadPhase The broad phase of the step, holding the grown box of each body at its index.
     * @param query The solid tiles, {@code null} for none.
     * @param joints The joints, bound to the bodies of the step.
     * @param settings The settings.
     * @param step The step, in seconds.
     */
    void sweep(Bodies bodies,
               BroadPhase broadPhase,
               ShapeQuery query,
               Joints joints,
               DynamicsSettings settings,
               double step)
    {
        this.joints = joints;
        double reach = -1.0;
        for (int i = 0; i < bodies.count; i++)
        {
            final RigidBody body = bodies.traits[i];
            if (bodies.awake[i] && bodies.isDynamic(i) && body.isSwept() && !body.isTrigger())
            {
                if (reach < 0.0)
                {
                    reach = kinematicReach(bodies, step);
                }
                bodies.fraction[i] = Math.min(1.0, advance(bodies, i, broadPhase, query, settings, step, reach));
            }
        }
    }

    /**
     * Returns the earliest hit of a swept body.
     *
     * @param bodies The bodies.
     * @param i The swept body index.
     * @param broadPhase The broad phase of the step.
     * @param query The solid tiles, {@code null} for none.
     * @param settings The settings.
     * @param step The step, in seconds.
     * @param reach The farthest move of a kinematic body over the step, in meters.
     * @return The fraction of the step to the earliest hit, {@link #NONE} if none.
     */
    private double advance(Bodies bodies,
                           int i,
                           BroadPhase broadPhase,
                           ShapeQuery query,
                           DynamicsSettings settings,
                           double step,
                           double reach)
    {
        moving = bodies.traits[i];
        movingIndex = i;
        movingReach = setPose(bodies, i, step, movingPose);
        final double radius = moving.isCircle() ? moving.getCircle().getRadius() : movingReach;
        final double margin = radius + reach + TARGET * settings.getSlop();
        final double endX = movingPose[X] + movingPose[MOVE_X];
        final double endY = movingPose[Y] + movingPose[MOVE_Y];
        swept.set((movingPose[X] + endX) / 2.0,
                  (movingPose[Y] + endY) / 2.0,
                  Math.abs(movingPose[MOVE_X]) + margin * 2.0,
                  Math.abs(movingPose[MOVE_Y]) + margin * 2.0);
        double best = NONE;
        final int count = queryBodies(broadPhase);
        for (int k = 0; k < count; k++)
        {
            final int j = found[k];
            if (isObstacle(bodies, j))
            {
                other = bodies.traits[j];
                otherReach = setPose(bodies, j, step, otherPose);
                best = Math.min(best, sweepBody(settings.getSlop()));
            }
        }
        if (query != null)
        {
            best = Math.min(best, sweepTiles(query, settings.getSlop()));
        }
        return best;
    }

    /**
     * Returns the earliest hit of the swept body against the tiles of the swept box.
     *
     * @param query The solid tiles.
     * @param slop The slop, in meters.
     * @return The fraction of the step to the earliest hit, {@link #NONE} if none.
     */
    private double sweepTiles(ShapeQuery query, double slop)
    {
        other = null;
        otherReach = 0.0;
        for (int k = 0; k < POSE; k++)
        {
            otherPose[k] = 0.0;
        }
        final int count = tiles.query(query, swept);
        place(moving, movingPose, 0.0);
        sides.begin(moving.geometry, 0.0, 0.0, 2.0 * slop);
        double best = NONE;
        for (int t = 0; t < count; t++)
        {
            tile = tiles.place(t, 0.0, 0.0);
            for (movingPart = 0; tile != null && movingPart < moving.geometry.getPartCount(); movingPart++)
            {
                final double hit = toi(slop);
                if (hit < best && sides.isMet(t, -separation.axisX, -separation.axisY, false))
                {
                    best = hit;
                }
            }
        }
        return best;
    }

    /**
     * Returns the earliest hit of the parts of the swept body against those of the other body.
     *
     * @param slop The slop, in meters.
     * @return The fraction of the step to the earliest hit, {@link #NONE} if none.
     */
    private double sweepBody(double slop)
    {
        double best = NONE;
        for (movingPart = 0; movingPart < moving.geometry.getPartCount(); movingPart++)
        {
            for (otherPart = 0; otherPart < other.geometry.getPartCount(); otherPart++)
            {
                best = Math.min(best, toi(slop));
            }
        }
        return best;
    }

    /**
     * Returns the time of impact of the swept body against the other shape, by conservative advancement.
     *
     * @param slop The slop, in meters.
     * @return The fraction of the step of the hit, {@link #NONE} if none.
     */
    private double toi(double slop)
    {
        double result = NONE;
        double t = 0.0;
        double gap = separateAt(t);
        if (gap > 0.0)
        {
            int advances = 0;
            while (advances < MAX_ADVANCES && t < 1.0 && gap > -ACCEPT * slop)
            {
                t = next(t, gap, TARGET * slop);
                gap = t < 1.0 ? separateAt(t) : gap;
                advances++;
            }
            result = t < 1.0 ? t : NONE;
        }
        return result;
    }

    /**
     * Returns the fraction of the next advance: the separation plus the overlap aimed at, over the fastest approach
     * along the separating axis.
     *
     * @param t The current fraction.
     * @param gap The separation at the current fraction, in meters.
     * @param target The overlap aimed at, in meters.
     * @return The next fraction, {@link #NONE} if the shapes do not approach.
     */
    private double next(double t, double gap, double target)
    {
        final double moveX = movingPose[MOVE_X] - otherPose[MOVE_X];
        final double moveY = movingPose[MOVE_Y] - otherPose[MOVE_Y];
        final double turns = Math.abs(movingPose[TURN]) * movingReach + Math.abs(otherPose[TURN]) * otherReach;
        final double approach = moveX * separation.axisX + moveY * separation.axisY + turns;
        return approach > 0.0 ? t + (gap + target) / approach : NONE;
    }

    /**
     * Places the swept body and the other body at a fraction of the step and returns their separation.
     *
     * @param t The fraction.
     * @return The separation, in meters, its axis in {@link #separation}.
     */
    private double separateAt(double t)
    {
        place(moving, movingPose, t);
        final double gap;
        if (other == null)
        {
            gap = separate(moving.geometry, movingPart, tile);
        }
        else
        {
            place(other, otherPose, t);
            gap = separate(moving.geometry, other.geometry);
        }
        return gap;
    }

    /**
     * Returns the separation of the tested parts of two bodies, their shapes placed.
     *
     * @param a The shape of the body {@code A}.
     * @param b The shape of the body {@code B}.
     * @return The separation, in meters.
     */
    private double separate(BodyShape a, BodyShape b)
    {
        final double gap;
        if (!b.isRound(otherPart))
        {
            gap = separate(a, movingPart, b.getHull(otherPart));
        }
        else if (a.isRound(movingPart))
        {
            gap = separation.circles(a.getRound(movingPart), b.getRound(otherPart));
        }
        else
        {
            gap = separation.shapeCircle(a.getHull(movingPart), b.getRound(otherPart));
        }
        return gap;
    }

    /**
     * Returns the separation of a part and a hull.
     *
     * @param a The shape of the body {@code A}, placed.
     * @param part The part.
     * @param hull The hull.
     * @return The separation, in meters.
     */
    private double separate(BodyShape a, int part, ConvexShape hull)
    {
        return a.isRound(part) ? separation.circleShape(a.getRound(part), hull)
                               : separation.shapes(a.getHull(part), hull);
    }

    /**
     * Finds the bodies whose grown box overlaps the swept box, growing the buffer when they do not fit.
     *
     * @param broadPhase The broad phase.
     * @return The number of bodies found.
     */
    private int queryBodies(BroadPhase broadPhase)
    {
        int count = broadPhase.query(swept, found);
        if (count > found.length)
        {
            found = new int[Math.max(count, found.length * 2)];
            count = broadPhase.query(swept, found);
        }
        return count;
    }

    /**
     * Tells whether a body may stop the swept body: static or kinematic, not a trigger, not the box of a platform
     * object (whose one-way contact the next step solves, ADR-0257), its layers and masks accepting it, no joint
     * keeping them from colliding.
     *
     * @param bodies The bodies.
     * @param j The body index.
     * @return {@code true} for an obstacle.
     */
    private boolean isObstacle(Bodies bodies, int j)
    {
        final RigidBody body = bodies.traits[j];
        final boolean meets = NarrowPhase.accepts(moving, body) && !joints.excludes(movingIndex, j);
        return !bodies.isDynamic(j) && !body.isTrigger() && !bodies.platform[j] && meets;
    }

    /**
     * Writes the start pose and the move of a body over the step, and returns the farthest point that a turn moves.
     *
     * @param bodies The bodies.
     * @param i The body index.
     * @param step The step, in seconds.
     * @param pose The pose receiving x, y, angle, move x, move y and turn.
     * @return The farthest point from the center that a turn moves, {@code 0} for a circle, in meters.
     */
    private static double setPose(Bodies bodies, int i, double step, double[] pose)
    {
        pose[X] = bodies.x[i];
        pose[Y] = bodies.y[i];
        pose[ANGLE] = bodies.angle[i];
        pose[MOVE_X] = bodies.velocityX[i] * step;
        pose[MOVE_Y] = bodies.velocityY[i] * step;
        pose[TURN] = bodies.spin[i] * step;
        return bodies.traits[i].geometry.getReach();
    }

    /**
     * Places a body at a fraction of its move.
     *
     * @param body The body.
     * @param pose Its start pose and move.
     * @param t The fraction.
     */
    private static void place(RigidBody body, double[] pose, double t)
    {
        final double angle = pose[ANGLE] + pose[TURN] * t;
        body.geometry.place(pose[X] + pose[MOVE_X] * t, pose[Y] + pose[MOVE_Y] * t, Radians.toDegrees(angle));
    }

    /**
     * Returns the farthest move of a kinematic body over the step: its move plus its turn times its farthest vertex.
     *
     * @param bodies The bodies.
     * @param step The step, in seconds.
     * @return The farthest move, in meters.
     */
    private static double kinematicReach(Bodies bodies, double step)
    {
        double reach = 0.0;
        for (int i = 0; i < bodies.count; i++)
        {
            if (!bodies.isDynamic(i) && bodies.awake[i])
            {
                final double speed = Math.sqrt(bodies.velocityX[i] * bodies.velocityX[i]
                                               + bodies.velocityY[i] * bodies.velocityY[i]);
                final double turn = Math.abs(bodies.spin[i]) * bodies.traits[i].geometry.getReach();
                reach = Math.max(reach, (speed + turn) * step);
            }
        }
        return reach;
    }
}
