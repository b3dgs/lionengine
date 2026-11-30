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
 * Registered game message types of a configuration, in registration order, immutable (REQ-NET-011, ADR-0109).
 *
 * <p>
 * Each delivery numbers its types from {@code 0} in registration order (their rank): a reliable message starts with
 * the unsigned varint of its rank plus {@value Protocol#SESSION_KINDS}, so that its first byte is a game byte (1 byte
 * for the first 96 reliable types, 2 up to {@value #MAX_RELIABLE}); an unreliable type is the stream of its rank,
 * without type byte (at most {@value #MAX_UNRELIABLE}, stream {@value Protocol#SESSION_STREAM} being the session's).
 * </p>
 */
final class MessageTypes
{
    /** No type. */
    static final MessageTypes NONE = new MessageTypes(new MessageType<?>[0]);
    /** Reliable types at most: their code fits a 2-byte varint. */
    static final int MAX_RELIABLE = (1 << (2 * NetWriter.GROUP_BITS)) - Protocol.SESSION_KINDS;
    /** Unreliable types at most: one game stream each. */
    static final int MAX_UNRELIABLE = Protocol.GAME_STREAMS;
    /** Bytes of the longest type code of a reliable message. */
    static final int MAX_CODE_BYTES = 2;

    /**
     * Creates the registration of types.
     *
     * @param types The types, in registration order.
     * @return The registration.
     * @throws IllegalArgumentException If the array or a type is {@code null}, an id is registered twice, or a delivery
     *             has too many types.
     */
    static MessageTypes of(MessageType<?>... types)
    {
        if (types == null)
        {
            throw new IllegalArgumentException("Missing message types");
        }
        final MessageType<?>[] copy = types.clone();
        int reliable = 0;
        int unreliable = 0;
        for (int i = 0; i < copy.length; i++)
        {
            checkType(copy, i);
            if (copy[i].delivery() == Delivery.RELIABLE)
            {
                reliable++;
            }
            else
            {
                unreliable++;
            }
        }
        if (reliable > MAX_RELIABLE || unreliable > MAX_UNRELIABLE)
        {
            throw new IllegalArgumentException("More than " + MAX_RELIABLE + " reliable or " + MAX_UNRELIABLE
                                               + " unreliable message types");
        }
        return new MessageTypes(copy);
    }

    /**
     * Checks a type against those before it.
     *
     * @param types The types.
     * @param index The index of the type checked.
     * @throws IllegalArgumentException If {@code null} or its id is registered before it.
     */
    private static void checkType(MessageType<?>[] types, int index)
    {
        final MessageType<?> type = types[index];
        if (type == null)
        {
            throw new IllegalArgumentException("Missing message type at " + index);
        }
        for (int i = 0; i < index; i++)
        {
            if (types[i].id().equals(type.id()))
            {
                throw new IllegalArgumentException("Message type registered twice: " + type.id());
            }
        }
    }

    /** Types, in registration order. */
    private final MessageType<?>[] types;
    /** Rank of each type within its delivery, by registration index. */
    private final int[] ranks;
    /** Registration index of each reliable type, by rank. */
    private final int[] reliable;
    /** Registration index of each unreliable type, by rank (its stream). */
    private final int[] unreliable;

    /**
     * Creates the registration.
     *
     * @param types The checked types, owned.
     */
    private MessageTypes(MessageType<?>[] types)
    {
        this.types = types;
        ranks = new int[types.length];
        int reliableCount = 0;
        for (int i = 0; i < types.length; i++)
        {
            if (types[i].delivery() == Delivery.RELIABLE)
            {
                reliableCount++;
            }
        }
        reliable = new int[reliableCount];
        unreliable = new int[types.length - reliableCount];
        int reliableRank = 0;
        int unreliableRank = 0;
        for (int i = 0; i < types.length; i++)
        {
            if (types[i].delivery() == Delivery.RELIABLE)
            {
                reliable[reliableRank] = i;
                ranks[i] = reliableRank;
                reliableRank++;
            }
            else
            {
                unreliable[unreliableRank] = i;
                ranks[i] = unreliableRank;
                unreliableRank++;
            }
        }
    }

    /**
     * Returns the id of a type.
     *
     * @param index The registration index.
     * @return The registry id.
     */
    String getId(int index)
    {
        return types[index].id();
    }

    /**
     * Returns the delivery of a type.
     *
     * @param index The registration index.
     * @return The delivery.
     */
    Delivery getDelivery(int index)
    {
        return types[index].delivery();
    }

    /**
     * Returns the number of types.
     *
     * @return The number of registered types.
     */
    int size()
    {
        return types.length;
    }

    /**
     * Finds a type.
     *
     * @param type The type.
     * @return Its registration index, or {@code -1} if not registered (compared by equality: the same id, delivery and
     *         codec).
     */
    int indexOf(MessageType<?> type)
    {
        int index = -1;
        for (int i = 0; index < 0 && i < types.length; i++)
        {
            if (types[i].equals(type))
            {
                index = i;
            }
        }
        return index;
    }

    /**
     * Returns the rank of a type within its delivery.
     *
     * @param index The registration index.
     * @return The rank: the stream of an unreliable type, the code less {@value Protocol#SESSION_KINDS} of a reliable
     *         one.
     */
    int getRank(int index)
    {
        return ranks[index];
    }

    /**
     * Returns the number of reliable types.
     *
     * @return The number of reliable types.
     */
    int getReliableCount()
    {
        return reliable.length;
    }

    /**
     * Returns the number of unreliable types.
     *
     * @return The number of unreliable types.
     */
    int getUnreliableCount()
    {
        return unreliable.length;
    }

    /**
     * Returns the registration index of a reliable type.
     *
     * @param rank The rank, in [0, {@link #getReliableCount()}[.
     * @return The registration index.
     */
    int getReliableIndex(int rank)
    {
        return reliable[rank];
    }

    /**
     * Returns the registration index of an unreliable type.
     *
     * @param stream The stream, in [0, {@link #getUnreliableCount()}[.
     * @return The registration index.
     */
    int getUnreliableIndex(int stream)
    {
        return unreliable[stream];
    }
}
