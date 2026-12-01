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
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * In-process local network of several hosts with their own IPv4 address, for the tests of the discovery: a datagram to
 * an address reaches the transport bound to it, a datagram to {@code 255.255.255.255} reaches every other transport
 * bound to its port, delivered at the next poll in sending order (ADR-0110). Runtime thread; not thread-safe.
 */
final class FakeLan
{
    /** Open transports. */
    private final List<Host> hosts = new ArrayList<>();

    /**
     * Creates an empty network.
     */
    FakeLan()
    {
        super();
    }

    /**
     * Opens a transport.
     *
     * @param ip The IPv4 literal of the host.
     * @param port The port.
     * @return The transport.
     */
    Transport open(String ip, int port)
    {
        final Host host = new Host(NetAddress.parse(ip, port));
        hosts.add(host);
        return host;
    }

    /**
     * Delivers a datagram.
     *
     * @param datagram The datagram.
     * @param from The sender.
     * @param target The destination.
     */
    void deliver(NetWriter datagram, NetAddress from, NetAddress target)
    {
        for (final Host host : hosts)
        {
            final NetAddress address = host.getLocalAddress();
            final boolean broadcast = target.isBroadcast()
                                      && address.getPort() == target.getPort()
                                      && !address.equals(from);
            if (address.equals(target) || broadcast)
            {
                host.receive(datagram, from);
            }
        }
    }

    /**
     * A transport of a host.
     */
    private final class Host implements Transport
    {
        /** Datagrams received, not polled yet. */
        private final Deque<byte[]> datagrams = new ArrayDeque<>();
        /** Senders of the datagrams received. */
        private final Deque<NetAddress> senders = new ArrayDeque<>();
        /** Local address. */
        private final NetAddress local;
        /** Closed flag. */
        private boolean closed;

        /**
         * Creates the transport.
         *
         * @param local The local address.
         */
        Host(NetAddress local)
        {
            this.local = local;
        }

        /**
         * Receives a copy of a datagram.
         *
         * @param datagram The datagram.
         * @param from The sender.
         */
        void receive(NetWriter datagram, NetAddress from)
        {
            if (!closed)
            {
                final byte[] copy = new byte[datagram.getSize()];
                System.arraycopy(datagram.getBuffer(), 0, copy, 0, copy.length);
                datagrams.add(copy);
                senders.add(from);
            }
        }

        @Override
        public void send(NetWriter datagram, NetAddress target)
        {
            deliver(datagram, local, target);
        }

        @Override
        public NetAddress poll(NetReader into)
        {
            NetAddress sender = null;
            if (!datagrams.isEmpty())
            {
                final byte[] datagram = datagrams.poll();
                into.load(datagram, 0, datagram.length);
                sender = senders.poll();
            }
            return sender;
        }

        @Override
        public NetAddress getLocalAddress()
        {
            return local;
        }

        @Override
        public int getMaxPayload()
        {
            return UdpTransport.DEFAULT_MAX_PAYLOAD;
        }

        @Override
        public int getOversizedDrops()
        {
            return 0;
        }

        @Override
        public int getSendFailures()
        {
            return 0;
        }

        @Override
        public void close()
        {
            closed = true;
            datagrams.clear();
            senders.clear();
            hosts.remove(this);
        }
    }
}
