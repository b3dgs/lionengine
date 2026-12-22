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

/**
 * What happened in a step, as flags: the sounds and the screen effects react to them.
 *
 * <p>
 * What happens at a place away from the soldier (a monster struck, slain or seeing the soldier, a barrel broken, loot
 * falling) is told only if it is heard: on the screen or near it ({@link #isHeard(double, double)}), so that an arrow
 * striking far away or a monster dying out of sight makes no sound. What the soldier does, and the ambience, are
 * always told.
 * </p>
 *
 * @since 11.0.0
 */
public final class Events
{
    /** A hunt started. */
    public static final int START = 1;
    /** The soldier swung its weapon. */
    public static final int SWING = 1 << 1;
    /** A monster was struck. */
    public static final int HIT = 1 << 2;
    /** The soldier was struck. */
    public static final int HURT = 1 << 3;
    /** A monster was slain. */
    public static final int SLAIN = 1 << 4;
    /** An item fell on the ground. */
    public static final int DROP = 1 << 5;
    /** An item was picked up. */
    public static final int PICKUP = 1 << 6;
    /** Gold was picked up. */
    public static final int GOLD = 1 << 7;
    /** An item was put on, taken off or sorted. */
    public static final int EQUIP = 1 << 8;
    /** A flask was drunk. */
    public static final int DRINK = 1 << 9;
    /** The backpack was opened. */
    public static final int OPEN = 1 << 10;
    /** The backpack was closed. */
    public static final int CLOSE = 1 << 11;
    /** The soldier ran out of breath. */
    public static final int TIRED = 1 << 12;
    /** Something could not be done: no room, nothing to heal. */
    public static final int REFUSE = 1 << 13;
    /** A monster saw the soldier. */
    public static final int GROWL = 1 << 14;
    /** The hollow is cleansed. */
    public static final int VICTORY = 1 << 15;
    /** The soldier fell. */
    public static final int DEFEAT = 1 << 16;
    /** An arrow or a bolt left the weapon. */
    public static final int SHOOT = 1 << 17;
    /** A barrel was broken. */
    public static final int BREAK = 1 << 18;
    /** The soldier burnt in a fire. */
    public static final int BURN = 1 << 19;
    /** Ambience: the rain falls. */
    public static final int RAIN = 1 << 20;
    /** Ambience: the thunder of a lightning. */
    public static final int THUNDER = 1 << 21;
    /** Ambience: the wind blows. */
    public static final int WIND = 1 << 22;
    /** Ambience: a fire crackles near the soldier. */
    public static final int FIRE = 1 << 23;
    /** The raised shield parried a blow. */
    public static final int PARRY = 1 << 24;
    /** The events of the ambience, which sound beside the events of the hunt. */
    public static final int AMBIENCE = RAIN | THUNDER | WIND | FIRE;

    /**
     * Tells whether what happens at a place is heard: within {@value Tuning#HEARD_X} m across and
     * {@value Tuning#HEARD_Y} m up or down from the soldier, which the camera keeps near the middle of the screen.
     *
     * @param dx The horizontal distance from the soldier to the place, in meters.
     * @param dy The vertical distance from the soldier to the place, in meters.
     * @return {@code true} if heard.
     */
    public static boolean isHeard(double dx, double dy)
    {
        return Math.abs(dx) <= Tuning.HEARD_X && Math.abs(dy) <= Tuning.HEARD_Y;
    }

    /**
     * Private constructor.
     */
    private Events()
    {
        throw new UnsupportedOperationException();
    }
}
