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

import java.util.function.Consumer;

import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;

/**
 * The bytes of snapshots built by hand for the tests: the layout of {@link SnapshotMessage} written with a
 * {@link NetWriter}, and the invalid snapshots a client world must refuse (ADR-0113).
 */
final class SnapshotBytes
{
    /** A server tick above those of the join steps. */
    static final int TICK = 1_000_000;
    /** A kind byte that is neither the complete nor the delta kind. */
    static final int OTHER_KIND = 2;

    /**
     * The invalid snapshots, for a schema of two object types and six replicated traits.
     */
    enum Invalid
    {
        /** The kind byte is unknown. */
        KIND(writer -> header(writer, OTHER_KIND, 0)),
        /** The header holds only the kind byte. */
        HEADER(writer -> writer.writeByte(SnapshotMessage.COMPLETE)),
        /** The count is larger than the bytes allow. */
        COUNT(writer -> header(writer, SnapshotMessage.COMPLETE, 1000)),
        /** The network id is {@code 0}. */
        ZERO_ID(writer ->
        {
            header(writer, SnapshotMessage.COMPLETE, 1);
            object(writer, 0, 0, 0, 0L);
        }),
        /** The network ids do not ascend. */
        NOT_ASCENDING(writer ->
        {
            header(writer, SnapshotMessage.COMPLETE, 2);
            object(writer, 2, 0, 0, 0L);
            object(writer, 2, 0, 0, 0L);
        }),
        /** The network id is {@link Integer#MAX_VALUE}. */
        MAX_ID(writer ->
        {
            header(writer, SnapshotMessage.COMPLETE, 1);
            object(writer, Integer.MAX_VALUE, 0, 0, 0L);
        }),
        /** The object type rank is out of range. */
        TYPE_RANK(writer ->
        {
            header(writer, SnapshotMessage.COMPLETE, 1);
            object(writer, 1, 2, 0, 0L);
        }),
        /** The owner is negative. */
        NEGATIVE_OWNER(writer ->
        {
            header(writer, SnapshotMessage.COMPLETE, 1);
            object(writer, 1, 0, -1, 0L);
        }),
        /** A bit of the mask is at the trait count. */
        MASK_BIT(writer ->
        {
            header(writer, SnapshotMessage.COMPLETE, 1);
            object(writer, 1, 0, 0, 1L << 6);
        }),
        /** The length of a trait is beyond the end. */
        TRAIT_LENGTH(writer ->
        {
            header(writer, SnapshotMessage.COMPLETE, 1);
            object(writer, 1, 0, 0, 1L);
            writer.writeVarInt(100);
        }),
        /** A byte follows the last object. */
        TRAILING(writer ->
        {
            header(writer, SnapshotMessage.COMPLETE, 1);
            object(writer, 1, 0, 0, 0L);
            writer.writeByte((byte) 7);
        });

        /** Writes the snapshot. */
        private final Consumer<NetWriter> content;

        /**
         * Creates an invalid snapshot.
         *
         * @param content Writes the bytes.
         */
        Invalid(Consumer<NetWriter> content)
        {
            this.content = content;
        }

        /**
         * Writes the snapshot.
         *
         * @return The writer holding the bytes.
         */
        NetWriter write()
        {
            final NetWriter writer = new NetWriter(SnapshotMessage.CAPACITY);
            content.accept(writer);
            return writer;
        }
    }

    /**
     * Writes the header of a snapshot: the kind, the tick {@link #TICK} and the object count.
     *
     * @param writer The writer.
     * @param kind The kind byte.
     * @param count The object count.
     */
    static void header(NetWriter writer, int kind, int count)
    {
        writer.writeByte((byte) kind);
        writer.writeVarInt(TICK);
        writer.writeVarInt(count);
    }

    /**
     * Writes the header of an object, without its traits.
     *
     * @param writer The writer.
     * @param networkId The network id.
     * @param typeRank The object type rank.
     * @param owner The owner.
     * @param mask The trait mask.
     */
    static void object(NetWriter writer, int networkId, int typeRank, int owner, long mask)
    {
        writer.writeVarInt(networkId);
        writer.writeVarInt(typeRank);
        writer.writeVarInt(owner);
        writer.writeVarLong(mask);
    }

    /**
     * Creates a message from the bytes of a writer.
     *
     * @param writer The writer.
     * @return The message.
     */
    static SnapshotMessage message(NetWriter writer)
    {
        final NetReader reader = new NetReader(SnapshotMessage.CAPACITY);
        reader.load(writer);
        final SnapshotMessage message = new SnapshotMessage();
        message.copyFrom(reader);
        return message;
    }

    /**
     * Private constructor.
     */
    private SnapshotBytes()
    {
        throw new UnsupportedOperationException();
    }
}
