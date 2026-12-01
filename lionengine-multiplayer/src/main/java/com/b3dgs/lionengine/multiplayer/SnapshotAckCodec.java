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
package com.b3dgs.lionengine.multiplayer;

import com.b3dgs.lionengine.network.MessageCodec;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;

/**
 * The codec of the acknowledgements of the snapshots: one varint, {@code 0} for a reset, otherwise the tick plus one,
 * read into one reused instance so that receiving allocates nothing (ADR-0115).
 *
 * <p>
 * A value above {@link Integer#MAX_VALUE} fails the reader. Every instance equals every other, as {@link SnapshotCodec}
 * does, so that the type of a rebuilt schema equals the type the session registered.
 * </p>
 */
final class SnapshotAckCodec implements MessageCodec<SnapshotAck>
{
    /** The acknowledgement read last, reused. */
    private final SnapshotAck received = new SnapshotAck();

    /**
     * Creates a codec.
     */
    SnapshotAckCodec()
    {
        super();
    }

    @Override
    public void write(NetWriter writer, SnapshotAck message)
    {
        writer.writeVarInt(message.getTick() + 1);
    }

    @Override
    public SnapshotAck read(NetReader reader)
    {
        final int value = reader.readVarInt();
        if (value < 0)
        {
            reader.fail();
        }
        return received.set(value - 1);
    }

    @Override
    public boolean equals(Object object)
    {
        return object instanceof SnapshotAckCodec;
    }

    @Override
    public int hashCode()
    {
        return SnapshotAckCodec.class.getName().hashCode();
    }
}
