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
 * The start of a network match, {@code bog:start} (ADR-0288): sent reliably by the server to every player when the
 * host starts it, with the setup, the faction of each side and the tick the rules start at, the current tick of the
 * session plus {@value Wire#START_DELAY}; each player opens its match on it, with the world epoch of the server world
 * (ADR-0130 decision 7).
 *
 * <p>
 * Encoding: the setup as {@link Setup}, the factions of sides 1 and 2 (a byte each), the tick and the epoch (varints).
 * </p>
 *
 * @param setup The map, the seed and the fog.
 * @param first The faction of side 1, the host's.
 * @param second The faction of side 2.
 * @param tick The tick of the session the rules start at.
 * @param epoch The world epoch of the server world.
 * @since 11.0.0
 */
public record Start(Setup setup, Faction first, Faction second, int tick, int epoch)
{
    /** The message type, registered after the replication of the schema on both sides. */
    public static final MessageType<Start> TYPE = new MessageType<>("bog:start", Delivery.RELIABLE, new Codec());

    /** The factions, by ordinal. */
    private static final Faction[] FACTIONS = Faction.values();

    /**
     * Returns the faction of a side.
     *
     * @param side The side, {@code 1} or {@code 2}.
     * @return Its faction.
     */
    public Faction getFaction(int side)
    {
        return side == 1 ? first : second;
    }

    /**
     * The codec of a start; refuses a map, a fog or a faction out of range.
     */
    private static final class Codec implements MessageCodec<Start>
    {
        /**
         * Creates the codec.
         */
        Codec()
        {
            super();
        }

        @Override
        public void write(NetWriter writer, Start message)
        {
            Setup.TYPE.codec().write(writer, message.setup());
            Codecs.writeSmall(writer, message.first().ordinal());
            Codecs.writeSmall(writer, message.second().ordinal());
            writer.writeVarInt(message.tick());
            writer.writeVarInt(message.epoch());
        }

        @Override
        public Start read(NetReader reader)
        {
            final Setup setup = Setup.TYPE.codec().read(reader);
            final Faction first = Codecs.readValue(reader, FACTIONS);
            final Faction second = Codecs.readValue(reader, FACTIONS);
            final int tick = reader.readVarInt();
            return new Start(setup, first, second, tick, reader.readVarInt());
        }
    }
}
