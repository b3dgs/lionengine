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
package com.b3dgs.lionengine.multiplayer;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.network.MessageListener;
import com.b3dgs.lionengine.network.PlayerList;

/**
 * The inputs of the players of a server world: the listener of the messages of the clients, which gives their snapshot
 * acknowledgements to the snapshots and their frames to the input of each player, and the application of the frames
 * at each tick (REQ-MP-006, REQ-MP-009, ADR-0118).
 *
 * <p>
 * The input of a player is created when the player first appears among the connected players (its first message, a
 * call to {@link #inputOf(int)} or the next tick applied), at rest until its first frame; at the tick it is no longer
 * connected, every action down is released, and it is forgotten at the start of the next update. Creating the input of
 * a player allocates (a warm-up cost per join); the steady state allocates nothing.
 * </p>
 */
final class ServerInputs implements MessageListener<InputMessage>
{
    /** The connected players. */
    private final PlayerList list;
    /** The layout of the frames. */
    private final InputLayout layout;
    /** The bindings of the states: the actions of the layout, without codes. */
    private final Bindings bindings;
    /** The snapshots, receiving the acknowledgements. */
    private final ServerSnapshots snapshots;
    /** The inputs of the players. */
    private final List<PlayerInput> players = new ArrayList<>();
    /** The frames dropped by the players forgotten. */
    private int droppedBefore;
    /** The tick about to run. */
    private int tick;

    /**
     * Creates the inputs of a server world.
     *
     * @param list The connected players of the session.
     * @param layout The layout of the frames.
     * @param snapshots The snapshots.
     */
    ServerInputs(PlayerList list, InputLayout layout, ServerSnapshots snapshots)
    {
        this.list = list;
        this.layout = layout;
        this.snapshots = snapshots;
        bindings = layout.createBindings();
    }

    /**
     * Starts the update of a tick: forgets the players released at the previous tick.
     *
     * @param current The tick about to run.
     */
    void begin(int current)
    {
        tick = current;
        for (int i = players.size() - 1; i >= 0; i--)
        {
            if (players.get(i).isReleased())
            {
                droppedBefore += players.remove(i).getDropped();
            }
        }
    }

    @Override
    public void onMessage(int senderId, InputMessage message)
    {
        snapshots.acknowledge(senderId, message.getAck());
        final PlayerInput player = findConnected(senderId);
        if (player != null)
        {
            player.take(message, tick);
        }
    }

    /**
     * Applies the frame of the current tick to each player, and the release of each player no longer connected.
     */
    void apply()
    {
        for (int i = 0; i < list.size(); i++)
        {
            findConnected(list.get(i).getId());
        }
        for (int i = 0; i < players.size(); i++)
        {
            final PlayerInput player = players.get(i);
            if (list.has(player.getPlayerId()))
            {
                player.apply(tick);
            }
            else if (!player.isReleased())
            {
                player.release(tick);
            }
        }
    }

    /**
     * Returns the input state of a player.
     *
     * @param playerId The player id.
     * @return The state.
     * @throws IllegalArgumentException If the player is not connected and was not released at this tick.
     */
    InputState inputOf(int playerId)
    {
        return checked(playerId).getState();
    }

    /**
     * Returns the tick about to run, or run last.
     *
     * @return The tick.
     */
    int getTick()
    {
        return tick;
    }

    /**
     * Returns the tick a player saw when it made its input of the current tick.
     *
     * @param playerId The player.
     * @return The tick, as its client told it, or {@link ServerWorld#NO_VIEW} if unknown.
     * @throws IllegalArgumentException If the player has no input.
     */
    double viewOf(int playerId)
    {
        return checked(playerId).getView();
    }

    /**
     * Returns the frame applied to a player at the current tick.
     *
     * @param playerId The player id.
     * @return The frame.
     * @throws IllegalArgumentException If the player is not connected and was not released at this tick.
     */
    InputFrame frameOf(int playerId)
    {
        return checked(playerId).getApplied();
    }

    /**
     * Returns the tick of the newest frame taken from a player: the acknowledgement of its frames.
     *
     * @param playerId The player id.
     * @return The tick, or {@link PlayerInput#NONE} if none.
     */
    int getFrameAck(int playerId)
    {
        final PlayerInput player = find(playerId);
        int ack = PlayerInput.NONE;
        if (player != null)
        {
            ack = player.getNewest();
        }
        return ack;
    }

    /**
     * Takes the input lead of a player measured since its previous snapshot, and starts a new measure.
     *
     * @param playerId The player id.
     * @return The smallest margin of the frames taken from the player since the previous call, or
     *         {@link SnapshotMessage#NO_LEAD} if none.
     */
    int takeLead(int playerId)
    {
        final PlayerInput player = find(playerId);
        int lead = SnapshotMessage.NO_LEAD;
        if (player != null)
        {
            lead = player.takeLead();
        }
        return lead;
    }

    /**
     * Returns the frames dropped because too far ahead.
     *
     * @return The count since the creation, repeats included.
     */
    int getDropped()
    {
        int count = droppedBefore;
        for (int i = 0; i < players.size(); i++)
        {
            count += players.get(i).getDropped();
        }
        return count;
    }

    /**
     * Returns the input of a player.
     *
     * @param playerId The player id.
     * @return The input, or {@code null} if none.
     */
    PlayerInput find(int playerId)
    {
        PlayerInput found = null;
        for (int i = 0; found == null && i < players.size(); i++)
        {
            if (players.get(i).getPlayerId() == playerId)
            {
                found = players.get(i);
            }
        }
        return found;
    }

    /**
     * Returns the input of a player, created if the player is connected.
     *
     * @param playerId The player id.
     * @return The input, or {@code null} if none and the player is not connected.
     */
    private PlayerInput findConnected(int playerId)
    {
        PlayerInput player = find(playerId);
        if (player == null && list.has(playerId))
        {
            player = new PlayerInput(playerId, layout, bindings);
            players.add(player);
        }
        return player;
    }

    /**
     * Returns the input of a player that has one.
     *
     * @param playerId The player id.
     * @return The input.
     * @throws IllegalArgumentException If none.
     */
    private PlayerInput checked(int playerId)
    {
        final PlayerInput player = findConnected(playerId);
        if (player == null)
        {
            throw new IllegalArgumentException("No input for player " + playerId);
        }
        return player;
    }
}
