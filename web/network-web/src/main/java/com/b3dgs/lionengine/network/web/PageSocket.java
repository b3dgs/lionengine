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
package com.b3dgs.lionengine.network.web;

import java.util.List;

import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;
import org.teavm.jso.dom.events.MessageEvent;
import org.teavm.jso.typedarrays.ArrayBuffer;
import org.teavm.jso.typedarrays.Int8Array;
import org.teavm.jso.websocket.WebSocket;

import com.b3dgs.lionengine.network.NetworkException;

/**
 * The object {@code WebSocket} of the page.
 */
final class PageSocket implements Socket
{
    /** The object. */
    private final WebSocket socket;

    /**
     * Makes the object, which refuses at once an address that is not encrypted in a page that is.
     *
     * @param url The address.
     * @param protocols The protocols, one after the other with a comma between them.
     * @return The object, {@code null} if refused.
     */
    @JSBody(params =
    {
        "url", "protocols"
    }, script = """
        try {
            var socket = new WebSocket(url, protocols ? protocols.split(',') : []);
            socket.binaryType = 'arraybuffer';
            return socket;
        } catch (error) {
            return null;
        }
        """)
    private static native WebSocket create(String url, String protocols);

    /**
     * Tells whether a message is a text.
     *
     * @param data The message.
     * @return {@code false} for bytes.
     */
    @JSBody(params = "data", script = "return typeof data === 'string';")
    private static native boolean isText(JSObject data);

    /**
     * Reads a message.
     *
     * @param event The event.
     * @return The text or the bytes.
     */
    private static Object read(MessageEvent event)
    {
        return isText(event.getData()) ? event.getDataAsString()
                                       : new Int8Array((ArrayBuffer) event.getData()).copyToJavaArray();
    }

    /**
     * Starts a connection.
     *
     * @param url The address.
     * @param protocols The protocols.
     * @param events Told what happens.
     * @throws NetworkException If the browser refuses the address.
     */
    PageSocket(String url, List<String> protocols, SocketEvents events)
    {
        super();
        socket = create(url, String.join(",", protocols));
        if (socket == null)
        {
            throw new NetworkException("Refused by the browser");
        }
        socket.onOpen(event -> events.onOpen());
        socket.onMessage(event -> events.onMessage(read(event)));
        socket.onClose(event -> events.onClose(event.getCode(), event.getReason()));
    }

    @Override
    public void send(String text)
    {
        socket.send(text);
    }

    @Override
    public void send(byte[] data)
    {
        socket.send(Int8Array.copyFromJavaArray(data));
    }

    @Override
    public int getBuffered()
    {
        return socket.getBufferedAmount();
    }

    @Override
    public String getProtocol()
    {
        return socket.getProtocol();
    }

    @Override
    public void close(int code, String reason)
    {
        socket.close(code, reason);
    }
}
