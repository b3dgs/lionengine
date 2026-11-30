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

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Transport of a {@link LoopbackNetwork}: the datagrams sent to its address wait in its queue until its next poll
 * (REQ-NET-002, REQ-NET-017, ADR-0101).
 *
 * <p>
 * Runtime thread; not thread-safe.
 * </p>
 */
final class LoopbackTransport implements Transport
{
    /** Received datagrams, in arrival order. */
    private final Deque<Datagram> received = new ArrayDeque<>();
    /** Network of the transport. */
    private final LoopbackNetwork network;
    /** Local address. */
    private final NetAddress address;
    /** Maximum payload, in bytes. */
    private final int maxPayload;
    /** Received datagrams dropped for their size. */
    private int oversizedDrops;
    /** Closed flag. */
    private boolean closed;

    /**
     * Creates a transport, bound by its network.
     *
     * @param network The network.
     * @param address The local address.
     * @param maxPayload The maximum payload, in bytes.
     */
    LoopbackTransport(LoopbackNetwork network, NetAddress address, int maxPayload)
    {
        this.network = network;
        this.address = address;
        this.maxPayload = maxPayload;
    }

    /**
     * Queues a datagram sent to this transport.
     *
     * @param datagram The datagram, owned by the transport until polled.
     */
    void receive(Datagram datagram)
    {
        received.addLast(datagram);
    }

    @Override
    public void send(NetWriter datagram, NetAddress target)
    {
        TransportChecks.checkSend(datagram, target, maxPayload, closed);
        network.deliver(datagram, address, target);
    }

    @Override
    public NetAddress poll(NetReader into)
    {
        TransportChecks.checkPoll(into, maxPayload, closed);
        Datagram next = received.pollFirst();
        while (next != null && next.getSize() > maxPayload)
        {
            oversizedDrops++;
            network.recycle(next);
            next = received.pollFirst();
        }
        NetAddress sender = null;
        if (next != null)
        {
            sender = next.load(into);
            network.recycle(next);
        }
        return sender;
    }

    @Override
    public NetAddress getLocalAddress()
    {
        return address;
    }

    @Override
    public int getMaxPayload()
    {
        return maxPayload;
    }

    @Override
    public int getOversizedDrops()
    {
        return oversizedDrops;
    }

    /**
     * Returns {@code 0}: a loopback network never refuses a datagram.
     *
     * @return {@code 0}.
     */
    @Override
    public int getSendFailures()
    {
        return 0;
    }

    @Override
    public void close()
    {
        if (!closed)
        {
            closed = true;
            network.unbind(address);
            Datagram next = received.pollFirst();
            while (next != null)
            {
                network.recycle(next);
                next = received.pollFirst();
            }
        }
    }
}
