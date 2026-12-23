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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Clock;

/**
 * A transport recording the type, the time and the first content byte of each packet sent through it, delegating
 * everything to another transport (ADR-0103).
 */
final class RecordingTransport implements Transport
{
    /** Index of the first content byte. */
    private static final int CONTENT = PacketHeader.SIZE;

    /** Packets sent: type, time and first content byte. */
    private final List<Sent> sent = new ArrayList<>();
    /** Wrapped transport. */
    private final Transport transport;
    /** Time source. */
    private final Clock time;

    /**
     * Creates a recording wrapper.
     *
     * @param transport The wrapped transport, owned.
     * @param time The time source.
     */
    RecordingTransport(Transport transport, Clock time)
    {
        this.transport = transport;
        this.time = time;
    }

    /**
     * Returns the times of the packets of a type, in nanoseconds.
     *
     * @param type The type.
     * @return The times, in sending order.
     */
    List<Long> times(PacketType type)
    {
        final List<Long> times = new ArrayList<>();
        for (final Sent packet : sent)
        {
            if (packet.type() == type)
            {
                times.add(Long.valueOf(packet.time()));
            }
        }
        return times;
    }

    /**
     * Returns the first content bytes of the packets of a type: the reason of a {@code DISCONNECT}.
     *
     * @param type The type.
     * @return The bytes, in sending order.
     */
    List<Integer> firstBytes(PacketType type)
    {
        final List<Integer> bytes = new ArrayList<>();
        for (final Sent packet : sent)
        {
            if (packet.type() == type)
            {
                bytes.add(Integer.valueOf(packet.first()));
            }
        }
        return bytes;
    }

    /**
     * Forgets the recorded packets.
     */
    void clear()
    {
        sent.clear();
    }

    @Override
    public void send(NetWriter datagram, NetAddress target)
    {
        transport.send(datagram, target);
        final byte[] bytes = datagram.getBuffer();
        final int first = datagram.getSize() > CONTENT ? bytes[CONTENT] : -1;
        sent.add(new Sent(PacketType.fromCode(bytes[PacketHeader.CHECKSUM_BYTES]), time.nanoTime(), first));
    }

    @Override
    public NetAddress poll(NetReader into)
    {
        return transport.poll(into);
    }

    @Override
    public NetAddress getLocalAddress()
    {
        return transport.getLocalAddress();
    }

    @Override
    public int getMaxPayload()
    {
        return transport.getMaxPayload();
    }

    @Override
    public int getOversizedDrops()
    {
        return transport.getOversizedDrops();
    }

    @Override
    public int getSendFailures()
    {
        return transport.getSendFailures();
    }

    @Override
    public void close()
    {
        transport.close();
    }

    /**
     * A sent packet.
     *
     * @param type Its type.
     * @param time Its sending time, in nanoseconds.
     * @param first Its first content byte, {@code -1} without content.
     */
    private record Sent(PacketType type, long time, int first)
    {
    }
}
