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
 * The phases of a match, in the order of a turn.
 *
 * @since 11.0.0
 */
public enum Phase
{
    /** A cart is about to play. */
    READY,
    /** The cart drives, aims and shoots. */
    AIM,
    /** The shot flies. */
    FLIGHT,
    /** The carts and the crates come to rest, those without health burst. */
    SETTLE,
    /** A supply crate falls, the water rises. */
    SUPPLY,
    /** One crew or none is left. */
    OVER
}
