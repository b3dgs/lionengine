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
import com.b3dgs.lionengine.network.MessageCodec;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;

/**
 * Codec of the messages of a client. The message read is the same object each time.
 */
final class ClientCodec implements MessageCodec<ClientMessage>
{
    /** The actions. */
    private final List<Action> actions;
    /** The message read. */
    private final ClientMessage received;

    /**
     * Creates the codec.
     *
     * @param actions The actions of the frames.
     */
    ClientCodec(List<Action> actions)
    {
        this.actions = actions;
        received = new ClientMessage(actions);
    }

    @Override
    public void write(NetWriter writer, ClientMessage message)
    {
        writer.writeVarInt(message.getMatch());
        writer.writeVarInt(message.getWanted());
        writer.writeVarInt(message.getHashStep() + 1);
        writer.writeLong(message.getHash());
        message.getSteps().write(writer);
    }

    @Override
    public ClientMessage read(NetReader reader)
    {
        final int match = reader.readVarInt();
        final int wanted = reader.readVarInt();
        final int hashStep = reader.readVarInt() - 1;
        received.set(match, wanted, hashStep, reader.readLong());
        final StepBlock steps = received.getSteps();
        steps.read(reader);
        if (hashStep >= wanted || steps.getSlots() != 1 || !steps.isFull())
        {
            reader.fail();
        }
        return received;
    }

    @Override
    public boolean equals(Object object)
    {
        return object instanceof final ClientCodec other && actions.equals(other.actions);
    }

    @Override
    public int hashCode()
    {
        return actions.hashCode();
    }
}
