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

import java.util.Arrays;

/**
 * An order of a side, the one path of every change to the world (real-time-strategy.md, "World, steps and orders"): the
 * player, the computer and a distant player give the same orders, applied at a step and checked there. One small object
 * per order given, the only allocation of the rules at a step.
 *
 * <p>
 * An order names its units (none for the orders of a building), a point or a cell, and what it acts on: a mine or a
 * site ({@code GATHER}, {@code BUILD}, {@code CANCEL_BUILD}), a building ({@code TRAIN}, {@code CANCEL_TRAIN},
 * {@code RALLY}), the kind to build or to train ({@code BUILD}, {@code TRAIN}); the slot of {@code CANCEL_TRAIN} is
 * its horizontal coordinate. A {@code GATHER} without an object names the cell of a tree by its point.
 * </p>
 *
 * @since 11.0.0
 */
public final class Order
{
    /** No unit. */
    private static final long[] NO_UNITS = new long[0];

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
    /** The object it acts on, {@link Board#NONE} if none. */
    private final long target;
    /** The kind to build or to train, {@code null} if none. */
    private final Kind kind;

    /**
     * Creates an order.
     *
     * @param type The type.
     * @param side The side that gives it.
     * @param units The units it names; copied.
     * @param x The horizontal coordinate of its point, in meters ({@code 0} if it has none).
     * @param y The vertical coordinate of its point, in meters ({@code 0} if it has none).
     */
    public Order(OrderType type, int side, long[] units, double x, double y)
    {
        this(type, side, units.clone(), x, y, Board.NONE, null);
    }

    /**
     * Creates an order.
     *
     * @param type The type.
     * @param side The side that gives it.
     * @param units The units it names, owned by the order.
     * @param x The horizontal coordinate of its point, in meters, or its slot.
     * @param y The vertical coordinate of its point, in meters.
     * @param target The object it acts on, {@link Board#NONE} if none.
     * @param kind The kind to build or to train, {@code null} if none.
     */
    private Order(OrderType type, int side, long[] units, double x, double y, long target, Kind kind)
    {
        this.type = type;
        this.side = side;
        this.units = units;
        this.x = x;
        this.y = y;
        this.target = target;
        this.kind = kind;
    }

    /**
     * Creates an order that names units and an object: workers sent to a mine ({@code GATHER}), to help a site
     * ({@code BUILD}).
     *
     * @param type The type.
     * @param side The side that gives it.
     * @param units The units; copied.
     * @param target The object.
     * @return The order.
     */
    public static Order toward(OrderType type, int side, long[] units, long target)
    {
        return new Order(type, side, units.clone(), 0.0, 0.0, target, null);
    }

    /**
     * Creates an order that names the first units of an array and a point: {@code MOVE} or {@code ATTACK_MOVE} of a
     * computer player (ADR-0287), its array reused from a decision to the next.
     *
     * @param type The type.
     * @param side The side that gives it.
     * @param units The units; the first ones copied.
     * @param count The units named, at most the length of the array.
     * @param x The horizontal coordinate of the point, in meters.
     * @param y The vertical coordinate of the point, in meters.
     * @return The order.
     */
    static Order group(OrderType type, int side, long[] units, int count, double x, double y)
    {
        return new Order(type, side, Arrays.copyOf(units, count), x, y, Board.NONE, null);
    }

    /**
     * Creates an order that names the first units of an array and an object: workers of a computer player sent to a
     * mine ({@code GATHER}) or to help a site ({@code BUILD}), its array reused from a decision to the next.
     *
     * @param type The type.
     * @param side The side that gives it.
     * @param units The units; the first ones copied.
     * @param count The units named, at most the length of the array.
     * @param target The object.
     * @return The order.
     */
    static Order groupToward(OrderType type, int side, long[] units, int count, long target)
    {
        return new Order(type, side, Arrays.copyOf(units, count), 0.0, 0.0, target, null);
    }

    /**
     * Creates the order to build a kind on a footprint.
     *
     * @param side The side that gives it.
     * @param units The workers; copied.
     * @param kind The building.
     * @param x The column of the bottom-left cell of the footprint.
     * @param y The row of the bottom-left cell of the footprint.
     * @return The order.
     */
    public static Order build(int side, long[] units, Kind kind, int x, int y)
    {
        return new Order(OrderType.BUILD, side, units.clone(), x, y, Board.NONE, kind);
    }

    /**
     * Creates the surrender of a side (ADR-0286): it is defeated at the end of the step.
     *
     * @param side The side that gives up.
     * @return The order.
     */
    public static Order surrender(int side)
    {
        return new Order(OrderType.SURRENDER, side, NO_UNITS, 0.0, 0.0, Board.NONE, null);
    }

    /**
     * Creates an order of a building: {@code CANCEL_BUILD}, {@code TRAIN} (with its kind), {@code CANCEL_TRAIN} (with
     * its slot as the horizontal coordinate) or {@code RALLY} (with its point).
     *
     * @param type The type.
     * @param side The side that gives it.
     * @param building The building.
     * @param kind The kind to train, {@code null} if none.
     * @param x The horizontal coordinate of the point, in meters, or the slot.
     * @param y The vertical coordinate of the point, in meters.
     * @return The order.
     */
    public static Order of(OrderType type, int side, long building, Kind kind, double x, double y)
    {
        return new Order(type, side, NO_UNITS, x, y, building, kind);
    }

    /**
     * Creates an order received from a distant player, in network play (ADR-0288): its fields as the wire carried
     * them, translated to the objects of the server.
     *
     * @param type The type.
     * @param side The side of the player that sent it.
     * @param units The units it names, owned by the order.
     * @param x The horizontal coordinate, in meters, or the slot of {@code CANCEL_TRAIN}.
     * @param y The vertical coordinate, in meters.
     * @param target The object it acts on, {@link Board#NONE} for none.
     * @param kind The kind to build or to train, {@code null} for none.
     * @return The order.
     */
    static Order received(OrderType type, int side, long[] units, double x, double y, long target, Kind kind)
    {
        return new Order(type, side, units, x, y, target, kind);
    }

    /**
     * Creates the attack-move of the units of this order to a point: an attack of a unit gone, in network play
     * (ADR-0621).
     *
     * @param toX The horizontal coordinate of the point, in meters.
     * @param toY The vertical coordinate of the point, in meters.
     * @return The order.
     */
    Order advanceTo(double toX, double toY)
    {
        return new Order(OrderType.ATTACK_MOVE, side, units, toX, toY, Board.NONE, null);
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

    /**
     * Returns the object it acts on.
     *
     * @return The object, {@link Board#NONE} if none.
     */
    long getTarget()
    {
        return target;
    }

    /**
     * Returns the kind to build or to train.
     *
     * @return The kind, {@code null} if none.
     */
    Kind getKind()
    {
        return kind;
    }

    /**
     * Returns the slot of a {@code CANCEL_TRAIN}: its horizontal coordinate.
     *
     * @return The slot.
     */
    int getSlot()
    {
        return (int) x;
    }

    /**
     * Returns the column of the cell of its point.
     *
     * @return The column.
     */
    int getCellX()
    {
        return (int) Math.floor(x);
    }

    /**
     * Returns the row of the cell of its point.
     *
     * @return The row.
     */
    int getCellY()
    {
        return (int) Math.floor(y);
    }
}
