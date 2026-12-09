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

import com.b3dgs.lionengine.multiplayer.ReplicatedTrait;
import com.b3dgs.lionengine.multiplayer.TraitCodecContract;
import com.b3dgs.lionengine.network.NetWriter;

/**
 * The contract of the trait codecs (ADR-0130 decision 4) bound to the codec of a side (ADR-0288).
 */
final class SideCodecTest extends TraitCodecContract<Side>
{
    @Override
    protected ReplicatedTrait<Side> getTrait()
    {
        return Codecs.SIDE;
    }

    @Override
    protected int getSampleCount()
    {
        return 2;
    }

    @Override
    protected void setSample(Side trait, int index)
    {
        trait.seat(index + 1, index == 0 ? Faction.GOBLINS : Faction.SKELETONS);
        trait.mirror(500 - index, 300 + index, 4 + index, 5 + index);
        for (int statistic = 0; statistic < Side.STATISTICS; statistic++)
        {
            trait.setCount(statistic, statistic + index);
        }
        trait.mirror(index == 1, index == 0, 12.5 + index);
    }

    @Override
    protected void setMoved(Side from, Side to)
    {
        to.copy(from, from.getTime());
    }

    @Override
    protected int getInvalidCount()
    {
        return 3;
    }

    @Override
    protected void writeInvalid(NetWriter writer, int index)
    {
        writer.writeByte((byte) (index == 0 ? Side.COUNT + 1 : 1));
        writer.writeByte((byte) (index == 1 ? Faction.values().length : 0));
        writer.writeSignedVarInt(0);
        writer.writeSignedVarInt(0);
        writer.writeVarInt(0);
        writer.writeVarInt(0);
        for (int statistic = 0; statistic < Side.STATISTICS; statistic++)
        {
            writer.writeVarInt(0);
        }
        writer.writeBoolean(false);
        writer.writeBoolean(false);
        writer.writeDouble(index == 2 ? Double.NaN : 0.0);
    }
}
