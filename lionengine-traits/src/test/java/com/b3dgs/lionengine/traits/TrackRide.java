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
package com.b3dgs.lionengine.traits;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.b3dgs.lionengine.physics.Track;

/**
 * What a rider did on a track, step by step, for {@link TrackSystemTest}: whether it left the track at one of its
 * ends, fell off, landed back, was upside down, the highest place reached and the largest move of its box beyond its
 * move along the track.
 */
final class TrackRide
{
    /** Tolerance of a point on the line of the ground. */
    private static final double EPSILON = 1e-9;
    /** Smallest angle of a rider upside down, in degrees. */
    private static final double UPSIDE_DOWN_MIN = 170.0;
    /** Largest angle of a rider upside down, in degrees. */
    private static final double UPSIDE_DOWN_MAX = 190.0;

    /** The track. */
    private final Track track;
    /** Height of the box of the rider. */
    private final double height;
    /** The rider left the track at one of its ends. */
    private boolean left;
    /** Falls off the track. */
    private int falls;
    /** The rider landed back on the track after a fall. */
    private boolean landed;
    /** The rider was upside down. */
    private boolean upsideDown;
    /** The highest place reached while riding, in meters. */
    private double highest = Double.NEGATIVE_INFINITY;
    /** The largest move of the box in a step riding beyond the move along the track, in meters. */
    private double jump = Double.NEGATIVE_INFINITY;

    /**
     * Creates the record.
     *
     * @param track The track, which ends on the line {@code y = 0}.
     * @param height The height of the box of the rider.
     */
    TrackRide(Track track, double height)
    {
        this.track = track;
        this.height = height;
    }

    /**
     * Records a step.
     *
     * @param before {@code true} if the rider was riding before the step.
     * @param rider The rider.
     * @param transformable Its position.
     * @param step The step, in seconds.
     */
    void record(boolean before, TrackRider rider, Transformable transformable, double step)
    {
        if (rider.isRiding())
        {
            landed = landed || falls > 0;
            final double angle = rider.getAngle();
            upsideDown = upsideDown || angle > UPSIDE_DOWN_MIN && angle < UPSIDE_DOWN_MAX;
            highest = Math.max(highest, track.getY(rider.getDistance()));
            if (before)
            {
                final double moveX = transformable.getX() - transformable.getPreviousX();
                final double moveY = transformable.getY() - transformable.getPreviousY();
                final double move = Math.sqrt(moveX * moveX + moveY * moveY);
                jump = Math.max(jump, move - Math.abs(rider.getSpeed()) * step);
            }
        }
        else if (before)
        {
            if (Math.abs(transformable.getY() - height / 2.0) > EPSILON)
            {
                falls++;
            }
            else
            {
                left = true;
            }
            assertEquals(0.0, rider.getSpeed());
        }
    }

    /**
     * Tells whether the rider left the track at one of its ends.
     *
     * @return {@code true} once it left.
     */
    boolean hasLeft()
    {
        return left;
    }

    /**
     * Returns the falls.
     *
     * @return The number of falls off the track.
     */
    int getFalls()
    {
        return falls;
    }

    /**
     * Tells whether the rider landed back on the track after a fall.
     *
     * @return {@code true} if it did.
     */
    boolean hasLanded()
    {
        return landed;
    }

    /**
     * Tells whether the rider was upside down.
     *
     * @return {@code true} if it was.
     */
    boolean isUpsideDown()
    {
        return upsideDown;
    }

    /**
     * Returns the highest place reached.
     *
     * @return The highest vertical coordinate of the track reached while riding, in meters.
     */
    double getHighest()
    {
        return highest;
    }

    /**
     * Returns the largest jump.
     *
     * @return The largest move of the box in a step it rode from start to end, beyond the move along the track, in
     *         meters.
     */
    double getJump()
    {
        return jump;
    }
}
