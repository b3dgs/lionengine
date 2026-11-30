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

/**
 * Outcome of a {@link ChatExample} run.
 *
 * @param players The list Ann holds at the end, one line per player in id order: id, name and host flag.
 * @param identical {@code true} if the server, the host's client and both guests hold the same list.
 * @param annLines The chat and emote lines of Ann, in their order.
 * @param bobLines The chat and emote lines of Bob, in their order.
 * @param limited The number of Bob's messages dropped by the rate limit of the server.
 * @param annCursor The last cursor of Bob that Ann saw.
 * @since 11.0.0
 */
public record ChatResult(List<String> players,
                         boolean identical,
                         List<String> annLines,
                         List<String> bobLines,
                         int limited,
                         String annCursor)
{
    // Plain value.
}
