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

import java.util.Arrays;

/**
 * The snapshot state of one player on the server: which of the kept captures it was sent, which objects of each were
 * relevant to it, and its baseline, the last snapshot it acknowledged (REQ-MP-006, REQ-MP-012, ADR-0115).
 *
 * <p>
 * The baseline only moves forward, to a tick kept in the history that this player was sent; an acknowledgement of
 * another tick is ignored, and a reset forgets the baseline so that the next snapshot is complete. The relevance of
 * the objects of a capture is a bit set over their indices, grown at a larger capture (a warm-up cost).
 * </p>
 */
final class PlayerBaseline
{
    /** No tick. */
    static final int NONE = -1;

    /** Bits of a word of a bit set. */
    private static final int WORD_BITS = 64;
    /** Shift from a bit index to its word. */
    private static final int WORD_SHIFT = 6;

    /**
     * Tells whether a bit is set.
     *
     * @param bits The bit set.
     * @param index The bit index, within the bits.
     * @return {@code true} if set.
     */
    static boolean isSet(long[] bits, int index)
    {
        return (bits[index >>> WORD_SHIFT] & 1L << index) != 0L;
    }

    /**
     * Sets a bit.
     *
     * @param bits The bit set.
     * @param index The bit index, within the bits.
     */
    static void set(long[] bits, int index)
    {
        bits[index >>> WORD_SHIFT] |= 1L << index;
    }

    /** The relevance of the objects of the capture of each slot. */
    private final long[][] relevance = new long[SnapshotHistory.SIZE][];
    /** The tick sent in each slot, {@link #NONE} if not sent. */
    private final int[] sent = new int[SnapshotHistory.SIZE];
    /** The player id, {@code 0} if unused. */
    private int playerId;
    /** The tick of the baseline, {@link #NONE} if none. */
    private int baseline = NONE;

    /**
     * Creates the state of a player.
     *
     * @param playerId The player id.
     */
    PlayerBaseline(int playerId)
    {
        reset(playerId);
    }

    /**
     * Gives the state to a player, forgetting everything.
     *
     * @param id The player id.
     */
    void reset(int id)
    {
        playerId = id;
        baseline = NONE;
        Arrays.fill(sent, NONE);
    }

    /**
     * Returns the player id.
     *
     * @return The player id.
     */
    int getPlayerId()
    {
        return playerId;
    }

    /**
     * Returns the relevance bits of a slot, cleared, for a capture of a number of objects.
     *
     * @param slot The slot.
     * @param count The number of objects of the capture.
     * @return The bit set, at least {@code count} bits, all clear.
     */
    long[] clearRelevance(int slot, int count)
    {
        final int words = (count + WORD_BITS - 1) >>> WORD_SHIFT;
        long[] bits = relevance[slot];
        if (bits == null || bits.length < words)
        {
            bits = new long[Math.max(words, 1)];
            relevance[slot] = bits;
        }
        else
        {
            Arrays.fill(bits, 0, words, 0L);
        }
        return bits;
    }

    /**
     * Returns the relevance bits of a slot.
     *
     * @param slot The slot.
     * @return The bit set, as last computed.
     */
    long[] getRelevance(int slot)
    {
        return relevance[slot];
    }

    /**
     * Records whether the snapshot of a slot was sent.
     *
     * @param slot The slot.
     * @param tick The tick sent, or {@link #NONE} if not sent.
     */
    void setSent(int slot, int tick)
    {
        sent[slot] = tick;
    }

    /**
     * Takes an acknowledgement of the player.
     *
     * @param tick The tick of the newest snapshot it applied, or {@link #NONE} for a reset.
     * @param history The history.
     */
    void acknowledge(int tick, SnapshotHistory history)
    {
        if (tick == NONE)
        {
            baseline = NONE;
        }
        else if (tick > baseline && history.find(tick) != null && sent[history.slotOf(tick)] == tick)
        {
            baseline = tick;
        }
    }

    /**
     * Returns the capture of the baseline, if still kept.
     *
     * @param history The history.
     * @param current The tick of the current capture.
     * @return The capture, or {@code null} for a complete snapshot (no baseline, or no longer kept).
     */
    Capture findBaseline(SnapshotHistory history, int current)
    {
        Capture found = null;
        if (baseline != NONE && baseline < current)
        {
            found = history.find(baseline);
        }
        if (found == null)
        {
            baseline = NONE;
        }
        return found;
    }

    /**
     * Returns the tick of the baseline.
     *
     * @return The tick, or {@link #NONE} if none.
     */
    int getBaseline()
    {
        return baseline;
    }
}
