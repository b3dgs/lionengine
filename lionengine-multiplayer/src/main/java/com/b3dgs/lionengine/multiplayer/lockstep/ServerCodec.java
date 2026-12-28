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
 * Codec of the messages of the server. The message read is the same object each time.
 */
final class ServerCodec implements MessageCodec<ServerMessage>
{
    /** The actions. */
    private final List<Action> actions;
    /** The message read. */
    private final ServerMessage received;

    /**
     * Creates the codec.
     *
     * @param actions The actions of the frames.
     */
    ServerCodec(List<Action> actions)
    {
        this.actions = actions;
        received = new ServerMessage(actions);
    }

    @Override
    public void write(NetWriter writer, ServerMessage message)
    {
        writer.writeVarInt(message.getMatch());
        writer.writeVarLong(message.getWaited());
        writer.writeVarInt(message.getDivergence() + 1);
        message.getSteps().write(writer);
    }

    @Override
    public ServerMessage read(NetReader reader)
    {
        final int match = reader.readVarInt();
        final long waited = reader.readVarLong();
        received.set(match, waited, reader.readVarInt() - 1);
        received.getSteps().read(reader);
        return received;
    }

    @Override
    public boolean equals(Object object)
    {
        return object instanceof final ServerCodec other && actions.equals(other.actions);
    }

    @Override
    public int hashCode()
    {
        return actions.hashCode();
    }
}
