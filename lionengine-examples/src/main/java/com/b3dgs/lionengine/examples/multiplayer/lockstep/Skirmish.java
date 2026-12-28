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
package com.b3dgs.lionengine.examples.multiplayer.lockstep;

import java.nio.ByteBuffer;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.StateHash;

/**
 * World of the match: an army per player, whose units walk to the last point ordered. It reads the seed, the orders and
 * nothing else, so that every machine that gives it the same ones has the same world.
 *
 * @since 11.0.0
 */
public final class Skirmish
{
    /** Units of an army. */
    public static final int UNITS = 100;
    /** Speed of a unit, in meters per second. */
    public static final double SPEED = 2.0;
    /** Side of the field, in meters. */
    private static final double FIELD = 50.0;
    /** Bytes of an order. */
    private static final int ORDER = 2 * Float.BYTES;

    /** Horizontal positions, the units of the first army first. */
    private final double[] x;
    /** Vertical positions. */
    private final double[] y;
    /** Horizontal point each army walks to. */
    private final double[] targetX;
    /** Vertical point each army walks to. */
    private final double[] targetY;
    /** Hash of the world. */
    private final StateHash hash = new StateHash();

    /**
     * Creates the armies, their units at random points of the field.
     *
     * @param seed The seed of the match.
     * @param armies The number of armies, positive.
     */
    public Skirmish(long seed, int armies)
    {
        final RandomSource random = new RandomSource(seed);
        final int count = Checks.positive(armies, "Armies") * UNITS;
        x = new double[count];
        y = new double[count];
        for (int i = 0; i < count; i++)
        {
            x[i] = random.nextDouble(0.0, FIELD);
            y[i] = random.nextDouble(0.0, FIELD);
        }
        targetX = new double[armies];
        targetY = new double[armies];
    }

    /**
     * Writes the order to walk to a point, the command of the match.
     *
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @return The bytes.
     */
    public static byte[] order(double x, double y)
    {
        return ByteBuffer.allocate(ORDER).putFloat((float) x).putFloat((float) y).array();
    }

    /**
     * Applies an order. One that comes from a player who cheats, of another size or out of the field, does nothing.
     *
     * @param army The army.
     * @param order The bytes.
     */
    public void apply(int army, byte[] order)
    {
        if (order.length == ORDER)
        {
            final ByteBuffer buffer = ByteBuffer.wrap(order);
            final double toX = buffer.getFloat();
            final double toY = buffer.getFloat();
            if (isInside(toX) && isInside(toY))
            {
                targetX[army] = toX;
                targetY[army] = toY;
            }
        }
    }

    /**
     * Tells whether a position is in the field.
     *
     * @param value The position, in meters.
     * @return {@code true} if it is, {@code false} for one that is not a number.
     */
    private static boolean isInside(double value)
    {
        return value >= 0.0 && value <= FIELD;
    }

    /**
     * Moves the units.
     *
     * @param stepSeconds The step, in seconds.
     */
    public void update(double stepSeconds)
    {
        final double step = SPEED * stepSeconds;
        for (int i = 0; i < x.length; i++)
        {
            final double toX = targetX[i / UNITS] - x[i];
            final double toY = targetY[i / UNITS] - y[i];
            // The square root is exact on every machine; a sine would be too with StrictMath, not with Math.
            final double distance = Math.sqrt(toX * toX + toY * toY);
            final double ratio = distance > step ? step / distance : 1.0;
            x[i] += toX * ratio;
            y[i] += toY * ratio;
        }
    }

    /**
     * Sums up the world.
     *
     * @return The hash.
     */
    public long hash()
    {
        hash.clear();
        for (int i = 0; i < x.length; i++)
        {
            hash.add(x[i]);
            hash.add(y[i]);
        }
        return hash.get();
    }

    /**
     * Returns the horizontal position of a unit.
     *
     * @param army The army.
     * @param unit The unit, from {@code 0}.
     * @return The position, in meters.
     */
    public double getX(int army, int unit)
    {
        return x[army * UNITS + unit];
    }
}
