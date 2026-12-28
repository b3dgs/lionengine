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

import java.util.List;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.multiplayer.InputFrame;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;
import com.b3dgs.lionengine.network.ServerConfig;

/**
 * Steps that follow each other, for one player or for all, carried by a message.
 */
final class StepBlock
{
    /** Largest bytes of the steps of a message: under the 65,536 of a message, with room for the sizes of the steps. */
    static final int CAPACITY = 60_000;
    /** Most steps of a message. */
    static final int MAX_STEPS = LockstepConfig.MAX_INPUT_DELAY + 1;

    /** The largest size of a step, in bytes. */
    private final int maxSize;
    /** The bytes of the steps, one after another. */
    private final byte[] data = new byte[CAPACITY];
    /** The size of each step: those of the first one for each slot, then those of the next one. */
    private final int[] sizes = new int[MAX_STEPS * ServerConfig.HIGHEST_MAX_PLAYERS];
    /** Checks the frames received. */
    private final InputFrame frame;
    /** Checks the steps received. */
    private final NetReader checker;
    /** The first step. */
    private int first;
    /** The number of steps. */
    private int count;
    /** The players of each step. */
    private int slots;
    /** The bytes used. */
    private int used;

    /**
     * Creates an empty block.
     *
     * @param actions The actions of the frames.
     */
    StepBlock(List<Action> actions)
    {
        frame = new InputFrame(actions);
        maxSize = frame.getSize() + LockstepConfig.STEP_COMMAND_BYTES;
        checker = new NetReader(maxSize);
    }

    /**
     * Forgets the steps.
     *
     * @param firstStep The first step to add.
     */
    void clear(int firstStep)
    {
        first = firstStep;
        count = 0;
        slots = 1;
        used = 0;
    }

    /**
     * Adds the next step, if there is room.
     *
     * @param rings The steps of each player.
     * @return {@code false} without room.
     */
    boolean add(StepRing... rings)
    {
        slots = rings.length;
        final int step = first + count;
        int size = 0;
        for (int i = 0; i < slots; i++)
        {
            size += Math.max(0, rings[i].getSize(step));
        }
        final boolean added = count < MAX_STEPS && size <= CAPACITY - used;
        if (added)
        {
            for (int i = 0; i < slots; i++)
            {
                final int length = rings[i].getSize(step);
                sizes[count * slots + i] = length;
                if (length > 0)
                {
                    rings[i].copyTo(step, data, used);
                    used += length;
                }
            }
            count++;
        }
        return added;
    }

    /**
     * Keeps the steps from a given one.
     *
     * @param from The first step wanted.
     * @param rings The steps of each player, as many as the slots of this block.
     * @return The step after the last one kept, {@code from} if none.
     */
    int copyTo(int from, StepRing... rings)
    {
        int offset = 0;
        int next = from;
        for (int i = 0; i < count; i++)
        {
            final boolean wanted = first + i == next;
            for (int slot = 0; slot < slots; slot++)
            {
                final int size = sizes[i * slots + slot];
                if (wanted)
                {
                    rings[slot].set(next, data, offset, size);
                }
                offset += Math.max(0, size);
            }
            if (wanted)
            {
                next++;
            }
        }
        return next;
    }

    /**
     * Tells whether a player is there in every step.
     *
     * @return {@code false} if one is gone.
     */
    boolean isFull()
    {
        boolean full = true;
        for (int i = 0; full && i < count * slots; i++)
        {
            full = sizes[i] != StepRing.GONE;
        }
        return full;
    }

    /**
     * Returns the number of players of each step.
     *
     * @return The slots.
     */
    int getSlots()
    {
        return slots;
    }

    /**
     * Returns the step after the last one.
     *
     * @return The step.
     */
    int getEnd()
    {
        return first + count;
    }

    /**
     * Writes the steps.
     *
     * @param writer The writer of the message.
     */
    void write(NetWriter writer)
    {
        writer.writeVarInt(first);
        writer.writeVarInt(count);
        writer.writeVarInt(slots);
        for (int i = 0; i < count * slots; i++)
        {
            writer.writeVarInt(sizes[i] + 1);
        }
        writer.writeBytes(data, 0, used);
    }

    /**
     * Reads steps, up to the end of the message. The reader fails when they are invalid, and the block is then empty.
     *
     * @param reader The reader of the message.
     */
    void read(NetReader reader)
    {
        first = reader.readVarInt();
        count = reader.readVarInt();
        slots = reader.readVarInt();
        used = 0;
        if (first < 0 || !isIn(count, 0, MAX_STEPS) || !isIn(slots, 1, ServerConfig.HIGHEST_MAX_PLAYERS))
        {
            reader.fail();
            clear(0);
        }
        boolean valid = !reader.hasFailed();
        for (int i = 0; valid && i < count * slots; i++)
        {
            sizes[i] = reader.readVarInt() - 1;
            valid = isIn(sizes[i], StepRing.GONE, maxSize);
            used += Math.max(0, sizes[i]);
        }
        if (valid && reader.getRemaining() == used && used <= CAPACITY)
        {
            reader.readBytes(data, 0, used);
            valid = check();
        }
        else
        {
            valid = false;
        }
        if (!valid)
        {
            reader.fail();
            clear(0);
        }
    }

    /**
     * Checks the bytes of each step.
     *
     * @return {@code true} if valid.
     */
    private boolean check()
    {
        boolean valid = true;
        int offset = 0;
        for (int i = 0; valid && i < count * slots; i++)
        {
            if (sizes[i] != StepRing.GONE)
            {
                checker.load(data, offset, sizes[i]);
                frame.read(InputFrame.NO_TICK, checker);
                while (!checker.hasFailed() && checker.getRemaining() > 0)
                {
                    // An empty command, that no player can give, fails as a negative size does.
                    checker.skip(checker.readVarInt() - 1);
                    checker.skip(1);
                }
                valid = !checker.hasFailed();
                offset += sizes[i];
            }
        }
        return valid;
    }

    /**
     * Tells whether a value is in a range.
     *
     * @param value The value.
     * @param lowest The lowest one.
     * @param highest The highest one.
     * @return {@code true} if it is.
     */
    private static boolean isIn(int value, int lowest, int highest)
    {
        return value >= lowest && value <= highest;
    }
}
