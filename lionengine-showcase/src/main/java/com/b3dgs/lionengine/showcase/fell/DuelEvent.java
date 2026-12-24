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
 * One thing that happened in the last step of a {@link Duel}. The instances belong to the duel, which writes them again
 * at each step: read them right after the update and keep none.
 *
 * @since 11.0.0
 */
public final class DuelEvent
{
    /** Kind. */
    private EventKind kind = EventKind.ROUND_START;
    /** Side, {@code null} for none. */
    private Side side;
    /** Zone. */
    private Zone zone = Zone.MID;
    /** Place along the ground, in meters. */
    private double x;
    /** Height, in meters. */
    private double height;
    /** Strength. */
    private double strength;

    /**
     * Creates an event.
     */
    DuelEvent()
    {
        super();
    }

    /**
     * Writes what happened.
     *
     * @param newKind The kind.
     * @param newSide The side, {@code null} for none.
     * @param newZone The zone.
     * @param newStrength The strength, in {@code [0, 1]}.
     */
    void set(EventKind newKind, Side newSide, Zone newZone, double newStrength)
    {
        kind = newKind;
        side = newSide;
        zone = newZone;
        strength = newStrength;
    }

    /**
     * Writes where it happened.
     *
     * @param newX The place along the ground, in meters.
     * @param newHeight The height, in meters.
     */
    void place(double newX, double newHeight)
    {
        x = newX;
        height = newHeight;
    }

    /**
     * Returns what happened.
     *
     * @return The kind.
     */
    public EventKind getKind()
    {
        return kind;
    }

    /**
     * Returns whose event it is, as each {@link EventKind} tells.
     *
     * @return The side, or {@code null} for an event of no side: a clash, a drawn round, the starts and the clock.
     */
    public Side getSide()
    {
        return side;
    }

    /**
     * Returns the zone of the blow or of the guard.
     *
     * @return The zone, {@link Zone#MID} for an event without one.
     */
    public Zone getZone()
    {
        return zone;
    }

    /**
     * Returns where it happened along the ground.
     *
     * @return The place, in meters, {@code 0} in the middle of the arena.
     */
    public double getX()
    {
        return x;
    }

    /**
     * Returns the height it happened at.
     *
     * @return The height above the ground, in meters.
     */
    public double getHeight()
    {
        return height;
    }

    /**
     * Returns how strong it was: the damage that reached the soldier or its guard for a blow, the speed for a landing.
     *
     * @return The strength, in {@code [0, 1]}.
     */
    public double getStrength()
    {
        return strength;
    }
}
