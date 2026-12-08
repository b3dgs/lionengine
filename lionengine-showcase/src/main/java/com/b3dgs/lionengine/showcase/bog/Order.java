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
package com.b3dgs.lionengine.showcase.bog;

/**
 * An order of a side, the one path of every change to the world (ADR-0272, "Rules of the game batches"): the player,
 * the computer and a distant player give the same orders, applied at a step and checked there. One small object per
 * order given, the only allocation of the rules at a step.
 */
final class Order
{
    /** The type. */
    private final OrderType type;
    /** The side that gives it, {@code 1} or {@code 2}. */
    private final int side;
    /** The units it names. */
    private final long[] units;
    /** The horizontal coordinate of its point, in meters. */
    private final double x;
    /** The vertical coordinate of its point, in meters. */
    private final double y;

    /**
     * Creates an order.
     *
     * @param type The type.
     * @param side The side that gives it.
     * @param units The units it names; copied.
     * @param x The horizontal coordinate of its point, in meters ({@code 0} if it has none).
     * @param y The vertical coordinate of its point, in meters ({@code 0} if it has none).
     */
    Order(OrderType type, int side, long[] units, double x, double y)
    {
        this.type = type;
        this.side = side;
        this.units = units.clone();
        this.x = x;
        this.y = y;
    }

    /**
     * Returns the type.
     *
     * @return The type.
     */
    OrderType getType()
    {
        return type;
    }

    /**
     * Returns the side that gives it.
     *
     * @return {@code 1} or {@code 2}.
     */
    int getSide()
    {
        return side;
    }

    /**
     * Returns the number of units it names.
     *
     * @return The count.
     */
    int getCount()
    {
        return units.length;
    }

    /**
     * Returns a unit it names.
     *
     * @param index The rank of the unit in the order.
     * @return The unit.
     */
    long getUnit(int index)
    {
        return units[index];
    }

    /**
     * Returns the horizontal coordinate of its point.
     *
     * @return The coordinate, in meters.
     */
    double getX()
    {
        return x;
    }

    /**
     * Returns the vertical coordinate of its point.
     *
     * @return The coordinate, in meters.
     */
    double getY()
    {
        return y;
    }
}
