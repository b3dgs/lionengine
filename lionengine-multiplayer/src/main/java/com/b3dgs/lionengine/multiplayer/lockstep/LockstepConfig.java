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
package com.b3dgs.lionengine.multiplayer.lockstep;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.CRC32;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.multiplayer.InputFrame;
import com.b3dgs.lionengine.network.ClientConfig;
import com.b3dgs.lionengine.network.Delivery;
import com.b3dgs.lionengine.network.MessageType;
import com.b3dgs.lionengine.network.ServerConfig;

/**
 * What the machines of a lockstep session agree on before they meet (REQ-MP-016, ADR-0562): the actions sent and the
 * input delay. {@link #configure(ServerConfig, MessageType...)} and {@link #configure(ClientConfig, MessageType...)}
 * put it in the content checked when a player joins: a machine with another one is refused. Immutable.
 *
 * @since 11.0.0
 */
public final class LockstepConfig
{
    /** Default input delay, in steps: a local network at 60 steps per second. */
    public static final int DEFAULT_INPUT_DELAY = 4;
    /** Longest input delay, in steps. */
    public static final int MAX_INPUT_DELAY = 32;
    /** Largest command, in bytes. */
    public static final int MAX_COMMAND_BYTES = 510;
    /** Largest commands of a player in a step, in bytes, their sizes included. */
    static final int STEP_COMMAND_BYTES = MAX_COMMAND_BYTES + 2;
    /** Id of the message that starts a match. */
    private static final String MATCH_TYPE_ID = "lionengine:lockstep-match";
    /** Id of the message of a client. */
    private static final String CLIENT_TYPE_ID = "lionengine:lockstep-player";
    /** Id of the message of the server. */
    private static final String SERVER_TYPE_ID = "lionengine:lockstep-steps";
    /** Types of this package. */
    private static final int TYPES = 3;

    /** The actions, unmodifiable. */
    private final List<Action> actions;
    /** The input delay, in steps. */
    private final int inputDelay;
    /** The message that starts a match. */
    private final MessageType<LockstepMatch> matchType;
    /** The message of a client. */
    private final MessageType<ClientMessage> clientType;
    /** The message of the server. */
    private final MessageType<ServerMessage> serverType;

    /**
     * Creates a configuration with the default input delay.
     *
     * @param actions The actions of a player that the simulation reads (never {@code null}): those of the interface,
     *            which only move the view of one player, stay out. Empty for a game of commands alone.
     * @throws IllegalArgumentException If the actions are refused by {@link InputFrame#InputFrame(List)}.
     */
    public LockstepConfig(List<Action> actions)
    {
        this(new InputFrame(actions).getActions(), DEFAULT_INPUT_DELAY);
    }

    /**
     * Creates a configuration.
     *
     * @param actions The actions, checked and unmodifiable.
     * @param inputDelay The input delay, in steps.
     */
    private LockstepConfig(List<Action> actions, int inputDelay)
    {
        this.actions = actions;
        this.inputDelay = inputDelay;
        matchType = new MessageType<>(MATCH_TYPE_ID, Delivery.RELIABLE, new MatchCodec());
        clientType = new MessageType<>(CLIENT_TYPE_ID, Delivery.UNRELIABLE_FRAGMENTED, new ClientCodec(actions));
        serverType = new MessageType<>(SERVER_TYPE_ID, Delivery.UNRELIABLE_FRAGMENTED, new ServerCodec(actions));
    }

    /**
     * Returns this configuration with another input delay: the time between what a player does and the step that
     * applies it, on every machine at once.
     *
     * <p>
     * Too short, the game stops and starts, waiting for the slowest player; too long, it answers late. A step reaches
     * the others in time when the delay is at least the time from the farthest player to the server and back to the
     * next one, in steps, plus three. A game of units, at 20 steps per second, hides a delay of 4 steps behind the
     * answer of a unit to its order.
     * </p>
     *
     * @param steps The delay, in steps, in {@code [1, }{@value #MAX_INPUT_DELAY}{@code ]}.
     * @return The configuration.
     * @throws IllegalArgumentException If out of range.
     */
    public LockstepConfig withInputDelay(int steps)
    {
        if (steps < 1 || steps > MAX_INPUT_DELAY)
        {
            throw new IllegalArgumentException("Input delay out of [1, " + MAX_INPUT_DELAY + "]: " + steps);
        }
        return new LockstepConfig(actions, steps);
    }

    /**
     * Returns the actions sent.
     *
     * @return The actions, unmodifiable.
     */
    public List<Action> getActions()
    {
        return actions;
    }

    /**
     * Returns the input delay.
     *
     * @return The delay, in steps.
     */
    public int getInputDelay()
    {
        return inputDelay;
    }

    /**
     * Returns the configuration of a lockstep server.
     *
     * @param config The configuration of the session (never {@code null}); its extra content hash and its message types
     *            are replaced.
     * @param gameTypes The message types of the game, for its lobby, the same on the clients.
     * @return The configuration to create the server with.
     * @throws IllegalArgumentException If an argument is {@code null} or a type is refused.
     */
    public ServerConfig configure(ServerConfig config, MessageType<?>... gameTypes)
    {
        Checks.notNull(config, "Server configuration");
        return config.withExtraContentHash(hash()).withMessageTypes(withTypes(gameTypes));
    }

    /**
     * Returns the configuration of a lockstep client.
     *
     * @param config The configuration of the session (never {@code null}); its extra content hash and its message types
     *            are replaced.
     * @param gameTypes The message types of the game, the same as those of the server.
     * @return The configuration to create the client with.
     * @throws IllegalArgumentException If an argument is {@code null} or a type is refused.
     */
    public ClientConfig configure(ClientConfig config, MessageType<?>... gameTypes)
    {
        Checks.notNull(config, "Client configuration");
        return config.withExtraContentHash(hash()).withMessageTypes(withTypes(gameTypes));
    }

    /**
     * Returns the message that starts a match.
     *
     * @return The type.
     */
    MessageType<LockstepMatch> getMatchType()
    {
        return matchType;
    }

    /**
     * Returns the message of a client.
     *
     * @return The type.
     */
    MessageType<ClientMessage> getClientType()
    {
        return clientType;
    }

    /**
     * Returns the message of the server.
     *
     * @return The type.
     */
    MessageType<ServerMessage> getServerType()
    {
        return serverType;
    }

    /**
     * Sums up the actions and the delay.
     *
     * @return The hash.
     */
    private int hash()
    {
        final StringBuilder text = new StringBuilder().append(inputDelay);
        for (final Action action : actions)
        {
            text.append('\n').append(action.id()).append(' ').append(action.kind()).append(' ').append(action.name());
        }
        final CRC32 crc = new CRC32();
        crc.update(text.toString().getBytes(StandardCharsets.UTF_8));
        return (int) crc.getValue();
    }

    /**
     * Adds the types of this package before those of the game.
     *
     * @param gameTypes The types of the game.
     * @return All the types.
     */
    private MessageType<?>[] withTypes(MessageType<?>[] gameTypes)
    {
        Checks.notNull(gameTypes, "Game message types");
        final List<MessageType<?>> types = new ArrayList<>(gameTypes.length + TYPES);
        types.add(matchType);
        types.add(clientType);
        types.add(serverType);
        for (final MessageType<?> type : gameTypes)
        {
            types.add(type);
        }
        return types.toArray(new MessageType<?>[0]);
    }
}
