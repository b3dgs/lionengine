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
package com.b3dgs.lionengine.dynamics;

import com.b3dgs.lionengine.ecs.World;

/**
 * A contact reported to the {@link RigidContactListener}s: its bodies, its normal, its point and its normal impulse
 * (REQ-DYN-003, ADR-0221, ADR-0233).
 *
 * <p>
 * A read-only view owned by its {@link DynamicsSystem}, filled before each event and valid during the call only.
 * Body {@code A} has the lower ID; body {@code B} the higher one, or {@link World#NO_OBJECT} for a solid tile, then
 * named by its center ({@link #getTileX()}, {@link #getTileY()}). The normal is the unit vector from {@code A} toward
 * {@code B}; the point is the middle of the points of the contact (one or two) at the poses where the step found it,
 * the start of the step; the normal impulse is the sum of the normal impulses the step applied at its points, positive
 * or zero, {@code 0} for a trigger contact. Meters, newton seconds. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class RigidContact
{
    /** Body {@code A}. */
    private long objectA;
    /** Body {@code B}, {@link World#NO_OBJECT} for a tile. */
    private long objectB;
    /** Tile center horizontal coordinate. */
    private double tileX;
    /** Tile center vertical coordinate. */
    private double tileY;
    /** Normal horizontal component. */
    private double normalX;
    /** Normal vertical component. */
    private double normalY;
    /** Point horizontal coordinate. */
    private double pointX;
    /** Point vertical coordinate. */
    private double pointY;
    /** Sum of the normal impulses. */
    private double normalImpulse;
    /** Trigger flag. */
    private boolean trigger;

    /**
     * Creates an empty view.
     */
    RigidContact()
    {
        super();
    }

    /**
     * Returns the body of lower ID.
     *
     * @return The ID of {@code A}, stale in an end if its object was removed.
     */
    public long getObjectA()
    {
        return objectA;
    }

    /**
     * Returns the body of higher ID.
     *
     * @return The ID of {@code B}, stale in an end if its object was removed; {@link World#NO_OBJECT} for a tile.
     */
    public long getObjectB()
    {
        return objectB;
    }

    /**
     * Tells whether {@code B} is a solid tile.
     *
     * @return {@code true} for a contact with a tile of the {@link com.b3dgs.lionengine.physics.ShapeQuery}.
     */
    public boolean isTile()
    {
        return objectB == World.NO_OBJECT;
    }

    /**
     * Returns the horizontal coordinate of the center of the tile.
     *
     * @return The coordinate, in meters, {@code 0} for a body.
     */
    public double getTileX()
    {
        return tileX;
    }

    /**
     * Returns the vertical coordinate of the center of the tile.
     *
     * @return The coordinate, in meters, {@code 0} for a body.
     */
    public double getTileY()
    {
        return tileY;
    }

    /**
     * Returns the horizontal component of the normal.
     *
     * @return The component of the unit normal from {@code A} toward {@code B}.
     */
    public double getNormalX()
    {
        return normalX;
    }

    /**
     * Returns the vertical component of the normal.
     *
     * @return The component of the unit normal from {@code A} toward {@code B}, Y up.
     */
    public double getNormalY()
    {
        return normalY;
    }

    /**
     * Returns the horizontal coordinate of the point.
     *
     * @return The middle of the points of the contact, in meters.
     */
    public double getPointX()
    {
        return pointX;
    }

    /**
     * Returns the vertical coordinate of the point.
     *
     * @return The middle of the points of the contact, in meters.
     */
    public double getPointY()
    {
        return pointY;
    }

    /**
     * Returns the normal impulse.
     *
     * @return The sum of the normal impulses of the points, in newton seconds, positive or zero.
     */
    public double getNormalImpulse()
    {
        return normalImpulse;
    }

    /**
     * Tells whether a trigger is in the contact.
     *
     * @return {@code true} if a body of the contact is a trigger: reported, not solved.
     */
    public boolean isTrigger()
    {
        return trigger;
    }

    /**
     * Fills the view from the contacts of a pair: the sum of their impulses, and the normal and the point of the one
     * with the largest impulse, the first one on a tie.
     *
     * @param contacts The contacts.
     * @param first The first contact of the pair.
     */
    void set(ContactSet contacts, int first)
    {
        final int end = contacts.nextPair(first);
        trigger = contacts.isTrigger(first);
        normalImpulse = 0.0;
        int strongest = first;
        double largest = 0.0;
        for (int c = first; c < end && !trigger; c++)
        {
            final double impulse = contacts.getNormalImpulse(c);
            normalImpulse += impulse;
            if (impulse > largest)
            {
                largest = impulse;
                strongest = c;
            }
        }
        objectA = contacts.ids[2 * first];
        objectB = contacts.ids[2 * first + 1];
        tileX = contacts.tileCenter[2 * first];
        tileY = contacts.tileCenter[2 * first + 1];
        normalX = contacts.normalX[strongest];
        normalY = contacts.normalY[strongest];
        pointX = contacts.middle[2 * strongest];
        pointY = contacts.middle[2 * strongest + 1];
    }
}
