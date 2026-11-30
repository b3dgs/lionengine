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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.network.ConnectionListener;
import com.b3dgs.lionengine.network.ConnectionState;
import com.b3dgs.lionengine.network.DisconnectReason;
import com.b3dgs.lionengine.network.PlayerInfo;
import com.b3dgs.lionengine.network.PlayerListener;
import com.b3dgs.lionengine.network.RejectReason;

/**
 * The lobby of a client of {@link LobbyExample}: a line per player event, the refusals of its requests and the end of
 * its connection.
 */
final class LobbyListener implements PlayerListener, ConnectionListener
{
    /** Mark of the host's player. */
    private static final String HOST_MARK = " (host)";

    /** Lines, in order. */
    private final List<String> lines = new ArrayList<>();
    /** Reason of the last name refusal. */
    private RejectReason nameRefusal;
    /** Text of the last property refusal. */
    private String propertyRefusal;
    /** Reason of the end of the connection. */
    private DisconnectReason end;

    /**
     * Creates an empty lobby.
     */
    LobbyListener()
    {
        super();
    }

    @Override
    public void onPlayerJoined(PlayerInfo player)
    {
        lines.add(player.getName() + " joined" + (player.isHost() ? HOST_MARK : ""));
    }

    @Override
    public void onPlayerLeft(PlayerInfo player, DisconnectReason reason, String text)
    {
        lines.add(player.getName() + " left: " + reason + (text.isEmpty() ? "" : " (" + text + ")"));
    }

    @Override
    public void onPlayerRenamed(PlayerInfo player, String previousName)
    {
        lines.add(previousName + " is now " + player.getName());
    }

    @Override
    public void onPropertyChanged(PlayerInfo player, String key, String previousValue)
    {
        lines.add(player.getName() + " " + key + " = " + player.getProperty(key));
    }

    @Override
    public void onNameRefused(String name, RejectReason reason)
    {
        nameRefusal = reason;
    }

    @Override
    public void onPropertyRefused(String key, String value, String text)
    {
        propertyRefusal = text;
    }

    @Override
    public void onConnectionChanged(ConnectionState state,
                                    RejectReason rejectReason,
                                    DisconnectReason disconnectReason,
                                    String text)
    {
        if (state == ConnectionState.DISCONNECTED)
        {
            end = disconnectReason;
        }
    }

    /**
     * Returns the lines.
     *
     * @return The lines, in order.
     */
    List<String> getLines()
    {
        return lines;
    }

    /**
     * Returns the reason of the last name refusal.
     *
     * @return The reason, or {@code null}.
     */
    RejectReason getNameRefusal()
    {
        return nameRefusal;
    }

    /**
     * Returns the text of the last property refusal.
     *
     * @return The text, or {@code null}.
     */
    String getPropertyRefusal()
    {
        return propertyRefusal;
    }

    /**
     * Returns the reason of the end of the connection.
     *
     * @return The reason, or {@code null}.
     */
    DisconnectReason getEnd()
    {
        return end;
    }
}
