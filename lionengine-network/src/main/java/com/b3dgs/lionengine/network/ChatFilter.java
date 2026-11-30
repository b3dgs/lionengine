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
 * Changes or drops the chat messages of the players before the server relays them (REQ-NET-010, ADR-0039 section 7,
 * ADR-0109).
 *
 * <p>
 * Called by {@link NetworkServer#update()} on the runtime thread, for each message of a player that passed the rate
 * limit and whose target is everyone or a connected player; without a filter every such message is relayed unchanged.
 * The messages the server sends itself ({@link NetworkServer#sendChat(int, String)}) are not filtered. A dropped
 * message is not reported to its sender.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface ChatFilter
{
    /**
     * Filters a message.
     *
     * @param message The message, with the sender, its current name, the target, the text and the current server tick.
     * @return The text to relay (the same or another one, of 1 to {@value ChatMessage#MAX_LENGTH} UTF-16 code units
     *         without control character or unpaired surrogate), or {@code null} to drop the message.
     */
    String filter(ChatMessage message);
}
