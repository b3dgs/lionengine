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

import com.b3dgs.lionengine.ecs.TraitFactory;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.TraitType;
import com.b3dgs.lionengine.physics.Track;

/**
 * Standard trait: an object that rides the tracks of a {@link TrackSystem}, loops, walls and ceilings included, and its
 * place on the track it rides (REQ-STD-022, ADR-0312).
 *
 * <p>
 * Data only, the riding rules being applied by {@link TrackSystem}. Settings:
 * </p>
 * <ul>
 * <li>the gravity ({@link #getGravity()}), in meters per second squared, finite, {@code 0} by default: the vertical
 * acceleration applied along the track, negative down (Y up), so that the rider slows down going up and speeds up
 * going down; a game gives it its own value, which may be weaker than the gravity of its jumps;</li>
 * <li>the grip speed ({@link #getGripSpeed()}), in meters per second, positive or zero, {@code 0} by default: under it,
 * the rider falls off a place of the track whose up side faces down (past a vertical wall, a ceiling); with
 * {@code 0}, it never falls off.</li>
 * </ul>
 *
 * <p>
 * State, written by {@link TrackSystem}:
 * </p>
 * <ul>
 * <li>the track ridden ({@link #getTrack()}), {@code null} when the object is free ({@link #isRiding()});</li>
 * <li>the distance ({@link #getDistance()}), in meters from the start of the track along it;</li>
 * <li>the speed ({@link #getSpeed()}), in meters per second along the track, negative going back toward its start.</li>
 * </ul>
 *
 * <p>
 * A new or reset instance has a gravity and a grip speed of {@code 0}, rides nothing, with a distance and a speed of
 * {@code 0}.
 * </p>
 *
 * <p>
 * Interactions: an object riding has a {@link Transformable}, a {@link Movable}, a {@link Collidable} and a
 * {@link TrackRider}; {@link TrackSystem} (slot {@value TrackSystem#SLOT}) catches it on a track, moves it along and
 * lets it go. The game reads {@link #isRiding()} and {@link #getAngle()}, for example to ignore the keys while riding
 * and to draw the object turned; it lets the object go with {@link #leave()}, for example when it is hit. Registered
 * in a world with {@link #TYPE}; instances are pooled by the world and must not be kept after their removal. Runtime
 * thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class TrackRider
{
    /**
     * The trait type to register in a world: creates instances in the reset state and resets them to it on removal.
     * Shared by every world, which each register it once.
     */
    public static final TraitType<TrackRider> TYPE = new TraitType<>()
    {
        @Override
        public TrackRider create()
        {
            return new TrackRider();
        }

        @Override
        public void reset(TrackRider trait)
        {
            trait.gravity = 0.0;
            trait.gripSpeed = 0.0;
            trait.leave();
        }
    };

    /**
     * The factory of the registry id {@code lionengine:track-rider} for object definition files (REQ-RT-007,
     * REQ-DEF-002, ADR-0137, ADR-0312): register it with the storage of {@link #TYPE} in a
     * {@link TraitFactoryRegistry}.
     *
     * <p>
     * Parameters: {@code gravity} (m/s&sup2;, finite, {@code 0} by default) and {@code gripSpeed} (m/s, positive or
     * zero, finite, {@code 0} by default). The track ridden, the distance and the speed are runtime state, not
     * parameters: a created rider rides nothing.
     * </p>
     */
    public static final TraitFactory<TrackRider> FACTORY = parameters ->
    {
        final double readGravity = Parameters.finite(parameters, "gravity", 0.0);
        final double readGripSpeed = Parameters.positive(parameters, "gripSpeed", 0.0);
        return trait ->
        {
            trait.setGravity(readGravity);
            trait.setGripSpeed(readGripSpeed);
        };
    };

    /** Vertical acceleration along the track, in meters per second squared. */
    private double gravity;
    /** Speed under which the rider falls off a place facing down, in meters per second. */
    private double gripSpeed;
    /** Track ridden, {@code null} for none. */
    private Track track;
    /** Distance from the start of the track, in meters. */
    private double distance;
    /** Speed along the track, in meters per second. */
    private double speed;

    /**
     * Creates a rider in its reset state: a gravity and a grip speed of {@code 0}, riding nothing.
     */
    public TrackRider()
    {
        super();
    }

    /**
     * Returns the gravity along the track.
     *
     * @return The vertical acceleration applied along the track, in meters per second squared, negative down.
     */
    public double getGravity()
    {
        return gravity;
    }

    /**
     * Sets the gravity along the track.
     *
     * @param gravity The vertical acceleration applied along the track, in meters per second squared, finite,
     *            negative down.
     * @throws IllegalArgumentException If the gravity is infinite or not a number.
     */
    public void setGravity(double gravity)
    {
        if (!Double.isFinite(gravity))
        {
            throw new IllegalArgumentException("Track gravity is not finite: " + gravity);
        }
        this.gravity = gravity;
    }

    /**
     * Returns the grip speed.
     *
     * @return The speed under which the rider falls off a place facing down, in meters per second, positive or zero.
     */
    public double getGripSpeed()
    {
        return gripSpeed;
    }

    /**
     * Sets the grip speed.
     *
     * @param gripSpeed The speed under which the rider falls off a place facing down, in meters per second, positive
     *            or zero, finite; {@code 0} never to fall off.
     * @throws IllegalArgumentException If the speed is negative, infinite or not a number.
     */
    public void setGripSpeed(double gripSpeed)
    {
        if (!Double.isFinite(gripSpeed) || gripSpeed < 0.0)
        {
            throw new IllegalArgumentException("Grip speed is not finite and positive or zero: " + gripSpeed);
        }
        this.gripSpeed = gripSpeed;
    }

    /**
     * Tells whether the object rides a track.
     *
     * @return {@code true} while it rides a track.
     */
    public boolean isRiding()
    {
        return track != null;
    }

    /**
     * Returns the track ridden.
     *
     * @return The track, {@code null} when the object rides none.
     */
    public Track getTrack()
    {
        return track;
    }

    /**
     * Returns the place on the track.
     *
     * @return The distance from the start of the track along it, in meters, {@code 0} when the object rides none.
     */
    public double getDistance()
    {
        return distance;
    }

    /**
     * Returns the speed along the track.
     *
     * @return The speed, in meters per second, negative going back toward the start, {@code 0} when the object rides
     *         none.
     */
    public double getSpeed()
    {
        return speed;
    }

    /**
     * Returns the angle of the ground under the object: the angle to draw it turned by.
     *
     * @return The angle of the track at the place of the object, in degrees in {@code [0, 360)} counter-clockwise from
     *         {@code +X}, {@code 0} when the object rides none.
     */
    public double getAngle()
    {
        return track != null ? track.getAngle(distance) : 0.0;
    }

    /**
     * Lets the object go: it rides nothing from now on, with the velocity of its {@link Movable}, which
     * {@link TrackSystem} wrote along the track at its last step. Nothing changes for an object riding nothing.
     */
    public void leave()
    {
        track = null;
        distance = 0.0;
        speed = 0.0;
    }

    /**
     * Sets the place of the object on a track; written by {@link TrackSystem}.
     *
     * @param track The track ridden, not {@code null}.
     * @param distance The distance from its start, in meters.
     * @param speed The speed along it, in meters per second.
     */
    void ride(Track track, double distance, double speed)
    {
        this.track = track;
        this.distance = distance;
        this.speed = speed;
    }
}
