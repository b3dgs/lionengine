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
package com.b3dgs.lionengine.showcase.bog;

import com.b3dgs.lionengine.ecs.GameSystem;

/**
 * The computer players of a match (real-time-strategy.md, "World, steps and orders", ADR-0287): they think at slot
 * {@value #SLOT}, after the orders received are applied, so that their orders join the queue and are applied at the
 * next step, as a distant player's; they hear the events of each step once it is over.
 *
 * @since 11.0.0
 */
public final class Rivals implements GameSystem
{
    /** Slot of the computer players in a step. */
    static final int SLOT = 600;

    /**
     * Creates the computer players of a match, none playing yet, and adds them to the systems of its world.
     *
     * @param realm The state of the rules.
     * @param minds The minds of the units.
     * @param orders The orders received.
     * @return The computer players.
     */
    static Rivals create(Realm realm, Minds minds, Orders orders)
    {
        final Rivals rivals = new Rivals(realm, minds, orders);
        realm.getBoard().addSystem(rivals, SLOT);
        return rivals;
    }

    /** The state of the rules. */
    private final Realm realm;
    /** The minds of the units. */
    private final Minds minds;
    /** The orders received. */
    private final Orders orders;
    /** The computer player of each side, {@code null} for none; index {@code 0} unused. */
    private final Rival[] players = new Rival[Side.COUNT + 1];

    /**
     * Creates the computer players of a match.
     *
     * @param realm The state of the rules.
     * @param minds The minds of the units.
     * @param orders The orders received.
     */
    private Rivals(Realm realm, Minds minds, Orders orders)
    {
        this.realm = realm;
        this.minds = minds;
        this.orders = orders;
    }

    /**
     * Gives a side to a computer player.
     *
     * @param side The side, {@code 1} or {@code 2}.
     * @param skill The level of the computer player.
     */
    public void add(int side, Skill skill)
    {
        players[side] = Rival.create(realm, minds, orders, side, skill);
    }

    /**
     * Returns the computer player of a side.
     *
     * @param side The side, {@code 1} or {@code 2}.
     * @return The computer player, {@code null} for none.
     */
    public Rival get(int side)
    {
        return players[side];
    }

    /**
     * Hears the events of a step once it is over.
     *
     * @param events The events of the step.
     */
    void hear(Events events)
    {
        for (int side = 1; side <= Side.COUNT; side++)
        {
            if (players[side] != null)
            {
                players[side].hear(events);
            }
        }
    }

    @Override
    public void update(double stepSeconds)
    {
        for (int side = 1; side <= Side.COUNT; side++)
        {
            if (players[side] != null)
            {
                players[side].update(stepSeconds);
            }
        }
    }
}
