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
 * What happened in a step, read in {@link Events}. The value, the crop and the cart are those each kind names; the
 * others are {@code 0}, {@code null} and {@link Events#NO_CART}.
 *
 * @since 11.0.0
 */
public enum EventKind
{
    /** A turn starts: the cart that plays, the value being the number of the turn. */
    TURN,
    /** One of the last seconds of the turn: the value is the seconds left. */
    TICK,
    /** A cart shot a crop, at its muzzle: the value is the power. */
    FIRE,
    /** A cart threw itself with a crop. */
    LEAP,
    /** A blast: the value is the radius of the ground dug, the crop {@code null} for a cart that burst. */
    BLAST,
    /** A crop burst into its berries: the value is their number. */
    SPLIT,
    /** A crop bounced: the value is the change of its speed at the hit, in meters per second. */
    BOUNCE,
    /** A crop starts to bore: the value is the length it bores at most. */
    BORE,
    /** A crop raised the ground: the value is the radius. */
    HEAP,
    /** A crop fell in the water, or a supply crate, the crop being {@code null}. */
    SPLASH,
    /** A cart was hurt by a blast: the value is the damage. */
    HURT,
    /** A cart was hurt by its landing: the value is the damage. */
    LAND,
    /** A cart without health burst: it is lost. */
    LOST,
    /** A cart sank: it is lost. */
    SUNK,
    /** A supply crate starts to fall. */
    CRATE,
    /** A supply crate landed: its parachute is gone. */
    CRATE_LANDED,
    /** A blast destroyed a supply crate. */
    CRATE_LOST,
    /**
     * A cart took a supply crate: the crop is the one it gives, the value its count; without crop, the crate repairs
     * the cart and the value is the health it gives, as for the repair of the crew that plays second before its first
     * turn.
     */
    PICKUP,
    /** The water rises: the value is the level it goes to. */
    TIDE,
    /** The match is over: the value is the crew that won, or {@link Match#NOBODY}. */
    OVER
}
