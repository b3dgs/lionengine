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

import java.util.List;
import java.util.Locale;

import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetworkException;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;
import com.b3dgs.lionengine.network.websocket.WebSocketConfig;
import com.b3dgs.lionengine.network.websocket.WebSocketTransport;
import com.b3dgs.lionengine.network.websocket.WebSockets;

/**
 * The transports of a web page, which joins a host over WebSocket, and neither hosts nor searches (ADR-0580).
 *
 * <p>
 * A host is named by its URL, {@code ws://} or {@code wss://} ({@code http://} and {@code https://} mean the same), or
 * by its name or its IP address, with a port or not. Without scheme, a page read over {@code https://} joins over
 * {@code wss://}, the only one its browser allows, and another page over {@code ws://} on the port
 * {@link UdpTransport#DEFAULT_PORT}, as both do on the computer itself. Letters are read as small ones.
 * </p>
 */
final class WebLan implements Lan
{
    /** The characters of a URL typed. */
    static final String CHARACTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789.:[]-/";

    /** What a page cannot do. */
    private static final String CLIENT_ONLY = "A page only joins";
    /** The start of the schemes of a page. */
    private static final String PAGE = "http";
    /** The scheme without encryption; with it, an {@code s} follows. */
    private static final String PLAIN = "ws";
    /** The end of a scheme. */
    private static final String SCHEME = "://";

    /** The connections of the page. */
    private final WebSockets sockets;
    /** The address of the page, empty for none. */
    private final String link;
    /** {@code true} for a page read over {@code https://}. */
    private final boolean secure;
    /** The time. */
    private final Clock time;
    /** The host joined, {@code null} until resolved. */
    private WebSocketConfig host;

    /**
     * Creates the transports of a page.
     *
     * @param sockets The connections of the page.
     * @param link The address of the host the page was opened with, empty for none.
     * @param secure {@code true} for a page read over {@code https://}.
     * @param time The time.
     */
    WebLan(WebSockets sockets, String link, boolean secure, Clock time)
    {
        this.sockets = sockets;
        this.link = link;
        this.secure = secure;
        this.time = time;
    }

    /**
     * Completes the address of a host.
     *
     * @param text The address.
     * @return The URL.
     */
    String complete(String text)
    {
        final String address = text.trim().toLowerCase(Locale.ROOT);
        final String url;
        if (address.contains(SCHEME))
        {
            // The schemes of the pages differ from those of WebSocket by their first letters only.
            url = address.startsWith(PAGE) ? PLAIN + address.substring(PAGE.length()) : address;
        }
        else
        {
            final boolean port = address.lastIndexOf(':') > address.lastIndexOf(']');
            final String name = port ? address.substring(0, address.lastIndexOf(':')) : address;
            if (secure && !LOOPBACK.equals(name) && !"localhost".equals(name))
            {
                url = PLAIN + "s" + SCHEME + address;
            }
            else
            {
                url = PLAIN + SCHEME + address + (port ? "" : ":" + UdpTransport.DEFAULT_PORT);
            }
        }
        return url;
    }

    @Override
    public NetAddress resolve(String text)
    {
        host = new WebSocketConfig(complete(text));
        return WebSocketTransport.SERVER;
    }

    @Override
    public Transport open(int port)
    {
        if (host == null)
        {
            throw new NetworkException(CLIENT_ONLY);
        }
        return new WebSocketTransport(sockets, host, UdpTransport.DEFAULT_MAX_PAYLOAD, time);
    }

    @Override
    public Transport openBroadcast()
    {
        throw new NetworkException(CLIENT_ONLY);
    }

    @Override
    public List<String> getAddresses()
    {
        return List.of();
    }

    @Override
    public boolean isLocal()
    {
        return false;
    }

    @Override
    public String getLink()
    {
        return link;
    }

    @Override
    public String getCharacters()
    {
        return CHARACTERS;
    }
}
