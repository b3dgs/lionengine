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
package com.b3dgs.lionengine.edit.session;

import com.b3dgs.lionengine.network.MessageCodec;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;

/**
 * The codecs of the messages of the session.
 */
final class SessionCodecs
{
    /** Codec of a part. */
    static final MessageCodec<Part> PART = new PartCodec();
    /** Codec of a number. */
    static final MessageCodec<Integer> NUMBER = new NumberCodec();
    /** Codec of a group applied. */
    static final MessageCodec<SessionMessages.Applied> APPLIED = new AppliedCodec();
    /** Codec of a group refused. */
    static final MessageCodec<SessionMessages.Refused> REFUSED = new RefusedCodec();
    /** Codec of a control. */
    static final MessageCodec<SessionMessages.Control> CONTROL = new ControlCodec();
    /** Codec of a state. */
    static final MessageCodec<SessionMessages.State> STATE = new StateCodec();

    /**
     * Private constructor.
     */
    private SessionCodecs()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Writes the bytes of a part and their count.
     *
     * @param writer The writer.
     * @param bytes The bytes.
     */
    static void writeBytes(NetWriter writer, byte[] bytes)
    {
        writer.writeVarInt(bytes.length);
        for (final byte value : bytes)
        {
            writer.writeByte(value);
        }
    }

    /**
     * Reads the bytes of a part after their count; a count out of range fails the reader.
     *
     * @param reader The reader.
     * @return The bytes, empty if the reader failed.
     */
    static byte[] readBytes(NetReader reader)
    {
        final int length = reader.readVarInt();
        if (length < 0 || length > SessionProtocol.PART_SIZE || length > reader.getRemaining())
        {
            reader.fail();
        }
        final byte[] bytes = new byte[reader.hasFailed() ? 0 : length];
        for (int i = 0; i < bytes.length; i++)
        {
            bytes[i] = reader.readByte();
        }
        return bytes;
    }

    /**
     * Codec of a part: the transfer, kind, number, index and count as varints, then the bytes and their count.
     */
    private static final class PartCodec implements MessageCodec<Part>
    {
        /**
         * Creates the codec.
         */
        PartCodec()
        {
            super();
        }

        @Override
        public void write(NetWriter writer, Part message)
        {
            writer.writeVarInt(message.transfer());
            writer.writeVarInt(message.kind());
            writer.writeVarInt(message.number());
            writer.writeVarInt(message.index());
            writer.writeVarInt(message.count());
            writeBytes(writer, message.bytes());
        }

        @Override
        public Part read(NetReader reader)
        {
            final int transfer = reader.readVarInt();
            final int kind = reader.readVarInt();
            final int number = reader.readVarInt();
            final int index = reader.readVarInt();
            final int count = reader.readVarInt();
            return new Part(transfer, kind, number, index, count, readBytes(reader));
        }
    }

    /**
     * Codec of a number, a varint.
     */
    private static final class NumberCodec implements MessageCodec<Integer>
    {
        /**
         * Creates the codec.
         */
        NumberCodec()
        {
            super();
        }

        @Override
        public void write(NetWriter writer, Integer message)
        {
            writer.writeVarInt(message.intValue());
        }

        @Override
        public Integer read(NetReader reader)
        {
            return Integer.valueOf(reader.readVarInt());
        }
    }

    /**
     * Codec of a group applied.
     */
    private static final class AppliedCodec implements MessageCodec<SessionMessages.Applied>
    {
        /**
         * Creates the codec.
         */
        AppliedCodec()
        {
            super();
        }

        @Override
        public void write(NetWriter writer, SessionMessages.Applied message)
        {
            writer.writeVarInt(message.number());
            writer.writeString(message.key(), SessionMessages.MAX_KEY);
            writer.writeVarInt(message.revision());
            writer.writeString(message.hash(), SessionMessages.MAX_HASH);
        }

        @Override
        public SessionMessages.Applied read(NetReader reader)
        {
            final int number = reader.readVarInt();
            final String key = reader.readString(SessionMessages.MAX_KEY);
            final int revision = reader.readVarInt();
            return new SessionMessages.Applied(number, key, revision, reader.readString(SessionMessages.MAX_HASH));
        }
    }

    /**
     * Codec of a group refused.
     */
    private static final class RefusedCodec implements MessageCodec<SessionMessages.Refused>
    {
        /**
         * Creates the codec.
         */
        RefusedCodec()
        {
            super();
        }

        @Override
        public void write(NetWriter writer, SessionMessages.Refused message)
        {
            writer.writeVarInt(message.number());
            writer.writeString(message.key(), SessionMessages.MAX_KEY);
            writer.writeString(message.message(), SessionMessages.MAX_MESSAGE);
        }

        @Override
        public SessionMessages.Refused read(NetReader reader)
        {
            final int number = reader.readVarInt();
            final String key = reader.readString(SessionMessages.MAX_KEY);
            return new SessionMessages.Refused(number, key, reader.readString(SessionMessages.MAX_MESSAGE));
        }
    }

    /**
     * Codec of a control.
     */
    private static final class ControlCodec implements MessageCodec<SessionMessages.Control>
    {
        /**
         * Creates the codec.
         */
        ControlCodec()
        {
            super();
        }

        @Override
        public void write(NetWriter writer, SessionMessages.Control message)
        {
            writer.writeVarInt(message.command());
            writer.writeVarInt(message.slowdown());
        }

        @Override
        public SessionMessages.Control read(NetReader reader)
        {
            final int command = reader.readVarInt();
            return new SessionMessages.Control(command, reader.readVarInt());
        }
    }

    /**
     * Codec of a state.
     */
    private static final class StateCodec implements MessageCodec<SessionMessages.State>
    {
        /**
         * Creates the codec.
         */
        StateCodec()
        {
            super();
        }

        @Override
        public void write(NetWriter writer, SessionMessages.State message)
        {
            writer.writeBoolean(message.paused());
            writer.writeVarInt(message.slowdown());
        }

        @Override
        public SessionMessages.State read(NetReader reader)
        {
            final boolean paused = reader.readBoolean();
            return new SessionMessages.State(paused, reader.readVarInt());
        }
    }
}
