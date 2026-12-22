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
package com.b3dgs.lionengine.edit.session;

/**
 * What a game tells of itself to the editor that attaches to it (ADR-0402).
 *
 * @param gameId The id of the game, {@code namespace:name} (never {@code null}, not empty).
 * @param gameVersion The version of the game, not negative.
 * @param name The name of the game, which the session and the search of the editor show: a valid player name of
 *            {@code network}, as the name of a {@link com.b3dgs.lionengine.network.ServerConfig}.
 * @since 11.0.0
 */
public record SessionConfig(String gameId, int gameVersion, String name)
{
    /**
     * Checks the values.
     *
     * @throws IllegalArgumentException If a value is {@code null}, empty or negative, or the name is not valid.
     */
    public SessionConfig
    {
        final boolean id = gameId != null && !gameId.isEmpty();
        if (!id || gameVersion < 0 || name == null || name.isEmpty())
        {
            throw new IllegalArgumentException("Invalid session configuration: " + gameId + ", " + name);
        }
        // The rules of a server name are those of network, which checks them here rather than once the session starts.
        SessionProtocol.serverConfig(name);
    }
}
