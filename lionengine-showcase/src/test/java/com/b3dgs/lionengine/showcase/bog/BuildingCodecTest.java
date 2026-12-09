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
 * The contract of the trait codecs (ADR-0130 decision 4) bound to the codec of a building (ADR-0288).
 */
final class BuildingCodecTest extends TraitCodecContract<Building>
{
    @Override
    protected ReplicatedTrait<Building> getTrait()
    {
        return Codecs.BUILDING;
    }

    @Override
    protected int getSampleCount()
    {
        return 2;
    }

    @Override
    protected void setSample(Building trait, int index)
    {
        final Kind kind = index == 0 ? Kind.GREAT_HUT : Kind.GRAVEYARD;
        trait.mirror(kind, index + 1, 4 + index, 50 - index);
        trait.mirror(200 + index, index + 1, 1.5 + index, 0.75 * index, index == 1);
        for (int slot = 0; slot <= index; slot++)
        {
            trait.enqueue(index == 0 ? Kind.GOBLIN_DIGGER : Kind.BONE_THRALL);
        }
    }

    @Override
    protected void setMoved(Building from, Building to)
    {
        to.mirror(from.getKind(), from.getSide(), from.getCellX(), from.getCellY());
        to.mirror(from.getHealth(), from.getStage(), from.getWork(), from.getTraining(), from.isTraining());
        for (int slot = 0; slot < from.getQueueSize(); slot++)
        {
            to.enqueue(from.getQueued(slot));
        }
    }

    @Override
    protected int getInvalidCount()
    {
        return 4;
    }

    @Override
    protected void writeInvalid(NetWriter writer, int index)
    {
        writer.writeByte((byte) (index == 3 ? Kind.GOBLIN_DIGGER : Kind.GREAT_HUT).ordinal());
        writer.writeByte((byte) 1);
        writer.writeSignedVarInt(4);
        writer.writeSignedVarInt(4);
        writer.writeSignedVarInt(100);
        writer.writeByte((byte) (index == 0 ? Building.GONE + 1 : Building.COMPLETE));
        writer.writeDouble(index == 1 ? Double.POSITIVE_INFINITY : 1.0);
        writer.writeDouble(0.0);
        writer.writeBoolean(false);
        writer.writeByte((byte) (index == 2 ? Building.QUEUE + 1 : 0));
    }
}
