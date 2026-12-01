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
package com.b3dgs.lionengine.multiplayer;

import com.b3dgs.lionengine.network.NetWriter;
import com.b3dgs.lionengine.traits.Lifetime;

/**
 * Binds {@link TraitCodecContract} to the standard codec of {@link Lifetime} (REQ-MP-013, ADR-0130).
 */
final class LifetimeCodecTest extends TraitCodecContract<Lifetime>
{
    /** Invalid encodings: the duration. */
    private static final double[] INVALID =
    {
        -0.5, Double.NaN, Double.NEGATIVE_INFINITY
    };

    @Override
    protected ReplicatedTrait<Lifetime> getTrait()
    {
        return StandardCodecs.LIFETIME;
    }

    @Override
    protected int getSampleCount()
    {
        return 3;
    }

    @Override
    protected void setSample(Lifetime trait, int index)
    {
        if (index == 0)
        {
            trait.setDuration(1.5);
        }
        else
        {
            trait.setDuration(index * 0.25);
        }
    }

    @Override
    protected void setMoved(Lifetime from, Lifetime to)
    {
        to.setDuration(from.getDuration());
    }

    @Override
    protected int getInvalidCount()
    {
        return INVALID.length;
    }

    @Override
    protected void writeInvalid(NetWriter writer, int index)
    {
        writer.writeDouble(INVALID[index]);
    }
}
