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
 * Checks the authentication data of a connect request, the last check of a join (REQ-NET-005, REQ-NET-014, ADR-0039
 * sections 4 and 12, ADR-0103).
 *
 * <p>
 * Called by {@link NetworkServer#update()} on the runtime thread, only for a request that passed every other check
 * (protocol, game, content, joinable, capacity, name). Without an authenticator every such request is accepted. The
 * data is opaque to the engine: a password, or a token of an external service, written by the client with
 * {@link ClientConfig#withAuthData(byte[])}. Protocol version 1 does not encrypt it.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface Authenticator
{
    /**
     * Accepts or refuses a join.
     *
     * @param sender The address of the client.
     * @param playerName The name of the player, trimmed, valid and not taken.
     * @param data The authentication data, from its first byte to its size (at most 512 bytes, empty by default),
     *            valid during the call only.
     * @return {@code null} to accept the player; otherwise the refusal text sent to the client (empty for none, at
     *         most 128 characters), the request being refused with {@link RejectReason#AUTH_FAILED}.
     */
    String authenticate(NetAddress sender, String playerName, NetReader data);
}
