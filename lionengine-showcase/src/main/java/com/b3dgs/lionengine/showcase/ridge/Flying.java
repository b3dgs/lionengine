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
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * A thing that flies, bounces or bores after a shot, valid until the end of the next step: the pool uses it again.
 *
 * @since 11.0.0
 */
public final class Flying
{
    /** The object. */
    private long id;
    /** The crop. */
    private Crop crop;
    /** What it is. */
    private FlyingState state;
    /** Its place, {@code null} once ended. */
    private Transformable place;
    /** Its velocity, {@code null} for a rigid body. */
    private Movable motion;
    /** Its box, {@code null} for a rigid body and a borer. */
    private Collidable box;
    /** Its body, {@code null} but for a rigid body. */
    private RigidBody body;
    /** The cart that shot it, until it is out of its box, then {@link Events#NO_CART}. */
    private int owner;
    /** Its age, in seconds. */
    private double age;
    /** The distance it bored, in meters. */
    private double bored;
    /** Tells whether it bored in the ground already. */
    private boolean inside;
    /** The contacts of its body with the ground. */
    private int contacts;
    /** The move of the step before the collision stopped it, horizontal, in meters. */
    private double moveX;
    /** The move of the step before the collision stopped it, vertical, in meters. */
    private double moveY;
    /** The velocity before the collision stopped it, horizontal, in meters per second. */
    private double speedX;
    /** The velocity before the collision stopped it, vertical, in meters per second. */
    private double speedY;

    /**
     * Creates the thing, ended.
     */
    Flying()
    {
        super();
    }

    /**
     * Starts the thing.
     *
     * @param newId The object.
     * @param newCrop The crop.
     * @param newState What it is.
     * @param newPlace Its place.
     * @param newOwner The cart that shot it, {@link Events#NO_CART} for none.
     */
    void start(long newId, Crop newCrop, FlyingState newState, Transformable newPlace, int newOwner)
    {
        id = newId;
        crop = newCrop;
        state = newState;
        place = newPlace;
        owner = newOwner;
        motion = null;
        box = null;
        body = null;
        age = 0.0;
        bored = 0.0;
        inside = false;
        contacts = 0;
    }

    /**
     * Gives it a velocity and a box.
     *
     * @param newMotion Its velocity.
     * @param newBox Its box, {@code null} for none.
     */
    void setMotion(Movable newMotion, Collidable newBox)
    {
        motion = newMotion;
        box = newBox;
    }

    /**
     * Gives it a rigid body.
     *
     * @param newBody Its body.
     */
    void setBody(RigidBody newBody)
    {
        body = newBody;
    }

    /**
     * Throws it.
     *
     * @param velocityX The horizontal velocity, in meters per second.
     * @param velocityY The vertical velocity, in meters per second.
     */
    void throwAt(double velocityX, double velocityY)
    {
        motion.setVelocity(velocityX, velocityY);
        speedX = velocityX;
        speedY = velocityY;
    }

    /**
     * Ends it.
     */
    void end()
    {
        place = null;
        motion = null;
        box = null;
        body = null;
    }

    /**
     * Makes it older.
     *
     * @param stepSeconds The step, in seconds.
     */
    void grow(double stepSeconds)
    {
        age += stepSeconds;
    }

    /**
     * Changes its horizontal velocity, unless it touches the ground.
     *
     * @param change The change, in meters per second.
     */
    void blow(double change)
    {
        if (motion != null && box != null)
        {
            motion.setVelocity(motion.getVelocityX() + change, motion.getVelocityY());
        }
        else if (body != null && contacts == 0)
        {
            body.setVelocity(body.getVelocityX() + change, body.getVelocityY());
        }
    }

    /**
     * Keeps the move and the velocity of the step, before the ground stops it.
     */
    void track()
    {
        if (motion != null)
        {
            moveX = place.getX() - place.getPreviousX();
            moveY = place.getY() - place.getPreviousY();
            speedX = motion.getVelocityX();
            speedY = motion.getVelocityY();
        }
    }

    /**
     * Tells which carts it hits.
     *
     * @param layers The layers of the carts.
     */
    void setTargets(int layers)
    {
        if (box != null)
        {
            box.setMask(layers);
        }
    }

    /**
     * Forgets the cart that shot it: it is out of its box.
     */
    void disown()
    {
        owner = Events.NO_CART;
    }

    /**
     * Counts the ground bored in a step.
     *
     * @param distance The distance, in meters.
     */
    void bore(double distance)
    {
        bored += distance;
    }

    /**
     * Keeps that it bores in the ground.
     */
    void setInside()
    {
        inside = true;
    }

    /**
     * Counts a contact of its body that starts or ends.
     *
     * @param change {@code 1} or {@code -1}.
     */
    void touch(int change)
    {
        contacts += change;
    }

    /**
     * Returns the number of contacts of its body with the ground.
     *
     * @return The number.
     */
    int getContacts()
    {
        return contacts;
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
     * Tells what it is.
     *
     * @return The state.
     */
    FlyingState getState()
    {
        return state;
    }

    /**
     * Tells whether it is still there.
     *
     * @return {@code false} once ended.
     */
    boolean isActive()
    {
        return place != null;
    }

    /**
     * Returns the cart that shot it.
     *
     * @return The index of the cart, {@link Events#NO_CART} once out of its box.
     */
    int getOwner()
    {
        return owner;
    }

    /**
     * Returns its age.
     *
     * @return The time since its first step, in seconds.
     */
    double getAge()
    {
        return age;
    }

    /**
     * Returns the distance bored.
     *
     * @return The distance, in meters.
     */
    double getBored()
    {
        return bored;
    }

    /**
     * Tells whether it bored in the ground already.
     *
     * @return {@code true} once it did.
     */
    boolean isInside()
    {
        return inside;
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
     * Returns the horizontal center at the start of the last step.
     *
     * @return The place, in meters.
     */
    double getPreviousX()
    {
        return place.getPreviousX();
    }

    /**
     * Returns the vertical center at the start of the last step.
     *
     * @return The place, in meters.
     */
    double getPreviousY()
    {
        return place.getPreviousY();
    }

    /**
     * Returns the horizontal move of the step before the ground stopped it.
     *
     * @return The move, in meters.
     */
    double getMoveX()
    {
        return moveX;
    }

    /**
     * Returns the vertical move of the step before the ground stopped it.
     *
     * @return The move, in meters.
     */
    double getMoveY()
    {
        return moveY;
    }

    /**
     * Returns the crop.
     *
     * @return The crop, the cluster for its berries.
     */
    public Crop getCrop()
    {
        return crop;
    }

    /**
     * Tells whether it is a berry of a cluster.
     *
     * @return {@code true} for a berry.
     */
    public boolean isBerry()
    {
        return state == FlyingState.BERRY;
    }

    /**
     * Tells whether it bores the ground.
     *
     * @return {@code true} while it bores.
     */
    public boolean isBoring()
    {
        return state == FlyingState.BORER;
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
     * Returns the horizontal velocity.
     *
     * @return The velocity, in meters per second.
     */
    public double getVelocityX()
    {
        return body == null ? speedX : body.getVelocityX();
    }

    /**
     * Returns the vertical velocity.
     *
     * @return The velocity, in meters per second.
     */
    public double getVelocityY()
    {
        return body == null ? speedY : body.getVelocityY();
    }

    /**
     * Returns the angle, to draw it only: the one of its body for a chestnut, the direction of its flight otherwise.
     *
     * @return The angle, in degrees counter-clockwise from the right.
     */
    public double getAngle()
    {
        return body == null ? Math.toDegrees(Math.atan2(speedY, speedX)) : body.getAngle();
    }

    /**
     * Returns its age as a part of the fuse of a chestnut, to draw it.
     *
     * @param data The numbers of its crop.
     * @return From {@code 0} at the shot to {@code 1} at the burst, {@code 0} without fuse.
     */
    public double getFuse(CropData data)
    {
        return data.getFuse() > 0.0 ? Math.min(1.0, age / data.getFuse()) : 0.0;
    }
}
