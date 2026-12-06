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
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionRole;

/**
 * Binds {@link TraitCodecContract} to the standard codec of {@link Collidable} (REQ-MP-013, ADR-0130).
 */
final class CollidableCodecTest extends TraitCodecContract<Collidable>
{
    /** Invalid radii of a circle: negative, not finite, or whose double is not finite. */
    private static final double[] INVALID_RADII =
    {
        -0.5, Double.NaN, Double.MAX_VALUE
    };
    /** Invalid encodings of a box: width, height, offset x, offset y. */
    private static final double[][] INVALID =
    {
        {-1.0, 1.0, 0.0, 0.0},
        {1.0, Double.POSITIVE_INFINITY, 0.0, 0.0},
        {1.0, 1.0, Double.NaN, 0.0},
        {1.0, 1.0, 0.0, Double.NEGATIVE_INFINITY}
    };
    /** Invalid role bytes. */
    private static final byte[] INVALID_ROLES =
    {
        (byte) CollisionRole.values().length, (byte) -1
    };

    @Override
    protected ReplicatedTrait<Collidable> getTrait()
    {
        return StandardCodecs.COLLIDABLE;
    }

    @Override
    protected int getSampleCount()
    {
        return 4;
    }

    @Override
    protected void setSample(Collidable trait, int index)
    {
        if (index == 3)
        {
            trait.setRadius(0.625);
        }
        else
        {
            trait.setSize(0.75 + index, 1.5 + index);
        }
        trait.setOffset(-0.25 * (index + 1), 0.125 + index);
        trait.setLayer(1 << index);
        trait.setMask(~(1 << index));
        trait.setTrigger(index == 1);
        trait.setSwept(index == 2);
        trait.setRole(CollisionRole.values()[index % CollisionRole.values().length]);
    }

    @Override
    protected void setMoved(Collidable from, Collidable to)
    {
        to.setSize(from.getWidth(), from.getHeight());
    }

    @Override
    protected int getInvalidCount()
    {
        return INVALID.length + INVALID_RADII.length + 3 + INVALID_ROLES.length;
    }

    @Override
    protected void writeInvalid(NetWriter writer, int index)
    {
        if (index < INVALID.length)
        {
            writer.writeBoolean(false);
            for (final double value : INVALID[index])
            {
                writer.writeDouble(value);
            }
            writer.writeInt(1);
            writer.writeInt(1);
            writer.writeBoolean(false);
            writer.writeBoolean(false);
            writer.writeByte((byte) 0);
        }
        else if (index < INVALID.length + INVALID_RADII.length)
        {
            writer.writeBoolean(true);
            writer.writeDouble(INVALID_RADII[index - INVALID.length]);
            writer.writeDouble(0.0);
            writer.writeDouble(0.0);
            writer.writeInt(1);
            writer.writeInt(1);
            writer.writeBoolean(false);
            writer.writeBoolean(false);
            writer.writeByte((byte) 0);
        }
        else if (index == INVALID.length + INVALID_RADII.length)
        {
            writer.writeByte((byte) 2);
        }
        else if (index >= INVALID.length + INVALID_RADII.length + 3)
        {
            writer.writeBoolean(false);
            for (int i = 0; i < 4; i++)
            {
                writer.writeDouble(1.0);
            }
            writer.writeInt(1);
            writer.writeInt(1);
            writer.writeBoolean(false);
            writer.writeBoolean(false);
            writer.writeByte(INVALID_ROLES[index - INVALID.length - INVALID_RADII.length - 3]);
        }
        else
        {
            writer.writeBoolean(false);
            for (int i = 0; i < 4; i++)
            {
                writer.writeDouble(1.0);
            }
            writer.writeInt(1);
            writer.writeInt(1);
            final boolean badTrigger = index == INVALID.length + INVALID_RADII.length + 1;
            if (!badTrigger)
            {
                writer.writeBoolean(false);
            }
            writer.writeByte((byte) 2);
            writer.writeByte((byte) 0);
        }
    }
}
