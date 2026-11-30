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
package com.b3dgs.lionengine.examples.network;

import java.util.List;

/**
 * An order of a strategy game: move units to a target, in a formation, now or after the current orders.
 *
 * @param units The ids of the moved units (never {@code null}, copied).
 * @param targetX The horizontal position of the target, in meters.
 * @param targetY The vertical position of the target, in meters.
 * @param formation The name of the formation (never {@code null}).
 * @param queued {@code true} to run after the current orders, {@code false} to replace them.
 * @since 11.0.0
 */
public record MoveOrder(List<Integer> units, double targetX, double targetY, String formation, boolean queued)
{
    /**
     * Creates an order.
     *
     * @param units The ids of the moved units (never {@code null}, copied).
     * @param targetX The horizontal position of the target, in meters.
     * @param targetY The vertical position of the target, in meters.
     * @param formation The name of the formation (never {@code null}).
     * @param queued {@code true} to run after the current orders, {@code false} to replace them.
     * @throws IllegalArgumentException If {@code units} or {@code formation} is {@code null}.
     */
    public MoveOrder
    {
        if (units == null || formation == null)
        {
            throw new IllegalArgumentException("Missing units or formation");
        }
        units = List.copyOf(units);
    }
}
