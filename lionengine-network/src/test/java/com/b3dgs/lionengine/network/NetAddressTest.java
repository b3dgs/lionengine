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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetSocketAddress;
import java.net.UnknownHostException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test {@link NetAddress} and its literals: IPv4 and IPv6 parsing without name lookup, refusals, the RFC 5952 text,
 * the IPv4-mapped form, equality and the port range (REQ-NET-002, ADR-0039 section 1, ADR-0101).
 */
final class NetAddressTest
{
    /** Port of the tests. */
    private static final int PORT = UdpTransport.DEFAULT_PORT;

    /**
     * A literal gives its canonical text: dotted decimal, or RFC 5952 (lower case, no leading zero, the longest run of
     * at least two zero groups compressed, the first on a tie).
     *
     * @param literal The literal.
     * @param host The canonical text.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0.0.0.0, 0.0.0.0", "127.0.0.1, 127.0.0.1", "255.255.255.255, 255.255.255.255", "192.0.2.10, 192.0.2.10",
        "::, ::", "::1, ::1", "1::, 1::", "100::, 100::", "2001:DB8::1, 2001:db8::1",
        "2001:0db8:0000:0000:0000:0000:0000:0001, 2001:db8::1", "2001:db8:0:0:1:0:0:1, 2001:db8::1:0:0:1",
        "2001:db8:0:1:1:1:1:1, 2001:db8:0:1:1:1:1:1", "1:0:0:2:0:0:0:3, 1:0:0:2::3", "1:2:3:4:5:6:7:8, 1:2:3:4:5:6:7:8",
        "0:0:0:0:0:0:0:0, ::", "fe80::abcd:12, fe80::abcd:12", "::ffff:192.0.2.1, 192.0.2.1", "::1.2.3.4, ::102:304",
        "1:2:3:4:5:6:1.2.3.4, 1:2:3:4:5:6:102:304", "a:b::c:d, a:b::c:d", "1:0:2:0:3:0:4:0, 1:0:2:0:3:0:4:0"
    })
    void testParse(String literal, String host)
    {
        final NetAddress address = NetAddress.parse(literal, PORT);

        assertEquals(host, address.getHost());
        assertEquals(PORT, address.getPort());
        assertEquals(NetAddress.parse(host, PORT), address);
    }

    /**
     * A text that is not a literal is refused, host names included, so that no lookup can happen.
     *
     * @param text The text.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "", " ", "localhost", "example.com", "1.2.3", "1.2.3.4.5", "1.2.3.", ".1.2.3", "1..2.3", "256.0.0.1",
        "01.2.3.4", "1.2.3.04", "1.2.3.-4", "+1.2.3.4", "1.2.3.4 ", " 1.2.3.4", "1.2.3.a", "1234.1.1.1", ":", ":::",
        "1:::2", "1::2::3", ":1:2:3:4:5:6:7", "1:2:3:4:5:6:7:", "1:2:3:4:5:6:7", "1:2:3:4:5:6:7:8:9",
        "1:2:3:4::5:6:7:8", "12345::", "g::", "[::1]", "::1%1", "fe80::1%eth0", "1.2.3.4::", "::1.2.3",
        "1:2:3:4:5:6:7:1.2.3.4", "::1.2.3.4:5", "1::2:", ":1::2", "١.2.3.4"
    })
    void testRefused(String text)
    {
        assertThrows(IllegalArgumentException.class, () -> NetAddress.parse(text, PORT));
    }

    /**
     * A missing literal and a port out of {@code [0, 65535]} are refused; both ends are accepted.
     */
    @Test
    void testArguments()
    {
        assertThrows(IllegalArgumentException.class, () -> NetAddress.parse(null, PORT));
        assertThrows(IllegalArgumentException.class, () -> NetAddress.parse("::1", -1));
        assertThrows(IllegalArgumentException.class, () -> NetAddress.parse("::1", 65_536));
        assertEquals(0, NetAddress.parse("::1", 0).getPort());
        assertEquals(65_535, NetAddress.parse("::1", 65_535).getPort());
        final String arabicIndicOne = String.valueOf((char) 0x0661) + ".2.3.4";
        assertThrows(IllegalArgumentException.class, () -> NetAddress.parse(arabicIndicOne, PORT));
    }

    /**
     * Equality and hash code follow the IP address and port, whatever the literal form.
     */
    @Test
    void testEquality()
    {
        final NetAddress address = NetAddress.parse("2001:db8::1", PORT);

        assertEquals(address, address);
        assertEquals(NetAddress.parse("2001:DB8:0:0:0:0:0:1", PORT), address);
        assertEquals(NetAddress.parse("2001:DB8:0:0:0:0:0:1", PORT).hashCode(), address.hashCode());
        assertNotEquals(NetAddress.parse("2001:db8::1", PORT + 1), address);
        assertNotEquals(NetAddress.parse("2001:db8::2", PORT), address);
        assertNotEquals(NetAddress.parse("127.0.0.1", PORT), NetAddress.parse("::1", PORT));
        assertNotEquals(address, address.toString());
    }

    /**
     * The text is {@code host:port}, an IPv6 host in brackets.
     */
    @Test
    void testToString()
    {
        assertEquals("192.0.2.1:19880", NetAddress.parse("192.0.2.1", PORT).toString());
        assertEquals("[2001:db8::1]:19880", NetAddress.parse("2001:db8::1", PORT).toString());
        assertEquals("[::]:0", NetAddress.parse("::", 0).toString());
    }

    /**
     * An IPv4-mapped IPv6 address gives the IPv4 address, from a literal or from a socket address of the JDK.
     *
     * @throws UnknownHostException If the test address cannot be built (never: no lookup).
     */
    @Test
    void testMapped() throws UnknownHostException
    {
        final byte[] mapped =
        {
            0, 0, 0, 0, 0, 0, 0, 0, 0, 0, (byte) 0xFF, (byte) 0xFF, 127, 0, 0, 1
        };
        final InetSocketAddress socket = new InetSocketAddress(Inet6Address.getByAddress(null, mapped, -1), PORT);

        final NetAddress address = NetAddress.of(socket);

        assertEquals(NetAddress.parse("127.0.0.1", PORT), address);
        assertInstanceOf(Inet4Address.class, address.getSocketAddress().getAddress());
        assertInstanceOf(Inet4Address.class, NetAddress.parse("::ffff:127.0.0.1", PORT).getSocketAddress().getAddress());
    }

    /**
     * A socket address of the JDK that is not mapped is kept as is; another port keeps the IP address.
     */
    @Test
    void testOfAndWithPort()
    {
        final InetSocketAddress socket = NetAddress.parse("192.0.2.1", PORT).getSocketAddress();

        final NetAddress address = NetAddress.of(socket);

        assertSame(socket, address.getSocketAddress());
        assertEquals(NetAddress.parse("192.0.2.1", 1), address.withPort(1));
    }

    /**
     * The mapped form needs ten zero bytes then two {@code 0xFF}.
     */
    @Test
    void testIsMapped()
    {
        final byte[] ip = new byte[IpLiterals.IPV6_BYTES];
        assertFalse(IpLiterals.isMapped(ip));
        ip[10] = (byte) 0xFF;
        assertFalse(IpLiterals.isMapped(ip));
        ip[11] = (byte) 0xFF;
        assertTrue(IpLiterals.isMapped(ip));
        ip[0] = 1;
        assertFalse(IpLiterals.isMapped(ip));
        assertFalse(IpLiterals.isMapped(new byte[IpLiterals.IPV4_BYTES]));
    }
}
