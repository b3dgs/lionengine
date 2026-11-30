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
 * Receives the changes of state of a {@link NetworkClient} with their reason (REQ-NET-006, ADR-0039 section 5,
 * ADR-0103).
 *
 * <p>
 * Called on the runtime thread: during {@link NetworkClient#update()} for a change coming from the network (accepted,
 * refused, timed out, disconnected by the server), and during {@link NetworkClient#connect()} and
 * {@link NetworkClient#close()} for a change the game asked for. Changes arrive in their order, also when a listener
 * calls {@code connect()} or {@code close()}: the change it causes is delivered after the current one reached every
 * listener. A listener registered during a call receives the changes after it (ADR-0018).
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface ConnectionListener
{
    /**
     * Called when the state of the client changed.
     *
     * @param state The new state.
     * @param rejectReason The reason of the refusal when the server refused the client ({@code state} is
     *            {@link ConnectionState#DISCONNECTED}), {@code null} otherwise.
     * @param disconnectReason The reason of the end when the connection or the join attempt ended otherwise
     *            ({@code state} is {@link ConnectionState#DISCONNECTED}), {@code null} otherwise.
     * @param text The text of the refusal or of the end given by the server (at most 128 characters), empty when none.
     */
    void onConnectionChanged(ConnectionState state,
                             RejectReason rejectReason,
                             DisconnectReason disconnectReason,
                             String text);
}
