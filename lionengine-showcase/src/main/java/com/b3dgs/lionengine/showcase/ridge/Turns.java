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

/**
 * Who plays: the crews one after the other, each going round its carts still on the field.
 */
final class Turns
{
    /** The last cart that played of each crew, by its place in the crew. */
    private final int[] last = new int[Tuning.CREWS];
    /** The number of the turn. */
    private int number;
    /** The crew that plays. */
    private int crew;
    /** The cart that plays. */
    private int cart;

    /**
     * Creates the turns, none played.
     */
    Turns()
    {
        super();
    }

    /**
     * Forgets the turns played.
     *
     * @param first The crew that plays the first turn.
     */
    void reset(int first)
    {
        for (int i = 0; i < last.length; i++)
        {
            last[i] = Tuning.CREW_CARTS - 1;
        }
        number = 0;
        crew = (first + Tuning.CREWS - 1) % Tuning.CREWS;
        cart = 0;
    }

    /**
     * Goes to the next turn.
     *
     * @param carts The carts, one at least of the next crew on the field.
     */
    void next(Cart[] carts)
    {
        number++;
        crew = (crew + 1) % Tuning.CREWS;
        int place = last[crew];
        do
        {
            place = (place + 1) % Tuning.CREW_CARTS;
            cart = place * Tuning.CREWS + crew;
        }
        while (!carts[cart].isAlive() && place != last[crew]);
        last[crew] = place;
    }

    /**
     * Returns the number of the turn.
     *
     * @return The number, from {@code 1}.
     */
    int getNumber()
    {
        return number;
    }

    /**
     * Returns the crew that plays.
     *
     * @return The crew.
     */
    int getCrew()
    {
        return crew;
    }

    /**
     * Returns the cart that plays.
     *
     * @return The index of the cart.
     */
    int getCart()
    {
        return cart;
    }
}
