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
 * A command of {@link NetworkInputExample}: the player orders its car back to a position. A {@code RELIABLE} game
 * message, applied by the server during the tick it is received (REQ-MP-009, ADR-0116).
 *
 * @param x The horizontal position ordered, in meters.
 */
record HomeOrder(double x)
{
    /** The message type, registered after those of the schema on both sides. */
    static final MessageType<HomeOrder> TYPE = new MessageType<>("demo:home", Delivery.RELIABLE, new Codec());

    /**
     * The codec: the position as an exact {@code double}, refused when not finite.
     */
    private static final class Codec implements MessageCodec<HomeOrder>
    {
        /**
         * Creates the codec.
         */
        Codec()
        {
            super();
        }

        @Override
        public void write(NetWriter writer, HomeOrder message)
        {
            writer.writeDouble(message.x());
        }

        @Override
        public HomeOrder read(NetReader reader)
        {
            final double x = reader.readDouble();
            if (!Double.isFinite(x))
            {
                reader.fail();
            }
            return new HomeOrder(x);
        }
    }
}
