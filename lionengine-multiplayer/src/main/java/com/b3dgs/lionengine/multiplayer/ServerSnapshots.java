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

import com.b3dgs.lionengine.network.MessageType;
import com.b3dgs.lionengine.network.NetWriter;
import com.b3dgs.lionengine.network.NetworkServer;
import com.b3dgs.lionengine.network.PlayerList;

/**
 * The snapshots of a server world: the capture of each snapshot tick into the history, then for each connected player
 * its relevant objects, its baseline, a complete or delta snapshot, and the snapshot limit; the acknowledgements of the
 * players move their baselines (REQ-MP-006, REQ-MP-012, ADR-0038 sections 3 and 11, ADR-0115).
 *
 * <p>
 * A snapshot larger than the limit is not sent to that player: it is counted, reported to the listener, and the player
 * keeps its baseline. The state of a player is created at its first snapshot (a warm-up cost) and given to the next
 * player once its player left; the steady state allocates nothing. Each snapshot starts with the acknowledgement of
 * the input frames of its player, the tick of the newest frame the server took from it (ADR-0118), then its input
 * lead, the smallest margin of the frames taken from it since its previous snapshot (ADR-0125), both after the world
 * epoch of the server world (ADR-0130).
 * </p>
 */
final class ServerSnapshots
{
    /** The session. */
    private final NetworkServer server;
    /** The message type of the snapshots. */
    private final MessageType<SnapshotMessage> snapshotType;
    /** The encoder of the captures. */
    private final SnapshotEncoder encoder;
    /** The world epoch. */
    private final int epoch;
    /** The captures kept. */
    private final SnapshotHistory history;
    /** The writer of the snapshot of a player. */
    private final SnapshotWriter writer = new SnapshotWriter();
    /** The state of each player that received a snapshot. */
    private final List<PlayerBaseline> players = new ArrayList<>();
    /** The relevance filter, {@code null} for every object. */
    private RelevanceFilter filter;
    /** The listener of the snapshots not sent, {@code null} if none. */
    private OversizedSnapshotListener listener;
    /** The snapshot limit, in fragments. */
    private int maxFragments = ServerWorld.DEFAULT_SNAPSHOT_FRAGMENTS;
    /** The snapshots not sent because they were too large. */
    private int oversized;
    /** The players whose snapshot of the current tick was too large, reported once every snapshot is sent. */
    private final int[] refusedPlayers;
    /** The size of these snapshots, in bytes. */
    private final int[] refusedSizes;
    /** The largest snapshot these players receive, in bytes. */
    private final int[] refusedLimits;
    /** The number of these players. */
    private int refusedCount;

    /**
     * Creates the snapshots of a server world.
     *
     * @param server The session.
     * @param schema The schema.
     * @param encoder The encoder of the captures.
     * @param epoch The world epoch of the server world, not negative.
     */
    ServerSnapshots(NetworkServer server, ReplicationSchema schema, SnapshotEncoder encoder, int epoch)
    {
        this.server = server;
        this.encoder = encoder;
        this.epoch = epoch;
        snapshotType = schema.getSnapshotType();
        history = new SnapshotHistory(server.getConfig().getSnapshotInterval());
        final int maxPlayers = server.getConfig().getMaxPlayers();
        refusedPlayers = new int[maxPlayers];
        refusedSizes = new int[maxPlayers];
        refusedLimits = new int[maxPlayers];
    }

    /**
     * Returns the captures kept.
     *
     * @return The captures.
     */
    SnapshotHistory getHistory()
    {
        return history;
    }

    /**
     * Sets the relevance filter.
     *
     * @param relevance The filter, {@code null} for every object.
     */
    void setFilter(RelevanceFilter relevance)
    {
        filter = relevance;
    }

    /**
     * Sets the listener of the snapshots not sent.
     *
     * @param oversizedListener The listener, {@code null} for none.
     */
    void setListener(OversizedSnapshotListener oversizedListener)
    {
        listener = oversizedListener;
    }

    /**
     * Sets the snapshot limit.
     *
     * @param fragments The fragments, in {@code [1, 255]}.
     */
    void setMaxFragments(int fragments)
    {
        maxFragments = fragments;
    }

    /**
     * Returns the snapshot limit.
     *
     * @return The fragments.
     */
    int getMaxFragments()
    {
        return maxFragments;
    }

    /**
     * Returns the snapshots not sent because they were too large.
     *
     * @return The count, one per player and snapshot.
     */
    int getOversized()
    {
        return oversized;
    }

    /**
     * Captures the replicated state of a snapshot tick and sends its snapshot to each connected player; nothing is
     * captured without player.
     *
     * @param tick The tick, a multiple of the snapshot interval.
     * @param inputs The inputs of the players, giving the acknowledgement of their frames and their input lead.
     * @throws IllegalArgumentException If a codec writes more than {@value SnapshotMessage#CAPACITY} bytes for one
     *             trait.
     */
    void send(int tick, ServerInputs inputs)
    {
        final PlayerList list = server.getPlayers();
        final int count = list.size();
        refusedCount = 0;
        if (count > 0)
        {
            final Capture capture = history.start(tick);
            encoder.capture(capture, tick);
            for (int i = 0; i < count; i++)
            {
                final int playerId = list.get(i).getId();
                sendTo(list, playerId, capture, inputs.getFrameAck(playerId), inputs.takeLead(playerId));
            }
            reportOversized(list, tick);
        }
    }

    /**
     * Reports the snapshots too large of the current tick, after the loop over the players: the listener may kick them.
     *
     * @param list The connected players.
     * @param tick The tick of the snapshots.
     */
    private void reportOversized(PlayerList list, int tick)
    {
        for (int i = 0; listener != null && i < refusedCount; i++)
        {
            if (list.has(refusedPlayers[i]))
            {
                listener.onOversizedSnapshot(refusedPlayers[i], tick, refusedSizes[i], refusedLimits[i]);
            }
        }
    }

    /**
     * Takes the snapshot acknowledgement of a player.
     *
     * @param playerId The player id.
     * @param tick The tick of the newest snapshot it applied, or {@link PlayerBaseline#NONE} for a reset.
     */
    void acknowledge(int playerId, int tick)
    {
        final PlayerBaseline player = find(playerId);
        if (player != null)
        {
            player.acknowledge(tick, history);
        }
    }

    /**
     * Returns the state of a player.
     *
     * @param playerId The player id.
     * @return The state, or {@code null} if the player received no snapshot.
     */
    PlayerBaseline find(int playerId)
    {
        PlayerBaseline found = null;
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
     * Sends the snapshot of a capture to a player, or records it too large.
     *
     * @param list The connected players.
     * @param playerId The player id.
     * @param capture The capture.
     * @param frameAck The tick of the newest frame taken from the player, or {@link PlayerBaseline#NONE}.
     * @param lead The input lead of the player, or {@link SnapshotMessage#NO_LEAD}.
     */
    private void sendTo(PlayerList list, int playerId, Capture capture, int frameAck, int lead)
    {
        final PlayerBaseline player = stateOf(list, playerId);
        final int tick = capture.getTick();
        final int slot = history.slotOf(tick);
        final long[] relevant = relevance(player, slot, capture, playerId);
        final Capture baseline = player.findBaseline(history, tick);
        final int body;
        if (baseline == null)
        {
            body = writer.writeComplete(capture, relevant);
        }
        else
        {
            final long[] baseRelevant = player.getRelevance(history.slotOf(baseline.getTick()));
            body = writer.writeDelta(capture, relevant, baseline, baseRelevant);
        }
        writer.getMessage().setEpoch(epoch);
        writer.getMessage().setFrameAck(frameAck);
        writer.getMessage().setLead(lead);
        final int size = body
                         + NetWriter.varIntBytes(epoch)
                         + NetWriter.varIntBytes(frameAck + 1)
                         + NetWriter.varIntBytes(SnapshotMessage.encodeLead(lead));
        final int maxSize = server.getMaxFragmentedSize(playerId, maxFragments);
        if (size <= maxSize)
        {
            server.send(playerId, snapshotType, writer.getMessage());
            player.setSent(slot, tick);
        }
        else
        {
            player.setSent(slot, PlayerBaseline.NONE);
            oversized++;
            refusedPlayers[refusedCount] = playerId;
            refusedSizes[refusedCount] = size;
            refusedLimits[refusedCount] = maxSize;
            refusedCount++;
        }
    }

    /**
     * Computes the relevance of the objects of a capture to a player.
     *
     * @param player The state of the player.
     * @param slot The slot of the capture.
     * @param capture The capture.
     * @param playerId The player id.
     * @return The relevance bits, kept for the deltas against this capture.
     */
    private long[] relevance(PlayerBaseline player, int slot, Capture capture, int playerId)
    {
        final int count = capture.getCount();
        final long[] bits = player.clearRelevance(slot, count);
        for (int i = 0; i < count; i++)
        {
            if (filter == null || filter.isRelevant(playerId, capture.getObject(i)))
            {
                PlayerBaseline.set(bits, i);
            }
        }
        return bits;
    }

    /**
     * Returns the state of a connected player: its own, the state of a player that left, or a new one.
     *
     * @param list The connected players.
     * @param playerId The player id.
     * @return The state.
     */
    private PlayerBaseline stateOf(PlayerList list, int playerId)
    {
        PlayerBaseline state = find(playerId);
        for (int i = 0; state == null && i < players.size(); i++)
        {
            final PlayerBaseline player = players.get(i);
            if (!list.has(player.getPlayerId()))
            {
                player.reset(playerId);
                state = player;
            }
        }
        if (state == null)
        {
            state = new PlayerBaseline(playerId);
            players.add(state);
        }
        return state;
    }
}
