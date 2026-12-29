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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.locks.LockSupport;
import java.util.function.BooleanSupplier;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.FakeWorkerPool;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetworkException;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;
import com.b3dgs.lionengine.network.websocket.SocketWebSockets;
import com.b3dgs.lionengine.network.websocket.WebSocketServerTransport;
import com.b3dgs.lionengine.network.websocket.WebSocketTransport;

/**
 * A player in a web page (ADR-0580): the address of its host, and a match of a computer joined over WebSocket through
 * the menus of two games.
 */
final class WebLanTest
{
    /** The most frames waited for something. */
    private static final int MOST = 3000;
    /** The pause of a frame, for the sockets, in nanoseconds. */
    private static final long PAUSE = 1_000_000L;

    /** The games. */
    private final List<Harness> games = new ArrayList<>();

    /**
     * Closes the games.
     */
    @AfterEach
    void close()
    {
        games.forEach(Harness::close);
    }

    /**
     * Opens a game.
     *
     * @return The game.
     */
    private Harness open()
    {
        final Harness game = new Harness(false);
        games.add(game);
        return game;
    }

    /**
     * Runs frames of the games until a condition holds.
     *
     * @param condition The condition.
     */
    private void until(BooleanSupplier condition)
    {
        for (int i = 0; !condition.getAsBoolean(); i++)
        {
            assertTrue(i < MOST, "Not reached");
            games.forEach(game -> game.frames(1));
            LockSupport.parkNanos(PAUSE);
        }
    }

    /**
     * Makes the transports of a page.
     *
     * @param link The address the page was opened with.
     * @param secure Whether the page is encrypted.
     * @return The transports.
     */
    private static WebLan page(String link, boolean secure)
    {
        return new WebLan(new SocketWebSockets(new FakeWorkerPool(0)), link, secure, System::nanoTime);
    }

    /**
     * The address of a host is completed as the page needs it.
     *
     * @param text The address typed.
     * @param plain The URL from a page that is not encrypted.
     * @param secure The URL from an encrypted page.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "192.168.1.5, ws://192.168.1.5:19880, wss://192.168.1.5",
        "GAME.EXAMPLE.ORG, ws://game.example.org:19880, wss://game.example.org",
        "a.org:8443, ws://a.org:8443, wss://a.org:8443",
        "[::1], ws://[::1]:19880, wss://[::1]",
        "[::1]:90, ws://[::1]:90, wss://[::1]:90",
        "LOCALHOST, ws://localhost:19880, ws://localhost:19880",
        "127.0.0.1:20000, ws://127.0.0.1:20000, ws://127.0.0.1:20000",
        "WS://A.ORG, ws://a.org, ws://a.org",
        "wss://a.org/bog, wss://a.org/bog, wss://a.org/bog",
        "https://a-b.org, wss://a-b.org, wss://a-b.org",
        "http://a.org:80, ws://a.org:80, ws://a.org:80"
    })
    void testAddress(String text, String plain, String secure)
    {
        assertEquals(plain, page("", false).complete(text));
        assertEquals(secure, page("", true).complete(text));
    }

    /**
     * A page joins what it resolved; it neither hosts nor searches.
     */
    @Test
    void testPage()
    {
        final WebLan lan = page("a.org", true);
        assertFalse(lan.isLocal());
        assertEquals("a.org", lan.getLink());
        assertTrue(lan.getAddresses().isEmpty());
        assertTrue(lan.openBeside().isEmpty());
        assertThrows(NetworkException.class, lan::openBroadcast);
        assertThrows(NetworkException.class, () -> lan.open(UdpTransport.EPHEMERAL_PORT));
        assertThrows(IllegalArgumentException.class, () -> lan.resolve("//"));
        assertEquals(WebSocketTransport.SERVER, lan.resolve("a.org"));
        lan.open(UdpTransport.EPHEMERAL_PORT).close();
    }

    /**
     * A computer listens on WebSocket beside UDP, and hosts without when its port is in use.
     */
    @Test
    void testHost()
    {
        final Log log = new Log();
        final List<Transport> opened = new WebHostLan(log, System::nanoTime, UdpTransport.EPHEMERAL_PORT).openBeside();
        try (Transport web = opened.get(0))
        {
            final int port = web.getLocalAddress().getPort();
            final WebHostLan second = new WebHostLan(log, System::nanoTime, port);
            assertTrue(second.openBeside().isEmpty());
            assertTrue(second.isLocal());
            assertFalse(second.getAddresses().isEmpty());
            second.open(UdpTransport.EPHEMERAL_PORT).close();
            second.openBroadcast().close();
        }
    }

    /**
     * A page opened with the address of a host joins its match from the menu, which offers neither to host nor to
     * search; the players see each other, and the host sees the page leave.
     */
    @Test
    void testJoin()
    {
        final Harness host = open();
        final Transport web = WebSocketServerTransport.open(NetAddress.parse(Lan.LOOPBACK, 0),
                                                            UdpTransport.DEFAULT_MAX_PAYLOAD,
                                                            System::nanoTime);
        host.getGame().setLan(new Computer(new Loopback(Loopback.LAN, host.getTime()), web));
        host.tap(Key.DOWN, 2);
        host.tap(Key.ENTER, 2);
        assertEquals(MenuScene.ROOM, host.menu().getPage());

        final Harness guest = open();
        guest.getGame().setLan(page("ws://127.0.0.1:" + web.getLocalAddress().getPort(), false));
        guest.tap(Key.DOWN, 2);
        guest.tap(Key.ENTER);
        assertEquals(MenuScene.NETWORK, guest.menu().getPage());
        assertEquals("JOIN", guest.menu().getChosen());
        guest.tap(Key.ENTER);
        assertEquals(MenuScene.ROOM, guest.menu().getPage());
        final Session joined = guest.getGame().getSession();
        final Session hosting = host.getGame().getSession();
        until(() -> joined.getPlayer(2) != null && joined.getSetup() != null && hosting.getPlayer(2) != null);
        assertEquals(2, joined.getSide());
        assertNull(joined.getHosting());

        guest.tap(Key.ESCAPE);
        until(() -> hosting.getPlayer(2) == null);
    }

    /**
     * The transports of a computer, reached over WebSocket too.
     *
     * @param network The other transports.
     * @param web The transport of the pages.
     */
    private record Computer(Lan network, Transport web) implements Lan
    {
        @Override
        public Transport open(int port)
        {
            return network.open(port);
        }

        @Override
        public Transport openBroadcast()
        {
            return network.openBroadcast();
        }

        @Override
        public List<String> getAddresses()
        {
            return network.getAddresses();
        }

        @Override
        public List<Transport> openBeside()
        {
            return List.of(web);
        }
    }
}
