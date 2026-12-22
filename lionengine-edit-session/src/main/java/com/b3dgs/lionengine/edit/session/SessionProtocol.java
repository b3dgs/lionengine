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
package com.b3dgs.lionengine.edit.session;

import java.nio.charset.StandardCharsets;

import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.network.ClientConfig;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.ServerConfig;

/**
 * The constants of the session protocol a game and an editor share (ADR-0402).
 *
 * <p>
 * The game is the server of the session, the editor its only client. Both join with the game id {@value #GAME_ID} and
 * the protocol version {@value #VERSION}, whatever the game: the id and version of the game travel in the
 * {@link SessionHello}. The message types of the protocol are registered in the same order on both sides, so that an
 * editor of another protocol is refused with {@code CONTENT_MISMATCH}. The editor sends the pairing code, the
 * {@value #CODE_LENGTH} ASCII digits the game shows, as its authentication data.
 * </p>
 *
 * <p>
 * The texts of the session (the hello, the journal of the run, each group) travel as the UTF-8 bytes of their JSON, in
 * parts, a few in flight at a time; a text over 16 MiB, the longest document of the engine's JSON reader, is never
 * sent.
 * </p>
 *
 * @since 11.0.0
 */
public final class SessionProtocol
{
    /** The game id of every session, whatever the game. */
    public static final String GAME_ID = "lionengine:edit-session";
    /**
     * The version of the protocol, raised with each change of a message or of a text of the session: a game and an
     * editor of two versions do not attach, the editor being refused with
     * {@link com.b3dgs.lionengine.network.RejectReason#GAME_MISMATCH}.
     */
    public static final int VERSION = 2;
    /** The default port of the session, UDP and TCP, distinct from the default port of the games (19880). */
    public static final int DEFAULT_PORT = 19_890;
    /** The digits of a pairing code. */
    public static final int CODE_LENGTH = 6;
    /** The wrong codes after which the game draws a new code. */
    static final int MAX_WRONG_CODES = 5;
    /** The longest part of a text, in bytes. */
    static final int PART_SIZE = 32 * 1024;
    /** The longest text, in bytes: the longest document of the engine's JSON reader. */
    static final int MAX_TEXT_SIZE = JsonReader.DEFAULT_MAX_DOCUMENT_SIZE;
    /** The parts of texts sent and not yet received, at most. */
    static final int WINDOW = 8;
    /** The refusal text of a wrong pairing code. */
    public static final String WRONG_CODE = "Wrong pairing code";

    /**
     * Returns the configuration of the server of a game's session.
     *
     * @param serverName The name the session shows, the game's name (a valid player name of {@code network}).
     * @return The configuration: one player at most, the message types of the protocol.
     * @throws IllegalArgumentException If the name is invalid.
     */
    static ServerConfig serverConfig(String serverName)
    {
        return new ServerConfig(serverName, GAME_ID, VERSION).withMaxPlayers(1)
                                                              .withMessageTypes(SessionMessages.TYPES);
    }

    /**
     * Returns the configuration of an editor joining a game's session.
     *
     * @param game The address of the game's session.
     * @param editorName The name of the editor, a valid player name of {@code network}.
     * @param code The pairing code the game shows.
     * @return The configuration.
     * @throws IllegalArgumentException If a value is invalid ({@code null} included).
     */
    static ClientConfig clientConfig(NetAddress game, String editorName, String code)
    {
        if (code == null)
        {
            throw new IllegalArgumentException("Code must not be null");
        }
        final byte[] data = code.getBytes(StandardCharsets.US_ASCII);
        return new ClientConfig(game, editorName, GAME_ID, VERSION).withMessageTypes(SessionMessages.TYPES)
                                                                   .withAuthData(data);
    }

    /**
     * Private constructor.
     */
    private SessionProtocol()
    {
        throw new UnsupportedOperationException();
    }
}
