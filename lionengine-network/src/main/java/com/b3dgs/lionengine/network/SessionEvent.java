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
 * An event of a session waiting to reach its listeners, so that the events caused by a listener arrive after the
 * current one (ADR-0018, ADR-0103, ADR-0108, ADR-0109).
 */
interface SessionEvent
{
    /**
     * Delivers the event to the listeners concerned.
     *
     * @param connectionListeners The connection listeners registered when the delivery starts.
     * @param playerListeners The player listeners registered when the delivery starts.
     * @param chatListeners The chat listeners registered when the delivery starts.
     */
    void deliverTo(ConnectionListener[] connectionListeners,
                   PlayerListener[] playerListeners,
                   ChatListener[] chatListeners);
}
