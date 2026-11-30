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
 * State of the connection of a {@link NetworkClient} (REQ-NET-006, ADR-0039 section 5, ADR-0103).
 *
 * <p>
 * A client goes from {@link #DISCONNECTED} to {@link #CONNECTING} when it starts joining
 * ({@link NetworkClient#connect()}), to {@link #CONNECTED} when the server accepts it, and back to
 * {@link #DISCONNECTED} when it is refused, gives up, times out, leaves or is disconnected; each change reaches its
 * {@link ConnectionListener}s with its reason.
 * </p>
 *
 * @since 11.0.0
 */
public enum ConnectionState
{
    /** No connection: before the first join, or after the end of one. */
    DISCONNECTED,
    /** Joining: connect requests are sent until the server answers or the attempt times out. */
    CONNECTING,
    /** Accepted by the server: the session exchanges packets until one side leaves or times out. */
    CONNECTED
}
