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

import com.b3dgs.lionengine.Angles;
import com.b3dgs.lionengine.dynamics.RigidBody;
import com.b3dgs.lionengine.traits.ProjectileEnd;

/**
 * The shots: how each crop leaves a cart, what it does while it flies, and where it ends. What it does at its end is in
 * {@link Impacts}.
 */
final class Shots
{
    /** Parts a path is checked in for the first point that touches a cart. */
    private static final int PATH_PARTS = 16;

    /** What the shots act on. */
    private final Site site;
    /** The carts. */
    private final Carts carts;
    /** The crops. */
    private final CropTable crops;
    /** The things that fly. */
    private final FlyingPool pool;
    /** What the crops do at their end. */
    private final Impacts impacts;

    /**
     * Creates the shots.
     *
     * @param site What they act on.
     * @param carts The carts.
     * @param crops The crops.
     * @param pool The things that fly.
     * @param impacts What the crops do at their end.
     */
    Shots(Site site, Carts carts, CropTable crops, FlyingPool pool, Impacts impacts)
    {
        super();

        this.site = site;
        this.carts = carts;
        this.crops = crops;
        this.pool = pool;
        this.impacts = impacts;
    }

    /**
     * Shoots a crop from a cart, along its barrel. A barrel whose muzzle is in the ground shoots into it.
     *
     * @param cart The cart.
     * @param crop The crop.
     * @param power The power, from {@code 0.1} to {@code 1}.
     */
    void fire(Cart cart, Crop crop, double power)
    {
        final CropData data = crops.get(crop);
        final double directionX = Angles.cos(cart.getAngle());
        final double directionY = Angles.sin(cart.getAngle());
        final double speed = data.getMuzzleSpeed() * power;
        if (data.getKind() == CropKind.LEAP)
        {
            cart.leap(directionX * speed, directionY * speed);
            site.events().add(EventKind.LEAP, cart.getX(), cart.getY(), power, crop, cart.getIndex());
        }
        else
        {
            final double pivotY = cart.getY() + Tuning.PIVOT;
            final double barrelX = directionX * Tuning.BARREL;
            final double barrelY = directionY * Tuning.BARREL;
            final double part = site.ground().march(cart.getX(), pivotY, barrelX, barrelY, Tuning.SHOT_RADIUS);
            final double x = cart.getX() + barrelX * part;
            final double y = pivotY + barrelY * part;
            site.events().add(EventKind.FIRE, x, y, power, crop, cart.getIndex());
            if (data.getKind() == CropKind.BOUNCER)
            {
                bounce(crop, x, y, directionX * speed, directionY * speed);
            }
            else if (part < 1.0)
            {
                impacts.land(crop, cart.getIndex(), x, y, directionX, directionY);
            }
            else
            {
                launch(crop, cart.getIndex(), x, y, directionX * speed, directionY * speed);
            }
        }
    }

    /**
     * Keeps the moves of the step, before the collision stops them.
     */
    void track()
    {
        for (int i = 0; i < pool.getCount(); i++)
        {
            if (pool.isThere(pool.get(i)))
            {
                pool.get(i).track();
            }
        }
    }

    /**
     * Plays what the things do by themselves in a step: the water, the sides of the map, the fuses, the boring.
     *
     * @param stepSeconds The step, in seconds.
     */
    void update(double stepSeconds)
    {
        final int count = pool.getCount();
        for (int i = 0; i < count; i++)
        {
            final Flying flying = pool.get(i);
            if (pool.isThere(flying))
            {
                flying.grow(stepSeconds);
                if (flying.getState() == FlyingState.BORER)
                {
                    impacts.bore(flying, stepSeconds);
                }
                else
                {
                    fly(flying);
                }
            }
        }
    }

    /**
     * Ends a shot that hit something; called by the projectiles of the engine.
     *
     * @param id The object of the shot.
     * @param end Why it ends.
     * @param other The object hit, if any.
     */
    void end(long id, ProjectileEnd end, long other)
    {
        final Flying flying = pool.find(id);
        if (flying != null)
        {
            final Cart hit = end == ProjectileEnd.HIT_OBJECT ? findCart(other) : null;
            final double fromX = flying.getPreviousX();
            final double fromY = flying.getPreviousY();
            final double part = getHitPart(flying, hit, fromX, fromY);
            final double x = fromX + flying.getMoveX() * part;
            final double y = fromY + flying.getMoveY() * part;
            pool.end(flying);
            if (flying.isBerry() && end != ProjectileEnd.EXPIRED)
            {
                impacts.burstBerry(flying.getCrop(), x, y);
            }
            else if (hit != null)
            {
                impacts.strike(flying.getCrop(), x, y);
            }
            else if (end == ProjectileEnd.HIT_TILE)
            {
                impacts.land(flying.getCrop(), flying.getOwner(), x, y, flying.getVelocityX(), flying.getVelocityY());
            }
        }
    }

    /**
     * Makes a shot.
     *
     * @param crop The crop.
     * @param owner The cart that shot it.
     * @param x The horizontal center, in meters.
     * @param y The vertical center, in meters.
     * @param velocityX The horizontal velocity, in meters per second.
     * @param velocityY The vertical velocity, in meters per second.
     */
    private void launch(Crop crop, int owner, double x, double y, double velocityX, double velocityY)
    {
        final Flying flying = pool.addShot(crop, FlyingState.SHOT, owner, x, y);
        if (flying != null)
        {
            flying.throwAt(velocityX, velocityY);
            flying.setTargets(Carts.CART_LAYERS & ~(1 << owner));
        }
    }

    /**
     * Makes a bouncer.
     *
     * @param crop The crop.
     * @param x The horizontal center, in meters.
     * @param y The vertical center, in meters.
     * @param velocityX The horizontal velocity, in meters per second.
     * @param velocityY The vertical velocity, in meters per second.
     */
    private void bounce(Crop crop, double x, double y, double velocityX, double velocityY)
    {
        final RigidBody body = pool.addBouncer(crop, crops.get(crop).getRestitution(), x, y);
        if (body != null)
        {
            body.setVelocity(velocityX, velocityY);
            body.setAngularVelocity(velocityX * Tuning.BOUNCER_SPIN);
        }
    }

    /**
     * Plays a step of a thing in the air: lost beyond the sides, ended by the water, burst by its fuse, and hitting
     * more carts once out of the box of the one that shot it or grown enough.
     *
     * @param flying The thing.
     */
    private void fly(Flying flying)
    {
        final CropData data = crops.get(flying.getCrop());
        final double x = flying.getX();
        final double y = flying.getY();
        if (x < 0.0 || x > Tuning.WIDTH)
        {
            pool.end(flying);
        }
        else if (y <= site.water().getLevel())
        {
            site.events().add(EventKind.SPLASH, x, site.water().getLevel(), 0.0, flying.getCrop());
            pool.end(flying);
        }
        else if (flying.getState() == FlyingState.BOUNCER && flying.getAge() >= data.getFuse())
        {
            pool.end(flying);
            impacts.strike(flying.getCrop(), x, y);
        }
        else if (flying.isBerry() && flying.getAge() >= Tuning.BERRY_ARM)
        {
            flying.setTargets(Carts.CART_LAYERS);
        }
        else if (isOut(flying))
        {
            flying.disown();
            flying.setTargets(Carts.CART_LAYERS);
        }
    }

    /**
     * Tells whether a shot just left the box of the cart that shot it.
     *
     * @param flying The shot.
     * @return {@code true} at its first step out of it, {@code false} once the cart is forgotten.
     */
    private boolean isOut(Flying flying)
    {
        return flying.getOwner() != Events.NO_CART
               && Blasts.getDistance(carts.getAll()[flying.getOwner()],
                                     flying.getX(),
                                     flying.getY()) > Tuning.SHOT_RADIUS;
    }

    /**
     * Returns the cart of an object.
     *
     * @param id The object.
     * @return The cart, {@code null} for none.
     */
    private Cart findCart(long id)
    {
        Cart found = null;
        for (final Cart cart : carts.getAll())
        {
            if (cart.isAlive() && cart.getId() == id)
            {
                found = cart;
            }
        }
        return found;
    }

    /**
     * Returns the part of the move of the step a shot did before it touched the ground or the cart it hit.
     *
     * @param flying The shot.
     * @param cart The cart hit, {@code null} for none.
     * @param x The start of the move, horizontal, in meters.
     * @param y The start of the move, vertical, in meters.
     * @return From {@code 0} to {@code 1}.
     */
    private double getHitPart(Flying flying, Cart cart, double x, double y)
    {
        final double dx = flying.getMoveX();
        final double dy = flying.getMoveY();
        final double wall = site.ground().march(x, y, dx, dy, Tuning.SHOT_RADIUS);
        double part = wall;
        if (cart != null)
        {
            int parts = 0;
            while (parts < PATH_PARTS && Blasts.getDistance(cart,
                                                            x + dx * parts / PATH_PARTS,
                                                            y + dy * parts / PATH_PARTS) > Tuning.SHOT_RADIUS)
            {
                parts++;
            }
            part = Math.min(wall, (double) parts / PATH_PARTS);
        }
        return part;
    }
}
