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

/**
 * Receives the messages of the channels of a session as bytes (REQ-NET-004, ADR-0106, ADR-0108, ADR-0109): implemented
 * by the players of a session, which read the session messages and the game messages by their types, and set on a
 * session by the tests of the package to receive the game messages as bytes instead.
 *
 * <p>
 * Called on the runtime thread during the {@code update()} of the session: reliable messages once each and in their
 * sending order, unreliable messages only when newer than the last delivered one of their stream. The session keeps
 * its own messages: a reliable message whose first byte is below {@value Protocol#SESSION_KINDS} and the stream
 * {@value Protocol#SESSION_STREAM} never reach a listener set by a test. The reader is shared by the session and valid
 * only during the call.
 * </p>
 */
interface ChannelListener
{
    /**
     * Receives a reliable message.
     *
     * @param senderId The player id of the sender, {@code 0} for the server.
     * @param message The reader of the message, from its first byte.
     */
    void onReliable(int senderId, NetReader message);

    /**
     * Receives an unreliable message.
     *
     * @param senderId The player id of the sender, {@code 0} for the server.
     * @param stream The stream id, in {@code [0, 255]}.
     * @param message The reader of the message, from its first byte.
     */
    void onUnreliable(int senderId, int stream, NetReader message);
}
