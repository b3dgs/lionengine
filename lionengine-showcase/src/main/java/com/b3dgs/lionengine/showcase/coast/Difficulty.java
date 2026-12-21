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
package com.b3dgs.lionengine.showcase.coast;

/**
 * How hard a run is: the time on the clock, the time a checkpoint gives back and how dense the traffic is (ADR-0454).
 */
enum Difficulty
{
    /** A generous clock and light traffic. */
    EASY(62.0, 50.0, 150.0),
    /** The clock of the arcade and steady traffic. */
    NORMAL(52.0, 43.0, 110.0),
    /** A tight clock and dense traffic. */
    HARD(46.0, 38.0, 80.0);

    /** Time on the clock at the start, in seconds. */
    private final double startSeconds;
    /** Time a checkpoint gives back, in seconds. */
    private final double bonusSeconds;
    /** Mean distance between two vehicles of the traffic, in meters. */
    private final double trafficGap;

    /**
     * Creates a difficulty.
     *
     * @param startSeconds The time on the clock at the start, in seconds.
     * @param bonusSeconds The time a checkpoint gives back, in seconds.
     * @param trafficGap The mean distance between two vehicles of the traffic, in meters.
     */
    Difficulty(double startSeconds, double bonusSeconds, double trafficGap)
    {
        this.startSeconds = startSeconds;
        this.bonusSeconds = bonusSeconds;
        this.trafficGap = trafficGap;
    }

    /**
     * Returns the time on the clock at the start.
     *
     * @return The time, in seconds.
     */
    double getStartSeconds()
    {
        return startSeconds;
    }

    /**
     * Returns the time a checkpoint gives back.
     *
     * @return The time, in seconds.
     */
    double getBonusSeconds()
    {
        return bonusSeconds;
    }

    /**
     * Returns the mean distance between two vehicles of the traffic.
     *
     * @return The distance, in meters.
     */
    double getTrafficGap()
    {
        return trafficGap;
    }
}
