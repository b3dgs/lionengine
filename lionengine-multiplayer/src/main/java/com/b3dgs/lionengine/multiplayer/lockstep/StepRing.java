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
package com.b3dgs.lionengine.multiplayer.lockstep;

import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;

/**
 * The last steps of one player, as they go in the messages: for each one, the input frame then the commands.
 */
final class StepRing
{
    /** Size of a player who is gone. */
    static final int GONE = -1;
    /** Steps kept: more than the longest input delay, which bounds how far a player can be ahead of another. */
    static final int SIZE = 64;
    /** Mask of the index. */
    private static final int MASK = SIZE - 1;

    /** The bytes, a row of the same size per step. */
    private final byte[] data;
    /** The size of a row. */
    private final int rowSize;
    /** The bytes used of each row, or {@link #GONE}. */
    private final int[] sizes = new int[SIZE];

    /**
     * Creates steps of players who are gone.
     *
     * @param rowSize The largest size of a step, in bytes.
     */
    StepRing(int rowSize)
    {
        this.rowSize = rowSize;
        data = new byte[SIZE * rowSize];
        for (int i = 0; i < SIZE; i++)
        {
            sizes[i] = GONE;
        }
    }

    /**
     * Keeps a step where the player does nothing.
     *
     * @param step The step.
     * @param size The size of an input frame, whose bytes are all zero.
     */
    void setIdle(int step, int size)
    {
        final int offset = (step & MASK) * rowSize;
        for (int i = 0; i < size; i++)
        {
            data[offset + i] = 0;
        }
        sizes[step & MASK] = size;
    }

    /**
     * Keeps a step where the player is gone.
     *
     * @param step The step.
     */
    void setGone(int step)
    {
        sizes[step & MASK] = GONE;
    }

    /**
     * Keeps a step.
     *
     * @param step The step.
     * @param source The bytes.
     * @param offset The index of the first one.
     * @param size The number of bytes, or {@link #GONE}.
     */
    void set(int step, byte[] source, int offset, int size)
    {
        if (size > 0)
        {
            System.arraycopy(source, offset, data, (step & MASK) * rowSize, size);
        }
        sizes[step & MASK] = size;
    }

    /**
     * Keeps a step.
     *
     * @param step The step.
     * @param writer The bytes.
     */
    void set(int step, NetWriter writer)
    {
        writer.copyTo(data, (step & MASK) * rowSize);
        sizes[step & MASK] = writer.getSize();
    }

    /**
     * Returns the size of a step.
     *
     * @param step The step.
     * @return The bytes, or {@link #GONE}.
     */
    int getSize(int step)
    {
        return sizes[step & MASK];
    }

    /**
     * Copies a step.
     *
     * @param step The step, of a player who is there.
     * @param target The array to fill.
     * @param offset The index of the first byte.
     */
    void copyTo(int step, byte[] target, int offset)
    {
        System.arraycopy(data, (step & MASK) * rowSize, target, offset, sizes[step & MASK]);
    }

    /**
     * Gives a step to read.
     *
     * @param step The step, of a player who is there.
     * @param reader The reader.
     */
    void load(int step, NetReader reader)
    {
        reader.load(data, (step & MASK) * rowSize, sizes[step & MASK]);
    }
}
