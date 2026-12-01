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

import com.b3dgs.lionengine.network.ServerInfo;

/**
 * Outcome of {@link DiscoveryExample}.
 *
 * @param found The servers found by the broadcast.
 * @param host The information of the host's server found by the broadcast, before the guest joined.
 * @param guestId The player id of the guest who joined it.
 * @param ping The information of the server queried at its address once the guest joined.
 * @param lockHeld {@code true} if the multicast lock was held while the server ran.
 * @param lockReleased {@code true} if the multicast lock was released once the server closed.
 * @since 11.0.0
 */
public record DiscoveryResult(int found,
                              ServerInfo host,
                              int guestId,
                              ServerInfo ping,
                              boolean lockHeld,
                              boolean lockReleased)
{
    // Plain value.
}
