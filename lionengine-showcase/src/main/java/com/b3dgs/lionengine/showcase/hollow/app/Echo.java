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
package com.b3dgs.lionengine.showcase.hollow.app;

import com.b3dgs.lionengine.audio.Reverb;
import com.b3dgs.lionengine.showcase.GameSounds;
import com.b3dgs.lionengine.showcase.hollow.Shelter;

/**
 * The echoes of the hunt: the effects ring in the chapel, ring shortly in a house, and stay dry in the open air
 * (ADR-0619).
 *
 * <p>
 * The part of the effects that echoes eases toward what the place asks, {@value #FULL_TIME} s from nothing to whole, so
 * that a door is not heard as a switch. The echoes already in the air go on by themselves. The music never echoes.
 * </p>
 */
final class Echo
{
    /** Time from no echo to the whole sound, in seconds. */
    private static final double FULL_TIME = 0.8;
    /** Part of the effects that echoes in a house. */
    static final double HOUSE_SEND = 0.4;
    /** Part of the effects that echoes in the chapel. */
    static final double CHAPEL_SEND = 0.55;

    /** The sounds. */
    private final GameSounds sounds;
    /** The part of the effects that echoes now. */
    private double send;

    /**
     * Creates the echoes of the open air: none.
     *
     * @param sounds The sounds.
     * @return The echoes.
     */
    static Echo create(GameSounds sounds)
    {
        return new Echo(sounds);
    }

    /**
     * Creates the echoes.
     *
     * @param sounds The sounds.
     */
    private Echo(GameSounds sounds)
    {
        this.sounds = sounds;
    }

    /**
     * Follows the place of the soldier.
     *
     * @param shelter What stands around the soldier.
     * @param seconds The step, in seconds.
     */
    void update(Shelter shelter, double seconds)
    {
        final double step = seconds / FULL_TIME;
        final double asked = switch (shelter)
        {
            case NONE -> 0.0;
            case HOUSE -> HOUSE_SEND;
            case CHAPEL -> CHAPEL_SEND;
        };
        if (shelter != Shelter.NONE)
        {
            sounds.setPlace(shelter == Shelter.CHAPEL ? Reverb.HALL : Reverb.ROOM);
        }
        change(asked > send ? Math.min(asked, send + step) : Math.max(asked, send - step));
    }

    /**
     * Ends the echoes of the sounds to come, once the hunt is left.
     */
    void stop()
    {
        change(0.0);
    }

    /**
     * Changes the part of the effects that echoes.
     *
     * @param part The part, from {@code 0} to {@code 1}.
     */
    private void change(double part)
    {
        if (Double.compare(part, send) != 0)
        {
            send = part;
            sounds.setEchoes(part);
        }
    }
}
