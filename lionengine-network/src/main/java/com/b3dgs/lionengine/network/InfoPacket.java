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

import com.b3dgs.lionengine.RegistryIds;

/**
 * Content of the information packets after their header, written and read here: {@code INFO_REQUEST} and
 * {@code INFO_RESPONSE} (REQ-NET-013, ADR-0039 sections 11 and 12, ADR-0103 decision 4, ADR-0110).
 *
 * <ul>
 * <li>{@code INFO_REQUEST}: protocol version ({@code int}) and nonce ({@code long}), the frozen prefix of a connect
 * request, then zeros up to {@value Protocol#INFO_REQUEST_SIZE} bytes in all, so that no answer is larger than the
 * request; the padding is not read. Its header carries the token {@code 0}, the number of the request in its search as
 * sequence, the ack {@code 65535} and no ack bits.</li>
 * <li>{@code INFO_RESPONSE}: nonce of the request ({@code long}), protocol version of the server ({@code int}), server
 * name (string of at most {@value ServerConfig#MAX_NAME_LENGTH}), game id (string of at most
 * {@value ServerConfig#MAX_GAME_ID_LENGTH}), game version ({@code int}), content hash ({@code int}), number of players
 * (varint), maximum number of players (varint), joinable (boolean): at most 182 bytes with the header. This layout is
 * frozen for every protocol version, a later version adding its values after it, which a reader ignores. Its header
 * carries the token {@code 0}, the sequence {@code 0}, the sequence of the request answered as ack and no ack
 * bits.</li>
 * </ul>
 *
 * <p>
 * A holder of the values read, reused for every packet; a value out of its range fails the reader, so that the packet
 * is dropped as {@link DropCause#MALFORMED}. Runtime thread; not thread-safe.
 * </p>
 */
final class InfoPacket
{
    /**
     * Writes the content of an information request with its padding.
     *
     * @param writer The writer, after the header.
     * @param nonce The nonce of the search.
     */
    static void writeRequest(NetWriter writer, long nonce)
    {
        writer.writeInt(PacketCodec.PROTOCOL_VERSION);
        writer.writeLong(nonce);
        while (writer.getSize() < Protocol.INFO_REQUEST_SIZE)
        {
            writer.writeByte((byte) 0);
        }
    }

    /**
     * Writes the content of an information answer.
     *
     * @param writer The writer, after the header.
     * @param nonce The nonce of the request answered.
     * @param config The configuration of the server.
     * @param serverName The current name of the server.
     * @param players The number of players connected.
     * @param joinable {@code true} if the server accepts new players.
     */
    static void writeResponse(NetWriter writer,
                              long nonce,
                              ServerConfig config,
                              String serverName,
                              int players,
                              boolean joinable)
    {
        writer.writeLong(nonce);
        writer.writeInt(PacketCodec.PROTOCOL_VERSION);
        writer.writeString(serverName, ServerConfig.MAX_NAME_LENGTH);
        writer.writeString(config.getGameId(), ServerConfig.MAX_GAME_ID_LENGTH);
        writer.writeInt(config.getGameVersion());
        writer.writeInt(config.getContentHash());
        writer.writeVarInt(players);
        writer.writeVarInt(config.getMaxPlayers());
        writer.writeBoolean(joinable);
    }

    /**
     * Checks that a value is in a range.
     *
     * @param value The value.
     * @param lowest The lowest value.
     * @param highest The highest value.
     * @return {@code true} if in [{@code lowest}, {@code highest}].
     */
    private static boolean isIn(int value, int lowest, int highest)
    {
        return value >= lowest && value <= highest;
    }

    /** Nonce. */
    private long nonce;
    /** Protocol version. */
    private int protocolVersion;
    /** Server name. */
    private String serverName = "";
    /** Game id. */
    private String gameId = "";
    /** Game version. */
    private int gameVersion;
    /** Content hash. */
    private int contentHash;
    /** Number of players. */
    private int playerCount;
    /** Maximum number of players. */
    private int maxPlayers;
    /** {@code true} if the server accepts new players. */
    private boolean joinable;

    /**
     * Creates an empty holder.
     */
    InfoPacket()
    {
        super();
    }

    /**
     * Reads the content of an information request of the protocol version of this engine; another version in its
     * prefix fails the reader. The padding is not read.
     *
     * @param reader The reader, after the header.
     * @return {@code null} if well-formed, {@link DropCause#MALFORMED} otherwise.
     */
    DropCause readRequest(NetReader reader)
    {
        protocolVersion = reader.readInt();
        nonce = reader.readLong();
        if (protocolVersion != PacketCodec.PROTOCOL_VERSION)
        {
            reader.fail();
        }
        return PacketCodec.close(reader);
    }

    /**
     * Reads the content of an information answer; a server name, game id or number out of its range fails the
     * reader. The bytes after the frozen layout, values of a later protocol version, are ignored.
     *
     * @param reader The reader, after the header.
     * @return {@code null} if well-formed, {@link DropCause#MALFORMED} otherwise.
     */
    DropCause readResponse(NetReader reader)
    {
        nonce = reader.readLong();
        protocolVersion = reader.readInt();
        serverName = reader.readString(ServerConfig.MAX_NAME_LENGTH);
        gameId = reader.readString(ServerConfig.MAX_GAME_ID_LENGTH);
        gameVersion = reader.readInt();
        contentHash = reader.readInt();
        playerCount = reader.readVarInt();
        maxPlayers = reader.readVarInt();
        joinable = reader.readBoolean();
        if (!isValidResponse())
        {
            reader.fail();
        }
        return PacketCodec.close(reader);
    }

    /**
     * Returns the nonce read.
     *
     * @return The nonce.
     */
    long getNonce()
    {
        return nonce;
    }

    /**
     * Returns the protocol version read.
     *
     * @return The protocol version.
     */
    int getProtocolVersion()
    {
        return protocolVersion;
    }

    /**
     * Returns the server name read.
     *
     * @return The server name.
     */
    String getServerName()
    {
        return serverName;
    }

    /**
     * Returns the game id read.
     *
     * @return The game id.
     */
    String getGameId()
    {
        return gameId;
    }

    /**
     * Returns the game version read.
     *
     * @return The game version.
     */
    int getGameVersion()
    {
        return gameVersion;
    }

    /**
     * Returns the content hash read.
     *
     * @return The content hash.
     */
    int getContentHash()
    {
        return contentHash;
    }

    /**
     * Returns the number of players read.
     *
     * @return The number of players.
     */
    int getPlayerCount()
    {
        return playerCount;
    }

    /**
     * Returns the maximum number of players read.
     *
     * @return The maximum number of players.
     */
    int getMaxPlayers()
    {
        return maxPlayers;
    }

    /**
     * Returns the joinable flag read.
     *
     * @return {@code true} if the server accepts new players.
     */
    boolean isJoinable()
    {
        return joinable;
    }

    /**
     * Checks the values of an answer.
     *
     * @return {@code true} if every value is in its range.
     */
    private boolean isValidResponse()
    {
        final boolean players = isIn(maxPlayers, ServerConfig.LOWEST_MAX_PLAYERS, ServerConfig.HIGHEST_MAX_PLAYERS)
                                && isIn(playerCount, 0, maxPlayers);
        final boolean names = serverName.equals(Names.validName(serverName)) && RegistryIds.isValid(gameId);
        return protocolVersion > 0 && players && names;
    }
}
