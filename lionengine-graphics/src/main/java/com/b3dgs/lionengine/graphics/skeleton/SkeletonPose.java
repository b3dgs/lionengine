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
package com.b3dgs.lionengine.graphics.skeleton;

import com.b3dgs.lionengine.Angles;

/**
 * What an animation adds to the rest of some bones: for each, a rotation in degrees, a move of its joint in pixels and
 * two scales, in one array of primitives (REQ-SKEL-002, REQ-SKEL-003, ADR-0501).
 *
 * <p>
 * The pose of a figure has an entry per bone, the keys of a track an entry per key. An entry at rest is {@code 0},
 * {@code 0}, {@code 0}, {@code 1} and {@code 1}. Nothing here allocates but the creation.
 * </p>
 */
final class SkeletonPose
{
    /** Index of the rotation, in degrees, in an entry. */
    private static final int ROTATION = 0;
    /** Index of the horizontal move, in pixels. */
    private static final int X = 1;
    /** Index of the vertical move, in pixels. */
    private static final int Y = 2;
    /** Index of the horizontal scale. */
    private static final int SCALE_X = 3;
    /** Index of the vertical scale. */
    private static final int SCALE_Y = 4;
    /** Numbers of an entry. */
    private static final int STRIDE = 5;
    /** Half a turn, in degrees. */
    private static final double HALF_TURN = 180.0;
    /** A turn, in degrees. */
    private static final double TURN = 360.0;

    /**
     * Returns the shortest turn that ends in the same direction as another.
     *
     * @param degrees The turn, in degrees.
     * @return The turn, in {@code ]-180, 180]}.
     */
    static double getShortest(double degrees)
    {
        final double turn = Angles.normalize(degrees);
        return turn > HALF_TURN ? turn - TURN : turn;
    }

    /** The numbers, {@link #STRIDE} per entry. */
    private final double[] values;

    /**
     * Creates entries at rest.
     *
     * @param count The number of entries.
     */
    SkeletonPose(int count)
    {
        super();

        values = new double[count * STRIDE];
        for (int i = 0; i < count; i++)
        {
            rest(i);
        }
    }

    /**
     * Puts an entry at rest.
     *
     * @param index The index of the entry.
     */
    void rest(int index)
    {
        setRotation(index, 0.0);
        setMove(index, 0.0, 0.0);
        setScale(index, 1.0, 1.0);
    }

    /**
     * Sets the rotation of an entry.
     *
     * @param index The index of the entry.
     * @param degrees The rotation, in degrees.
     */
    void setRotation(int index, double degrees)
    {
        values[index * STRIDE + ROTATION] = degrees;
    }

    /**
     * Sets the move of an entry.
     *
     * @param index The index of the entry.
     * @param x The horizontal move, in pixels.
     * @param y The vertical move, in pixels, Y down.
     */
    void setMove(int index, double x, double y)
    {
        values[index * STRIDE + X] = x;
        values[index * STRIDE + Y] = y;
    }

    /**
     * Sets the scale of an entry.
     *
     * @param index The index of the entry.
     * @param x The horizontal scale.
     * @param y The vertical scale.
     */
    void setScale(int index, double x, double y)
    {
        values[index * STRIDE + SCALE_X] = x;
        values[index * STRIDE + SCALE_Y] = y;
    }

    /**
     * Copies every entry of a pose of the same size.
     *
     * @param other The pose to copy.
     */
    void copy(SkeletonPose other)
    {
        System.arraycopy(other.values, 0, values, 0, values.length);
    }

    /**
     * Copies an entry.
     *
     * @param index The index of the entry to write.
     * @param other The entries to read.
     * @param from The index of the entry to read.
     */
    void copy(int index, SkeletonPose other, int from)
    {
        System.arraycopy(other.values, from * STRIDE, values, index * STRIDE, STRIDE);
    }

    /**
     * Writes an entry between a key and the next one; a scale brought under zero is zero.
     *
     * @param index The index of the entry to write.
     * @param keys The keys.
     * @param key The index of the key.
     * @param turn The turn from the key to the next one, in degrees.
     * @param part The part of the way done, out of {@code [0, 1]} for an easing that overshoots.
     */
    void read(int index, SkeletonPose keys, int key, double turn, double part)
    {
        final int start = index * STRIDE;
        final int from = key * STRIDE;
        for (int i = X; i < STRIDE; i++)
        {
            final double first = keys.values[from + i];
            values[start + i] = first + (keys.values[from + STRIDE + i] - first) * part;
        }
        setRotation(index, keys.getRotation(key) + turn * part);
        setScale(index, Math.max(0.0, getScaleX(index)), Math.max(0.0, getScaleY(index)));
    }

    /**
     * Follows the turn from the entry of another pose to the values held, by the way that is the nearest to the turn
     * known: the turn goes on past half a turn while the values held move away.
     *
     * @param index The index of the entry, in both poses.
     * @param left The pose that is left.
     * @param turn The turn known, in degrees, {@code 0} for the shortest way.
     * @return The turn that ends in the direction of the values held, in degrees.
     */
    double follow(int index, SkeletonPose left, double turn)
    {
        return turn + getShortest(getRotation(index) - left.getRotation(index) - turn);
    }

    /**
     * Brings an entry back toward the one of another pose, linearly, the rotation by the way of a turn.
     *
     * @param index The index of the entry, in both poses.
     * @param left The pose that is left.
     * @param turn The turn from the pose left to the values held as last followed, in degrees.
     * @param weight The part of the way done from the pose left to the values held, in {@code [0, 1[}.
     */
    void mix(int index, SkeletonPose left, double turn, double weight)
    {
        final int start = index * STRIDE;
        for (int i = start + X; i < start + STRIDE; i++)
        {
            values[i] = left.values[i] + (values[i] - left.values[i]) * weight;
        }
        setRotation(index, left.getRotation(index) + follow(index, left, turn) * weight);
    }

    /**
     * Returns the rotation of an entry.
     *
     * @param index The index of the entry.
     * @return The rotation, in degrees.
     */
    double getRotation(int index)
    {
        return values[index * STRIDE + ROTATION];
    }

    /**
     * Returns the horizontal move of an entry.
     *
     * @param index The index of the entry.
     * @return The move, in pixels.
     */
    double getX(int index)
    {
        return values[index * STRIDE + X];
    }

    /**
     * Returns the vertical move of an entry.
     *
     * @param index The index of the entry.
     * @return The move, in pixels, Y down.
     */
    double getY(int index)
    {
        return values[index * STRIDE + Y];
    }

    /**
     * Returns the horizontal scale of an entry.
     *
     * @param index The index of the entry.
     * @return The scale.
     */
    double getScaleX(int index)
    {
        return values[index * STRIDE + SCALE_X];
    }

    /**
     * Returns the vertical scale of an entry.
     *
     * @param index The index of the entry.
     * @return The scale.
     */
    double getScaleY(int index)
    {
        return values[index * STRIDE + SCALE_Y];
    }
}
