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
 * The contract of the trait codecs (ADR-0130 decision 4) bound to the codec of a shot (ADR-0288).
 */
final class ShotCodecTest extends TraitCodecContract<Shot>
{
    @Override
    protected ReplicatedTrait<Shot> getTrait()
    {
        return Codecs.SHOT;
    }

    @Override
    protected int getSampleCount()
    {
        return 2;
    }

    @Override
    protected void setSample(Shot trait, int index)
    {
        trait.launch(index == 0 ? Kind.GOBLIN_SLINGER : Kind.SKELETON_ARCHER, index + 1, Fight.NONE, Fight.NONE, 0);
        trait.aim(3.5 + index, 7.25 - index);
    }

    @Override
    protected void setMoved(Shot from, Shot to)
    {
        to.launch(from.getKind(), from.getSide(), Fight.NONE, Fight.NONE, 0);
        to.aim(from.getAimX(), from.getAimY());
    }

    @Override
    protected int getInvalidCount()
    {
        return 2;
    }

    @Override
    protected void writeInvalid(NetWriter writer, int index)
    {
        writer.writeByte((byte) (index == 0 ? Kind.values().length : 0));
        writer.writeByte((byte) 1);
        writer.writeDouble(index == 1 ? Double.NaN : 1.0);
        writer.writeDouble(1.0);
    }
}
