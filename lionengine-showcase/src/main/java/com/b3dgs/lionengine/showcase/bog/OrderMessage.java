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
package com.b3dgs.lionengine.showcase.bog;

import com.b3dgs.lionengine.network.Delivery;
import com.b3dgs.lionengine.network.MessageCodec;
import com.b3dgs.lionengine.network.MessageType;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;

/**
 * An order of a player on the wire, {@code bog:order} (ADR-0288): sent reliably by the client of each player, the
 * host's own included, and applied by the server in the step it receives it (ADR-0038 section 6). The objects it names
 * are their network ids, since the objects of a client are not those of the server; the side is not sent: the server
 * takes the side of the player that sent it.
 *
 * <p>
 * Encoding: the type (a byte), the number of units (a varint, at most {@value #MAX_UNITS}) and their network ids
 * (varints), the point as two exact {@code double} values (finite), the network id of the object it acts on (a varint,
 * {@value #NONE} for none), the kind plus one (a byte, {@code 0} for none).
 * </p>
 *
 * @since 11.0.0
 */
public final class OrderMessage
{
    /** The message type, registered after the replication of the schema on both sides. */
    public static final MessageType<OrderMessage> TYPE = new MessageType<>("bog:order", Delivery.RELIABLE, new Codec());
    /** No object: network ids start at {@code 1}. */
    public static final int NONE = 0;
    /** The most units an order names. */
    public static final int MAX_UNITS = 256;

    /** The types, by ordinal. */
    private static final OrderType[] TYPES = OrderType.values();
    /** The kinds, by ordinal. */
    private static final Kind[] KINDS = Kind.values();

    /** The type of the order. */
    private final OrderType order;
    /** The network ids of the units. */
    private final int[] units;
    /** The horizontal coordinate, in meters, or the slot. */
    private final double x;
    /** The vertical coordinate, in meters. */
    private final double y;
    /** The network id of the object it acts on, {@link #NONE} for none. */
    private final int target;
    /** The kind to build or to train, {@code null} for none. */
    private final Kind kind;

    /**
     * Creates an order on the wire.
     *
     * @param type The type.
     * @param units The network ids of the units, owned by the command.
     * @param x The horizontal coordinate, in meters, or the slot.
     * @param y The vertical coordinate, in meters.
     * @param target The network id of the object it acts on, {@link #NONE} for none.
     * @param kind The kind, {@code null} for none.
     */
    public OrderMessage(OrderType type, int[] units, double x, double y, int target, Kind kind)
    {
        order = type;
        this.units = units;
        this.x = x;
        this.y = y;
        this.target = target;
        this.kind = kind;
    }

    /**
     * Returns the type.
     *
     * @return The type.
     */
    public OrderType getType()
    {
        return order;
    }

    /**
     * Returns the number of units.
     *
     * @return The count.
     */
    public int getCount()
    {
        return units.length;
    }

    /**
     * Returns the network id of a unit.
     *
     * @param index The index.
     * @return The network id.
     */
    public int getUnit(int index)
    {
        return units[index];
    }

    /**
     * Returns the horizontal coordinate.
     *
     * @return The coordinate, in meters, or the slot.
     */
    public double getX()
    {
        return x;
    }

    /**
     * Returns the vertical coordinate.
     *
     * @return The coordinate, in meters.
     */
    public double getY()
    {
        return y;
    }

    /**
     * Returns the network id of the object it acts on.
     *
     * @return The network id, {@link #NONE} for none.
     */
    public int getTarget()
    {
        return target;
    }

    /**
     * Returns the kind.
     *
     * @return The kind, {@code null} for none.
     */
    public Kind getKind()
    {
        return kind;
    }

    /**
     * Reads the network ids of the units of an order; fails the reader above {@value #MAX_UNITS}.
     *
     * @param reader The reader.
     * @return The network ids, at most {@value #MAX_UNITS}.
     */
    static int[] readUnits(NetReader reader)
    {
        final int count = reader.readVarInt();
        final int[] units = new int[Math.clamp(count, 0, MAX_UNITS)];
        if (count != units.length)
        {
            reader.fail();
        }
        for (int i = 0; i < units.length; i++)
        {
            units[i] = reader.readVarInt();
        }
        return units;
    }

    /**
     * The codec of an order on the wire; refuses a type or a kind out of range, too many units and a point not finite.
     */
    private static final class Codec implements MessageCodec<OrderMessage>
    {
        /**
         * Creates the codec.
         */
        Codec()
        {
            super();
        }

        @Override
        public void write(NetWriter writer, OrderMessage message)
        {
            Codecs.writeSmall(writer, message.order.ordinal());
            writer.writeVarInt(message.units.length);
            for (final int unit : message.units)
            {
                writer.writeVarInt(unit);
            }
            writer.writeDouble(message.x);
            writer.writeDouble(message.y);
            writer.writeVarInt(message.target);
            Codecs.writeSmall(writer, message.kind == null ? 0 : message.kind.ordinal() + 1);
        }

        @Override
        public OrderMessage read(NetReader reader)
        {
            final OrderType type = Codecs.readValue(reader, TYPES);
            final int[] units = readUnits(reader);
            final double x = Codecs.readFinite(reader);
            final double y = Codecs.readFinite(reader);
            final int target = reader.readVarInt();
            final int kind = Codecs.readSmall(reader, KINDS.length);
            return new OrderMessage(type, units, x, y, target, kind == 0 ? null : KINDS[kind - 1]);
        }
    }
}
