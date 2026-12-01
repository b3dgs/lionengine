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
import com.b3dgs.lionengine.traits.Movable;

/**
 * Binds {@link TraitCodecContract} to the standard codec of {@link Movable} (REQ-MP-013, ADR-0130).
 */
final class MovableCodecTest extends TraitCodecContract<Movable>
{
    /** Invalid encodings: velocity x, velocity y, maximum speed. */
    private static final double[][] INVALID =
    {
        {Double.NaN, 0.0, 1.0},
        {0.0, Double.NEGATIVE_INFINITY, 1.0},
        {0.0, 0.0, -0.5},
        {0.0, 0.0, Double.NaN}
    };

    @Override
    protected ReplicatedTrait<Movable> getTrait()
    {
        return StandardCodecs.MOVABLE;
    }

    @Override
    protected int getSampleCount()
    {
        return 3;
    }

    @Override
    protected void setSample(Movable trait, int index)
    {
        trait.setVelocity(0.1 + index, -2.5 * (index + 1));
        if (index == 0)
        {
            trait.setMaxSpeed(Double.POSITIVE_INFINITY);
        }
        else
        {
            trait.setMaxSpeed(4.0 + index);
        }
    }

    @Override
    protected void setMoved(Movable from, Movable to)
    {
        to.setVelocity(from.getVelocityX(), from.getVelocityY());
        to.setMaxSpeed(from.getMaxSpeed());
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
