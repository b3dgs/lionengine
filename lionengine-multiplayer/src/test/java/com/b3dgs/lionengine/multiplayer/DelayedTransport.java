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

import java.util.ArrayDeque;
import java.util.Deque;

import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.Transport;

/**
 * Transport wrapper delivering what another transport receives after a delay that can change, in order, with no loss:
 * a datagram is due its delay after the poll that took it, and never before the one received ahead of it, so that a
 * shorter delay brings the next datagrams sooner without reordering them. For the latency changes of the tick
 * alignment tests; allocates for each datagram.
 */
final class DelayedTransport implements Transport
{
    /** Nanoseconds per second. */
    private static final double NANOS_PER_SECOND = 1_000_000_000.0;

    /**
     * A datagram waiting.
     *
     * @param bytes The bytes.
     * @param sender The sender.
     * @param due The time it is due, in nanoseconds.
     */
    private record Waiting(byte[] bytes, NetAddress sender, long due)
    {
    }

    /** The wrapped transport. */
    private final Transport transport;
    /** The time. */
    private final NetworkTime time;
    /** The datagrams waiting, oldest first. */
    private final Deque<Waiting> waiting = new ArrayDeque<>();
    /** The reader of the wrapped transport. */
    private final NetReader scratch;
    /** The delay, in nanoseconds. */
    private long delayNanos;

    /**
     * Creates the wrapper.
     *
     * @param transport The wrapped transport.
     * @param time The time.
     * @param seconds The delay, in seconds.
     */
    DelayedTransport(Transport transport, NetworkTime time, double seconds)
    {
        this.transport = transport;
        this.time = time;
        scratch = new NetReader(transport.getMaxPayload());
        setDelay(seconds);
    }

    /**
     * Changes the delay of the datagrams received from now on.
     *
     * @param seconds The delay, in seconds.
     */
    void setDelay(double seconds)
    {
        delayNanos = Math.round(seconds * NANOS_PER_SECOND);
    }

    @Override
    public void send(NetWriter datagram, NetAddress target)
    {
        transport.send(datagram, target);
    }

    @Override
    public NetAddress poll(NetReader into)
    {
        final long now = time.nanoTime();
        NetAddress sender = transport.poll(scratch);
        while (sender != null)
        {
            final byte[] bytes = new byte[scratch.getRemaining()];
            for (int i = 0; i < bytes.length; i++)
            {
                bytes[i] = scratch.readByte();
            }
            final Waiting last = waiting.peekLast();
            long due = now + delayNanos;
            if (last != null)
            {
                due = Math.max(due, last.due());
            }
            waiting.addLast(new Waiting(bytes, sender, due));
            sender = transport.poll(scratch);
        }
        NetAddress taken = null;
        final Waiting next = waiting.peekFirst();
        if (next != null && now >= next.due())
        {
            waiting.pollFirst();
            into.load(next.bytes(), 0, next.bytes().length);
            taken = next.sender();
        }
        return taken;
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
        waiting.clear();
        transport.close();
    }
}
