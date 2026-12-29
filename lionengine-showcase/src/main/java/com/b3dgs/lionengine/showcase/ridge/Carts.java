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

import com.b3dgs.lionengine.traits.Collidable;

/**
 * The carts of a match and what moves them: the drive of the one that plays, the slide of those a blast threw, the
 * landings, and the water that sinks them. A cart that fell into the place of another one rolls out of it.
 */
final class Carts
{
    /** Layer of the shots. */
    static final int SHOT_LAYER = 1 << Tuning.CARTS;
    /** Layers of every cart, one for each. */
    static final int CART_LAYERS = SHOT_LAYER - 1;
    /** No cart drives. */
    private static final int NOBODY = -1;

    /** What the carts act on. */
    private final Site site;
    /** The carts. */
    private final Cart[] all = new Cart[Tuning.CARTS];
    /** How they roll. */
    private final Wheels wheels;
    /** The cart that drives. */
    private int driver = NOBODY;
    /** Its direction. */
    private int direction;

    /**
     * Creates the carts, out of the field.
     *
     * @param site What they act on.
     */
    Carts(Site site)
    {
        super();

        this.site = site;
        for (int i = 0; i < all.length; i++)
        {
            all[i] = new Cart(i);
        }
        wheels = new Wheels(site.ground(), all);
    }

    /**
     * Puts the carts on the field.
     *
     * @param places The horizontal center of each cart, in meters.
     */
    void enter(double[] places)
    {
        for (int i = 0; i < all.length; i++)
        {
            final Space space = site.space();
            final double y = CartPlaces.getFeet(site.ground(), places[i]) + Tuning.CART_HEIGHT / 2.0;
            final long id = space.create(places[i], y, Tuning.CART_WIDTH, Tuning.CART_HEIGHT);
            space.launch(id, 0.0, 0.0);
            space.drop(id);
            final Collidable box = space.getBoxes().add(id);
            box.setSize(Tuning.CART_WIDTH, Tuning.CART_HEIGHT);
            box.setSwept(true);
            box.setLayer(1 << i);
            box.setMask(SHOT_LAYER);
            space.getWheels().add(id);
            space.getWorld().flush();
            all[i].enter(id, space.getPlaces().get(id), space.getMotions().get(id), space.getWheels().get(id));
        }
    }

    /**
     * Drives a cart until told otherwise.
     *
     * @param cart The index of the cart.
     * @param newDirection {@code -1} to the left, {@code 1} to the right, {@code 0} to stay.
     */
    void drive(int cart, int newDirection)
    {
        driver = cart;
        direction = newDirection;
    }

    /**
     * Stops the drive.
     */
    void park()
    {
        drive(NOBODY, 0);
    }

    /**
     * Moves the carts that stand on the ground, before the movement of the step.
     *
     * @param stepSeconds The step, in seconds.
     */
    void steer(double stepSeconds)
    {
        for (final Cart cart : all)
        {
            if (cart.isAlive())
            {
                cart.startStep();
                if (cart.isGrounded())
                {
                    roll(cart, stepSeconds);
                }
                else if (!cart.isLeaping())
                {
                    cart.brake(Tuning.DRAG * stepSeconds);
                }
                final double x = cart.getX() + cart.getVelocityX() * stepSeconds;
                final double kept = Wheels.confine(x);
                if (Double.compare(kept, x) != 0)
                {
                    cart.slide((kept - cart.getX()) / stepSeconds);
                }
            }
        }
    }

    /**
     * Keeps the falls of the step, before the collision stops them.
     */
    void track()
    {
        for (final Cart cart : all)
        {
            if (cart.isAlive())
            {
                cart.trackFall();
            }
        }
    }

    /**
     * Ends the moves of the step: the rolls, the landings and the water.
     */
    void settle()
    {
        for (final Cart cart : all)
        {
            if (cart.isAlive())
            {
                final int damage = (int) Math.round((cart.endStep() - Tuning.LANDING_SPEED) * Tuning.LANDING_DAMAGE);
                if (damage > 0)
                {
                    cart.hurt(damage);
                    site.events().add(EventKind.LAND, cart, damage);
                }
                if (cart.getFeet() <= site.water().getLevel() - Tuning.SINK_DEPTH)
                {
                    lose(cart, true);
                }
            }
        }
    }

    /**
     * Takes a cart off the field.
     *
     * @param cart The cart.
     * @param drowned {@code true} if it sank, {@code false} if it burst.
     */
    void lose(Cart cart, boolean drowned)
    {
        site.space().getWorld().remove(cart.leave(drowned));
        site.events().add(drowned ? EventKind.SUNK : EventKind.LOST, cart, 0.0);
    }

    /**
     * Repairs the hurt carts of a crew, each one told as a repair.
     *
     * @param crew The crew.
     * @param gain The health each one gets at most.
     */
    void repair(int crew, int gain)
    {
        for (final Cart cart : all)
        {
            final int before = cart.getHealth();
            if (cart.isAlive() && cart.getCrew() == crew && before < Tuning.HEALTH)
            {
                cart.repair(gain);
                site.events().add(EventKind.PICKUP, cart, (double) cart.getHealth() - before);
            }
        }
    }

    /**
     * Returns the carts.
     *
     * @return The carts, by index, shared: not changed by the caller.
     */
    Cart[] getAll()
    {
        return all;
    }

    /**
     * Counts the carts of a crew on the field.
     *
     * @param crew The crew.
     * @return Their number.
     */
    int count(int crew)
    {
        int count = 0;
        for (final Cart cart : all)
        {
            if (cart.isAlive() && cart.getCrew() == crew)
            {
                count++;
            }
        }
        return count;
    }

    /**
     * Tells whether every cart is at rest.
     *
     * @return {@code true} without a cart that moves.
     */
    boolean isResting()
    {
        boolean resting = true;
        for (final Cart cart : all)
        {
            resting &= cart.isResting();
        }
        return resting;
    }

    /**
     * Tells whether a cart flies by its own throw.
     *
     * @return {@code true} until it lands.
     */
    boolean isLeaping()
    {
        boolean leaping = false;
        for (final Cart cart : all)
        {
            leaping |= cart.isLeaping();
        }
        return leaping;
    }

    /**
     * Moves a cart that stands on the ground: out of the place of another one, by its drive, or slowing down.
     *
     * @param cart The cart.
     * @param stepSeconds The step, in seconds.
     */
    private void roll(Cart cart, double stepSeconds)
    {
        final Cart other = wheels.findOverlap(cart);
        if (other != null)
        {
            final int side = Double.compare(cart.getX(), other.getX());
            final int away = side == 0 ? Integer.compare(cart.getIndex(), other.getIndex()) : side;
            wheels.roll(cart, away, Tuning.SPREAD_SPEED * stepSeconds, stepSeconds);
        }
        else if (cart.getIndex() == driver && direction != 0 && cart.getFuel() > 0.0)
        {
            final double distance = Math.min(cart.getFuel(), Tuning.DRIVE_SPEED * stepSeconds);
            if (wheels.roll(cart, direction, distance, stepSeconds))
            {
                cart.setFuel(cart.getFuel() - distance);
            }
        }
        else
        {
            cart.brake(Tuning.FRICTION * stepSeconds);
        }
    }
}
