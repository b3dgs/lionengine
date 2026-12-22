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

import java.util.ArrayList;
import java.util.List;

/**
 * Records the player events and the connection changes of a session as text, in their order of delivery.
 */
final class PlayerLog implements PlayerListener, ConnectionListener
{
    /**
     * Describes a player list: id, name, host flag and properties of each player, in id order.
     *
     * @param players The list.
     * @return The description.
     */
    static String describe(PlayerList players)
    {
        final StringBuilder text = new StringBuilder();
        for (int i = 0; i < players.size(); i++)
        {
            final PlayerInfo player = players.get(i);
            text.append(player.getId()).append(' ').append(player.getName());
            if (player.isHost())
            {
                text.append(" host");
            }
            text.append(" {");
            for (int p = 0; p < player.getPropertyCount(); p++)
            {
                text.append(player.getPropertyKey(p)).append('=').append(player.getPropertyValue(p)).append(';');
            }
            text.append("} ");
        }
        return text.toString();
    }

    /**
     * Describes the round trips of a player list, in id order.
     *
     * @param players The list.
     * @return The description.
     */
    static String describeRoundTrips(PlayerList players)
    {
        final StringBuilder text = new StringBuilder();
        for (int i = 0; i < players.size(); i++)
        {
            text.append(players.get(i).getId()).append('=').append(players.get(i).getRoundTrip()).append(' ');
        }
        return text.toString();
    }

    /** Events, in order. */
    private final List<String> events = new ArrayList<>();

    /**
     * Creates an empty log.
     */
    PlayerLog()
    {
        super();
    }

    @Override
    public void onPlayerJoined(PlayerInfo player)
    {
        events.add("joined " + player.getId() + " " + player.getName() + (player.isHost() ? " host" : ""));
    }

    @Override
    public void onPlayerLeft(PlayerInfo player, DisconnectReason reason, String text)
    {
        events.add("left " + player.getId() + " " + reason + (text.isEmpty() ? "" : " " + text));
    }

    @Override
    public void onPlayerRenamed(PlayerInfo player, String previousName)
    {
        events.add("renamed " + player.getId() + " " + previousName + " " + player.getName());
    }

    @Override
    public void onPropertyChanged(PlayerInfo player, String key, String previousValue)
    {
        events.add("property " + player.getId() + " " + key + " " + previousValue + " " + player.getProperty(key));
    }

    @Override
    public void onNameRefused(String name, RejectReason reason)
    {
        events.add("name refused " + name + " " + reason);
    }

    @Override
    public void onPropertyRefused(String key, String value, String text)
    {
        events.add("property refused " + key + " " + value + " [" + text + "]");
    }

    @Override
    public void onConnecting()
    {
        events.add(ConnectionState.CONNECTING.name());
    }

    @Override
    public void onConnected()
    {
        events.add(ConnectionState.CONNECTED.name());
    }

    @Override
    public void onRejected(RejectReason reason, String text)
    {
        ended(reason, text);
    }

    @Override
    public void onDisconnected(DisconnectReason reason, String text)
    {
        ended(reason, text);
    }

    /**
     * Records an end.
     *
     * @param reason The reason.
     * @param text The text, empty when none.
     */
    private void ended(Enum<?> reason, String text)
    {
        events.add((ConnectionState.DISCONNECTED + " " + reason.name() + " " + text).trim());
    }

    /**
     * Returns the events.
     *
     * @return The events, in order, live.
     */
    List<String> getEvents()
    {
        return events;
    }

    /**
     * Returns the last event.
     *
     * @return The last event, empty if none.
     */
    String last()
    {
        final String last;
        if (events.isEmpty())
        {
            last = "";
        }
        else
        {
            last = events.get(events.size() - 1);
        }
        return last;
    }

    /**
     * Forgets the events.
     */
    void clear()
    {
        events.clear();
    }
}
