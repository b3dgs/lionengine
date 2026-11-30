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
package com.b3dgs.lionengine.network;

/**
 * Layout of the entries of a {@code DATA} packet, one after another until its end, each starting with a tag byte
 * (REQ-NET-004, ADR-0039 section 3, ADR-0106).
 *
 * <ul>
 * <li>{@value #RELIABLE}, reliable message: id ({@code uint16}), length (varint), bytes.</li>
 * <li>{@value #UNRELIABLE}, unreliable message: stream ({@code uint8}), stream sequence ({@code uint16}), length
 * (varint), bytes.</li>
 * <li>{@value #RELIABLE_FRAGMENT}, fragment of a reliable message: id, index ({@code uint8}), count ({@code uint8},
 * {@code 2} to {@value Protocol#MAX_FRAGMENTS}), length, bytes; each fragment is a reliable message with its own
 * id, the ids of a message following each other.</li>
 * <li>{@value #UNRELIABLE_FRAGMENT}, fragment of an unreliable message: stream, stream sequence (the same for every
 * fragment of the message), index, count, length, bytes.</li>
 * </ul>
 *
 * <p>
 * Every fragment but the last holds exactly the fragment size of the connection (the room of a packet of its datagram
 * size less the entry header, the length on 2 bytes); the last holds {@code 1} to that size.
 * </p>
 */
final class Entries
{
    /** Tag of a reliable message. */
    static final int RELIABLE = 0;
    /** Tag of an unreliable message. */
    static final int UNRELIABLE = 1;
    /** Tag of a fragment of a reliable message. */
    static final int RELIABLE_FRAGMENT = 2;
    /** Tag of a fragment of an unreliable message. */
    static final int UNRELIABLE_FRAGMENT = 3;
    /** Bytes of the smallest entry: a reliable message without content. */
    static final int MIN_ENTRY_BYTES = 4;

    /** Bytes of the tag. */
    private static final int TAG_BYTES = 1;
    /** Bytes of a reliable message id. */
    private static final int ID_BYTES = 2;
    /** Bytes of a stream id and of its sequence. */
    private static final int STREAM_BYTES = 3;
    /** Bytes of the index and count of a fragment. */
    private static final int FRAGMENT_BYTES = 2;
    /** Bytes of the length of a fragment: a varint of 2 bytes, a fragment holding 128 to 16,383 bytes. */
    private static final int FRAGMENT_LENGTH_BYTES = 2;

    /**
     * Returns the bytes a packet holds after its header.
     *
     * @param payload The datagram size of the connection.
     * @return The room for entries, in bytes.
     */
    static int room(int payload)
    {
        return payload - PacketHeader.SIZE;
    }

    /**
     * Returns the fragment size of a reliable message.
     *
     * @param payload The datagram size of the connection.
     * @return The bytes of every fragment but the last.
     */
    static int reliableFragmentSize(int payload)
    {
        return room(payload) - TAG_BYTES - ID_BYTES - FRAGMENT_BYTES - FRAGMENT_LENGTH_BYTES;
    }

    /**
     * Returns the fragment size of an unreliable message.
     *
     * @param payload The datagram size of the connection.
     * @return The bytes of every fragment but the last.
     */
    static int unreliableFragmentSize(int payload)
    {
        return room(payload) - TAG_BYTES - STREAM_BYTES - FRAGMENT_BYTES - FRAGMENT_LENGTH_BYTES;
    }

    /**
     * Returns the largest unreliable message sent whole, in one packet.
     *
     * @param payload The datagram size of the connection.
     * @return The bytes of the message: the room of a packet less the entry header with a 2-byte length (the datagram
     *         size less 27 bytes).
     */
    static int maxWholeUnreliable(int payload)
    {
        return room(payload) - TAG_BYTES - STREAM_BYTES - FRAGMENT_LENGTH_BYTES;
    }

    /**
     * Returns the bytes of a reliable entry.
     *
     * @param count The fragments of its message, {@code 1} for a whole message.
     * @param length The bytes of its content.
     * @return The bytes of the entry.
     */
    static int reliableBytes(int count, int length)
    {
        return TAG_BYTES + ID_BYTES + fragmentBytes(count) + NetWriter.varIntBytes(length) + length;
    }

    /**
     * Returns the bytes of an unreliable entry.
     *
     * @param count The fragments of its message, {@code 1} for a whole message.
     * @param length The bytes of its content.
     * @return The bytes of the entry.
     */
    static int unreliableBytes(int count, int length)
    {
        return TAG_BYTES + STREAM_BYTES + fragmentBytes(count) + NetWriter.varIntBytes(length) + length;
    }

    /**
     * Returns the fragments of a message: {@code 1} when its whole entry fits a packet.
     *
     * @param length The bytes of the message.
     * @param wholeBytes The bytes of its whole entry.
     * @param payload The datagram size of the connection.
     * @param fragmentSize The fragment size of its channel.
     * @return The fragments.
     */
    static int fragments(int length, int wholeBytes, int payload, int fragmentSize)
    {
        final int count;
        if (wholeBytes <= room(payload))
        {
            count = 1;
        }
        else
        {
            count = (length + fragmentSize - 1) / fragmentSize;
        }
        return count;
    }

    /**
     * Returns the bytes of a fragment.
     *
     * @param length The bytes of the message.
     * @param fragmentSize The fragment size of its channel.
     * @param index The index of the fragment.
     * @param count The fragments of the message, {@code 1} for a whole message.
     * @return The bytes of the fragment: the fragment size, the rest of the message for the last one (the whole
     *         message when not fragmented).
     */
    static int fragmentLength(int length, int fragmentSize, int index, int count)
    {
        final int bytes;
        if (index < count - 1)
        {
            bytes = fragmentSize;
        }
        else
        {
            bytes = length - index * fragmentSize;
        }
        return bytes;
    }

    /**
     * Checks the length of a fragment.
     *
     * @param index Its index.
     * @param count The fragments of its message.
     * @param length Its length.
     * @param fragmentSize The fragment size of its channel.
     * @return {@code true} if it is the fragment size, or {@code 1} to that size for the last fragment.
     */
    static boolean isFragmentLength(int index, int count, int length, int fragmentSize)
    {
        final boolean valid;
        if (index < count - 1)
        {
            valid = length == fragmentSize;
        }
        else
        {
            valid = length >= 1 && length <= fragmentSize;
        }
        return valid;
    }

    /**
     * Writes the header of a reliable entry; its content follows.
     *
     * @param writer The writer of the packet.
     * @param id The message id.
     * @param index The index of the fragment, {@code 0} for a whole message.
     * @param count The fragments of the message, {@code 1} for a whole message.
     * @param length The bytes of the content.
     */
    static void beginReliable(NetWriter writer, int id, int index, int count, int length)
    {
        if (count > 1)
        {
            writer.writeByte((byte) RELIABLE_FRAGMENT);
            writer.writeShort(id);
            writeFragment(writer, index, count);
        }
        else
        {
            writer.writeByte((byte) RELIABLE);
            writer.writeShort(id);
        }
        writer.writeVarInt(length);
    }

    /**
     * Writes the header of an unreliable entry; its content follows.
     *
     * @param writer The writer of the packet.
     * @param stream The stream id.
     * @param sequence The stream sequence of the message.
     * @param index The index of the fragment, {@code 0} for a whole message.
     * @param count The fragments of the message, {@code 1} for a whole message.
     * @param length The bytes of the content.
     */
    static void beginUnreliable(NetWriter writer, int stream, int sequence, int index, int count, int length)
    {
        if (count > 1)
        {
            writer.writeByte((byte) UNRELIABLE_FRAGMENT);
            writer.writeByte((byte) stream);
            writer.writeShort(sequence);
            writeFragment(writer, index, count);
        }
        else
        {
            writer.writeByte((byte) UNRELIABLE);
            writer.writeByte((byte) stream);
            writer.writeShort(sequence);
        }
        writer.writeVarInt(length);
    }

    /**
     * Returns the bytes of the index and count of an entry.
     *
     * @param count The fragments of its message.
     * @return {@code 0} for a whole message.
     */
    private static int fragmentBytes(int count)
    {
        final int bytes;
        if (count > 1)
        {
            bytes = FRAGMENT_BYTES;
        }
        else
        {
            bytes = 0;
        }
        return bytes;
    }

    /**
     * Writes the index and count of a fragment.
     *
     * @param writer The writer of the packet.
     * @param index The index.
     * @param count The count.
     */
    private static void writeFragment(NetWriter writer, int index, int count)
    {
        writer.writeByte((byte) index);
        writer.writeByte((byte) count);
    }

    /**
     * Private constructor.
     */
    private Entries()
    {
        throw new UnsupportedOperationException();
    }
}
