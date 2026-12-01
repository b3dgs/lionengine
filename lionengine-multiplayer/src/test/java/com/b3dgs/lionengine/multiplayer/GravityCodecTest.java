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
import com.b3dgs.lionengine.traits.Gravity;

/**
 * Binds {@link TraitCodecContract} to the standard codec of {@link Gravity} (REQ-MP-013, ADR-0130).
 */
final class GravityCodecTest extends TraitCodecContract<Gravity>
{
    /** Invalid encodings: acceleration, terminal velocity. */
    private static final double[][] INVALID =
    {
        {Double.NaN, 1.0},
        {Double.POSITIVE_INFINITY, 1.0},
        {-9.81, -1.0},
        {-9.81, Double.NaN}
    };

    @Override
    protected ReplicatedTrait<Gravity> getTrait()
    {
        return StandardCodecs.GRAVITY;
    }

    @Override
    protected int getSampleCount()
    {
        return 3;
    }

    @Override
    protected void setSample(Gravity trait, int index)
    {
        trait.setAcceleration(-9.81 - index);
        if (index == 0)
        {
            trait.setTerminalVelocity(Double.POSITIVE_INFINITY);
        }
        else
        {
            trait.setTerminalVelocity(20.0 + index);
        }
    }

    @Override
    protected void setMoved(Gravity from, Gravity to)
    {
        to.setAcceleration(from.getAcceleration());
        to.setTerminalVelocity(from.getTerminalVelocity());
    }

    @Override
    protected int getInvalidCount()
    {
        return INVALID.length;
    }

    @Override
    protected void writeInvalid(NetWriter writer, int index)
    {
        for (final double value : INVALID[index])
        {
            writer.writeDouble(value);
        }
    }
}
