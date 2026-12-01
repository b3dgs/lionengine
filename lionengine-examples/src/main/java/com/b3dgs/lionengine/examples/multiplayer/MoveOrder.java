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
package com.b3dgs.lionengine.examples.multiplayer;

import com.b3dgs.lionengine.network.Delivery;
import com.b3dgs.lionengine.network.MessageCodec;
import com.b3dgs.lionengine.network.MessageType;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;

/**
 * A command of {@link OrdersExample}: the player orders a group of its units to a place, where they line up in rows of
 * ten. A {@code RELIABLE} game message, applied by the server during the tick it is received, after it checked that
 * the units are the sender's (REQ-MP-009, ADR-0118).
 *
 * @param first The first unit of the group, an index among the units of the player.
 * @param count The number of units of the group.
 * @param x The horizontal position of the first unit, in meters.
 * @param y The vertical position of the first unit, in meters.
 */
record MoveOrder(int first, int count, double x, double y)
{
    /** The message type, registered after those of the schema on both sides. */
    static final MessageType<MoveOrder> TYPE = new MessageType<>("demo:move", Delivery.RELIABLE, new Codec());

    /**
     * The codec: the group as two varints, the place as two exact {@code double} values, refused when not finite.
     */
    private static final class Codec implements MessageCodec<MoveOrder>
    {
        /**
         * Creates the codec.
         */
        Codec()
        {
            super();
        }

        @Override
        public void write(NetWriter writer, MoveOrder message)
        {
            writer.writeVarInt(message.first());
            writer.writeVarInt(message.count());
            writer.writeDouble(message.x());
            writer.writeDouble(message.y());
        }

        @Override
        public MoveOrder read(NetReader reader)
        {
            final int first = reader.readVarInt();
            final int count = reader.readVarInt();
            final double x = reader.readDouble();
            final double y = reader.readDouble();
            if (!Double.isFinite(x + y))
            {
                reader.fail();
            }
            return new MoveOrder(first, count, x, y);
        }
    }
}
