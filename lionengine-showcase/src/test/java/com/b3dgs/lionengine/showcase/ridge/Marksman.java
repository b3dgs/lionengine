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

import java.util.Random;

/**
 * A person of the tests: at each of its turns it asks {@link Ballistics}, by its public members only, for the arc of an
 * apple that ends the nearest to an enemy, and shoots it at once, with the hand of a person or without a tremble.
 */
final class Marksman
{
    /** Step between two angles tried, in degrees. */
    private static final int TURN = 5;
    /** Powers tried. */
    private static final int POWERS = 90;

    /** What it draws its trembles from, apart from the match. */
    private final Random random;
    /** The standard deviation of its power, a part of it. */
    private final double powerSpread;
    /** The standard deviation of its angle, in degrees. */
    private final double angleSpread;
    /** The best angle, in degrees. */
    private double angle;
    /** The best power. */
    private double power;

    /**
     * Creates the person.
     *
     * @param seed The seed of its trembles.
     * @param powerSpread The standard deviation of its power, a part of it.
     * @param angleSpread The standard deviation of its angle, in degrees.
     */
    Marksman(long seed, double powerSpread, double angleSpread)
    {
        super();

        random = new Random(seed);
        this.powerSpread = powerSpread;
        this.angleSpread = angleSpread;
    }

    /**
     * Asks for a shot when the cart that plays aims.
     *
     * @param match The match.
     * @param command The command filled.
     */
    void play(Match match, Command command)
    {
        command.clear();
        if (match.getPhase() == Phase.AIM && match.getSeat(match.getCrew()) == Seat.PLAYER)
        {
            search(match);
            command.setCrop(Crop.APPLE);
            command.shoot(angle + random.nextGaussian() * angleSpread,
                          power * (1.0 + random.nextGaussian() * powerSpread));
        }
    }

    /**
     * Searches the best arc.
     *
     * @param match The match.
     */
    private void search(Match match)
    {
        double best = Double.POSITIVE_INFINITY;
        for (int tried = 15; tried <= 165; tried += TURN)
        {
            for (int i = 0; i <= POWERS; i++)
            {
                final double strength = 0.1 + 0.9 * i / POWERS;
                match.getBallistics().trace(Fixtures.STEP, match.getPlayer(), Crop.APPLE, tried, strength);
                final double miss = getMiss(match);
                if (miss < best)
                {
                    best = miss;
                    angle = tried;
                    power = strength;
                }
            }
        }
    }

    /**
     * Returns how far the last arc ends from an enemy.
     *
     * @param match The match.
     * @return The distance to the box of the nearest one, in meters, infinite for an arc that hurts its crew.
     */
    private static double getMiss(Match match)
    {
        final Ballistics arc = match.getBallistics();
        double miss = Double.POSITIVE_INFINITY;
        boolean safe = arc.getLanding() == Landing.GROUND || arc.getLanding() == Landing.CART;
        for (int i = 0; i < Tuning.CARTS; i++)
        {
            final Cart cart = match.getCart(i);
            final double distance = Blasts.getDistance(cart, arc.getX(), arc.getY());
            if (cart.isAlive() && cart.getCrew() == match.getCrew())
            {
                safe &= distance > 2.25;
            }
            else if (cart.isAlive() && cart.getHealth() > 0)
            {
                miss = Math.min(miss, distance);
            }
        }
        return safe ? miss : Double.POSITIVE_INFINITY;
    }
}
