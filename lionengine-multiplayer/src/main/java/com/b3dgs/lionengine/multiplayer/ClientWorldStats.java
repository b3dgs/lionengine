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

/**
 * Measurements of a client world, read at any time without allocation: how often its prediction was wrong, how its
 * client tick was paced and which snapshots were dropped (REQ-MP-008, REQ-MP-010, REQ-MP-011, REQ-MP-015, ADR-0474).
 *
 * <p>
 * One instance per client world, updated in place by {@link ClientWorld#update(double)} and given by
 * {@link ClientWorld#getStats()}: a debug overlay or a test reads it, a game does not need it to play. Every count is
 * since the creation of the client world. The measurements of the connection (round trip, loss, rates) are those of
 * {@link com.b3dgs.lionengine.network.ConnectionStats}.
 * </p>
 *
 * <ul>
 * <li>Prediction: a snapshot whose predicted objects differ from the state recorded at its tick is a correction,
 * followed by a replay; one whose tick is not in the prediction history is a snap, taken without replay.</li>
 * <li>Tick alignment: the input lead the server reported last, the updates that ran two world ticks or none, and the
 * jumps of the client tick.</li>
 * <li>Snapshots: the deltas without their baseline, and the snapshots of another world epoch.</li>
 * </ul>
 *
 * @since 11.0.0
 */
public final class ClientWorldStats
{
    /** The input lead before the server reported one. */
    public static final int NO_LEAD = SnapshotMessage.NO_LEAD;

    /** The snapshots whose prediction was wrong. */
    private int corrections;
    /** The snapshots taken without replay. */
    private int snaps;
    /** The input lead of the newest snapshot that carried one. */
    private int inputLead = NO_LEAD;
    /** The updates that ran two ticks. */
    private int doubleUpdates;
    /** The updates that ran no tick. */
    private int skippedUpdates;
    /** The jumps of the client tick. */
    private int jumps;
    /** The deltas dropped because their baseline is not kept. */
    private int droppedSnapshots;
    /** The snapshots of another world epoch, dropped. */
    private int foreignSnapshots;

    /**
     * Creates empty measurements.
     */
    ClientWorldStats()
    {
        super();
    }

    /**
     * Returns the corrections of the prediction: the snapshots whose predicted objects differed from the state recorded
     * at their tick, each followed by a replay.
     *
     * @return The count since the creation.
     */
    public int getCorrections()
    {
        return corrections;
    }

    /**
     * Returns the snaps of the prediction: the snapshots holding a predicted object whose tick was not in the
     * prediction history, taken without replay (the first snapshot after a start or a jump of the client tick, a client
     * tick behind the snapshot, or a snapshot older than the history).
     *
     * @return The count since the creation.
     */
    public int getSnaps()
    {
        return snaps;
    }

    /**
     * Returns the input lead the server reported last: the smallest margin, in ticks, by which the frames of this
     * client it took between two snapshots arrived before their tick ran.
     *
     * @return The lead of the newest snapshot received that carried one ({@code 0} for a frame applied at once,
     *         negative for a late one, at most {@code 63}), or {@link #NO_LEAD} before any.
     */
    public int getInputLead()
    {
        return inputLead;
    }

    /**
     * Returns the updates that ran two world ticks to bring the frames of this client earlier.
     *
     * @return The count since the creation.
     */
    public int getDoubleUpdates()
    {
        return doubleUpdates;
    }

    /**
     * Returns the updates that ran no world tick to bring the frames of this client later.
     *
     * @return The count since the creation.
     */
    public int getSkippedUpdates()
    {
        return skippedUpdates;
    }

    /**
     * Returns the jumps of the client tick, more than {@code 60} ticks away from its destination.
     *
     * @return The count since the creation.
     */
    public int getJumps()
    {
        return jumps;
    }

    /**
     * Returns the delta snapshots dropped because their baseline was not among the snapshots the client world applied
     * (a delta meant for a previous client world on the same session, for example); a reset follows each.
     *
     * @return The count since the creation.
     */
    public int getDroppedSnapshots()
    {
        return droppedSnapshots;
    }

    /**
     * Returns the snapshots dropped because they carried another world epoch than the one of the client world:
     * snapshots of the previous server world of the session, arriving after a level change.
     *
     * @return The count since the creation.
     */
    public int getForeignSnapshots()
    {
        return foreignSnapshots;
    }

    /**
     * Counts a correction of the prediction.
     */
    void correct()
    {
        corrections++;
    }

    /**
     * Counts a snap of the prediction.
     */
    void snap()
    {
        snaps++;
    }

    /**
     * Records the input lead reported by the server.
     *
     * @param lead The lead, in ticks.
     */
    void setInputLead(int lead)
    {
        inputLead = lead;
    }

    /**
     * Counts an update of two world ticks.
     */
    void updateTwice()
    {
        doubleUpdates++;
    }

    /**
     * Counts an update without world tick.
     */
    void skipUpdate()
    {
        skippedUpdates++;
    }

    /**
     * Counts a jump of the client tick.
     */
    void jump()
    {
        jumps++;
    }

    /**
     * Counts a delta dropped without its baseline.
     */
    void dropSnapshot()
    {
        droppedSnapshots++;
    }

    /**
     * Counts a snapshot dropped for its world epoch.
     */
    void dropForeign()
    {
        foreignSnapshots++;
    }
}
