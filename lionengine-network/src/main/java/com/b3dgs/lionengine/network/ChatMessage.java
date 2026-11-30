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
 * A chat message as the server relays it (REQ-NET-010, ADR-0039 section 7, ADR-0109).
 *
 * <ul>
 * <li>Sender: the player id, {@link PlayerInfo#SERVER_ID} for a message of the server, and the name of the sender
 * when the server relayed it (the server name for a message of the server).</li>
 * <li>Target: {@link #EVERYONE}, or the id of one player; a message to one player reaches that player and its
 * sender.</li>
 * <li>Text: 1 to {@value #MAX_LENGTH} UTF-16 code units, without control character or unpaired surrogate, as the
 * {@link ChatFilter} of the server left it.</li>
 * <li>Tick: the server tick ({@link NetworkServer#setTick(int)}) when the server relayed the message.</li>
 * </ul>
 *
 * <p>
 * Immutable; created by the server for its {@link ChatFilter} and its {@link ChatListener}s, and by a client for its
 * {@link ChatListener}s.
 * </p>
 *
 * @since 11.0.0
 */
public final class ChatMessage
{
    /** Target of a message to everyone. */
    public static final int EVERYONE = 0;
    /** Longest text, in UTF-16 code units. */
    public static final int MAX_LENGTH = 256;

    /**
     * Checks a chat text.
     *
     * @param text The text (may be {@code null}).
     * @return {@code true} if it has 1 to {@value #MAX_LENGTH} UTF-16 code units, no control character and no unpaired
     *         surrogate.
     */
    static boolean isValid(String text)
    {
        return text != null && !text.isEmpty() && text.length() <= MAX_LENGTH && isClean(text);
    }

    /**
     * Checks the characters of a chat text.
     *
     * @param text The text.
     * @return {@code true} if it has no control character and no unpaired surrogate.
     */
    private static boolean isClean(String text)
    {
        return !Names.hasControl(text) && NetWriter.utf8Bytes(text) >= 0L;
    }

    /** Sender id. */
    private final int senderId;
    /** Sender name. */
    private final String senderName;
    /** Target. */
    private final int targetId;
    /** Text. */
    private final String text;
    /** Server tick of the relay. */
    private final int tick;

    /**
     * Creates a message.
     *
     * @param senderId The sender id, {@link PlayerInfo#SERVER_ID} for the server.
     * @param senderName The valid name of the sender.
     * @param targetId The target, {@link #EVERYONE} or a player id.
     * @param text The valid text.
     * @param tick The server tick of the relay.
     */
    ChatMessage(int senderId, String senderName, int targetId, String text, int tick)
    {
        this.senderId = senderId;
        this.senderName = senderName;
        this.targetId = targetId;
        this.text = text;
        this.tick = tick;
    }

    /**
     * Returns the sender id.
     *
     * @return The player id of the sender, {@link PlayerInfo#SERVER_ID} for the server.
     */
    public int getSenderId()
    {
        return senderId;
    }

    /**
     * Returns the sender name.
     *
     * @return The name of the sender when the server relayed the message, the server name for the server.
     */
    public String getSenderName()
    {
        return senderName;
    }

    /**
     * Returns the target.
     *
     * @return {@link #EVERYONE}, or the id of the player the message was sent to.
     */
    public int getTargetId()
    {
        return targetId;
    }

    /**
     * Returns the text.
     *
     * @return The text, 1 to {@value #MAX_LENGTH} UTF-16 code units.
     */
    public String getText()
    {
        return text;
    }

    /**
     * Returns the server tick of the relay.
     *
     * @return The tick, {@code 0} for a server that does not set it.
     */
    public int getTick()
    {
        return tick;
    }

    @Override
    public String toString()
    {
        return senderName + " (" + senderId + ") to " + targetId + " at " + tick + ": " + text;
    }
}
