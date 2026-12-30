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
package com.b3dgs.lionengine.showcase.hollow;

import com.b3dgs.lionengine.StateHandler;
import com.b3dgs.lionengine.StateTrack;

/**
 * A mind that does nothing while its monster is thrown back by a blow, its time running.
 */
abstract class AbstractMind implements StateHandler<Mind, MonsterSystem>
{
    /**
     * Creates the mind.
     */
    AbstractMind()
    {
        super();
    }

    @Override
    public final Mind update(StateTrack<Mind> track, MonsterSystem system, double stepSeconds)
    {
        final Mind next;
        if (system.isStunned())
        {
            next = track.getState();
        }
        else
        {
            next = act(track, system);
        }
        return next;
    }

    /**
     * Acts on the mind, the monster not thrown back.
     *
     * @param track The track of the monster.
     * @param system The minds, with the monster selected.
     * @return The mind to have: the current one to stay.
     */
    abstract Mind act(StateTrack<Mind> track, MonsterSystem system);
}
