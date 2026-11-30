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
final class PlayerEvent implements SessionEvent
{
    /**
     * Creates a joined event.
     *
     * @param player The player.
     * @return The event.
     */
    static PlayerEvent joined(PlayerInfo player)
    {
        return new PlayerEvent(Kind.JOINED, player, null, null, null, null, null);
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
        return new PlayerEvent(Kind.LEFT, player, reason, null, text, null, null);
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
        return new PlayerEvent(Kind.RENAMED, player, null, null, previousName, null, null);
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
        return new PlayerEvent(Kind.PROPERTY, player, null, null, null, key, previousValue);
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
        return new PlayerEvent(Kind.NAME_REFUSED, null, null, reason, name, null, null);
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
        return new PlayerEvent(Kind.PROPERTY_REFUSED, null, null, null, text, key, value);
    }

    /** Kind. */
    private final Kind kind;
    /** Player, {@code null} for a refusal. */
    private final PlayerInfo player;
    /** Reason of a left event, or {@code null}. */
    private final DisconnectReason disconnectReason;
    /** Reason of a name refusal, or {@code null}. */
    private final RejectReason rejectReason;
    /** Text of a left event or of a property refusal, previous name, or name refused. */
    private final String text;
    /** Key of a property event or refusal. */
    private final String key;
    /** Previous value of a property, or value refused. */
    private final String value;

    /**
     * Creates an event.
     *
     * @param kind The kind.
     * @param player The player, {@code null} for a refusal.
     * @param disconnectReason The reason of a left event, or {@code null}.
     * @param rejectReason The reason of a name refusal, or {@code null}.
     * @param text The text, previous name or name refused, or {@code null}.
     * @param key The key, or {@code null}.
     * @param value The previous value or the value refused, or {@code null}.
     */
    private PlayerEvent(Kind kind,
                        PlayerInfo player,
                        DisconnectReason disconnectReason,
                        RejectReason rejectReason,
                        String text,
                        String key,
                        String value)
    {
        this.kind = kind;
        this.player = player;
        this.disconnectReason = disconnectReason;
        this.rejectReason = rejectReason;
        this.text = text;
        this.key = key;
        this.value = value;
    }

    @Override
    public void deliverTo(ConnectionListener[] connectionListeners,
                          PlayerListener[] playerListeners,
                          ChatListener[] chatListeners)
    {
        for (final PlayerListener listener : playerListeners)
        {
            switch (kind)
            {
                case JOINED -> listener.onPlayerJoined(player);
                case LEFT -> listener.onPlayerLeft(player, disconnectReason, text);
                case RENAMED -> listener.onPlayerRenamed(player, text);
                case PROPERTY -> listener.onPropertyChanged(player, key, value);
                case NAME_REFUSED -> listener.onNameRefused(text, rejectReason);
                case PROPERTY_REFUSED -> listener.onPropertyRefused(key, value, text);
                default -> throw new IllegalStateException(kind.name());
            }
        }
    }

    /**
     * The kinds of player events.
     */
    private enum Kind
    {
        /** A player joined. */
        JOINED,
        /** A player left. */
        LEFT,
        /** A player was renamed. */
        RENAMED,
        /** A property changed. */
        PROPERTY,
        /** A name request was refused. */
        NAME_REFUSED,
        /** A property request was refused. */
        PROPERTY_REFUSED;
    }
}
