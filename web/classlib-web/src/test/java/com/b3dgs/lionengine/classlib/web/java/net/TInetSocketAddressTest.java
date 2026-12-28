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
package com.b3dgs.lionengine.classlib.web.java.net;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.net.InetAddress;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.classlib.web.java.nio.channels.TDatagramChannel;

/**
 * Test the addresses of the web against those of the JDK, and the network that a page does not have (ADR-0554).
 */
final class TInetSocketAddressTest
{
    /**
     * Addresses of both lengths.
     *
     * @throws IOException Never.
     */
    @Test
    void testAddress() throws IOException
    {
        final byte[] four =
        {
            -64, -88, 0, 1
        };
        final byte[] sixteen = new byte[16];
        sixteen[0] = 0x20;
        sixteen[1] = 0x01;
        sixteen[15] = -1;
        for (final byte[] bytes : new byte[][]
        {
            four, sixteen
        })
        {
            final TInetAddress address = TInetAddress.getByAddress(bytes);
            assertEquals(InetAddress.getByAddress(bytes).getHostAddress(), address.getHostAddress());
            assertArrayEquals(bytes, address.getAddress());
            assertEquals(address, TInetAddress.getByAddress(bytes));
            assertEquals(address.hashCode(), TInetAddress.getByAddress(bytes).hashCode());
        }
        assertInstanceOf(TInet4Address.class, TInetAddress.getByAddress(four));
        assertThrows(TUnknownHostException.class, () -> TInetAddress.getByAddress(new byte[3]));
    }

    /**
     * An address and its port.
     *
     * @throws IOException Never.
     */
    @Test
    void testSocketAddress() throws IOException
    {
        final TInetAddress loopback = TInetAddress.getByAddress(new byte[]
        {
            127, 0, 0, 1
        });
        final TInetSocketAddress socket = new TInetSocketAddress(loopback, 80);
        assertEquals(80, socket.getPort());
        assertEquals(loopback, socket.getAddress());
        assertEquals(socket, new TInetSocketAddress(loopback, 80));
        assertEquals(socket.hashCode(), new TInetSocketAddress(loopback, 80).hashCode());
        assertNotEquals(socket, new TInetSocketAddress(loopback, 81));
        assertNotEquals(socket, new TInetSocketAddress(80));
        assertEquals("0.0.0.0", new TInetSocketAddress(80).getAddress().getHostAddress());
        assertThrows(IllegalArgumentException.class, () -> new TInetSocketAddress(65_536));
        assertThrows(IllegalArgumentException.class, () -> new TInetSocketAddress(-1));
    }

    /**
     * A page has no interface and opens no socket.
     */
    @Test
    void testNoNetwork()
    {
        assertFalse(TNetworkInterface.getNetworkInterfaces().hasMoreElements());
        assertThrows(IOException.class, TDatagramChannel::open);
    }
}
