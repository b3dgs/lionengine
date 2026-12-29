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
 * What happened in the last step, in order, for what the application shows and plays: a fixed buffer, emptied by the
 * next step. An event beyond its size is not kept.
 *
 * @since 11.0.0
 */
public final class Events
{
    /** Cart of an event of no cart. */
    public static final int NO_CART = -1;
    /** Most events of a step. */
    static final int SIZE = 64;

    /** The kinds. */
    private final EventKind[] kinds = new EventKind[SIZE];
    /** The horizontal places, in meters. */
    private final double[] xs = new double[SIZE];
    /** The vertical places, in meters. */
    private final double[] ys = new double[SIZE];
    /** The values. */
    private final double[] values = new double[SIZE];
    /** The crops. */
    private final Crop[] crops = new Crop[SIZE];
    /** The carts. */
    private final int[] carts = new int[SIZE];
    /** Number of events. */
    private int count;

    /**
     * Creates the buffer, empty.
     */
    Events()
    {
        super();
    }

    /**
     * Forgets the events.
     */
    void clear()
    {
        count = 0;
    }

    /**
     * Adds an event of a crop, or of none.
     *
     * @param kind The kind.
     * @param x The horizontal place, in meters.
     * @param y The vertical place, in meters.
     * @param value The value.
     * @param crop The crop, {@code null} for none.
     */
    void add(EventKind kind, double x, double y, double value, Crop crop)
    {
        add(kind, x, y, value, crop, NO_CART);
    }

    /**
     * Adds an event of a cart, at its place.
     *
     * @param kind The kind.
     * @param cart The cart.
     * @param value The value.
     */
    void add(EventKind kind, Cart cart, double value)
    {
        add(kind, cart.getX(), cart.getY(), value, null, cart.getIndex());
    }

    /**
     * Adds an event.
     *
     * @param kind The kind.
     * @param x The horizontal place, in meters.
     * @param y The vertical place, in meters.
     * @param value The value.
     * @param crop The crop, {@code null} for none.
     * @param cart The cart, {@link #NO_CART} for none.
     */
    void add(EventKind kind, double x, double y, double value, Crop crop, int cart)
    {
        if (count < SIZE)
        {
            kinds[count] = kind;
            xs[count] = x;
            ys[count] = y;
            values[count] = value;
            crops[count] = crop;
            carts[count] = cart;
            count++;
        }
    }

    /**
     * Returns the number of events of the last step.
     *
     * @return The number.
     */
    public int getCount()
    {
        return count;
    }

    /**
     * Returns the kind of an event.
     *
     * @param index The event, from {@code 0} to {@link #getCount()} excluded.
     * @return The kind.
     */
    public EventKind getKind(int index)
    {
        return kinds[index];
    }

    /**
     * Returns the place of an event.
     *
     * @param index The event.
     * @return The horizontal place, in meters.
     */
    public double getX(int index)
    {
        return xs[index];
    }

    /**
     * Returns the place of an event.
     *
     * @param index The event.
     * @return The vertical place, in meters.
     */
    public double getY(int index)
    {
        return ys[index];
    }

    /**
     * Returns the value of an event.
     *
     * @param index The event.
     * @return The value its kind names.
     */
    public double getValue(int index)
    {
        return values[index];
    }

    /**
     * Returns the crop of an event.
     *
     * @param index The event.
     * @return The crop, {@code null} for none.
     */
    public Crop getCrop(int index)
    {
        return crops[index];
    }

    /**
     * Returns the cart of an event.
     *
     * @param index The event.
     * @return The index of the cart, {@link #NO_CART} for none.
     */
    public int getCart(int index)
    {
        return carts[index];
    }
}
