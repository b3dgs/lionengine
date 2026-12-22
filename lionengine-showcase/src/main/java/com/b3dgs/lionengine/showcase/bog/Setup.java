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
 * The setup of a network match the host chooses in the lobby, {@code bog:setup} (ADR-0288): the map, the seed of the
 * match (that draws the random map) and the fog, sent reliably by the server to every player at each change and to a
 * player joining.
 *
 * <p>
 * Encoding: the map and the fog (a byte each), the seed (8 bytes).
 * </p>
 *
 * @param map The map.
 * @param seed The seed of the match and of the random map.
 * @param fog The fog.
 * @since 11.0.0
 */
public record Setup(MapChoice map, long seed, Fog fog)
{
    /** The message type, registered after the replication of the schema on both sides. */
    public static final MessageType<Setup> TYPE = new MessageType<>("bog:setup", Delivery.RELIABLE, new Codec());

    /** The maps, by ordinal. */
    private static final MapChoice[] MAPS = MapChoice.values();
    /** The fogs, by ordinal. */
    private static final Fog[] FOGS = Fog.values();

    /**
     * The codec of a setup; refuses a map or a fog out of range.
     */
    private static final class Codec implements MessageCodec<Setup>
    {
        /**
         * Creates the codec.
         */
        Codec()
        {
            super();
        }

        @Override
        public void write(NetWriter writer, Setup message)
        {
            Codecs.writeSmall(writer, message.map().ordinal());
            writer.writeLong(message.seed());
            Codecs.writeSmall(writer, message.fog().ordinal());
        }

        @Override
        public Setup read(NetReader reader)
        {
            final MapChoice map = Codecs.readValue(reader, MAPS);
            final long seed = reader.readLong();
            return new Setup(map, seed, Codecs.readValue(reader, FOGS));
        }
    }
}
