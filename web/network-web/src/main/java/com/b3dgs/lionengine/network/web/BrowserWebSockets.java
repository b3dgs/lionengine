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

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.network.websocket.WebSocket;
import com.b3dgs.lionengine.network.websocket.WebSocketConfig;
import com.b3dgs.lionengine.network.websocket.WebSocketListener;
import com.b3dgs.lionengine.network.websocket.WebSockets;

/**
 * Opens the WebSocket connections of the browser (REQ-NET-020, ADR-0561).
 *
 * <p>
 * The browser holds the connection: it receives while the game makes no update, answers the questions of the server
 * itself, and gives no reason for a failure. A page given by {@code https} may only open {@code wss} addresses, and the
 * server sees the site of the page in the header {@code Origin}.
 * </p>
 *
 * @since 11.0.0
 */
public final class BrowserWebSockets implements WebSockets
{
    /**
     * Creates the connections of the page.
     */
    public BrowserWebSockets()
    {
        super();
    }

    @Override
    public WebSocket open(WebSocketConfig config, WebSocketListener listener)
    {
        Checks.notNull(config, "Configuration");
        Checks.notNull(listener, "Listener");
        return new BrowserWebSocket(config, listener, PageSocket::new, System::nanoTime);
    }
}
