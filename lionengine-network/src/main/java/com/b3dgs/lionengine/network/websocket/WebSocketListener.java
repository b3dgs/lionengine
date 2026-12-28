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
 * Hears a {@link WebSocket}, during its {@link WebSocket#update()} (REQ-NET-020, ADR-0561).
 *
 * <p>
 * Runtime thread. A listener may send and close.
 * </p>
 *
 * @since 11.0.0
 */
public interface WebSocketListener
{
    /**
     * Called once when the server accepted the connection.
     */
    void onOpen();

    /**
     * Called for each text received, in the order sent.
     *
     * @param text The text.
     */
    void onText(String text);

    /**
     * Called for each binary message received, in the order sent.
     *
     * @param data The bytes, a new array the listener may keep.
     */
    void onBinary(byte[] data);

    /**
     * Called once at the end, whoever ended it, and also when the server was never reached.
     *
     * @param code The code of the server, or one of the constants of {@link WebSocket}: {@link WebSocket#NORMAL},
     *            {@link WebSocket#NO_CODE}, {@link WebSocket#LOST} and those of a server that breaks the protocol.
     * @param reason The text of the server, or what failed, for the log; empty if none.
     */
    void onClosed(int code, String reason);
}
