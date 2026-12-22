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
 * Receives the changes of the player list of a session, and on a client the refusals of its requests (REQ-NET-007,
 * REQ-NET-008, REQ-NET-009, ADR-0039 section 6, ADR-0108).
 *
 * <p>
 * Registered with {@link NetworkServer#addPlayerListener(PlayerListener)} or
 * {@link NetworkClient#addPlayerListener(PlayerListener)}; called on the runtime thread, during the {@code update()}
 * of the session for the changes from the network, or during the server administration call that made the change.
 * Each change is reported once applied and before the next one is applied, so that the list and the player read in a
 * method hold the values of that change, unless a listener made another change meanwhile (a change caused by a
 * listener is applied at once and reported after the current one reached every listener, ADR-0018). Every peer
 * receives the same changes in the same order; a client that joins first receives a joined event for each player
 * already there (itself last), in id order, and a client whose connection ends receives a left event for each player,
 * with the reason of the end, before its {@link ConnectionListener}s are told. Each method does nothing by default, so
 * that a game overrides only those it needs. Player events and their strings may allocate.
 * </p>
 *
 * @since 11.0.0
 */
public interface PlayerListener
{
    /**
     * A player joined; the player is in the list.
     *
     * @param player The player.
     */
    default void onPlayerJoined(PlayerInfo player)
    {
        // Nothing by default
    }

    /**
     * A player left; the player is no longer in the list and keeps its last values.
     *
     * @param player The player.
     * @param reason The reason: {@link DisconnectReason#KICKED} with the text of the server, or the end of its
     *            connection.
     * @param text The text, empty when none.
     */
    default void onPlayerLeft(PlayerInfo player, DisconnectReason reason, String text)
    {
        // Nothing by default
    }

    /**
     * A player was renamed, at its request.
     *
     * @param player The player, with its new name.
     * @param previousName The previous name.
     */
    default void onPlayerRenamed(PlayerInfo player, String previousName)
    {
        // Nothing by default
    }

    /**
     * A property of a player was set, changed or removed, by the server or at the request of the player.
     *
     * @param player The player, with its new value ({@link PlayerInfo#getProperty(String)}, {@code null} when
     *            removed).
     * @param key The key.
     * @param previousValue The previous value, or {@code null} if the property was not set.
     */
    default void onPropertyChanged(PlayerInfo player, String key, String previousValue)
    {
        // Nothing by default
    }

    /**
     * The server refused a name requested with {@link NetworkClient#requestName(String)}; client only.
     *
     * @param name The name, as requested.
     * @param reason {@link RejectReason#NAME_INVALID}, {@link RejectReason#NAME_TAKEN}, or
     *            {@link RejectReason#RATE_LIMITED} over the request limit of the server
     *            ({@link ServerConfig#withRequestLimit(int, int)}).
     */
    default void onNameRefused(String name, RejectReason reason)
    {
        // Nothing by default
    }

    /**
     * The server refused a property requested with {@link NetworkClient#requestProperty(String, String)}; client
     * only.
     *
     * @param key The key.
     * @param value The value requested, or {@code null} for a removal.
     * @param text The text of the {@link PropertyValidator}, empty when none, when the player already had
     *            {@value PlayerInfo#MAX_PROPERTIES} properties, or over the request limit of the server
     *            ({@link ServerConfig#withRequestLimit(int, int)}).
     */
    default void onPropertyRefused(String key, String value, String text)
    {
        // Nothing by default
    }
}
