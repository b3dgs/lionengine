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

import java.util.Arrays;

/**
 * Configuration of a {@link NetworkClient}: the server to join and what the connect request carries (REQ-NET-005,
 * REQ-NET-006, REQ-NET-011, REQ-NET-014, ADR-0039 sections 4, 5, 8 and 12, ADR-0103, ADR-0109, ADR-0466).
 *
 * <p>
 * Immutable: the constructor takes the required values, every other value has its default and is changed by a
 * {@code withXxx} method returning a copy. {@link ServerConfig#toClient(NetAddress, String)} gives the one that matches
 * a server.
 * </p>
 *
 * <ul>
 * <li>Server: an IP literal and a port ({@link NetAddress#parse(String, int)}), or the address of a loopback
 * transport.</li>
 * <li>Player name: sent as given and checked by the server, which trims it and refuses it with
 * {@link RejectReason#NAME_INVALID} or {@link RejectReason#NAME_TAKEN}.</li>
 * <li>Game id, game version, game message types and extra content hash: as in {@link ServerConfig}, compared by the
 * server (the types and the extra hash through the content hash).</li>
 * <li>Authentication data: empty by default, at most {@value #MAX_AUTH_DATA} bytes, checked by the
 * {@link Authenticator} of the server.</li>
 * <li>Timeout: {@value ServerConfig#DEFAULT_TIMEOUT} s by default, in [{@value ServerConfig#LOWEST_TIMEOUT},
 * {@value ServerConfig#HIGHEST_TIMEOUT}] s: a join attempt without answer, and a connection without any packet, end
 * with {@link DisconnectReason#TIMEOUT} after it.</li>
 * </ul>
 *
 * @since 11.0.0
 */
public final class ClientConfig
{
    /** Largest authentication data, in bytes. */
    public static final int MAX_AUTH_DATA = 512;

    /** No authentication data. */
    private static final byte[] NO_DATA = new byte[0];
    /** Error message of a missing argument. */
    private static final String ERROR_NULL = "Missing server address or player name";
    /** Error message of authentication data too large. */
    private static final String ERROR_AUTH_DATA = "Authentication data missing or over 512 bytes";

    /**
     * Creates the configuration of a client that joins a server.
     *
     * @param config The configuration of the server.
     * @param server The address of the server.
     * @param playerName The name of the player.
     * @return The configuration, with the game, the types, the extra content hash and the timeout of the server.
     * @throws IllegalArgumentException If an argument is {@code null} or the port is {@code 0}.
     */
    static ClientConfig of(ServerConfig config, NetAddress server, String playerName)
    {
        final ClientConfig client = new ClientConfig(server, playerName, config.getGameId(), config.getGameVersion());
        client.extraContentHash = config.getExtraContentHash();
        client.messageTypes = config.getMessageTypes();
        client.timeout = config.getTimeout();
        return client;
    }

    /** Server address. */
    private final NetAddress server;
    /** Player name, as given. */
    private final String playerName;
    /** Game id. */
    private final String gameId;
    /** Game version. */
    private final int gameVersion;
    /** Extra content hash. */
    private int extraContentHash;
    /** Game message types. */
    private MessageTypes messageTypes = MessageTypes.NONE;
    /** Authentication data, never shared. */
    private byte[] authData = NO_DATA;
    /** Timeout, in seconds. */
    private double timeout = ServerConfig.DEFAULT_TIMEOUT;

    /**
     * Creates a configuration with the default values.
     *
     * @param server The address of the server, its port not {@code 0}.
     * @param playerName The name of the player, checked by the server.
     * @param gameId The game id, a registry id {@code namespace:name} of at most
     *            {@value ServerConfig#MAX_GAME_ID_LENGTH} characters.
     * @param gameVersion The game version.
     * @throws IllegalArgumentException If an argument is {@code null}, the port is {@code 0} or the game id is not a
     *             registry id of at most {@value ServerConfig#MAX_GAME_ID_LENGTH} characters.
     */
    public ClientConfig(NetAddress server, String playerName, String gameId, int gameVersion)
    {
        if (server == null || server.getPort() == UdpTransport.EPHEMERAL_PORT || playerName == null)
        {
            throw new IllegalArgumentException(ERROR_NULL);
        }
        this.server = server;
        this.playerName = playerName;
        this.gameId = ServerConfig.checkGameId(gameId);
        this.gameVersion = gameVersion;
    }

    /**
     * Creates a copy of a configuration.
     *
     * @param other The configuration to copy.
     */
    private ClientConfig(ClientConfig other)
    {
        server = other.server;
        playerName = other.playerName;
        gameId = other.gameId;
        gameVersion = other.gameVersion;
        extraContentHash = other.extraContentHash;
        messageTypes = other.messageTypes;
        authData = other.authData;
        timeout = other.timeout;
    }

    /**
     * Returns a copy with another extra content hash, such as a {@link ContentHash} of the level that the server and
     * its clients must share.
     *
     * @param value The extra content hash ({@code 0} by default).
     * @return The copy.
     */
    public ClientConfig withExtraContentHash(int value)
    {
        final ClientConfig copy = new ClientConfig(this);
        copy.extraContentHash = value;
        return copy;
    }

    /**
     * Returns a copy with other game message types, which replace those registered before; the server and its clients
     * register the same types in the same order, the content hash covering them.
     *
     * @param types The types, in registration order (none by default): at most {@value MessageTypes#MAX_RELIABLE}
     *            reliable and {@value MessageTypes#MAX_UNRELIABLE} unreliable, each id once.
     * @return The copy.
     * @throws IllegalArgumentException If the array or a type is {@code null}, an id is given twice, or a delivery has
     *             too many types.
     */
    public ClientConfig withMessageTypes(MessageType<?>... types)
    {
        final ClientConfig copy = new ClientConfig(this);
        copy.messageTypes = MessageTypes.of(types);
        return copy;
    }

    /**
     * Returns a copy with other authentication data.
     *
     * @param value The data, copied, at most {@value #MAX_AUTH_DATA} bytes (empty by default).
     * @return The copy.
     * @throws IllegalArgumentException If {@code null} or larger than {@value #MAX_AUTH_DATA} bytes.
     */
    public ClientConfig withAuthData(byte[] value)
    {
        if (value == null || value.length > MAX_AUTH_DATA)
        {
            throw new IllegalArgumentException(ERROR_AUTH_DATA);
        }
        final ClientConfig copy = new ClientConfig(this);
        copy.authData = Arrays.copyOf(value, value.length);
        return copy;
    }

    /**
     * Returns a copy with another timeout.
     *
     * @param value The duration after which a join attempt without answer, and a connection without any packet, end
     *            with {@link DisconnectReason#TIMEOUT}, in seconds, in [{@value ServerConfig#LOWEST_TIMEOUT},
     *            {@value ServerConfig#HIGHEST_TIMEOUT}].
     * @return The copy.
     * @throws IllegalArgumentException If out of range or NaN.
     */
    public ClientConfig withTimeout(double value)
    {
        final ClientConfig copy = new ClientConfig(this);
        copy.timeout = ServerConfig.checkTimeout(value);
        return copy;
    }

    /**
     * Returns the server address.
     *
     * @return The server address.
     */
    public NetAddress getServer()
    {
        return server;
    }

    /**
     * Returns the player name.
     *
     * @return The player name, as given.
     */
    public String getPlayerName()
    {
        return playerName;
    }

    /**
     * Returns the game id.
     *
     * @return The game id, a registry id.
     */
    public String getGameId()
    {
        return gameId;
    }

    /**
     * Returns the game version.
     *
     * @return The game version.
     */
    public int getGameVersion()
    {
        return gameVersion;
    }

    /**
     * Returns the extra content hash.
     *
     * @return The extra content hash.
     */
    public int getExtraContentHash()
    {
        return extraContentHash;
    }

    /**
     * Tells whether a game message type is registered.
     *
     * @param type The type, compared by equality: the same id, delivery and codec.
     * @return {@code true} if registered, {@code false} otherwise, for {@code null} too.
     */
    public boolean isRegistered(MessageType<?> type)
    {
        return messageTypes.indexOf(type) >= 0;
    }

    /**
     * Returns the content hash compared at the join: the 32-bit FNV-1a hash of each message type in registration order
     * (the UTF-8 bytes of its id, a {@code 0} byte, the position of its delivery as one byte), then of the 4 big-endian
     * bytes of the extra content hash.
     *
     * @return The content hash.
     */
    public int getContentHash()
    {
        return ContentHash.of(messageTypes, extraContentHash);
    }

    /**
     * Returns the game message types.
     *
     * @return The types.
     */
    MessageTypes getMessageTypes()
    {
        return messageTypes;
    }

    /**
     * Returns a copy of the authentication data.
     *
     * @return The data, a new array.
     */
    public byte[] getAuthData()
    {
        return Arrays.copyOf(authData, authData.length);
    }

    /**
     * Returns the timeout.
     *
     * @return The timeout, in seconds.
     */
    public double getTimeout()
    {
        return timeout;
    }

    /**
     * Returns the authentication data without copy, for the connect request.
     *
     * @return The data, not to be changed.
     */
    byte[] authData()
    {
        return authData;
    }
}
