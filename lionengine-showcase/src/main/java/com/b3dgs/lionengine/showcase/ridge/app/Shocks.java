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
package com.b3dgs.lionengine.showcase.ridge.app;

import com.b3dgs.lionengine.showcase.ridge.Cart;
import com.b3dgs.lionengine.showcase.ridge.Events;
import com.b3dgs.lionengine.showcase.ridge.Match;
import com.b3dgs.lionengine.showcase.ridge.Tuning;
import com.b3dgs.lionengine.showcase.ridge.app.input.Controls;

/**
 * What the hands of the players feel of a match: a short rumble for a blast near a cart of a person, a long one when
 * such a cart is lost.
 */
final class Shocks
{
    /** Distance at which a blast is felt by a cart, in meters. */
    static final double NEAR = 4.0;
    /** Strength of the heavy motor for a blast near. */
    private static final double BLAST_LOW = 0.45;
    /** Strength of the light motor for a blast near. */
    private static final double BLAST_HIGH = 0.7;
    /** Time of the rumble of a blast, in seconds. */
    private static final double BLAST_TIME = 0.15;
    /** Strength of the heavy motor for a cart lost. */
    private static final double LOST_LOW = 1.0;
    /** Strength of the light motor for a cart lost. */
    private static final double LOST_HIGH = 0.5;
    /** Time of the rumble of a cart lost, in seconds. */
    private static final double LOST_TIME = 0.6;

    /** The match. */
    private final Match match;
    /** Which crews are held from this machine. */
    private final Hands hands;
    /** The devices. */
    private final Controls controls;

    /**
     * Creates the shocks of a match.
     *
     * @param match The match.
     * @param hands Which crews are held from this machine.
     * @param controls The devices.
     */
    Shocks(Match match, Hands hands, Controls controls)
    {
        super();

        this.match = match;
        this.hands = hands;
        this.controls = controls;
    }

    /**
     * Feels an event of the step.
     *
     * @param index The rank of the event.
     */
    void feel(int index)
    {
        final Events events = match.getEvents();
        switch (events.getKind(index))
        {
            case BLAST -> feelBlast(events.getX(index), events.getY(index));
            case LOST, SUNK -> feelLoss(match.getCart(events.getCart(index)));
            default ->
            {
                // The other events do not shake
            }
        }
    }

    /**
     * Rumbles for a blast near a cart of a person.
     *
     * @param x The horizontal place of the blast, in meters.
     * @param y The vertical place of the blast, in meters.
     */
    private void feelBlast(double x, double y)
    {
        if (isNear(x, y))
        {
            controls.rumble(BLAST_LOW, BLAST_HIGH, BLAST_TIME);
        }
    }

    /**
     * Rumbles for a lost cart of a person.
     *
     * @param cart The cart lost.
     */
    private void feelLoss(Cart cart)
    {
        if (isHeld(cart))
        {
            controls.rumble(LOST_LOW, LOST_HIGH, LOST_TIME);
        }
    }

    /**
     * Tells whether a person plays a cart.
     *
     * @param cart The cart.
     * @return {@code true} for a cart of a person.
     */
    private boolean isHeld(Cart cart)
    {
        return hands.hold(cart.getCrew());
    }

    /**
     * Tells whether a living cart of a person is near a place.
     *
     * @param x The horizontal place, in meters.
     * @param y The vertical place, in meters.
     * @return {@code true} if a person feels what happens there.
     */
    private boolean isNear(double x, double y)
    {
        boolean near = false;
        for (int i = 0; i < Tuning.CARTS; i++)
        {
            final Cart cart = match.getCart(i);
            near |= cart.isAlive() && isHeld(cart) && Math.hypot(cart.getX(1.0) - x, cart.getY(1.0) - y) <= NEAR;
        }
        return near;
    }
}
