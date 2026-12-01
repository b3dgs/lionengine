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
 * Configuration of a {@link NetworkServer} (REQ-NET-005, REQ-NET-006, REQ-NET-008, REQ-NET-011, ADR-0039 sections 4
 * to 6 and 8, ADR-0103, ADR-0109).
 *
 * <p>
 * Immutable: the constructor takes the required values, every other value has its default and is changed by a
 * {@code withXxx} method returning a copy, for example
 * {@code new ServerConfig("My server", "mygame:arena", 3).withMaxPlayers(8)}.
 * </p>
 *
 * <ul>
 * <li>Server name: 1 to {@value #MAX_NAME_LENGTH} characters (UTF-16 code units) after trimming, without control
 * character, kept trimmed; sent to each client at its acceptance.</li>
 * <li>Game id: a registry id {@code namespace:name} (ADR-0032) of at most {@value #MAX_GAME_ID_LENGTH} characters, so
 * that the information answer of a server fits 512 bytes ({@link ServerInfo}), and game version: any {@code int}; a
 * client of another id or version is refused with {@link RejectReason#GAME_MISMATCH}.</li>
 * <li>Game message types ({@link MessageType}): none by default, registered in the same order as on the clients; and
 * extra content hash: {@code 0} by default, {@code multiplayer} passing the hash of its replication schema; both make
 * the content hash ({@link #getContentHash()}), a client of another content hash being refused with
 * {@link RejectReason#CONTENT_MISMATCH}.</li>
 * <li>Maximum players: {@value #DEFAULT_MAX_PLAYERS} by default, in [{@value #LOWEST_MAX_PLAYERS},
 * {@value #HIGHEST_MAX_PLAYERS}], the host's own player included.</li>
 * <li>Timeout: {@value #DEFAULT_TIMEOUT} s without any packet from a connection by default, in
 * [{@value #LOWEST_TIMEOUT}, {@value #HIGHEST_TIMEOUT}] s; a refused request is answered again with the same answer
 * for this duration.</li>
 * <li>Step rate: {@value #DEFAULT_STEP_RATE} Hz by default, in [{@value #LOWEST_STEP_RATE},
 * {@value #HIGHEST_STEP_RATE}] (the update rate of the game loop), and snapshot interval:
 * {@value #DEFAULT_SNAPSHOT_INTERVAL} ticks by default, in [{@value #LOWEST_SNAPSHOT_INTERVAL},
 * {@value #HIGHEST_SNAPSHOT_INTERVAL}]; sent to each client at its acceptance for {@code multiplayer}.</li>
 * </ul>
 *
 * @since 11.0.0
 */
public final class ServerConfig
{
    /** Longest server or player name after trimming, in UTF-16 code units. */
    public static final int MAX_NAME_LENGTH = Names.MAX_LENGTH;
    /** Longest game id, in characters (ADR-0110). */
    public static final int MAX_GAME_ID_LENGTH = 64;
    /** Default maximum number of players, the host's own player included. */
    public static final int DEFAULT_MAX_PLAYERS = 16;
    /** Lowest maximum number of players. */
    public static final int LOWEST_MAX_PLAYERS = 1;
    /** Highest maximum number of players. */
    public static final int HIGHEST_MAX_PLAYERS = 64;
    /** Default timeout of a connection without any packet, in seconds. */
    public static final double DEFAULT_TIMEOUT = 10.0;
    /** Lowest timeout, in seconds. */
    public static final double LOWEST_TIMEOUT = 1.0;
    /** Highest timeout, in seconds. */
    public static final double HIGHEST_TIMEOUT = 60.0;
    /** Default step rate, in Hz: the default update rate of the game loop. */
    public static final int DEFAULT_STEP_RATE = 60;
    /** Lowest step rate, in Hz. */
    public static final int LOWEST_STEP_RATE = 1;
    /** Highest step rate, in Hz. */
    public static final int HIGHEST_STEP_RATE = 1000;
    /** Default snapshot interval, in ticks. */
    public static final int DEFAULT_SNAPSHOT_INTERVAL = 3;
    /** Lowest snapshot interval, in ticks. */
    public static final int LOWEST_SNAPSHOT_INTERVAL = 1;
    /** Highest snapshot interval, in ticks. */
    public static final int HIGHEST_SNAPSHOT_INTERVAL = 60;

    /** Error message of an invalid server name. */
    private static final String ERROR_NAME = "Server name empty or over 24 characters after trimming, or with a "
                                             + "control character: ";
    /** Error message of an invalid game id. */
    private static final String ERROR_GAME_ID = "Game id not a registry id namespace:name of at most 64 characters: ";
    /** Error message of a maximum number of players out of range. */
    private static final String ERROR_MAX_PLAYERS = "Maximum players out of [1, 64]: ";
    /** Error message of a step rate out of range. */
    private static final String ERROR_STEP_RATE = "Step rate out of [1, 1000]: ";
    /** Error message of a snapshot interval out of range. */
    private static final String ERROR_SNAPSHOT_INTERVAL = "Snapshot interval out of [1, 60]: ";

    /**
     * Checks a timeout.
     *
     * @param timeout The timeout, in seconds.
     * @return The timeout.
     * @throws IllegalArgumentException If out of [{@value #LOWEST_TIMEOUT}, {@value #HIGHEST_TIMEOUT}] or NaN.
     */
    static double checkTimeout(double timeout)
    {
        if (Double.isNaN(timeout) || timeout < LOWEST_TIMEOUT || timeout > HIGHEST_TIMEOUT)
        {
            throw new IllegalArgumentException("Timeout out of [1, 60] s: " + timeout);
        }
        return timeout;
    }

    /**
     * Checks a game id.
     *
     * @param gameId The game id.
     * @return The game id.
     * @throws IllegalArgumentException If not a registry id of at most {@value #MAX_GAME_ID_LENGTH} characters.
     */
    static String checkGameId(String gameId)
    {
        if (!Names.isRegistryId(gameId) || gameId.length() > MAX_GAME_ID_LENGTH)
        {
            throw new IllegalArgumentException(ERROR_GAME_ID + gameId);
        }
        return gameId;
    }

    /**
     * Checks that a value is in a range.
     *
     * @param value The value.
     * @param lowest The lowest value.
     * @param highest The highest value.
     * @param error The error message.
     * @return The value.
     * @throws IllegalArgumentException If out of [{@code lowest}, {@code highest}].
     */
    private static int checkRange(int value, int lowest, int highest, String error)
    {
        if (value < lowest || value > highest)
        {
            throw new IllegalArgumentException(error + value);
        }
        return value;
    }

    /** Server name, trimmed. */
    private final String serverName;
    /** Game id. */
    private final String gameId;
    /** Game version. */
    private final int gameVersion;
    /** Extra content hash. */
    private int extraContentHash;
    /** Game message types. */
    private MessageTypes messageTypes = MessageTypes.NONE;
    /** Maximum number of players. */
    private int maxPlayers = DEFAULT_MAX_PLAYERS;
    /** Timeout, in seconds. */
    private double timeout = DEFAULT_TIMEOUT;
    /** Step rate, in Hz. */
    private int stepRate = DEFAULT_STEP_RATE;
    /** Snapshot interval, in ticks. */
    private int snapshotInterval = DEFAULT_SNAPSHOT_INTERVAL;

    /**
     * Creates a configuration with the default values.
     *
     * @param serverName The server name, 1 to {@value #MAX_NAME_LENGTH} characters after trimming, without control
     *            character.
     * @param gameId The game id, a registry id {@code namespace:name} of at most {@value #MAX_GAME_ID_LENGTH}
     *            characters.
     * @param gameVersion The game version.
     * @throws IllegalArgumentException If the server name or the game id is invalid ({@code null} included).
     */
    public ServerConfig(String serverName, String gameId, int gameVersion)
    {
        final String name = Names.validName(serverName);
        if (name == null)
        {
            throw new IllegalArgumentException(ERROR_NAME + serverName);
        }
        this.serverName = name;
        this.gameId = checkGameId(gameId);
        this.gameVersion = gameVersion;
    }

    /**
     * Creates a copy of a configuration.
     *
     * @param other The configuration to copy.
     */
    private ServerConfig(ServerConfig other)
    {
        serverName = other.serverName;
        gameId = other.gameId;
        gameVersion = other.gameVersion;
        extraContentHash = other.extraContentHash;
        messageTypes = other.messageTypes;
        maxPlayers = other.maxPlayers;
        timeout = other.timeout;
        stepRate = other.stepRate;
        snapshotInterval = other.snapshotInterval;
    }

    /**
     * Returns a copy with another extra content hash.
     *
     * @param value The extra content hash ({@code 0} by default).
     * @return The copy.
     */
    public ServerConfig withExtraContentHash(int value)
    {
        final ServerConfig copy = new ServerConfig(this);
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
    public ServerConfig withMessageTypes(MessageType<?>... types)
    {
        final ServerConfig copy = new ServerConfig(this);
        copy.messageTypes = MessageTypes.of(types);
        return copy;
    }

    /**
     * Returns a copy with another maximum number of players.
     *
     * @param value The maximum, in [{@value #LOWEST_MAX_PLAYERS}, {@value #HIGHEST_MAX_PLAYERS}], the host's own player
     *            included.
     * @return The copy.
     * @throws IllegalArgumentException If out of range.
     */
    public ServerConfig withMaxPlayers(int value)
    {
        final ServerConfig copy = new ServerConfig(this);
        copy.maxPlayers = checkRange(value, LOWEST_MAX_PLAYERS, HIGHEST_MAX_PLAYERS, ERROR_MAX_PLAYERS);
        return copy;
    }

    /**
     * Returns a copy with another timeout.
     *
     * @param value The time without any packet after which a connection ends with {@link DisconnectReason#TIMEOUT},
     *            in seconds, in [{@value #LOWEST_TIMEOUT}, {@value #HIGHEST_TIMEOUT}].
     * @return The copy.
     * @throws IllegalArgumentException If out of range or NaN.
     */
    public ServerConfig withTimeout(double value)
    {
        final ServerConfig copy = new ServerConfig(this);
        copy.timeout = checkTimeout(value);
        return copy;
    }

    /**
     * Returns a copy with another step rate.
     *
     * @param value The step rate, in Hz, in [{@value #LOWEST_STEP_RATE}, {@value #HIGHEST_STEP_RATE}].
     * @return The copy.
     * @throws IllegalArgumentException If out of range.
     */
    public ServerConfig withStepRate(int value)
    {
        final ServerConfig copy = new ServerConfig(this);
        copy.stepRate = checkRange(value, LOWEST_STEP_RATE, HIGHEST_STEP_RATE, ERROR_STEP_RATE);
        return copy;
    }

    /**
     * Returns a copy with another snapshot interval.
     *
     * @param value The snapshot interval, in ticks, in [{@value #LOWEST_SNAPSHOT_INTERVAL},
     *            {@value #HIGHEST_SNAPSHOT_INTERVAL}].
     * @return The copy.
     * @throws IllegalArgumentException If out of range.
     */
    public ServerConfig withSnapshotInterval(int value)
    {
        final ServerConfig copy = new ServerConfig(this);
        copy.snapshotInterval = checkRange(value,
                                           LOWEST_SNAPSHOT_INTERVAL,
                                           HIGHEST_SNAPSHOT_INTERVAL,
                                           ERROR_SNAPSHOT_INTERVAL);
        return copy;
    }

    /**
     * Returns the server name.
     *
     * @return The server name, trimmed.
     */
    public String getServerName()
    {
        return serverName;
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
     * Returns the number of game message types.
     *
     * @return The number of registered types.
     */
    public int getMessageTypeCount()
    {
        return messageTypes.size();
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
     * Returns the maximum number of players.
     *
     * @return The maximum, the host's own player included.
     */
    public int getMaxPlayers()
    {
        return maxPlayers;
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
     * Returns the step rate.
     *
     * @return The step rate, in Hz.
     */
    public int getStepRate()
    {
        return stepRate;
    }

    /**
     * Returns the snapshot interval.
     *
     * @return The snapshot interval, in ticks.
     */
    public int getSnapshotInterval()
    {
        return snapshotInterval;
    }
}
