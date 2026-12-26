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

import com.b3dgs.lionengine.network.DisconnectReason;
import com.b3dgs.lionengine.network.RejectReason;

/**
 * Outcome of a {@link JoinExample} run.
 *
 * @param hostId The player id of the host's own client.
 * @param guestId The player id of the guest.
 * @param refusal The reason the second guest was refused.
 * @param roundTrip The round trip the guest measured, in seconds.
 * @param loss The packet loss the guest measured, in {@code [0, 1]}.
 * @param silence The time without a packet from the server the guest measured last, in seconds.
 * @param playersAfterLeave The players connected once the guest left.
 * @param hostEnd The reason the host's own client was disconnected when the server stopped.
 * @since 11.0.0
 */
public record JoinResult(int hostId,
                         int guestId,
                         RejectReason refusal,
                         double roundTrip,
                         double loss,
                         double silence,
                         int playersAfterLeave,
                         DisconnectReason hostEnd)
{
    // Plain value.
}
