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
package com.b3dgs.lionengine.network.websocket;

/**
 * Opens the WebSocket connections of a platform (REQ-NET-020, ADR-0561): {@link SocketWebSockets} on the desktop and
 * Android, {@code BrowserWebSockets} of {@code network-web} in a page. The launcher of a game makes it; the code of the
 * game takes it as an argument and stays the same everywhere.
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface WebSockets
{
    /**
     * Starts a connection. The listener hears its opening, or its end if the server cannot be reached, in the updates.
     *
     * @param config The server and the options (never {@code null}).
     * @param listener The listener (never {@code null}).
     * @return The connection, to update once per step.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    WebSocket open(WebSocketConfig config, WebSocketListener listener);
}
