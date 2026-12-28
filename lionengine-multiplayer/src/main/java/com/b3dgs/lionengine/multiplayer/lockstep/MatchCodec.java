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

import com.b3dgs.lionengine.network.MessageCodec;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;
import com.b3dgs.lionengine.network.ServerConfig;

/**
 * Codec of the start of a match.
 */
final class MatchCodec implements MessageCodec<LockstepMatch>
{
    /** Returned with a failed reader, whose message nobody hears. */
    private static final LockstepMatch INVALID = new LockstepMatch(1, 0L, "", List.of(Integer.valueOf(0)));

    /**
     * Creates the codec.
     */
    MatchCodec()
    {
        super();
    }

    @Override
    public void write(NetWriter writer, LockstepMatch message)
    {
        writer.writeVarInt(message.number());
        writer.writeLong(message.seed());
        writer.writeString(message.setup(), LockstepMatch.MAX_SETUP_LENGTH);
        final List<Integer> players = message.players();
        writer.writeVarInt(players.size());
        for (int i = 0; i < players.size(); i++)
        {
            writer.writeVarInt(players.get(i).intValue());
        }
    }

    @Override
    public LockstepMatch read(NetReader reader)
    {
        final int number = reader.readVarInt();
        final long seed = reader.readLong();
        final String setup = reader.readString(LockstepMatch.MAX_SETUP_LENGTH);
        final int count = reader.readVarInt();
        LockstepMatch match = INVALID;
        if (number < 1 || count < 1 || count > ServerConfig.HIGHEST_MAX_PLAYERS)
        {
            reader.fail();
        }
        if (!reader.hasFailed())
        {
            final List<Integer> players = new ArrayList<>(count);
            for (int i = 0; i < count; i++)
            {
                players.add(Integer.valueOf(reader.readVarInt()));
            }
            match = new LockstepMatch(number, seed, setup, players);
        }
        return match;
    }

    @Override
    public boolean equals(Object object)
    {
        return object instanceof MatchCodec;
    }

    @Override
    public int hashCode()
    {
        return MatchCodec.class.hashCode();
    }
}
