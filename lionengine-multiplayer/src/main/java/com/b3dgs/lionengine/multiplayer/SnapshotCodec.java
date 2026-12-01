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
 * The codec of the message type of the snapshots: the world epoch (varint), the acknowledgement of the input frames
 * (varint, the tick plus one, {@code 0} for none), the input lead (varint, {@code 0} for none, otherwise its zigzag
 * form plus one), then the encoded bytes, reading into one reused message so that receiving allocates nothing
 * (ADR-0113, ADR-0118, ADR-0125, ADR-0130).
 *
 * <p>
 * An epoch or an acknowledgement above an {@code int}, or a lead above {@link SnapshotMessage#MAX_LEAD}, fails the
 * reader, so that {@code network} ends the connection.
 * </p>
 *
 * <p>
 * Every instance equals every other, so that the snapshot message type of a schema rebuilt with the same registrations
 * (for the factories of a new world) equals the type the session registered: {@code network} finds a type by equality.
 * </p>
 */
final class SnapshotCodec implements MessageCodec<SnapshotMessage>
{
    /** The message read last, reused. */
    private final SnapshotMessage received = new SnapshotMessage();

    /**
     * Creates a codec.
     */
    SnapshotCodec()
    {
        super();
    }

    @Override
    public void write(NetWriter writer, SnapshotMessage message)
    {
        writer.writeVarInt(message.getEpoch());
        writer.writeVarInt(message.getFrameAck() + 1);
        writer.writeVarInt(SnapshotMessage.encodeLead(message.getLead()));
        message.writeTo(writer);
    }

    @Override
    public SnapshotMessage read(NetReader reader)
    {
        final int epoch = reader.readVarInt();
        final int frameAck = reader.readVarInt();
        if (epoch < 0 || frameAck < 0)
        {
            reader.fail();
        }
        final int lead = SnapshotMessage.decodeLead(reader.readVarInt());
        if (lead > SnapshotMessage.MAX_LEAD)
        {
            reader.fail();
        }
        received.setEpoch(Math.max(epoch, 0));
        received.setFrameAck(Math.max(frameAck, 0) - 1);
        received.setLead(lead);
        received.copyFrom(reader);
        return received;
    }

    @Override
    public boolean equals(Object object)
    {
        return object instanceof SnapshotCodec;
    }

    @Override
    public int hashCode()
    {
        return SnapshotCodec.class.getName().hashCode();
    }
}
