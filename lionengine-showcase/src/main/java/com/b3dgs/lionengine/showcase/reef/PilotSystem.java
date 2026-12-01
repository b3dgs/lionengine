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
package com.b3dgs.lionengine.showcase.reef;

import com.b3dgs.lionengine.ecs.GameSystem;
import com.b3dgs.lionengine.ecs.Query;

/**
 * Turns the keys of the players into the wishes of the actors they play: a direction pressed at a step becomes the
 * wish, kept until another one, so a turn pressed early is taken at the next crossing. Slot {@value #SLOT}, an input
 * slot of ADR-0034.
 */
final class PilotSystem implements GameSystem
{
    /** Slot of the system. */
    static final int SLOT = 100;

    /** The round, for the keys pressed. */
    private final Round round;
    /** The actors played. */
    private final Cast cast;
    /** The actors played by a player. */
    private final Query query;

    /**
     * Creates the system.
     *
     * @param round The round.
     * @param cast The actors.
     */
    PilotSystem(Round round, Cast cast)
    {
        this.round = round;
        this.cast = cast;
        query = cast.getWorld().createQuery(cast.getWalkers(), cast.getPilots());
    }

    @Override
    public void update(double stepSeconds)
    {
        for (int i = 0; i < query.getCount(); i++)
        {
            final long id = query.getId(i);
            final Direction pressed = round.getIntent(cast.getPilots().get(id).getPlayer());
            if (pressed != Direction.NONE)
            {
                cast.getWalkers().get(id).setWish(pressed);
            }
        }
    }
}
