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

import com.b3dgs.lionengine.Values;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * A cart of a crew: an object of the world while it is on the field, then the place where it was lost.
 *
 * @since 11.0.0
 */
public final class Cart
{
    /** Horizontal speed under which a cart is at rest, in meters per second. */
    private static final double REST_SPEED = 0.01;

    /** The index among the carts of the match. */
    private final int index;
    /** The object. */
    private long id;
    /** Its place, {@code null} once lost. */
    private Transformable place;
    /** Its velocity, {@code null} once lost. */
    private Movable motion;
    /** Its contact with the ground, {@code null} once lost. */
    private Jumpable wheels;
    /** Where it was lost, horizontal center, in meters. */
    private double lostX;
    /** Where it was lost, vertical center, in meters. */
    private double lostY;
    /** The health. */
    private int health = Tuning.HEALTH;
    /** The angle of the barrel, in degrees. */
    private double angle;
    /** The fuel left, in meters. */
    private double fuel;
    /** Tells whether it stood on the ground at the end of the last step. */
    private boolean grounded;
    /** Tells whether it sank. */
    private boolean sunk;
    /** Tells whether it throws itself. */
    private boolean leaping;
    /** Vertical velocity before the collision of the step, in meters per second. */
    private double fallSpeed;
    /** Tells whether it rolls in the step. */
    private boolean rolling;
    /** Where it rolls to, horizontal center, in meters. */
    private double rollX;
    /** Where it rolls to, bottom, in meters. */
    private double rollFeet;

    /**
     * Creates the cart, out of the field.
     *
     * @param index The index among the carts of the match.
     */
    Cart(int index)
    {
        super();

        this.index = index;
    }

    /**
     * Puts the cart on the field.
     *
     * @param newId The object.
     * @param newPlace Its place.
     * @param newMotion Its velocity.
     * @param newWheels Its contact with the ground.
     */
    void enter(long newId, Transformable newPlace, Movable newMotion, Jumpable newWheels)
    {
        id = newId;
        place = newPlace;
        motion = newMotion;
        wheels = newWheels;
        angle = place.getX() < Tuning.WIDTH / 2.0 ? Tuning.ANGLE_START : Tuning.ANGLE_MOST - Tuning.ANGLE_START;
    }

    /**
     * Takes the cart off the field, its object being removed by the caller.
     *
     * @param drowned {@code true} if it sank.
     * @return The object to remove.
     */
    long leave(boolean drowned)
    {
        lostX = place.getX();
        lostY = place.getY();
        place = null;
        motion = null;
        wheels = null;
        health = 0;
        sunk = drowned;
        grounded = false;
        leaping = false;
        rolling = false;
        return id;
    }

    /**
     * Moves the cart at once, at rest.
     *
     * @param x The horizontal center, in meters.
     * @param feet The bottom, in meters.
     */
    void put(double x, double feet)
    {
        place.place(x, feet + Tuning.CART_HEIGHT / 2.0);
        motion.setVelocity(0.0, 0.0);
    }

    /**
     * Rolls the cart in this step.
     *
     * @param x Where it rolls to, horizontal center, in meters.
     * @param feet Where it rolls to, bottom, in meters.
     */
    void roll(double x, double feet)
    {
        rolling = true;
        rollX = x;
        rollFeet = feet;
        motion.setVelocity(0.0, motion.getVelocityY());
    }

    /**
     * Starts a step, no roll asked yet.
     */
    void startStep()
    {
        rolling = false;
    }

    /**
     * Keeps the vertical velocity of the step, before the ground stops it.
     */
    void trackFall()
    {
        fallSpeed = motion.getVelocityY();
    }

    /**
     * Ends the move of a step: the cart rolls to its place, and lands.
     *
     * @return The speed of the landing, in meters per second, {@code 0} without any or for a cart that threw itself.
     */
    double endStep()
    {
        if (rolling)
        {
            place.setPosition(rollX, rollFeet + Tuning.CART_HEIGHT / 2.0);
        }
        final boolean landing = wheels.isGrounded() && !grounded;
        final double speed = landing && !leaping ? Math.max(0.0, -fallSpeed) : 0.0;
        grounded = wheels.isGrounded();
        leaping &= !landing;
        return speed;
    }

    /**
     * Throws the cart: its velocity is changed and it leaves the ground.
     *
     * @param velocityX The horizontal velocity added, in meters per second.
     * @param velocityY The vertical velocity added, in meters per second.
     */
    void push(double velocityX, double velocityY)
    {
        motion.setVelocity(motion.getVelocityX() + velocityX, motion.getVelocityY() + velocityY);
        grounded = false;
    }

    /**
     * Throws the cart by itself.
     *
     * @param velocityX The horizontal velocity, in meters per second.
     * @param velocityY The vertical velocity, in meters per second.
     */
    void leap(double velocityX, double velocityY)
    {
        motion.setVelocity(velocityX, velocityY);
        grounded = false;
        leaping = true;
    }

    /**
     * Sets the horizontal velocity.
     *
     * @param velocityX The horizontal velocity, in meters per second.
     */
    void slide(double velocityX)
    {
        motion.setVelocity(velocityX, motion.getVelocityY());
    }

    /**
     * Slows the cart down on the ground.
     *
     * @param change The largest change of its speed, in meters per second.
     */
    void brake(double change)
    {
        slide(Values.approach(motion.getVelocityX(), 0.0, change));
    }

    /**
     * Takes health.
     *
     * @param damage The damage.
     */
    void hurt(int damage)
    {
        health = Math.max(0, health - damage);
    }

    /**
     * Gives health.
     *
     * @param gain The health given, up to {@value Tuning#HEALTH} in all.
     */
    void repair(int gain)
    {
        health = Math.min(Tuning.HEALTH, health + gain);
    }

    /**
     * Turns the barrel.
     *
     * @param newAngle The angle, in degrees, brought into the range of a barrel.
     */
    void setAngle(double newAngle)
    {
        angle = Math.clamp(newAngle, 0.0, Tuning.ANGLE_MOST);
    }

    /**
     * Sets the fuel.
     *
     * @param newFuel The fuel, in meters.
     */
    void setFuel(double newFuel)
    {
        fuel = Math.max(0.0, newFuel);
    }

    /**
     * Returns the object.
     *
     * @return The id, stale once the cart is lost.
     */
    long getId()
    {
        return id;
    }

    /**
     * Returns the horizontal velocity.
     *
     * @return The velocity, in meters per second, {@code 0} once lost.
     */
    double getVelocityX()
    {
        return motion == null ? 0.0 : motion.getVelocityX();
    }

    /**
     * Returns the vertical velocity.
     *
     * @return The velocity, in meters per second, {@code 0} once lost.
     */
    double getVelocityY()
    {
        return motion == null ? 0.0 : motion.getVelocityY();
    }

    /**
     * Returns the bottom of the cart.
     *
     * @return The height of its wheels on the ground, in meters.
     */
    double getFeet()
    {
        return getY() - Tuning.CART_HEIGHT / 2.0;
    }

    /**
     * Returns the horizontal center at the end of the last step.
     *
     * @return The place, in meters.
     */
    double getX()
    {
        return place == null ? lostX : place.getX();
    }

    /**
     * Returns the vertical center at the end of the last step.
     *
     * @return The place, in meters.
     */
    double getY()
    {
        return place == null ? lostY : place.getY();
    }

    /**
     * Tells whether the cart does not move.
     *
     * @return {@code true} on the ground and still, or lost.
     */
    boolean isResting()
    {
        return !isAlive() || grounded && !rolling && Math.abs(motion.getVelocityX()) < REST_SPEED;
    }

    /**
     * Returns the index of the cart.
     *
     * @return The index among the carts of the match, from {@code 0} to {@value Tuning#CARTS} excluded, from the left
     *         to the right at the start.
     */
    public int getIndex()
    {
        return index;
    }

    /**
     * Returns the crew.
     *
     * @return {@code 0} or {@code 1}.
     */
    public int getCrew()
    {
        return index % Tuning.CREWS;
    }

    /**
     * Returns the horizontal center.
     *
     * @param alpha The part of the step drawn, from {@code 0} to {@code 1}.
     * @return The place, in meters, the last one once the cart is lost.
     */
    public double getX(double alpha)
    {
        return place == null ? lostX : place.getX(alpha);
    }

    /**
     * Returns the vertical center.
     *
     * @param alpha The part of the step drawn, from {@code 0} to {@code 1}.
     * @return The place, in meters, the last one once the cart is lost.
     */
    public double getY(double alpha)
    {
        return place == null ? lostY : place.getY(alpha);
    }

    /**
     * Returns the health.
     *
     * @return The health, from {@code 0} to {@value Tuning#HEALTH}.
     */
    public int getHealth()
    {
        return health;
    }

    /**
     * Returns the angle of the barrel.
     *
     * @return The angle, in degrees, {@code 0} to the right, {@code 90} up, {@code 180} to the left.
     */
    public double getAngle()
    {
        return angle;
    }

    /**
     * Tells where the cart faces, the side of its barrel.
     *
     * @return {@code true} to the left, {@code false} to the right and straight up.
     */
    public boolean isFacingLeft()
    {
        return angle > Tuning.ANGLE_UP;
    }

    /**
     * Returns the fuel left.
     *
     * @return The distance the cart may drive, in meters, up to {@value Tuning#FUEL}.
     */
    public double getFuel()
    {
        return fuel;
    }

    /**
     * Tells whether the cart stands on the ground.
     *
     * @return {@code true} on the ground at the end of the last step.
     */
    public boolean isGrounded()
    {
        return grounded;
    }

    /**
     * Tells whether the cart rolls on its wheels.
     *
     * @return {@code true} if it rolled in the last step.
     */
    public boolean isRolling()
    {
        return rolling;
    }

    /**
     * Tells whether the cart flies by its own throw.
     *
     * @return {@code true} until it lands.
     */
    public boolean isLeaping()
    {
        return leaping;
    }

    /**
     * Tells whether the cart is on the field.
     *
     * @return {@code false} once it burst or sank; a cart without health bursts when the ground is settled.
     */
    public boolean isAlive()
    {
        return place != null;
    }

    /**
     * Tells whether the cart sank.
     *
     * @return {@code true} once lost in the water.
     */
    public boolean isSunk()
    {
        return sunk;
    }
}
