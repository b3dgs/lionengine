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
 * Transport of the tests that loses chosen datagrams it sends: after a number of datagrams let through, the next ones
 * are dropped.
 */
final class DroppingTransport implements Transport
{
    /** Wrapped transport. */
    private final Transport transport;
    /** Datagrams still let through before the drops. */
    private int pass;
    /** Datagrams still dropped. */
    private int drop;

    /**
     * Wraps a transport, dropping nothing.
     *
     * @param transport The transport.
     */
    DroppingTransport(Transport transport)
    {
        this.transport = transport;
    }

    /**
     * Drops datagrams after others.
     *
     * @param passed The datagrams let through first.
     * @param dropped The datagrams dropped after them.
     */
    void drop(int passed, int dropped)
    {
        pass = passed;
        drop = dropped;
    }

    @Override
    public void send(NetWriter datagram, NetAddress target)
    {
        if (pass > 0)
        {
            pass--;
            transport.send(datagram, target);
        }
        else if (drop > 0)
        {
            drop--;
        }
        else
        {
            transport.send(datagram, target);
        }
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
}
