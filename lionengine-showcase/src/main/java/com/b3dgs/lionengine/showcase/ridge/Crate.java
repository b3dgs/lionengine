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
package com.b3dgs.lionengine.showcase.ridge;

import com.b3dgs.lionengine.dynamics.RigidBody;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * A supply crate: a rigid body that falls under a parachute, then lies on the ground until a cart takes it. Valid until
 * the end of the next step: the match uses it again.
 *
 * @since 11.0.0
 */
public final class Crate
{
    /** The object. */
    private long id;
    /** Its place, {@code null} once gone. */
    private Transformable place;
    /** Its body, {@code null} once gone. */
    private RigidBody body;
    /** The crop it gives, {@code null} for a repair. */
    private Crop content;
    /** Tells whether it falls under its parachute. */
    private boolean falling;

    /**
     * Creates the crate, out of the field.
     */
    Crate()
    {
        super();
    }

    /**
     * Puts the crate in the sky, under its parachute.
     *
     * @param newId The object.
     * @param newPlace Its place.
     * @param newBody Its body, its shape set.
     * @param newContent The crop it gives, {@code null} for a repair.
     */
    void enter(long newId, Transformable newPlace, RigidBody newBody, Crop newContent)
    {
        id = newId;
        place = newPlace;
        body = newBody;
        content = newContent;
        falling = true;
        body.setDamping(Tuning.CRATE_DAMPING, 0.0);
        body.setVelocity(0.0, -Tuning.CRATE_FALL);
    }

    /**
     * Takes the parachute away: the crate is on the ground.
     */
    void land()
    {
        falling = false;
        body.setDamping(0.0, Tuning.BOUNCER_DAMPING);
    }

    /**
     * Lets the crate move again after a change of the ground under it.
     */
    void wake()
    {
        body.setSleeping(false);
    }

    /**
     * Takes the crate off the field.
     *
     * @return The object to remove.
     */
    long leave()
    {
        place = null;
        body = null;
        return id;
    }

    /**
     * Returns the object.
     *
     * @return The id.
     */
    long getId()
    {
        return id;
    }

    /**
     * Returns what it gives.
     *
     * @return The crop, {@code null} for a repair.
     */
    Crop getContent()
    {
        return content;
    }

    /**
     * Tells whether it is on the field.
     *
     * @return {@code false} once taken, destroyed or sunk.
     */
    boolean isActive()
    {
        return place != null;
    }

    /**
     * Tells whether it does not move.
     *
     * @return {@code true} at rest on the ground.
     */
    boolean isResting()
    {
        return !falling
               && Math.abs(body.getVelocityX()) < Tuning.CRATE_REST
               && Math.abs(body.getVelocityY()) < Tuning.CRATE_REST;
    }

    /**
     * Returns the horizontal center at the end of the last step.
     *
     * @return The place, in meters.
     */
    double getX()
    {
        return place.getX();
    }

    /**
     * Returns the vertical center at the end of the last step.
     *
     * @return The place, in meters.
     */
    double getY()
    {
        return place.getY();
    }

    /**
     * Returns the horizontal center.
     *
     * @param alpha The part of the step drawn, from {@code 0} to {@code 1}.
     * @return The place, in meters.
     */
    public double getX(double alpha)
    {
        return place.getX(alpha);
    }

    /**
     * Returns the vertical center.
     *
     * @param alpha The part of the step drawn, from {@code 0} to {@code 1}.
     * @return The place, in meters.
     */
    public double getY(double alpha)
    {
        return place.getY(alpha);
    }

    /**
     * Returns the angle.
     *
     * @return The angle, in degrees counter-clockwise, {@code 0} upright.
     */
    public double getAngle()
    {
        return body.getAngle();
    }

    /**
     * Tells whether the crate falls under its parachute.
     *
     * @return {@code true} until it first touches the ground.
     */
    public boolean isFalling()
    {
        return falling;
    }
}
