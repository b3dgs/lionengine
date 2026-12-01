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
 * Information of a server, received by a {@link Discovery}: what a game shows in a list of servers before joining one
 * (REQ-NET-013, ADR-0039 section 11, ADR-0110).
 *
 * <p>
 * Immutable. The address is the one the answer came from, to give to {@link ClientConfig} to join; the round trip is
 * the time between the request answered and the {@link Discovery#update()} that received the answer, in seconds. The
 * other values are those of the server when it answered: its name, game id and version, content hash, protocol version,
 * number of players (the host's own player included), maximum number of players and whether it accepts new players.
 * A server of another protocol version also answers, with these values read in the layout that every protocol version
 * keeps; {@link #isCompatible(ClientConfig)} tells whether a client could join it.
 * </p>
 *
 * @since 11.0.0
 */
public final class ServerInfo
{
    /** Multiplier of the hash code. */
    private static final int HASH = 31;

    /** Address of the server. */
    private final NetAddress address;
    /** Server name. */
    private final String serverName;
    /** Game id. */
    private final String gameId;
    /** Game version. */
    private final int gameVersion;
    /** Content hash. */
    private final int contentHash;
    /** Protocol version. */
    private final int protocolVersion;
    /** Number of players. */
    private final int playerCount;
    /** Maximum number of players. */
    private final int maxPlayers;
    /** {@code true} if the server accepts new players. */
    private final boolean joinable;
    /** Round trip, in seconds. */
    private final double roundTrip;

    /**
     * Creates the information of an answer.
     *
     * @param address The address of the server.
     * @param packet The answer read.
     * @param roundTrip The round trip, in seconds.
     */
    ServerInfo(NetAddress address, InfoPacket packet, double roundTrip)
    {
        this.address = address;
        serverName = packet.getServerName();
        gameId = packet.getGameId();
        gameVersion = packet.getGameVersion();
        contentHash = packet.getContentHash();
        protocolVersion = packet.getProtocolVersion();
        playerCount = packet.getPlayerCount();
        maxPlayers = packet.getMaxPlayers();
        joinable = packet.isJoinable();
        this.roundTrip = roundTrip;
    }

    /**
     * Returns the address of the server.
     *
     * @return The address the answer came from.
     */
    public NetAddress getAddress()
    {
        return address;
    }

    /**
     * Returns the name of the server.
     *
     * @return The name, 1 to {@value ServerConfig#MAX_NAME_LENGTH} characters, trimmed.
     */
    public String getServerName()
    {
        return serverName;
    }

    /**
     * Returns the game id of the server.
     *
     * @return The game id, a registry id {@code namespace:name}.
     */
    public String getGameId()
    {
        return gameId;
    }

    /**
     * Returns the game version of the server.
     *
     * @return The game version.
     */
    public int getGameVersion()
    {
        return gameVersion;
    }

    /**
     * Returns the content hash of the server ({@link ServerConfig#getContentHash()}).
     *
     * @return The content hash.
     */
    public int getContentHash()
    {
        return contentHash;
    }

    /**
     * Returns the protocol version of the server.
     *
     * @return The protocol version, the one of this engine for a server a client can join.
     */
    public int getProtocolVersion()
    {
        return protocolVersion;
    }

    /**
     * Returns the number of players of the server.
     *
     * @return The players connected, the host's own player included.
     */
    public int getPlayerCount()
    {
        return playerCount;
    }

    /**
     * Returns the maximum number of players of the server.
     *
     * @return The maximum, in [{@value ServerConfig#LOWEST_MAX_PLAYERS}, {@value ServerConfig#HIGHEST_MAX_PLAYERS}].
     */
    public int getMaxPlayers()
    {
        return maxPlayers;
    }

    /**
     * Tells whether the server accepts new players ({@link NetworkServer#setJoinable(boolean)}).
     *
     * @return {@code true} if joining is open; a full server is still refused with {@link RejectReason#SERVER_FULL}.
     */
    public boolean isJoinable()
    {
        return joinable;
    }

    /**
     * Returns the round trip of the answer.
     *
     * @return The time between the request answered and the update that received the answer, in seconds.
     */
    public double getRoundTrip()
    {
        return roundTrip;
    }

    /**
     * Tells whether a client of a configuration passes the checks of protocol, game and content of this server: the
     * same protocol version, game id, game version and content hash. Joining may still be refused for the state of the
     * server or for the player.
     *
     * @param config The configuration of the client (never {@code null}).
     * @return {@code true} if compatible.
     * @throws IllegalArgumentException If {@code config} is {@code null}.
     */
    public boolean isCompatible(ClientConfig config)
    {
        if (config == null)
        {
            throw new IllegalArgumentException("Missing configuration");
        }
        return protocolVersion == PacketCodec.PROTOCOL_VERSION
               && gameVersion == config.getGameVersion()
               && contentHash == config.getContentHash()
               && gameId.equals(config.getGameId());
    }

    @Override
    public boolean equals(Object object)
    {
        boolean equal = this == object;
        if (!equal && object instanceof final ServerInfo other)
        {
            equal = address.equals(other.address)
                    && serverName.equals(other.serverName)
                    && gameId.equals(other.gameId)
                    && hasSameValues(other);
        }
        return equal;
    }

    @Override
    public int hashCode()
    {
        int hash = address.hashCode();
        hash = HASH * hash + serverName.hashCode();
        hash = HASH * hash + gameId.hashCode();
        hash = HASH * hash + gameVersion;
        hash = HASH * hash + contentHash;
        hash = HASH * hash + protocolVersion;
        hash = HASH * hash + playerCount;
        hash = HASH * hash + maxPlayers;
        hash = HASH * hash + Boolean.hashCode(joinable);
        return HASH * hash + Double.hashCode(roundTrip);
    }

    @Override
    public String toString()
    {
        return serverName
               + " at "
               + address
               + " ("
               + gameId
               + " version "
               + gameVersion
               + ", "
               + playerCount
               + "/"
               + maxPlayers
               + " players, "
               + roundTrip
               + " s)";
    }

    /**
     * Compares the numbers and the flag of two informations.
     *
     * @param other The other information.
     * @return {@code true} if they are equal.
     */
    private boolean hasSameValues(ServerInfo other)
    {
        final boolean versions = gameVersion == other.gameVersion
                                 && contentHash == other.contentHash
                                 && protocolVersion == other.protocolVersion;
        final boolean players = playerCount == other.playerCount
                                && maxPlayers == other.maxPlayers
                                && joinable == other.joinable;
        return versions && players && Double.compare(roundTrip, other.roundTrip) == 0;
    }
}
