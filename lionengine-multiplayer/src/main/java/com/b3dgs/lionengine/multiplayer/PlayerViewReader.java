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

import com.b3dgs.lionengine.network.NetReader;

/**
 * Reads a replicated trait as a player saw it: the lag compensation of a server world, created by
 * {@link ServerWorld#createViewReader(ReplicatedTrait)} (REQ-MP-018, REQ-MP-019, ADR-0563).
 *
 * <p>
 * A client shows the proxies in the past ({@link ClientWorld#getPresentationTick()}), and its input reaches the server
 * later still: a player who aims at a target on its screen would miss the target of the server, already further. During
 * the update of a tick, {@link #read(int, long, Object)} gives the value the trait had on the screen of a player when
 * it made the input the server applies at this tick ({@link ServerWorld#getViewTick(int)}): decoded from the snapshots
 * the server kept, and interpolated by the codec like {@link ClientWorld} does. A system that tests a shot reads the
 * targets with it, tests the shot against these values, then applies the damage to the present objects. The world never
 * goes back: only the value given is written.
 * </p>
 *
 * <p>
 * The value is the one of the server at that tick. It may differ from the screen of the player by the rounding of the
 * tick ({@code 1/256} of a tick at most), after a lost snapshot (the client interpolated between two snapshots further
 * apart) and when the view is older than the longest rewind ({@link ServerWorld#setMaxRewind(double)}). The relevance
 * filter is not applied: an object hidden from the player is read all the same.
 * </p>
 *
 * <p>
 * Create one reader per trait and per system, at the creation of the system: reading allocates nothing after a warm-up.
 * Runtime thread only.
 * </p>
 *
 * @param <T> The trait class.
 * @since 11.0.0
 */
public final class PlayerViewReader<T>
{
    /** Initial capacity of the readers, in bytes. */
    private static final int INITIAL_BYTES = 256;

    /** The replicated trait. */
    private final ReplicatedTrait<T> trait;
    /** Its rank in the schema. */
    private final int rank;
    /** The views. */
    private final ServerViews views;
    /** The older value of an interpolation. */
    private final T from;
    /** The newer value of an interpolation. */
    private final T to;
    /** The reader of a value. */
    private NetReader reader = new NetReader(INITIAL_BYTES);

    /**
     * Creates a reader.
     *
     * @param trait The replicated trait.
     * @param rank Its rank in the schema.
     * @param views The views.
     */
    PlayerViewReader(ReplicatedTrait<T> trait, int rank, ServerViews views)
    {
        this.trait = trait;
        this.rank = rank;
        this.views = views;
        from = trait.type().create();
        to = trait.type().create();
    }

    /**
     * Reads the trait of an object as a player saw it when it made the input of the current tick.
     *
     * <p>
     * Returns {@code false}, {@code out} unchanged, when the present value is the right one: no view for this player
     * ({@link ServerWorld#getViewTick(int)}), an object this player predicts (it saw its present state), an object not
     * alive or not replicated, or one without this trait in every snapshot from the view on. An object or a trait that
     * appeared after the view has the value of the first snapshot holding it, as on the client.
     * </p>
     *
     * @param playerId The id of a connected player, or of a player that left during the last update.
     * @param objectId The object, in the world of the server.
     * @param out The instance receiving the value (never {@code null}), reset first; not a trait of the world, which it
     *            would move to the past. The fields the codec does not write keep their reset value.
     * @return {@code true} if {@code out} received the value, {@code false} if the present value is to be used.
     * @throws IllegalArgumentException If the player is not connected and did not leave during the last update.
     * @throws IllegalStateException If the codec reads the trait back wrongly.
     */
    public boolean read(int playerId, long objectId, T out)
    {
        final double tick = views.getTick(playerId);
        final int networkId = views.getNetworkId(playerId, objectId);
        return tick >= 0.0 && networkId != 0 && read(tick, networkId, out);
    }

    /**
     * Reads the trait at a tick.
     *
     * @param tick The tick, between the oldest and the newest capture.
     * @param networkId The network id of the object.
     * @param out The instance receiving the value.
     * @return {@code true} if read.
     */
    private boolean read(double tick, int networkId, T out)
    {
        final SnapshotHistory history = views.getHistory();
        final int interval = history.getInterval();
        final int before = (int) tick / interval * interval;
        final Capture older = history.find(before);
        final int entry = older.findEntry(networkId, rank);
        final boolean found;
        if (entry == Capture.NO_ENTRY)
        {
            found = readLater(before + interval, networkId, out);
        }
        else
        {
            found = true;
            decode(older, entry, out);
            if (tick > before)
            {
                interpolate(older, entry, (tick - before) / interval, networkId, out);
            }
        }
        return found;
    }

    /**
     * Interpolates between a capture and the next one, if it holds the trait.
     *
     * @param older The older capture.
     * @param entry The entry of the trait in it.
     * @param ratio The ratio.
     * @param networkId The network id of the object.
     * @param out The instance, holding the older value.
     */
    private void interpolate(Capture older, int entry, double ratio, int networkId, T out)
    {
        final SnapshotHistory history = views.getHistory();
        final Capture newer = history.find(older.getTick() + history.getInterval());
        final int next = newer.findEntry(networkId, rank);
        if (next != Capture.NO_ENTRY)
        {
            decode(older, entry, from);
            decode(newer, next, to);
            trait.codec().interpolate(from, to, ratio, out);
        }
    }

    /**
     * Reads the trait from the first capture holding it.
     *
     * @param first The tick of the first capture to look at.
     * @param networkId The network id of the object.
     * @param out The instance receiving the value.
     * @return {@code true} if a capture holds it.
     */
    private boolean readLater(int first, int networkId, T out)
    {
        final SnapshotHistory history = views.getHistory();
        boolean found = false;
        for (int tick = first; !found && tick <= history.getNewest(); tick += history.getInterval())
        {
            final Capture later = history.find(tick);
            final int entry = later.findEntry(networkId, rank);
            if (entry != Capture.NO_ENTRY)
            {
                decode(later, entry, out);
                found = true;
            }
        }
        return found;
    }

    /**
     * Decodes an entry of a capture into an instance, from its reset state.
     *
     * @param capture The capture.
     * @param entry The entry.
     * @param into The instance.
     * @throws IllegalStateException If the codec read more or fewer bytes, or refused the value.
     */
    private void decode(Capture capture, int entry, T into)
    {
        reader = capture.load(entry, reader);
        trait.type().reset(into);
        trait.codec().read(reader, into);
        if (reader.hasFailed() || reader.getRemaining() != 0)
        {
            throw new IllegalStateException("Codec of " + trait.id() + " read back a trait wrongly");
        }
    }
}
