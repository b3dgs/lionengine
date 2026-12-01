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
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Binds {@link TraitCodecContract} to the standard codec of {@link Transformable} (REQ-MP-013, ADR-0130).
 */
final class TransformableCodecTest extends TraitCodecContract<Transformable>
{
    /** Invalid encodings: x, y, previous x, previous y, width, height. */
    private static final double[][] INVALID =
    {
        {Double.NaN, 0.0, 0.0, 0.0, 1.0, 1.0},
        {0.0, Double.POSITIVE_INFINITY, 0.0, 0.0, 1.0, 1.0},
        {0.0, 0.0, Double.NEGATIVE_INFINITY, 0.0, 1.0, 1.0},
        {0.0, 0.0, 0.0, Double.NaN, 1.0, 1.0},
        {0.0, 0.0, 0.0, 0.0, -1.0, 1.0},
        {0.0, 0.0, 0.0, 0.0, 1.0, Double.POSITIVE_INFINITY}
    };

    @Override
    protected ReplicatedTrait<Transformable> getTrait()
    {
        return StandardCodecs.TRANSFORMABLE;
    }

    @Override
    protected int getSampleCount()
    {
        return 3;
    }

    @Override
    protected void setSample(Transformable trait, int index)
    {
        trait.setPosition(1.25 + index, -3.5 - index * 0.1);
        trait.setPreviousPosition(1.0 + index, -3.0 - index * 0.3);
        trait.setSize(0.5 + index, 2.0 + index * 0.7);
    }

    @Override
    protected void setMoved(Transformable from, Transformable to)
    {
        to.setPosition(from.getX() + 0.3, from.getY() - 7.1);
        to.setPreviousPosition(from.getPreviousX() - 0.2, from.getPreviousY() + 1.0 / 3.0);
        to.setSize(from.getWidth(), from.getHeight());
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
