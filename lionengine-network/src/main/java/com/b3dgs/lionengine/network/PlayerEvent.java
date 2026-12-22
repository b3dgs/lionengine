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
 * A player event waiting to reach the {@link PlayerListener}s of a session (REQ-NET-007, REQ-NET-008, ADR-0018,
 * ADR-0108).
 */
@FunctionalInterface
interface PlayerEvent extends SessionEvent
{
    /**
     * Creates a joined event.
     *
     * @param player The player.
     * @return The event.
     */
    static PlayerEvent joined(PlayerInfo player)
    {
        return listener -> listener.onPlayerJoined(player);
    }

    /**
     * Creates a left event.
     *
     * @param player The player.
     * @param reason The reason.
     * @param text The text, empty when none.
     * @return The event.
     */
    static PlayerEvent left(PlayerInfo player, DisconnectReason reason, String text)
    {
        return listener -> listener.onPlayerLeft(player, reason, text);
    }

    /**
     * Creates a renamed event.
     *
     * @param player The player, with its new name.
     * @param previousName The previous name.
     * @return The event.
     */
    static PlayerEvent renamed(PlayerInfo player, String previousName)
    {
        return listener -> listener.onPlayerRenamed(player, previousName);
    }

    /**
     * Creates a property event.
     *
     * @param player The player, with its new value.
     * @param key The key.
     * @param previousValue The previous value, or {@code null}.
     * @return The event.
     */
    static PlayerEvent property(PlayerInfo player, String key, String previousValue)
    {
        return listener -> listener.onPropertyChanged(player, key, previousValue);
    }

    /**
     * Creates a name refusal event.
     *
     * @param name The name requested.
     * @param reason The reason.
     * @return The event.
     */
    static PlayerEvent nameRefused(String name, RejectReason reason)
    {
        return listener -> listener.onNameRefused(name, reason);
    }

    /**
     * Creates a property refusal event.
     *
     * @param key The key.
     * @param value The value requested, or {@code null} for a removal.
     * @param text The text, empty when none.
     * @return The event.
     */
    static PlayerEvent propertyRefused(String key, String value, String text)
    {
        return listener -> listener.onPropertyRefused(key, value, text);
    }

    /**
     * Tells a listener.
     *
     * @param listener The listener.
     */
    void tell(PlayerListener listener);

    @Override
    default void deliverTo(ConnectionListener[] connectionListeners,
                           PlayerListener[] playerListeners,
                           ChatListener[] chatListeners)
    {
        for (final PlayerListener listener : playerListeners)
        {
            tell(listener);
        }
    }
}
