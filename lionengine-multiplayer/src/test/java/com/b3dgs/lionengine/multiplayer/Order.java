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

import com.b3dgs.lionengine.network.MessageCodec;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;

/**
 * A command of the tests, an RTS-style order with a number, sent as a {@code RELIABLE} game message (REQ-MP-009).
 */
final class Order
{
    /** Registry id of the message type. */
    static final String TYPE_ID = "test:order";

    /**
     * The codec of the orders: the number as a varint, read into a new order.
     */
    static final class Codec implements MessageCodec<Order>
    {
        /**
         * Creates the codec.
         */
        Codec()
        {
            super();
        }

        @Override
        public void write(NetWriter writer, Order message)
        {
            writer.writeVarInt(message.getNumber());
        }

        @Override
        public Order read(NetReader reader)
        {
            return new Order(reader.readVarInt());
        }

        @Override
        public boolean equals(Object object)
        {
            return object instanceof Codec;
        }

        @Override
        public int hashCode()
        {
            return Codec.class.getName().hashCode();
        }
    }

    /** The number of the order. */
    private final int number;

    /**
     * Creates an order.
     *
     * @param number The number.
     */
    Order(int number)
    {
        this.number = number;
    }

    /**
     * Returns the number.
     *
     * @return The number.
     */
    int getNumber()
    {
        return number;
    }
}
