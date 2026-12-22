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
 * A change of a cell of the map on the wire, {@code bog:tile} (ADR-0288): sent reliably by the server to every player
 * from the tile listeners of its layers, and applied by each player to the same layer of its own map. A tree felled is
 * sent as the destruction of its cell of the {@code forest} layer, which the player destroys in turn
 * ({@code TileMap.destroy}, its neighbours taking their borders as on the server); a stump or a rubble is sent as the
 * tile set in the {@code ground} layer.
 *
 * <p>
 * Encoding: the layer, the cell (two bytes, the map being of {@value Level#SIZE} cells), the tile (a signed varint).
 * </p>
 *
 * @param layer The layer, {@link Level#GROUND_LAYER} or {@link Level#FOREST_LAYER}.
 * @param x The column of the cell.
 * @param y The row of the cell.
 * @param tile The tile set in the ground layer; unused for the forest, whose cell is destroyed.
 * @since 11.0.0
 */
public record TileChange(int layer, int x, int y, int tile)
{
    /** The message type, registered after the replication of the schema on both sides. */
    public static final MessageType<TileChange> TYPE = new MessageType<>("bog:tile", Delivery.RELIABLE, new Codec());

    /**
     * The codec of a change; refuses a layer other than the ground and the forest, and a cell outside the map.
     */
    private static final class Codec implements MessageCodec<TileChange>
    {
        /**
         * Creates the codec.
         */
        Codec()
        {
            super();
        }

        @Override
        public void write(NetWriter writer, TileChange message)
        {
            Codecs.writeSmall(writer, message.layer());
            Codecs.writeSmall(writer, message.x());
            Codecs.writeSmall(writer, message.y());
            writer.writeSignedVarInt(message.tile());
        }

        @Override
        public TileChange read(NetReader reader)
        {
            final int layer = Codecs.readSmall(reader, Level.FOREST_LAYER);
            if (layer != Level.GROUND_LAYER && layer != Level.FOREST_LAYER)
            {
                reader.fail();
            }
            final int x = Codecs.readSmall(reader, Level.SIZE - 1);
            final int y = Codecs.readSmall(reader, Level.SIZE - 1);
            return new TileChange(layer, x, y, reader.readSignedVarInt());
        }
    }
}
