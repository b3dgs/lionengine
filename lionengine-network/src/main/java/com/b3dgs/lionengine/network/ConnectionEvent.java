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
 * A change of state of a client waiting to reach its listeners, so that the changes caused by a listener arrive after
 * the current one (ADR-0018, ADR-0103).
 *
 * @param state The new state.
 * @param rejectReason The reason of a refusal, or {@code null}.
 * @param disconnectReason The reason of another end, or {@code null}.
 * @param text The text of the refusal or of the end, empty when none.
 */
record ConnectionEvent(ConnectionState state,
                       RejectReason rejectReason,
                       DisconnectReason disconnectReason,
                       String text) implements SessionEvent
{
    @Override
    public void deliverTo(ConnectionListener[] connectionListeners,
                          PlayerListener[] playerListeners,
                          ChatListener[] chatListeners)
    {
        for (final ConnectionListener listener : connectionListeners)
        {
            listener.onConnectionChanged(state, rejectReason, disconnectReason, text);
        }
    }
}
