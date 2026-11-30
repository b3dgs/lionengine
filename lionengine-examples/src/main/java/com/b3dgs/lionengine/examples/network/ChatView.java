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

import com.b3dgs.lionengine.network.ChatListener;
import com.b3dgs.lionengine.network.ChatMessage;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.PlayerInfo;

/**
 * The chat window of a client in {@link ChatExample}: one line per message, a count of the messages the rate limit of
 * the server dropped, and the emotes and cursors of the other players (REQ-NET-010, REQ-NET-011, ADR-0109).
 */
final class ChatView implements ChatListener
{
    /** Client of the view. */
    private final NetworkClient client;
    /** Lines, in order. */
    private final List<String> lines = new ArrayList<>();
    /** Messages dropped by the rate limit. */
    private int limited;
    /** Last cursor seen, as text. */
    private String cursor = "";

    /**
     * Creates the view of a client and registers it.
     *
     * @param client The client.
     */
    ChatView(NetworkClient client)
    {
        this.client = client;
    }

    /**
     * Registers the view on its client: the chat, the emotes and the cursors.
     *
     * @return The view.
     */
    ChatView register()
    {
        client.addChatListener(this);
        client.addMessageListener(ChatTypes.EMOTE, (sender, emote) -> showEmote(emote));
        client.addMessageListener(ChatTypes.CURSOR, (sender, position) -> keepCursor(position));
        return this;
    }

    /**
     * Shows the emote of a player, relayed by the server.
     *
     * @param emote The emote, with the id of the player stamped by the server.
     */
    private void showEmote(ChatTypes.Emote emote)
    {
        lines.add(name(emote.playerId()) + " " + emote.name() + "s");
    }

    /**
     * Keeps the last cursor of a player, relayed by the server.
     *
     * @param position The cursor, valid during the call (its codec reuses it).
     */
    private void keepCursor(ChatTypes.Cursor position)
    {
        cursor = name(position.getPlayerId()) + " at " + position.getX() + "," + position.getY();
    }

    /**
     * Returns the name of a player of the list.
     *
     * @param playerId The player id.
     * @return The name, or the id if the player is not listed.
     */
    private String name(int playerId)
    {
        final PlayerInfo player = client.getPlayers().find(playerId);
        final String name;
        if (player == null)
        {
            name = String.valueOf(playerId);
        }
        else
        {
            name = player.getName();
        }
        return name;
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
     * Returns the messages dropped by the rate limit.
     *
     * @return The count.
     */
    int getLimited()
    {
        return limited;
    }

    /**
     * Returns the last cursor seen.
     *
     * @return The cursor, as text, empty before any.
     */
    String getCursor()
    {
        return cursor;
    }

    @Override
    public void onChat(ChatMessage message)
    {
        final String scope;
        if (message.getTargetId() == ChatMessage.EVERYONE)
        {
            scope = "[all] ";
        }
        else if (message.getSenderId() == client.getPlayerId())
        {
            scope = "[to " + name(message.getTargetId()) + "] ";
        }
        else
        {
            scope = "[private] ";
        }
        lines.add(scope + message.getSenderName() + ": " + message.getText());
    }

    @Override
    public void onChatLimited(int targetId, String text)
    {
        limited++;
    }
}
