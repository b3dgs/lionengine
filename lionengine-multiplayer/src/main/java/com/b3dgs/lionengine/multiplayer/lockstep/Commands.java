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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.network.NetWriter;

/**
 * Commands in order, each with the slot of its player.
 */
final class Commands
{
    /** The commands. */
    private final List<byte[]> data = new ArrayList<>();
    /** The slot of each one. */
    private final List<Integer> slots = new ArrayList<>();

    /**
     * Creates an empty list.
     */
    Commands()
    {
        super();
    }

    /**
     * Adds a command.
     *
     * @param slot The slot of its player.
     * @param command The bytes, kept.
     */
    void add(int slot, byte[] command)
    {
        data.add(command);
        slots.add(Integer.valueOf(slot));
    }

    /**
     * Writes and removes the first commands, as many as a step takes.
     *
     * @param writer The writer, with room for {@value LockstepConfig#STEP_COMMAND_BYTES} bytes.
     */
    void moveTo(NetWriter writer)
    {
        int moved = 0;
        while (moved < data.size() && getBytes(data.get(moved)) <= writer.getRemaining())
        {
            final byte[] command = data.get(moved);
            writer.writeVarInt(command.length);
            writer.writeBytes(command, 0, command.length);
            moved++;
        }
        if (moved > 0)
        {
            data.subList(0, moved).clear();
            slots.subList(0, moved).clear();
        }
    }

    /**
     * Returns the size of a command in a message.
     *
     * @param command The command.
     * @return The bytes, its size included.
     */
    private static int getBytes(byte[] command)
    {
        return command.length + NetWriter.varIntBytes(command.length);
    }

    /**
     * Removes every command.
     */
    void clear()
    {
        data.clear();
        slots.clear();
    }

    /**
     * Returns the number of commands.
     *
     * @return The number.
     */
    int size()
    {
        return data.size();
    }

    /**
     * Returns a command.
     *
     * @param index Its index.
     * @return The bytes.
     */
    byte[] get(int index)
    {
        return data.get(index);
    }

    /**
     * Returns the slot of the player of a command.
     *
     * @param index The index of the command.
     * @return The slot.
     */
    int getSlot(int index)
    {
        return slots.get(index).intValue();
    }
}
