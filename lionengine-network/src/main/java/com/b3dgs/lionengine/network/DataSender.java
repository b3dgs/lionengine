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
 * Sends what is due to a peer at the end of an update, packed into as few {@code DATA} packets of the datagram size of
 * the connection as possible (REQ-NET-004, REQ-NET-016, ADR-0039 section 3, ADR-0106).
 *
 * <ol>
 * <li>The queued unreliable messages, each once, in queuing order: whole when its entry fits a packet, otherwise in
 * fragments of the fragment size, the last one shorter.</li>
 * <li>The reliable messages in flight that are due (never sent, or not acknowledged 0.1 s after their last copy), in
 * id order, in at most {@value Protocol#RELIABLE_PACKETS} packets carrying reliable messages per update, so that the
 * acknowledgements of the peer (the newest sequence number and the 32 before it) cover them.</li>
 * <li>An empty {@code DATA} packet when nothing was sent and the peer sent reliable messages in this update, or when
 * nothing was sent for the keepalive interval.</li>
 * </ol>
 *
 * <p>
 * Uses the writer of the session; allocates nothing. Runtime thread; not thread-safe.
 * </p>
 */
final class DataSender
{
    /** Buffers of the session. */
    private final PacketBuffers buffers;
    /** Connection being flushed. */
    private Connection connection;
    /** Writer of the open packet, {@code null} when none is open. */
    private NetWriter writer;
    /** Datagram size of the connection. */
    private int payload;
    /** Current time, in nanoseconds. */
    private long now;
    /** Packets carrying reliable messages in this update. */
    private int reliablePackets;
    /** {@code true} when the open packet carries a reliable message. */
    private boolean reliablePacket;

    /**
     * Creates a sender.
     *
     * @param buffers The buffers of the session.
     */
    DataSender(PacketBuffers buffers)
    {
        this.buffers = buffers;
    }

    /**
     * Sends what is due to the peer of a connection.
     *
     * @param target The connection.
     * @param time The current time, in nanoseconds.
     */
    void flush(Connection target, long time)
    {
        connection = target;
        now = time;
        payload = target.getPayload();
        writer = null;
        reliablePackets = 0;
        reliablePacket = false;
        writeUnreliable(target.getUnreliableOut());
        writeReliable(target.getReliableOut());
        if (writer != null)
        {
            send();
        }
        target.keepAlive(buffers, time);
        connection = null;
    }

    /**
     * Writes the queued unreliable messages, then forgets them.
     *
     * @param out The unreliable messages of the connection.
     */
    private void writeUnreliable(UnreliableSender out)
    {
        out.rewind();
        while (out.next())
        {
            final int length = out.getLength();
            final int fragmentSize = Entries.unreliableFragmentSize(payload);
            final int count = Entries.fragments(length, Entries.unreliableBytes(1, length), payload, fragmentSize);
            for (int i = 0; i < count; i++)
            {
                final int fragmentLength = Entries.fragmentLength(length, fragmentSize, i, count);
                open(Entries.unreliableBytes(count, fragmentLength));
                Entries.beginUnreliable(writer, out.getStream(), out.getSequence(), i, count, fragmentLength);
                writer.writeBytes(out.getQueue(), out.getOffset() + i * fragmentSize, fragmentLength);
            }
        }
        out.clear();
    }

    /**
     * Writes the reliable messages due, until the limit of packets carrying them.
     *
     * @param out The reliable messages of the connection.
     */
    private void writeReliable(ReliableSender out)
    {
        final int sendable = out.getSendable();
        boolean room = true;
        for (int i = 0; room && i < sendable; i++)
        {
            final int id = out.idAt(i);
            if (out.isDue(id, now))
            {
                room = openReliable(out.getEntryBytes(id));
                writeReliable(out, id, room);
            }
        }
    }

    /**
     * Writes a reliable message due in the open packet and records its copy.
     *
     * @param out The reliable messages of the connection.
     * @param id The message id.
     * @param room {@code true} if a packet with room for it is open.
     */
    private void writeReliable(ReliableSender out, int id, boolean room)
    {
        if (room)
        {
            out.write(writer, id);
            if (out.sent(id, connection.getSequence(), now))
            {
                connection.getStats().resend();
            }
        }
    }

    /**
     * Opens a packet with room for an entry, sending the open one if it lacks room.
     *
     * @param bytes The bytes of the entry.
     */
    private void open(int bytes)
    {
        if (writer != null && writer.getSize() + bytes > payload)
        {
            send();
        }
        if (writer == null)
        {
            writer = connection.begin(buffers, PacketType.DATA);
        }
    }

    /**
     * Opens a packet with room for a reliable entry, unless the limit of packets carrying reliable messages is reached.
     *
     * @param bytes The bytes of the entry.
     * @return {@code true} if a packet with room is open, {@code false} if the limit is reached.
     */
    private boolean openReliable(int bytes)
    {
        if (writer != null && writer.getSize() + bytes > payload)
        {
            send();
        }
        final boolean allowed = reliablePacket || reliablePackets < Protocol.RELIABLE_PACKETS;
        if (allowed && !reliablePacket)
        {
            open(bytes);
            reliablePacket = true;
            reliablePackets++;
        }
        return allowed;
    }

    /**
     * Seals and sends the open packet.
     */
    private void send()
    {
        connection.sendSequenced(buffers, now);
        writer = null;
        reliablePacket = false;
    }
}
