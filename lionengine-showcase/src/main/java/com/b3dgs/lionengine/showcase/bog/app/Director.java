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
package com.b3dgs.lionengine.showcase.bog.app;

import com.b3dgs.lionengine.camera.FollowLookup;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.showcase.bog.Board;
import com.b3dgs.lionengine.showcase.bog.Events;
import com.b3dgs.lionengine.showcase.bog.Match;
import com.b3dgs.lionengine.showcase.bog.Unit;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The camera of a demo (ADR-0272, "Demo", ADR-0287 decision 11): once a second it chooses its point, the mean position
 * of the blows and shots of the last {@value #WINDOW} s if any, else the middle of the larger army; the camera follows
 * that point ({@link com.b3dgs.lionengine.camera.CameraFollow} with this lookup, a time constant of
 * {@value #SMOOTHING} s), the point changing only when the new one is more than {@value #MOVE} m away and
 * {@value #STAY} s have passed since its last change. Reads only the world and the events of the steps, the view's
 * side of the rules; no allocation.
 */
final class Director implements FollowLookup
{
    /** The key the camera follows: the point of the director, not an object. */
    static final long KEY = 1L;
    /** Time constant of the follow, in seconds. */
    static final double SMOOTHING = 0.5;
    /** Time between two choices of the point, in seconds. */
    static final double PERIOD = 1.0;
    /** Time of the blows and shots looked at, in seconds: two periods. */
    static final double WINDOW = 2.0;
    /** Distance beyond which a new point is taken, in meters. */
    static final double MOVE = 8.0;
    /** Time a point is kept at least, in seconds. */
    static final double STAY = 6.0;
    /** Tolerance of the time of a choice, in seconds. */
    private static final double EPSILON = 1E-9;

    /** Sum of the horizontal coordinates of the blows and shots of each of the two last periods, in meters. */
    private final double[] sumX = new double[2];
    /** Sum of the vertical coordinates of the blows and shots of each of the two last periods, in meters. */
    private final double[] sumY = new double[2];
    /** Blows and shots of each of the two last periods. */
    private final int[] counts = new int[2];
    /** The period being counted, {@code 0} or {@code 1}. */
    private int current;
    /** Time left before the next choice, in seconds. */
    private double wait;
    /** Time since the last change of the point, in seconds. */
    private double kept;
    /** {@code true} once a point was chosen. */
    private boolean chosen;
    /** Horizontal coordinate of the point, in meters. */
    private double pointX;
    /** Vertical coordinate of the point, in meters. */
    private double pointY;
    /** Horizontal coordinate of the last candidate, in meters. */
    private double candidateX;
    /** Vertical coordinate of the last candidate, in meters. */
    private double candidateY;

    /**
     * Creates the director, no point chosen.
     */
    Director()
    {
        super();
    }

    /**
     * Forgets everything: a new match.
     */
    void reset()
    {
        sumX[0] = 0.0;
        sumX[1] = 0.0;
        sumY[0] = 0.0;
        sumY[1] = 0.0;
        counts[0] = 0;
        counts[1] = 0;
        wait = 0.0;
        kept = 0.0;
        chosen = false;
    }

    /**
     * Hears the events of a step: the blows and shots that leave.
     *
     * @param events The events of the step.
     */
    void hear(Events events)
    {
        for (int i = 0; i < events.getCount(); i++)
        {
            if (Events.isFight(events.getKind(i)))
            {
                sumX[current] += events.getX(i);
                sumY[current] += events.getY(i);
                counts[current]++;
            }
        }
    }

    /**
     * Runs a step: chooses the point once a second.
     *
     * @param match The match.
     * @param stepSeconds The step, in seconds.
     */
    void update(Match match, double stepSeconds)
    {
        kept += stepSeconds;
        wait -= stepSeconds;
        if (wait <= EPSILON)
        {
            wait += PERIOD;
            choose(match);
            current = 1 - current;
            sumX[current] = 0.0;
            sumY[current] = 0.0;
            counts[current] = 0;
        }
    }

    /**
     * Chooses the point: the mean of the blows and shots of the two last periods, else the middle of the larger army;
     * taken when none was chosen, or when far enough from the point kept long enough.
     *
     * @param match The match.
     */
    private void choose(Match match)
    {
        final int count = counts[0] + counts[1];
        final boolean found;
        if (count > 0)
        {
            candidateX = (sumX[0] + sumX[1]) / count;
            candidateY = (sumY[0] + sumY[1]) / count;
            found = true;
        }
        else
        {
            found = findArmy(match.getBoard());
        }
        final boolean far = Math.hypot(candidateX - pointX, candidateY - pointY) > MOVE && kept >= STAY;
        if (found && (!chosen || far))
        {
            pointX = candidateX;
            pointY = candidateY;
            chosen = true;
            kept = 0.0;
        }
    }

    /**
     * Finds the middle of the larger army: the soldiers of the side that has more of them, side 1 on a tie, or its
     * units when no side has a soldier.
     *
     * @param board The objects.
     * @return {@code true} if a unit was found.
     */
    private boolean findArmy(Board board)
    {
        final int first = count(board, 1, true);
        final int second = count(board, 2, true);
        final boolean soldiers = first + second > 0;
        final int side;
        if (soldiers)
        {
            side = second > first ? 2 : 1;
        }
        else
        {
            side = count(board, 2, false) > count(board, 1, false) ? 2 : 1;
        }
        return middle(board, side, soldiers);
    }

    /**
     * Counts the units of a side alive.
     *
     * @param board The objects.
     * @param side The side.
     * @param soldiers {@code true} for its soldiers only.
     * @return The count.
     */
    private static int count(Board board, int side, boolean soldiers)
    {
        int count = 0;
        final Query units = board.getUnits();
        for (int i = 0; i < units.getCount(); i++)
        {
            count += isCounted(board.getUnit(units.getId(i)), side, soldiers) ? 1 : 0;
        }
        return count;
    }

    /**
     * Tells whether a unit is counted in the army of a side.
     *
     * @param unit The unit.
     * @param side The side.
     * @param soldiers {@code true} for its soldiers only.
     * @return {@code true} if counted.
     */
    private static boolean isCounted(Unit unit, int side, boolean soldiers)
    {
        return unit.getSide() == side && !unit.isDead() && !(soldiers && unit.getKind().isWorker());
    }

    /**
     * Takes the mean position of the army of a side as the candidate.
     *
     * @param board The objects.
     * @param side The side.
     * @param soldiers {@code true} for its soldiers only.
     * @return {@code true} if it has a unit.
     */
    private boolean middle(Board board, int side, boolean soldiers)
    {
        double x = 0.0;
        double y = 0.0;
        int count = 0;
        final Query units = board.getUnits();
        for (int i = 0; i < units.getCount(); i++)
        {
            final long id = units.getId(i);
            if (isCounted(board.getUnit(id), side, soldiers))
            {
                final Transformable position = board.getPosition(id);
                x += position.getX();
                y += position.getY();
                count++;
            }
        }
        if (count > 0)
        {
            candidateX = x / count;
            candidateY = y / count;
        }
        return count > 0;
    }

    @Override
    public boolean locate(long key, double[] position)
    {
        position[0] = pointX;
        position[1] = pointY;
        return chosen;
    }

    /**
     * Tells whether a point was chosen.
     *
     * @return {@code true} once chosen.
     */
    boolean isChosen()
    {
        return chosen;
    }

    /**
     * Returns the horizontal coordinate of the point.
     *
     * @return The coordinate, in meters.
     */
    double getPointX()
    {
        return pointX;
    }

    /**
     * Returns the vertical coordinate of the point.
     *
     * @return The coordinate, in meters.
     */
    double getPointY()
    {
        return pointY;
    }
}
