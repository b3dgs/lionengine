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
 * The contract of the trait codecs (ADR-0130 decision 4) bound to the codec of a mine (ADR-0288).
 */
final class MineCodecTest extends TraitCodecContract<Mine>
{
    @Override
    protected ReplicatedTrait<Mine> getTrait()
    {
        return Codecs.MINE;
    }

    @Override
    protected int getSampleCount()
    {
        return 2;
    }

    @Override
    protected void setSample(Mine trait, int index)
    {
        trait.mirror(10 + index, 20 - index, 4000 + index, index + 1);
    }

    @Override
    protected void setMoved(Mine from, Mine to)
    {
        to.mirror(from.getCellX(), from.getCellY(), from.getGold(), from.getInside());
    }

    @Override
    protected int getInvalidCount()
    {
        return 1;
    }

    @Override
    protected void writeInvalid(NetWriter writer, int index)
    {
        writer.writeSignedVarInt(1);
        writer.writeSignedVarInt(1);
        writer.writeByte((byte) 0x80);
        writer.writeByte((byte) 0x80);
        writer.writeByte((byte) 0x80);
        writer.writeByte((byte) 0x80);
        writer.writeByte((byte) 0x80);
        writer.writeByte((byte) 0x80);
    }
}
