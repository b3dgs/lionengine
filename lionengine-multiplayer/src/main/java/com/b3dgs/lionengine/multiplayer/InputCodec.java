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
 * The codec of the message type {@value ReplicationSchema#INPUT_TYPE_ID}: the snapshot acknowledgement and the input
 * frames of a client with their views, read into one reused message so that receiving allocates nothing (ADR-0118).
 *
 * <p>
 * A message that breaks its layout fails the reader, so that {@code network} ends the connection of its sender with
 * {@code PROTOCOL_ERROR}: a value above an {@code int}, a frame count out of {@code [1, }{@value
 * InputMessage#MAX_FRAMES}{@code ]} or above the newest tick plus one, bytes left over or missing, a padding bit set
 * or an analog value of {@code -32768}. Two codecs of the same layout are equal, so that the type of a rebuilt schema
 * equals the type the session registered.
 * </p>
 */
final class InputCodec implements MessageCodec<InputMessage>
{
    /** The bits of a byte read as unsigned. */
    private static final int BYTE_MASK = 0xFF;

    /** The layout of the frames. */
    private final InputLayout layout;
    /** The message read last, reused. */
    private final InputMessage received;

    /**
     * Creates a codec.
     *
     * @param layout The layout of the frames.
     */
    InputCodec(InputLayout layout)
    {
        this.layout = layout;
        received = new InputMessage(layout);
    }

    @Override
    public void write(NetWriter writer, InputMessage message)
    {
        writer.writeVarInt(message.getAck() + 1);
        writer.writeVarInt(message.getNewest() + 1);
        final int count = message.getCount();
        if (count > 0)
        {
            writer.writeByte((byte) count);
            writer.writeBytes(message.getFrames(), 0, count * message.getFrameSize());
            final int[] views = message.getViews();
            for (int i = 0; i < count; i++)
            {
                writer.writeByte((byte) (views[i] >> Byte.SIZE));
                writer.writeByte((byte) views[i]);
            }
        }
    }

    @Override
    public InputMessage read(NetReader reader)
    {
        final int ack = reader.readVarInt();
        final int newest = reader.readVarInt();
        int count = 0;
        if (newest > 0)
        {
            count = reader.readByte() & BYTE_MASK;
        }
        final int size = layout.getSize();
        final int expected = count * (size + ViewDelay.BYTES);
        if (ack < 0 || newest < 0 || !isCount(count, newest) || reader.getRemaining() != expected)
        {
            reader.fail();
            return received.set(InputMessage.NONE, InputMessage.NONE, 0);
        }
        final byte[] frames = received.getFrames();
        reader.readBytes(frames, 0, count * size);
        boolean valid = true;
        for (int i = 0; i < count; i++)
        {
            valid = valid && layout.isValid(frames, i * size);
        }
        final int[] views = received.getViews();
        for (int i = 0; i < count; i++)
        {
            final int high = reader.readByte() & BYTE_MASK;
            views[i] = high << Byte.SIZE | reader.readByte() & BYTE_MASK;
        }
        if (!valid)
        {
            reader.fail();
            count = 0;
        }
        return received.set(ack - 1, newest - 1, count);
    }

    /**
     * Tells whether a frame count is valid.
     *
     * @param count The count read.
     * @param newest The newest tick plus one read.
     * @return {@code true} for no frame without newest tick, or a count in {@code [1, 32]} not above the newest tick
     *         plus one.
     */
    private static boolean isCount(int count, int newest)
    {
        final boolean none = newest == 0 && count == 0;
        final boolean some = count >= 1 && count <= InputMessage.MAX_FRAMES && count <= newest;
        return none || some;
    }

    @Override
    public boolean equals(Object object)
    {
        return object instanceof final InputCodec other && layout.equals(other.layout);
    }

    @Override
    public int hashCode()
    {
        return layout.hashCode();
    }
}
