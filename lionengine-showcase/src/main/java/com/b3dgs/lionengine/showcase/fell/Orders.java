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
package com.b3dgs.lionengine.showcase.fell;

/**
 * The attack and the hop a soldier was asked for, each kept a moment until it is free to start it.
 */
final class Orders
{
    /** Time an attack asked for is still kept. */
    private double attack;
    /** Time a hop asked for is still kept. */
    private double jump;
    /** Zone of the attack asked for. */
    private Zone zone = Zone.MID;

    /**
     * Creates the orders, none asked for.
     */
    Orders()
    {
        super();
    }

    /**
     * Counts the times left down.
     *
     * @param step The step, in seconds.
     */
    void count(double step)
    {
        attack -= step;
        jump -= step;
    }

    /**
     * Keeps the attack and the hop asked for.
     *
     * @param intent What the soldier is asked to do.
     */
    void keep(Intent intent)
    {
        if (intent.isAttack())
        {
            attack = Tuning.BUFFER_TIME;
            zone = intent.getAim();
        }
        if (intent.isJump())
        {
            jump = Tuning.BUFFER_TIME;
        }
    }

    /**
     * Forgets the attack and the hop.
     */
    void forget()
    {
        dropAttack();
        dropJump();
    }

    /**
     * Forgets the attack.
     */
    void dropAttack()
    {
        attack = 0.0;
    }

    /**
     * Forgets the hop.
     */
    void dropJump()
    {
        jump = 0.0;
    }

    /**
     * Tells whether an attack is kept.
     *
     * @return {@code true} while it is.
     */
    boolean isAttack()
    {
        return attack > 0.0;
    }

    /**
     * Tells whether a hop is kept.
     *
     * @return {@code true} while it is.
     */
    boolean isJump()
    {
        return jump > 0.0;
    }

    /**
     * Returns the zone of the last attack asked for.
     *
     * @return The zone.
     */
    Zone getZone()
    {
        return zone;
    }
}
