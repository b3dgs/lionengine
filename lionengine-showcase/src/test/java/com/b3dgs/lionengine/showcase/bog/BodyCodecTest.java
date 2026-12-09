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
 * The contract of the trait codecs (ADR-0130 decision 4) bound to the codec of a body (ADR-0288).
 */
final class BodyCodecTest extends TraitCodecContract<Body>
{
    @Override
    protected ReplicatedTrait<Body> getTrait()
    {
        return Codecs.BODY;
    }

    @Override
    protected int getSampleCount()
    {
        return 2;
    }

    @Override
    protected void setSample(Body trait, int index)
    {
        trait.lay(index == 0 ? Kind.GOBLIN_RAIDER : Kind.SKELETON_GUARD, index + 1, Facing.values()[index]);
        trait.age(1.5 + index);
    }

    @Override
    protected void setMoved(Body from, Body to)
    {
        to.lay(from.getKind(), from.getSide(), from.getFacing());
        to.age(from.getTime());
    }

    @Override
    protected int getInvalidCount()
    {
        return 2;
    }

    @Override
    protected void writeInvalid(NetWriter writer, int index)
    {
        writer.writeByte((byte) 0);
        writer.writeByte((byte) 1);
        writer.writeByte((byte) (index == 0 ? Facing.values().length : 0));
        writer.writeDouble(index == 1 ? Double.NEGATIVE_INFINITY : 0.5);
    }
}
