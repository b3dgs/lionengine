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
 * State of a {@link WebSocket}, which changes in its updates only, or when the game closes it (REQ-NET-020, ADR-0561).
 *
 * @since 11.0.0
 */
public enum WebSocketState
{
    /** The server is not reached yet. */
    CONNECTING,
    /** Messages go both ways. */
    OPEN,
    /** The game left and waits for the answer of the server: messages may still arrive, none is sent. */
    CLOSING,
    /** Ended, or never opened. */
    CLOSED
}
