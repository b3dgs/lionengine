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
 * The contract of the trait codecs (ADR-0130 decision 4) bound to the codec of a unit (ADR-0288).
 */
final class UnitCodecTest extends TraitCodecContract<Unit>
{
    @Override
    protected ReplicatedTrait<Unit> getTrait()
    {
        return Codecs.UNIT;
    }

    @Override
    protected int getSampleCount()
    {
        return 2;
    }

    @Override
    protected void setSample(Unit trait, int index)
    {
        final Kind kind = index == 0 ? Kind.GOBLIN_DIGGER : Kind.SKELETON_ARCHER;
        trait.mirror(kind, index + 1, 10 + index, Facing.values()[index + 1], index == 0, 0.25 + index);
        trait.getFight().mirror(index == 1, 0.5 * index + 0.125);
        trait.getChore().mirror(index == 0 ? Load.WOOD : Load.GOLD, 3 + index, index + 1, index == 1);
    }

    @Override
    protected void setMoved(Unit from, Unit to)
    {
        to.mirror(from.getKind(),
                  from.getSide(),
                  from.getHealth(),
                  from.getFacing(),
                  from.isWalking(),
                  from.getPoseTime());
        to.getFight().mirror(from.getFight().isStriking(), from.getFight().getTime());
        final Chore chore = from.getChore();
        to.getChore().mirror(chore.getLoad(), chore.getAmount(), chore.getAction(), chore.isHidden());
    }

    @Override
    protected int getInvalidCount()
    {
        return 4;
    }

    @Override
    protected void writeInvalid(NetWriter writer, int index)
    {
        final Kind kind = index == 3 ? Kind.CRYPT : Kind.GOBLIN_DIGGER;
        writer.writeByte((byte) (index == 0 ? Kind.values().length : kind.ordinal()));
        writer.writeByte((byte) (index == 1 ? Side.COUNT + 1 : 1));
        writer.writeSignedVarInt(10);
        writer.writeByte((byte) 0);
        writer.writeBoolean(false);
        writer.writeDouble(index == 2 ? Double.NaN : 0.0);
        writer.writeBoolean(false);
        writer.writeDouble(0.0);
        writer.writeByte((byte) 0);
        writer.writeVarInt(0);
        writer.writeByte((byte) 0);
        writer.writeBoolean(false);
    }
}
