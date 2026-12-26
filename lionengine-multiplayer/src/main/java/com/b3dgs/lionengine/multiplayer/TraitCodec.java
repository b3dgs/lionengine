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
import com.b3dgs.lionengine.network.NetWriter;

/**
 * Writes and reads the replicated value of one trait type, for the snapshots (REQ-MP-005, ADR-0038, ADR-0113).
 *
 * <p>
 * Registered with its trait type in a {@link ReplicatedTrait}. The server writes each replicated trait of each object
 * with {@link #write(Object, NetWriter)}; a client reads it back with {@link #read(NetReader, Object)} into the pooled
 * instance attached to its proxy, so that receiving allocates nothing. The codec chooses what is replicated: fields it
 * does not write keep on the client the value its factory or its systems gave them.
 * </p>
 *
 * <p>
 * Rules:
 * </p>
 * <ul>
 * <li>{@link #read(NetReader, Object)} reads exactly the bytes {@link #write(Object, NetWriter)} wrote, in the same
 * order: a client leaves its server with {@link com.b3dgs.lionengine.network.DisconnectReason#PROTOCOL_ERROR} when a
 * codec reads more or fewer bytes than were written for its trait, and logs the id of the trait.</li>
 * <li>The same values give the same bytes, so that the server skips unchanged traits in its deltas and a client checks
 * its predictions byte for byte (ADR-0115, ADR-0128): a codec that quantizes makes a prediction differ whenever the
 * quantization does.</li>
 * <li>A {@code double} is written exactly ({@link NetWriter#writeDouble(double)}) unless the game chooses to quantize
 * it.</li>
 * <li>A value the codec refuses (out of range, not finite) is reported with {@link NetReader#fail()}, never by an
 * exception: the client then leaves its server the same way, its world unchanged.</li>
 * <li>{@link #read(NetReader, Object)} changes the instance given only: a client reads each trait of a snapshot into an
 * instance outside its world first, to refuse the snapshot before the world changes (ADR-0520).</li>
 * <li>No state between calls: one instance serves every world, on both sides.</li>
 * </ul>
 *
 * <p>
 * Called on the runtime thread only, during {@link ServerWorld#update(double)} and {@link ClientWorld#update(double)}.
 * </p>
 *
 * @param <T> The trait class.
 * @since 11.0.0
 */
public interface TraitCodec<T>
{
    /**
     * Writes the replicated value of a trait.
     *
     * @param trait The trait of a replicated object (never {@code null}), only read.
     * @param writer The writer (never {@code null}), the bytes appended.
     */
    void write(T trait, NetWriter writer);

    /**
     * Reads the replicated value of a trait into an instance, the bytes of one {@link #write(Object, NetWriter)}.
     *
     * @param reader The reader (never {@code null}), positioned on the first byte of the trait.
     * @param trait The instance to fill (never {@code null}): the trait attached to the proxy, or the instance just
     *            added to it.
     */
    void read(NetReader reader, T trait);

    /**
     * Interpolates between two values of a trait, for the presentation of proxies between two snapshots (ADR-0038
     * section 5, ADR-0123).
     *
     * <p>
     * A client world calls it at each update for each proxy whose presentation tick lies strictly between two buffered
     * snapshots holding the trait, after reading the older value into {@code out}: the codec writes the fields it
     * interpolates, the others keep the older value. {@code from} and {@code to} are read from their reset state and
     * owned by the client world. By default nothing is interpolated: the method returns {@code false} and the older
     * value is shown until the presentation tick reaches the newer snapshot.
     * </p>
     *
     * @param from The older value (never {@code null}), only read.
     * @param to The newer value (never {@code null}), only read.
     * @param ratio The position between them, in {@code [0, 1]}: {@code 0} gives {@code from}, {@code 1} gives
     *            {@code to}.
     * @param out The instance receiving the interpolated value (never {@code null}).
     * @return {@code true} if {@code out} received the interpolated value, {@code false} if the codec does not
     *         interpolate.
     */
    default boolean interpolate(T from, T to, double ratio, T out)
    {
        return false;
    }
}
