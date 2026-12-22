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
 * Content of a {@code CONNECT_REQUEST} after its header (REQ-NET-005, REQ-NET-014, ADR-0039 sections 4 and 12,
 * ADR-0103, ADR-0474).
 *
 * <p>
 * Layout: protocol version ({@code int}) and nonce ({@code long}), the frozen prefix that every protocol version keeps
 * at the same place; cookie of the challenge answered ({@code long}, {@code 0} in the first request); game id (string),
 * game version ({@code int}), content hash ({@code int}), player name (string), authentication data (varint length of
 * at most {@value ClientConfig#MAX_AUTH_DATA}, then the bytes); then zeros up to the maximum payload of the client, at
 * least {@value Protocol#MIN_REQUEST} bytes in all, so that no answer is larger than the request. The padding is not
 * read.
 * </p>
 *
 * <p>
 * A holder of the values read, reused for every request; a value out of its range fails the reader. Runtime thread;
 * not thread-safe.
 * </p>
 */
final class JoinRequest
{
    /**
     * Writes the content of a connect request.
     *
     * @param writer The writer, after the header.
     * @param config The configuration of the client.
     * @param nonce The nonce of the join.
     * @param cookie The cookie of the challenge answered, {@code 0} for none.
     * @param size The size of the request with its padding, the maximum payload of the client transport.
     * @throws IllegalArgumentException If the request does not fit {@code size}, or a string holds an unpaired
     *             surrogate.
     */
    static void write(NetWriter writer, ClientConfig config, long nonce, long cookie, int size)
    {
        writer.writeInt(PacketCodec.PROTOCOL_VERSION);
        writer.writeLong(nonce);
        writer.writeLong(cookie);
        writer.writeString(config.getGameId(), config.getGameId().length());
        writer.writeInt(config.getGameVersion());
        writer.writeInt(config.getContentHash());
        writer.writeString(config.getPlayerName(), config.getPlayerName().length());
        final byte[] data = config.authData();
        writer.writeVarInt(data.length);
        writer.writeBytes(data, 0, data.length);
        if (writer.getSize() > size)
        {
            throw new IllegalArgumentException("Connect request larger than the maximum payload: " + writer.getSize());
        }
        while (writer.getSize() < size)
        {
            writer.writeByte((byte) 0);
        }
    }

    /** Authentication data of the last request. */
    private final NetReader authData = new NetReader(ClientConfig.MAX_AUTH_DATA);
    /** Protocol version. */
    private int version;
    /** Nonce. */
    private long nonce;
    /** Cookie. */
    private long cookie;
    /** Game id. */
    private String gameId = "";
    /** Game version. */
    private int gameVersion;
    /** Content hash. */
    private int contentHash;
    /** Player name, as sent. */
    private String playerName = "";

    /**
     * Creates an empty holder.
     */
    JoinRequest()
    {
        super();
    }

    /**
     * Reads the content of a connect request; authentication data longer than {@value ClientConfig#MAX_AUTH_DATA}
     * bytes or past the end fails the reader.
     *
     * @param reader The reader, after the header.
     */
    void read(NetReader reader)
    {
        version = reader.readInt();
        nonce = reader.readLong();
        cookie = reader.readLong();
        gameId = reader.readString(reader.getRemaining());
        gameVersion = reader.readInt();
        contentHash = reader.readInt();
        playerName = reader.readString(reader.getRemaining());
        final int length = reader.readVarInt();
        if (length < 0 || length > ClientConfig.MAX_AUTH_DATA || length > reader.getRemaining())
        {
            reader.fail();
            authData.load(reader.getBuffer(), 0, 0);
        }
        else
        {
            authData.load(reader.getBuffer(), reader.getPosition(), length);
            reader.skip(length);
        }
    }

    /**
     * Returns the protocol version read.
     *
     * @return The protocol version.
     */
    int getVersion()
    {
        return version;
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
     * Returns the cookie read.
     *
     * @return The cookie, {@code 0} for none.
     */
    long getCookie()
    {
        return cookie;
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
     * Returns the player name read.
     *
     * @return The name, as sent.
     */
    String getPlayerName()
    {
        return playerName;
    }

    /**
     * Returns the authentication data read.
     *
     * @return A reader of the data, from its first byte.
     */
    NetReader getAuthData()
    {
        return authData;
    }
}
