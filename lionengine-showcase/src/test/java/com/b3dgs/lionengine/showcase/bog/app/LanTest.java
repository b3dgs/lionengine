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
package com.b3dgs.lionengine.showcase.bog.app;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;

/**
 * The UDP sockets of the machine (ADR-0288): the transports of a player joining and of the search, opened on ephemeral
 * ports, and the addresses a host shows.
 */
final class LanTest
{
    /**
     * A player joining opens a transport on an ephemeral port, the search a transport allowed to broadcast.
     */
    @Test
    void testOpen()
    {
        final Lan lan = Lan.udp(new Log());
        try (Transport joining = lan.open(UdpTransport.EPHEMERAL_PORT);
             Transport search = lan.openBroadcast())
        {
            assertNotEquals(0, joining.getLocalAddress().getPort());
            assertNotEquals(0, search.getLocalAddress().getPort());
        }
    }

    /**
     * The addresses shown are IPv4 addresses: those of the interfaces that are up without the loopback, or the
     * loopback alone.
     *
     * @throws UnknownHostException If an address shown is not a literal address (a failure).
     */
    @Test
    void testAddresses() throws UnknownHostException
    {
        final List<String> addresses = Lan.udp(new Log()).getAddresses();

        assertFalse(addresses.isEmpty());
        for (int i = 0; i < addresses.size(); i++)
        {
            final String address = addresses.get(i);
            final InetAddress parsed = InetAddress.getByName(address);
            assertInstanceOf(Inet4Address.class, parsed, address);
            final boolean loopback = parsed.isLoopbackAddress();
            assertTrue(!loopback || addresses.size() == 1, addresses::toString);
        }
    }
}
