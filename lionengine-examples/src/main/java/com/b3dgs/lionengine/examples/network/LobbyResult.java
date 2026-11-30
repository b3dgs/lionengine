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
package com.b3dgs.lionengine.examples.network;

import java.util.List;

import com.b3dgs.lionengine.network.DisconnectReason;
import com.b3dgs.lionengine.network.RejectReason;

/**
 * Outcome of a {@link LobbyExample} run.
 *
 * @param players The list Ann holds before the kick, one line per player in id order: id, name, host flag and
 *            properties.
 * @param identical {@code true} if the server, the host's client and both guests held the same list before the kick.
 * @param nameRefusal The reason Bob's request for a name taken was refused.
 * @param propertyRefusal The text of the validator that refused Bob's team request.
 * @param events The player events of Ann, as a lobby shows them, in their order.
 * @param serverName The server name Ann holds at the end.
 * @param kicked The reason Bob's connection ended.
 * @since 11.0.0
 */
public record LobbyResult(List<String> players,
                            boolean identical,
                            RejectReason nameRefusal,
                            String propertyRefusal,
                            List<String> events,
                            String serverName,
                            DisconnectReason kicked)
{
    // Plain value.
}
